package com.zhongjie.farm.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import java.sql.Timestamp;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminScreenServiceTest {
    private JdbcTemplate jdbc;
    private AdminScreenService service;
    @BeforeEach void setup() {
        jdbc=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
        jdbc.execute("CREATE TABLE land_plot(plot_id BIGINT PRIMARY KEY,plot_code VARCHAR(80),plot_area DECIMAL(9,2),plot_status INT,crop_id BIGINT,farmer_id BIGINT,soil_type VARCHAR(80))");
        jdbc.execute("CREATE TABLE crop_type(crop_id BIGINT PRIMARY KEY,crop_name VARCHAR(80))");
        jdbc.execute("CREATE TABLE farmer_user(farmer_id BIGINT)");
        jdbc.execute("CREATE TABLE sim_weather(weather_id BIGINT PRIMARY KEY,plot_id BIGINT,sim_time TIMESTAMP,temperature DECIMAL(5,2),humidity DECIMAL(5,2),light_val INT,rainfall DECIMAL(6,2),data_source VARCHAR(32),source_info TEXT,create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        jdbc.execute("CREATE TABLE warn_record(warn_id BIGINT,plot_id BIGINT,weather_id BIGINT,warn_kind VARCHAR(80),real_val DECIMAL(5,2),warn_grade INT,deal_flag INT DEFAULT 0,create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        jdbc.execute("CREATE TABLE growth_record(record_id BIGINT,plot_id BIGINT,stage VARCHAR(80),record_time TIMESTAMP)");
        jdbc.execute("CREATE TABLE service_order(order_id BIGINT,plot_id BIGINT,service_type VARCHAR(80),order_status INT,create_time TIMESTAMP)");
        service=new AdminScreenService();ReflectionTestUtils.setField(service,"jdbc",jdbc);
        ReflectionTestUtils.setField(service,"schema",mock(WeatherSchema.class));
        ReflectionTestUtils.setField(service,"showcase",mock(ShowcaseWeather.class));
        AdminAlertService alerts=new AdminAlertService();ReflectionTestUtils.setField(alerts,"jdbc",jdbc);
        ReflectionTestUtils.setField(service,"followUps",alerts);
    }
    @Test void emptyDatabaseDoesNotInventObservationsOrAgentMetrics() {
        Map<String,Object> result=service.snapshot();
        assertEquals(0L,((Map<?,?>)result.get("stats")).get("plots"));
        assertEquals(Collections.emptyList(),result.get("trend"));
        assertEquals("unavailable",result.get("trendSource"));
        Map<?,?> agent=(Map<?,?>)result.get("agent");assertEquals(false,agent.get("available"));assertNull(agent.get("total"));
    }
    @Test void unassignedAndOrphanedHistoricalPlotsStayOutOfTheUserFieldDashboard() {
        jdbc.update("INSERT INTO farmer_user VALUES(7)");
        jdbc.update("INSERT INTO crop_type VALUES(4,'番茄')");
        jdbc.update("INSERT INTO land_plot VALUES(1,'用户番茄田',2,1,4,7,'壤土'),(2,'旧管理员新增空地',1,0,NULL,0,NULL),(3,'不存在的用户',1,0,NULL,99,NULL)");
        Map<String,Object> result=service.snapshot();
        assertEquals(1L,((Map<?,?>)result.get("stats")).get("plots"));
        assertEquals(1,((List<?>)result.get("fields")).size());
    }
    @Test void aggregatesOnlyVerifiedObservationsAndPreservesNullAndZero() {
        jdbc.update("INSERT INTO crop_type VALUES(4,'番茄')");
        jdbc.update("INSERT INTO land_plot VALUES(1,'番茄田',2,1,4,7,'壤土'),(2,'空地',3,0,NULL,7,NULL)");
        jdbc.update("INSERT INTO farmer_user VALUES(7)");
        Timestamp at=new Timestamp(System.currentTimeMillis()-60000);
        String verified="{\"timeVerified\":true,\"temperature\":\"weather_api\",\"humidity\":\"missing\"}";
        jdbc.update("INSERT INTO sim_weather(weather_id,plot_id,sim_time,temperature,data_source,source_info) VALUES(1,1,?,0,'weather_api',?)",at,verified);
        jdbc.update("INSERT INTO sim_weather(weather_id,plot_id,sim_time,temperature,data_source,source_info) VALUES(2,2,?,50,'simulated','{}'),(3,2,?,99,'weather_api','{}')",at,at);
        jdbc.update("INSERT INTO warn_record(warn_id,plot_id,weather_id,warn_kind,warn_grade) VALUES(1,1,1,'气温偏低（参考）',1),(2,2,2,'旧预警',3),(3,2,3,'气温偏高（参考）',1)");
        jdbc.execute("CREATE TABLE ai_agent_run(id VARCHAR(50),status VARCHAR(30),created_at BIGINT)");
        jdbc.update("INSERT INTO ai_agent_run VALUES('a','running',?),('b','needs_input',?),('c','failed',?),('old','failed',0)",System.currentTimeMillis(),System.currentTimeMillis(),System.currentTimeMillis());
        Map<String,Object> result=service.snapshot();
        Map<?,?> stats=(Map<?,?>)result.get("stats");assertEquals(2L,stats.get("plots"));assertEquals(1L,stats.get("planted"));assertEquals(1L,stats.get("fallow"));
        List<?> rows=(List<?>)result.get("trend");assertEquals(1,rows.size());assertEquals(0.0,((Map<?,?>)rows.get(0)).get("temperature"));assertNull(((Map<?,?>)rows.get(0)).get("humidity"));
        assertEquals(1,((List<?>)result.get("alerts")).size());assertEquals("weather_api",result.get("trendSource"));
        Map<?,?> first=(Map<?,?>)((List<?>)result.get("fields")).get(0);assertEquals("weather_api",((Map<?,?>)first.get("environment")).get("dataSource"));assertNull(((Map<?,?>)first.get("environment")).get("humidity"));
        Map<?,?> agent=(Map<?,?>)result.get("agent");assertEquals(true,agent.get("available"));assertEquals(3L,agent.get("total"));assertEquals(1L,agent.get("needsInput"));
    }

    @Test void scopeKeepsSceneCountsCropsAndSearchConsistent() {
        jdbc.update("INSERT INTO farmer_user VALUES(7)");
        jdbc.update("INSERT INTO crop_type VALUES(1,'冬小麦'),(4,'番茄')");
        jdbc.update("INSERT INTO land_plot VALUES(1,'北区麦田',2,1,1,7,'壤土'),(2,'南区番茄',3,1,4,7,NULL),(3,'空地',1,0,NULL,7,NULL),(4,'编号_100%',1,1,4,7,NULL)");
        Map<String,Object> scoped=service.snapshot("wheat","北区");
        assertEquals(1L,((Map<?,?>)scoped.get("stats")).get("plots"));
        assertEquals(1,((List<?>)scoped.get("fields")).size());assertEquals(1,((List<?>)scoped.get("crops")).size());
        assertEquals("冬小麦",((Map<?,?>)((List<?>)scoped.get("crops")).get(0)).get("name"));
        assertEquals(1L,((Map<?,?>)service.snapshot("fallow","").get("stats")).get("fallow"));
        assertEquals(0L,((Map<?,?>)service.snapshot("tomato","不存在").get("stats")).get("plots"));
        assertEquals(1L,((Map<?,?>)service.snapshot("all","_100%").get("stats")).get("plots"));
        assertEquals(0L,((Map<?,?>)service.snapshot("all","' OR 1=1 --").get("stats")).get("plots"));
        assertThrows(com.zhongjie.farm.common.BizException.class,()->service.snapshot("potato",""));
    }
    @Test void retiredDemoPlotDoesNotContributeToDashboardOrRecentRecords() {
        jdbc.update("INSERT INTO farmer_user VALUES(7)");
        jdbc.update("INSERT INTO crop_type VALUES(1,'冬小麦')");
        jdbc.update("INSERT INTO land_plot VALUES(1,'LP-WF-001',2,1,1,7,'壤土'),(5,'LP-WF-005',3,1,1,7,'壤土')");
        jdbc.update("INSERT INTO growth_record VALUES(1,1,'浇水',CURRENT_TIMESTAMP),(2,5,'浇水',CURRENT_TIMESTAMP)");
        Map<String,Object> result=service.snapshot();
        assertEquals(1L,((Map<?,?>)result.get("stats")).get("plots"));
        assertEquals(1,((List<?>)result.get("fields")).size());
        assertEquals(1,((List<?>)result.get("records")).size());
        assertEquals(1L,((Map<?,?>)((List<?>)result.get("crops")).get(0)).get("plots"));
    }
}
