package com.zhongjie.farm.task;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.agent.FieldConditions;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import com.zhongjie.farm.service.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/** Append current observations only. Missing observations are persisted as gaps, never backfilled. */
@Component
public class WeatherSimTask {
    @Resource private LandPlotMapper landPlotMapper;
    @Resource private CropTypeMapper cropTypeMapper;
    @Resource private SimWeatherMapper simWeatherMapper;
    @Resource private WarnRecordMapper warnRecordMapper;
    @Resource private RealWeatherService realWeather;
    @Resource private WeatherSchema schema;
    @Resource private FieldConditions conditions;
    @Value("${ai.weather.simulation-enabled:false}") private boolean simulationEnabled;
    private final ObjectMapper json=new ObjectMapper();
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(WeatherSimTask.class);

    @Scheduled(initialDelay=10000,fixedDelay=3600000)
    public synchronized void hourlySimulate() {
        try {
            schema.ensure();List<LandPlot> plots=landPlotMapper.selectActivePlots();if(plots==null)return;
            Map<String,RealWeatherService.FetchResult> cache=new HashMap<>();
            for(LandPlot plot:plots) {
                try {
                    String location=location(plot);
                    RealWeatherService.FetchResult result=location.isEmpty()?new RealWeatherService.FetchResult(null,"未填写地块坐标或田块地区"):cache.computeIfAbsent(location,realWeather::fetch);
                    persist(plot,result,simulationEnabled);
                }catch(Exception failure){LOG.warn("地块{}天气更新未完成（{}），保留已有历史",plot.getPlotId(),failure.getClass().getSimpleName());}
            }
        }catch(Exception failure){LOG.warn("环境更新暂未完成（{}），未清空历史",failure.getClass().getSimpleName());}
    }
    public synchronized void refreshPlot(LandPlot plot) throws Exception {
        schema.ensure();
        String region = location(plot);
        SimWeather latest = simWeatherMapper.selectLatestByPlot(plot.getPlotId());
        if (latest != null && latest.getSourceInfo() != null) {
            com.fasterxml.jackson.databind.JsonNode source = json.readTree(latest.getSourceInfo());
            if (region.equals(source.path("requestedLocation").asText())
                && System.currentTimeMillis() - source.path("fetchedAt").asLong() < 300000) return;
        }
        RealWeatherService.FetchResult result = region.isEmpty()
            ? new RealWeatherService.FetchResult(null, "请在田块资料中填写地区")
            : realWeather.fetch(region);
        persist(plot, result, false);
    }

