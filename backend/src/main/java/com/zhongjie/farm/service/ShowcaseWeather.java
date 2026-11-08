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
    public boolean enabled(FarmerUser farmer){return phone!=null&&!phone.trim().isEmpty()&&farmer!=null&&phone.trim().equals(farmer.getPhone());}
    @Transactional
    public synchronized void prepare(FarmerUser farmer) {
        if(!enabled(farmer))return;
        List<LandPlot> existing=new ArrayList<>(plots.selectByFarmerId(farmer.getFarmerId()));
        // Login must never restore a deleted plot or replace a farmer's planting choices.
        farmers.updatePlotCount(farmer.getFarmerId(),existing.size());farmer.setPlotCount(existing.size());
    }
    public List<SimWeather> readings(Long plotId,int limit) {
        if(phone==null||phone.trim().isEmpty())return null;
        LandPlot plot=plots.selectById(plotId);
        if(plot==null||plot.getFarmerId()==null)return null;
        FarmerUser owner=farmers.selectById(plot.getFarmerId());
        if(owner==null||!phone.trim().equals(owner.getPhone()))return null;
        List<SimWeather> result=new ArrayList<>();
        long hour=System.currentTimeMillis()/3600000L*3600000L;
        for(int i=0;i<Math.min(Math.max(limit,1),168);i++){
            long sampleHour=hour/3600000L-i;
            int localHour=java.time.Instant.ofEpochMilli(sampleHour*3600000L).atZone(java.time.ZoneId.of("Asia/Shanghai")).getHour();
            double seed=Math.floorMod(plotId,97L),phase=(localHour-8)*Math.PI/12;
            double variation=Math.sin(sampleHour*.71+seed*1.31)*.45;
            SimWeather row=new SimWeather();row.setPlotId(plotId);row.setSimTime(new Date(hour-i*3600000L));row.setCreateTime(row.getSimTime());
            row.setTemperature(decimal(20+(seed%7)*.65+(4+(seed%3)*.3)*Math.sin(phase)+variation));
            row.setHumidity(decimal(58+(seed%9)*1.3-11*Math.sin(phase)-variation));
            row.setLightVal((int)(Math.max(0,Math.sin((localHour-6)*Math.PI/12))*(45000+(seed%7)*1300)));
            row.setRainfall(decimal(Math.floorMod(sampleHour+(long)seed*3,23L)==0?.8+(seed%5)*.4:0));row.setWarnLevel(0);row.setDataSource("simulated");
            row.setSourceInfo("{\"provider\":\"展示账号模拟\",\"timeVerified\":false,\"temperature\":\"simulated\",\"humidity\":\"simulated\",\"lightVal\":\"simulated\",\"rainfall\":\"simulated\",\"reason\":\"展示样本，非田间实测，不参与真实预警或可信温度统计\"}");
            result.add(row);
        }
        return result;
    }
    private BigDecimal decimal(double value){return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP);}
}
