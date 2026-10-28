package com.zhongjie.farm.service;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class WeatherSchemaTest {
    @Test void provenanceUpgradePreservesOldValuesAndAcceptsNullGaps(){
        JdbcTemplate jdbc=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
        jdbc.execute("CREATE TABLE sim_weather(weather_id BIGINT PRIMARY KEY,temperature DECIMAL(5,2) NOT NULL,humidity DECIMAL(5,2) NOT NULL,light_val INT NOT NULL,rainfall DECIMAL(6,2) DEFAULT 0)");
        jdbc.update("INSERT INTO sim_weather VALUES(1,20,60,1000,0)");WeatherSchema schema=new WeatherSchema();ReflectionTestUtils.setField(schema,"jdbc",jdbc);schema.ensure();schema.ensure();
        assertEquals("legacy_unknown",jdbc.queryForObject("SELECT data_source FROM sim_weather WHERE weather_id=1",String.class));assertEquals(20,jdbc.queryForObject("SELECT temperature FROM sim_weather WHERE weather_id=1",Integer.class));
        jdbc.update("INSERT INTO sim_weather(weather_id,temperature,humidity,light_val,rainfall,data_source) VALUES(2,NULL,NULL,NULL,NULL,'unavailable')");assertNull(jdbc.queryForObject("SELECT rainfall FROM sim_weather WHERE weather_id=2",java.math.BigDecimal.class));jdbc.execute("DROP ALL OBJECTS");
    }
}
