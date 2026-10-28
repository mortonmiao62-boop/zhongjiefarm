package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.entity.SimWeather;

public final class WeatherEvidence {
    private static final ObjectMapper JSON=new ObjectMapper();
    private WeatherEvidence(){}
    public static boolean usable(SimWeather row,String metric) {
        if(row==null||!"weather_api".equals(row.getDataSource())||row.getSimTime()==null)return false;
        try{com.fasterxml.jackson.databind.JsonNode source=JSON.readTree(row.getSourceInfo());return source.path(metric).asText().equals("weather_api")&&source.path("timeVerified").asBoolean();}
        catch(Exception malformed){return false;}
    }
}
