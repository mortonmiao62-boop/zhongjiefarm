package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.HttpsURLConnection;
import java.math.BigDecimal;
import java.net.URL;
import java.util.Scanner;

/**
 * 真实天气数据接口调用类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class RealWeatherService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(RealWeatherService.class);

    /** 心知天气 API Key */
    @Value("${ai.weather.api-key:}")
    private String apiKey;

    /** JSON 解析器 */
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * 构建心知天气接口请求地址
     *
     * @param location 查询地点（城市拼音或"纬度:经度"）
     * @return 请求地址
     */
    private String buildUrl(String location) {
        return "https://api.seniverse.com/v3/weather/now.json?key=" + apiKey + "&location=" + location + "&language=zh-Hans&unit=c";
    }

    /**
     * 拉取指定地点实时天气数据
     *
     * @param location 查询地点（城市拼音或"纬度:经度"）
     * @return 实时天气数据，拉取失败返回 null
     */
    public WeatherNow fetchNow(String location) {
        if (location == null || location.trim().isEmpty()) return null;
        try {
            HttpsURLConnection c = (HttpsURLConnection) new URL(buildUrl(location.trim())).openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000);
            int code = c.getResponseCode();
            if (code != 200) { log.warn("心知天气API: {}", code); return null; }
            String body = new Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A").next();
            JsonNode node = mapper.readTree(body).path("results").get(0).path("now");
            WeatherNow w = new WeatherNow();
            w.temp = new BigDecimal(node.path("temperature").asText());
            w.humidity = new BigDecimal(node.path("humidity").asText());
            w.text = node.path("text").asText();
            w.precip = BigDecimal.ZERO;
            log.info("天气({}): {}℃ {}% {}", location, w.temp, w.humidity, w.text);
            return w;
        } catch (Exception e) { log.warn("天气API失败: {}", e.getMessage()); return null; }
    }

    /**
     * 拉取潍坊实时天气数据（默认地点，供测试接口使用）
     *
     * @return 实时天气数据，拉取失败返回 null
     */
    public WeatherNow fetchNow() {
        return fetchNow("weifang");
    }

    /**
     * 当前天气数据对象
     *
     * @author 茫茫然
     * @date 2026-08-29
     */
    public static class WeatherNow {
        /** 温度、湿度、降水量 */
        public BigDecimal temp, humidity, precip;
        /** 天气现象描述 */
        public String text;
        /** 风速 */
        public BigDecimal windSpeed;
    }

    /**
     * 根据序号对基准温度进行微调
     *
     * @param base 基准温度
     * @param idx 序号
     * @return 调整后的温度
     */
    public BigDecimal varyTemp(BigDecimal base, int idx) {
        return base.add(new BigDecimal(String.format("%.1f", (idx % 5 - 2) * 0.4)));
    }
    /**
     * 根据序号对基准湿度进行微调
     *
     * @param base 基准湿度
     * @param idx 序号
     * @return 调整后的湿度
     */
    public BigDecimal varyHumidity(BigDecimal base, int idx) {
        return base.add(new BigDecimal(String.format("%.0f", (idx % 5 - 2) * 1.5)));
    }
}
