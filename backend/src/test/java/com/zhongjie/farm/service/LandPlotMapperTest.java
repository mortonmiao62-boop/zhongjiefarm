package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.mapper.LandPlotMapper;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class LandPlotMapperTest {
    @Test void pageResolvesNamesAndKeepsUnassignedOrMissingReferences() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
            "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE land_plot(plot_id BIGINT PRIMARY KEY,plot_code VARCHAR(80),plot_area DECIMAL(9,2),farmer_id BIGINT,crop_id BIGINT,plot_status INT,create_time TIMESTAMP)");
        jdbc.execute("CREATE TABLE farmer_user(farmer_id BIGINT PRIMARY KEY,farmer_name VARCHAR(80),phone VARCHAR(30))");
        jdbc.execute("CREATE TABLE crop_type(crop_id BIGINT PRIMARY KEY,crop_name VARCHAR(80))");
        jdbc.update("INSERT INTO farmer_user VALUES(7,'测试农户','13800000000')");
        jdbc.update("INSERT INTO crop_type VALUES(1,'小麦')");
        jdbc.update("INSERT INTO land_plot VALUES(1,'小麦田',2,7,1,1,CURRENT_TIMESTAMP),(2,'空地',1,0,NULL,0,CURRENT_TIMESTAMP),(3,'旧地块',1,8,99,1,CURRENT_TIMESTAMP)");
        SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setMapperLocations(new ClassPathResource("mapper/LandPlotMapper.xml"));
        try (SqlSession session = factory.getObject().openSession(true)) {
            List<LandPlot> plots = session.getMapper(LandPlotMapper.class).selectPage(null, null, false, "");
            assertEquals(3, plots.size());
            LandPlot planted = plots.stream().filter(plot -> plot.getPlotId() == 1L).findFirst().get();
            assertEquals("测试农户", planted.getFarmerName());
            assertEquals("小麦", planted.getCropName());
            LandPlot unassigned = plots.stream().filter(plot -> plot.getPlotId() == 2L).findFirst().get();
            assertNull(unassigned.getFarmerName());
            assertNull(unassigned.getCropName());
        }
    }
}
