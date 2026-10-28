package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.net.ssl.HttpsURLConnection;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLEncoder;
import java.time.OffsetDateTime;
import java.util.Date;
import java.io.InputStream;

/** City-level weather references, never field sensor observations. */
@Service
public class RealWeatherService {
    @Value("${ai.weather.api-key:}") private String apiKey;
    private final ObjectMapper mapper=new ObjectMapper();
    public static class WeatherNow {
        public BigDecimal temp,humidity,precip,windSpeed;
        public String text,location;
        public Date observedAt;
    }
    public static class FetchResult {
        public WeatherNow weather;
        public String reason;
        public FetchResult(WeatherNow weather,String reason){this.weather=weather;this.reason=reason;}
    }
    public FetchResult fetch(String location) {
        if(location==null||location.trim().isEmpty())return new FetchResult(null,"未填写地块坐标或查询地点");
        if(apiKey==null||apiKey.trim().isEmpty())return new FetchResult(null,"未配置天气接口密钥");
        HttpsURLConnection connection=null;
        try {
            String url="https://api.seniverse.com/v3/weather/now.json?key="+URLEncoder.encode(apiKey.trim(),"UTF-8")+"&location="+URLEncoder.encode(location.trim(),"UTF-8")+"&language=zh-Hans&unit=c";
            connection=(HttpsURLConnection)new URL(url).openConnection();connection.setConnectTimeout(5000);connection.setReadTimeout(8000);connection.setInstanceFollowRedirects(false);
            int status=connection.getResponseCode();
            if(status!=200)return new FetchResult(null,"天气接口返回HTTP "+status+"，未取得观测值");
            try(InputStream input=connection.getInputStream()) {
                WeatherNow result=parse(mapper.readTree(input));
                return new FetchResult(result,result==null?"天气接口未返回有效温湿度":"");
            }
        }catch(Exception error){return new FetchResult(null,"天气接口暂不可用，未生成替代观测值");}
        finally{if(connection!=null)connection.disconnect();}
    }
    WeatherNow parse(JsonNode root) {
        JsonNode result=root.path("results").path(0),now=result.path("now");
        WeatherNow weather=new WeatherNow();weather.temp=decimal(now.path("temperature"),new BigDecimal("-100"),new BigDecimal("70"));
        weather.humidity=decimal(now.path("humidity"),BigDecimal.ZERO,new BigDecimal("100"));
        if(weather.temp==null&&weather.humidity==null)return null;
        weather.text=now.path("text").asText("");weather.location=result.path("location").path("name").asText("");
        try{weather.observedAt=Date.from(OffsetDateTime.parse(result.path("last_update").asText()).toInstant());}catch(Exception missingTime){weather.observedAt=null;}
        // This endpoint does not supply a measured rain accumulation or illuminance; absence is not zero.
        weather.precip=null;
        return weather;
    }
    private BigDecimal decimal(JsonNode node,BigDecimal minimum,BigDecimal maximum){
        try{BigDecimal value=new BigDecimal(node.asText());return value.compareTo(minimum)>=0&&value.compareTo(maximum)<=0?value:null;}catch(Exception absent){return null;}
    }
    public WeatherNow fetchNow(String location){return fetch(location).weather;}
    public WeatherNow fetchNow(){return fetchNow("weifang");}
}