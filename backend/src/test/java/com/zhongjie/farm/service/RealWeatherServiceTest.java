package com.zhongjie.farm.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RealWeatherServiceTest {
    RealWeatherService service=new RealWeatherService();ObjectMapper json=new ObjectMapper();
    @Test void freeResponseKeepsTemperatureAndLeavesAbsentMetricsNull() throws Exception {
        RealWeatherService.WeatherNow row=service.parse(json.readTree("{\"results\":[{\"location\":{\"name\":\"泰安\"},\"now\":{\"temperature\":\"14\",\"text\":\"晴\"},\"last_update\":\"2026-10-26T10:00:00+08:00\"}]}"));
        assertEquals(14,row.temp.intValue());assertNull(row.humidity);assertNull(row.precip);assertNotNull(row.observedAt);
    }
    @Test void zeroHumidityIsAValueButUnknownTimeStaysUnknown() throws Exception {
        RealWeatherService.WeatherNow row=service.parse(json.readTree("{\"results\":[{\"now\":{\"temperature\":\"20\",\"humidity\":\"0\"}}]}"));
        assertEquals(0,row.humidity.intValue());assertNull(row.observedAt);assertNull(row.precip);
    }
    @Test void invalidPayloadAndMissingKeyDoNotInventObservations() throws Exception {
        assertNull(service.parse(json.readTree("{\"results\":[]}")));assertNull(service.fetch("泰安").weather);assertTrue(service.fetch("泰安").reason.contains("密钥"));
    }
}
