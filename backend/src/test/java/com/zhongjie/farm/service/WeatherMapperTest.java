package com.zhongjie.farm.service;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.apache.ibatis.session.SqlSession;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class WeatherMapperTest {
    @Test void provenanceAndNullsRoundTripAndLegacyWarningsAreNotCounted() throws Exception {
        DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate jdbc=new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE sim_weather(weather_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT,sim_time DATETIME,temperature DECIMAL(5,2),humidity DECIMAL(5,2),light_val INT,rainfall DECIMAL(6,2),warn_level INT,create_time DATETIME DEFAULT CURRENT_TIMESTAMP,data_source VARCHAR(32) DEFAULT 'legacy_unknown',source_info TEXT)");
        jdbc.execute("CREATE TABLE warn_record(warn_id BIGINT AUTO_INCREMENT PRIMARY KEY,plot_id BIGINT,crop_id BIGINT,weather_id BIGINT,warn_kind VARCHAR(30),trigger_val DECIMAL(8,2),real_val DECIMAL(8,2),warn_grade INT,deal_flag INT DEFAULT 0,create_time DATETIME DEFAULT CURRENT_TIMESTAMP)");
        SqlSessionFactoryBean factory=new SqlSessionFactoryBean();factory.setDataSource(ds);factory.setMapperLocations(new ClassPathResource("mapper/SimWeatherMapper.xml"),new ClassPathResource("mapper/WarnRecordMapper.xml"));
        try(SqlSession session=factory.getObject().openSession(true)) {
            SimWeatherMapper weather=session.getMapper(SimWeatherMapper.class);WarnRecordMapper warnings=session.getMapper(WarnRecordMapper.class);
            SimWeather sample=new SimWeather();sample.setPlotId(1L);sample.setSimTime(new Date());sample.setTemperature(new BigDecimal("40"));sample.setDataSource("weather_api");sample.setSourceInfo("{\"temperature\":\"weather_api\",\"timeVerified\":true}");sample.setWarnLevel(0);weather.insertOne(sample);
            SimWeather read=weather.selectById(sample.getWeatherId());assertEquals("weather_api",read.getDataSource());assertNull(read.getRainfall());assertNull(read.getHumidity());
            WarnRecord warning=new WarnRecord();warning.setPlotId(1L);warning.setCropId(4L);warning.setWeatherId(sample.getWeatherId());warning.setWarnKind("气温偏高（参考）");warning.setRealVal(new BigDecimal("40"));warning.setTriggerVal(new BigDecimal("30"));warning.setWarnGrade(1);warnings.insertOne(warning);
            assertEquals("weather_api",warnings.selectByPlotIds(Collections.singletonList(1L)).get(0).getEnvironmentSource());assertEquals(1,warnings.selectUnhandledCount(Collections.singletonList(1L)));
            jdbc.update("UPDATE sim_weather SET data_source='legacy_unknown'");session.clearCache();assertEquals(0,warnings.selectUnhandledCount(Collections.singletonList(1L)));
        }finally{jdbc.execute("DROP ALL OBJECTS");}
    }
}
