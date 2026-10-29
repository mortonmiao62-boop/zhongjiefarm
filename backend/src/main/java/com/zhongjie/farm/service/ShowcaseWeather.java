package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Explicitly configured showcase account only. Generated samples never become measured evidence. */
@Service
public class ShowcaseWeather {
    @Value("${ai.showcase.phone:${SHOWCASE_PHONE:}}") private String phone;
    @Resource private LandPlotMapper plots;
    @Resource private FarmerUserMapper farmers;
    @Resource private CropTypeMapper crops;
    public boolean enabled(FarmerUser farmer){return phone!=null&&!phone.trim().isEmpty()&&farmer!=null&&phone.trim().equals(farmer.getPhone());}
    @Transactional
    public synchronized void prepare(FarmerUser farmer) {
        if(!enabled(farmer))return;
        List<LandPlot> existing=new ArrayList<>(plots.selectByFarmerId(farmer.getFarmerId()));
        List<CropType> catalog=crops.selectAll();
        if(catalog==null)catalog=Collections.emptyList();
        for(String name:Arrays.asList("番茄","小麦","玉米")){
            CropType crop=catalog.stream().filter(c->matchesCrop(name,c.getCropName())).findFirst().orElse(null);
            if(crop==null)continue;
            if(existing.stream().anyMatch(p->crop.getCropId().equals(p.getCropId())&&Integer.valueOf(1).equals(p.getPlotStatus())))continue;
            LandPlot plot=demoPlot(farmer.getFarmerId(),"展示 · "+name+"田");plot.setCropId(crop.getCropId());plot.setPlotStatus(1);plots.insertOne(plot);existing.add(plot);
        }
        if(existing.stream().noneMatch(p->Integer.valueOf(0).equals(p.getPlotStatus()))){LandPlot plot=demoPlot(farmer.getFarmerId(),"展示 · 休耕地");plot.setPlotStatus(0);plots.insertOne(plot);existing.add(plot);}
        farmers.updatePlotCount(farmer.getFarmerId(),existing.size());farmer.setPlotCount(existing.size());
    }
    private boolean matchesCrop(String expected,String actual){
        if(actual==null)return false;
        String name=actual.trim();
        if("小麦".equals(expected))return Arrays.asList("小麦","冬小麦","春小麦").contains(name);
        if("玉米".equals(expected))return Arrays.asList("玉米","夏玉米","春玉米").contains(name);
        return Arrays.asList("番茄","西红柿").contains(name);
    }
    private LandPlot demoPlot(Long farmerId,String name){LandPlot plot=new LandPlot();plot.setFarmerId(farmerId);plot.setPlotCode(name+"-"+farmerId);plot.setSoilType("展示模拟资料");plot.setPlotArea(new BigDecimal("2.00"));return plot;}
    public List<SimWeather> readings(Long plotId,int limit) {
        if(phone==null||phone.trim().isEmpty())return null;
        LandPlot plot=plots.selectById(plotId);
        if(plot==null||plot.getFarmerId()==null||!Integer.valueOf(1).equals(plot.getPlotStatus()))return null;
        FarmerUser owner=farmers.selectById(plot.getFarmerId());
        if(owner==null||!phone.trim().equals(owner.getPhone()))return null;
        List<SimWeather> result=new ArrayList<>();
        long hour=System.currentTimeMillis()/3600000L*3600000L;
        for(int i=0;i<Math.min(Math.max(limit,1),168);i++){
            double phase=(hour/3600000L-i)%24*Math.PI/12;
            SimWeather row=new SimWeather();row.setPlotId(plotId);row.setSimTime(new Date(hour-i*3600000L));row.setCreateTime(row.getSimTime());
            row.setTemperature(decimal(23+5*Math.sin(phase)));row.setHumidity(decimal(63-12*Math.sin(phase)));
            row.setLightVal((int)(Math.max(0,Math.sin(phase-Math.PI/2))*55000));row.setRainfall(decimal(i%17==0?1.2:0));row.setWarnLevel(0);row.setDataSource("simulated");
            row.setSourceInfo("{\"provider\":\"展示账号模拟\",\"timeVerified\":false,\"temperature\":\"simulated\",\"humidity\":\"simulated\",\"lightVal\":\"simulated\",\"rainfall\":\"simulated\",\"reason\":\"展示样本，非田间实测，不参与真实预警或可信温度统计\"}");
            result.add(row);
        }
        return result;
    }
    private BigDecimal decimal(double value){return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP);}
}
