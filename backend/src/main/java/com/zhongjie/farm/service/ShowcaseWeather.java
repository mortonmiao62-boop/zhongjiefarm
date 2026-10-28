package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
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
