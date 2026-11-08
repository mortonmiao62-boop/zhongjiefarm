package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import org.springframework.stereotype.Service;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.io.InputStream;
import java.util.*;

/** City-centre lookup is a coordinate aid, not a surveyed field boundary. */
@Service
public class PlaceSearchService {
    private final ObjectMapper json=new ObjectMapper();
    public List<Map<String,Object>> search(String query) {
        String name=query==null?"":query.trim();
        if(name.length()<2||name.length()>80)throw BizException.wrongParam("请输入2至80字的城市或地区名称");
        try {
            List<Map<String,Object>> rows=fetch(name);
            String shorter=name.replaceFirst("^.*省","").replaceFirst("[市区县]$","");
            if(rows.isEmpty()&&!shorter.equals(name)&&shorter.length()>=2)rows=fetch(shorter);
            return rows;
        } catch(Exception failure) {throw new BizException(503,"地点搜索暂不可用，可使用当前位置或手动填写经纬度");}
    }
    private List<Map<String,Object>> fetch(String query) throws Exception {
        URL url=new URL("https://geocoding-api.open-meteo.com/v1/search?countryCode=CN&language=zh&count=5&name="+URLEncoder.encode(query,"UTF-8"));
        HttpsURLConnection connection=(HttpsURLConnection)url.openConnection();
        connection.setConnectTimeout(4000);connection.setReadTimeout(5000);connection.setInstanceFollowRedirects(false);
        try {
            if(connection.getResponseCode()!=200)throw new java.io.IOException("Location provider unavailable");
            try(InputStream input=connection.getInputStream()){return parse(json.readTree(input));}
        } finally {connection.disconnect();}
    }
    List<Map<String,Object>> parse(JsonNode root) {
        List<Map<String,Object>> rows=new ArrayList<>();
        for(JsonNode result:root.path("results")) {
            if(!"CN".equals(result.path("country_code").asText())||!result.path("latitude").isNumber()||!result.path("longitude").isNumber())continue;
            double lat=result.path("latitude").asDouble(),lng=result.path("longitude").asDouble();
            if(!Double.isFinite(lat)||!Double.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)continue;
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("name",result.path("name").asText());row.put("region",result.path("admin1").asText()+" "+result.path("admin2").asText());row.put("longitude",lng);row.put("latitude",lat);rows.add(row);
        }
        return rows;
    }
}