    private void persist(LandPlot plot, RealWeatherService.FetchResult result, boolean demo) throws Exception {
        SimWeather row=collect(plot.getPlotId(),result,demo);
        SimWeather latest=simWeatherMapper.selectLatestByPlot(plot.getPlotId());
        if(sameObservation(latest,row))return;
        com.fasterxml.jackson.databind.node.ObjectNode source = (com.fasterxml.jackson.databind.node.ObjectNode) json.readTree(row.getSourceInfo());
        source.put("requestedLocation", location(plot));
        row.setSourceInfo(json.writeValueAsString(source));
        simWeatherMapper.insertOne(row);
        CropType crop=plot.getCropId()==null?null:cropTypeMapper.selectById(plot.getCropId());
        List<WarnRecord> warnings=checkWarn(row,crop);
        for(WarnRecord warning:warnings) {
            if (warnRecordMapper.countActiveByPlotKind(warning.getPlotId(), warning.getWarnKind()) > 0) continue;
            warnRecordMapper.insertOne(warning);
        }
        if(!warnings.isEmpty())simWeatherMapper.updateWarnLevel(row.getWeatherId(),warnings.stream().mapToInt(WarnRecord::getWarnGrade).max().orElse(0));
    }
    private String location(LandPlot plot) {
        if(plot.getPlotLat()!=null&&plot.getPlotLng()!=null)return plot.getPlotLat().toPlainString()+":"+plot.getPlotLng().toPlainString();
        FieldConditions.Snapshot saved=conditions.read(plot.getPlotId(),plot.getFarmerId(),plot.getCropId());
        return saved==null||saved.region==null?"":saved.region.trim();
    }
    SimWeather collect(Long plotId,RealWeatherService.FetchResult result,boolean demo) throws Exception {
        Date fetched=new Date();SimWeather row=new SimWeather();row.setPlotId(plotId);row.setSimTime(fetched);row.setWarnLevel(0);
        Map<String,Object> source=new LinkedHashMap<>();source.put("fetchedAt",fetched.getTime());
        RealWeatherService.WeatherNow now=result==null?null:result.weather;
        if(now!=null) {
            row.setDataSource("weather_api");row.setTemperature(now.temp);row.setHumidity(now.humidity);
            if(now.observedAt!=null)row.setSimTime(now.observedAt);
            source.put("provider","心知天气 · 区域气象参考");source.put("location",now.location);source.put("timeVerified",now.observedAt!=null);
            source.put("temperature",now.temp==null?"missing":"weather_api");source.put("humidity",now.humidity==null?"missing":"weather_api");
            source.put("lightVal","missing");source.put("rainfall","missing");source.put("reason","当前实况接口未提供光照与实测降雨；缺少的湿度或观测时间也不会补造");
        } else if(demo) {
            ThreadLocalRandom random=ThreadLocalRandom.current();row.setDataSource("simulated");
            row.setTemperature(BigDecimal.valueOf(random.nextInt(150,300),1));row.setHumidity(BigDecimal.valueOf(random.nextInt(40,80)));row.setLightVal(random.nextInt(5000,30000));
            source.put("temperature","simulated");source.put("humidity","simulated");source.put("lightVal","simulated");source.put("rainfall","missing");source.put("timeVerified",false);source.put("reason","显式开启的演示数据，不产生真实预警");
        } else {
            row.setDataSource("unavailable");for(String metric:Arrays.asList("temperature","humidity","lightVal","rainfall"))source.put(metric,"missing");
            source.put("timeVerified",false);source.put("reason",result==null?"天气服务未返回结果":result.reason);
        }
        row.setSourceInfo(json.writeValueAsString(source));return row;
    }
    static boolean sameObservation(SimWeather a,SimWeather b) {
        return a!=null&&"weather_api".equals(a.getDataSource())&&"weather_api".equals(b.getDataSource())&&Objects.equals(a.getSimTime(),b.getSimTime())&&Objects.equals(a.getTemperature(),b.getTemperature())&&Objects.equals(a.getHumidity(),b.getHumidity());
    }
    List<WarnRecord> checkWarn(SimWeather row,CropType crop) {
        List<WarnRecord> warnings=new ArrayList<>();long now=System.currentTimeMillis();
        if(crop==null||row.getSimTime()==null||row.getSimTime().getTime()<now-3*3600000L||row.getSimTime().getTime()>now+300000)return warnings;
        if(WeatherEvidence.usable(row,"temperature")&&row.getTemperature()!=null) {
            compare(warnings,row,crop,"气温偏高（参考）",row.getTemperature(),crop.getTempMax(),true);
            compare(warnings,row,crop,"气温偏低（参考）",row.getTemperature(),crop.getTempMin(),false);
        }
        if(WeatherEvidence.usable(row,"humidity")&&row.getHumidity()!=null) {
            compare(warnings,row,crop,"空气高湿（参考）",row.getHumidity(),crop.getHumidityMax(),true);
            compare(warnings,row,crop,"空气低湿（参考）",row.getHumidity(),crop.getHumidityMin(),false);
        }
        // No drought/flood or light alerts without suitable observed inputs and an established time window.
        return warnings;
    }
    private void compare(List<WarnRecord> out,SimWeather row,CropType crop,String kind,BigDecimal value,BigDecimal threshold,boolean above) {
        if(threshold==null || (above?value.compareTo(threshold)<=0:value.compareTo(threshold)>=0))return;
        WarnRecord warning=new WarnRecord();warning.setPlotId(row.getPlotId());warning.setCropId(crop.getCropId());warning.setWeatherId(row.getWeatherId());warning.setWarnKind(kind);
        warning.setTriggerVal(threshold);warning.setRealVal(value);warning.setWarnGrade(1);warning.setDealFlag(0);out.add(warning);
    }
}