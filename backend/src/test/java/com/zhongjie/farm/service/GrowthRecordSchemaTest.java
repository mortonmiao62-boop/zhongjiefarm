package com.zhongjie.farm.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;
import com.zhongjie.farm.common.BizException;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GrowthRecordSchemaTest {
    @Test void upgradesLegacyColumnAndKeepsTheOriginalRecord() {
        DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");JdbcTemplate jdbc=new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE growth_record (record_id BIGINT PRIMARY KEY, description VARCHAR(300))");jdbc.update("INSERT INTO growth_record VALUES(?,?)",1,"原记录");
        GrowthRecordSchema schema=new GrowthRecordSchema();ReflectionTestUtils.setField(schema,"jdbc",jdbc);schema.ensureLongDescriptions();schema.ensureLongDescriptions();
        String longNote=String.join("",java.util.Collections.nCopies(1000,"田"));jdbc.update("INSERT INTO growth_record VALUES(?,?)",2,longNote);
        assertEquals("原记录",jdbc.queryForObject("SELECT description FROM growth_record WHERE record_id=1",String.class));assertEquals(longNote,jdbc.queryForObject("SELECT description FROM growth_record WHERE record_id=2",String.class));jdbc.execute("DROP ALL OBJECTS");
    }
    @Test void databaseFailureProducesAnActionableMessageRatherThanTruncatingText() {
        JdbcTemplate jdbc=mock(JdbcTemplate.class);when(jdbc.execute(org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.ConnectionCallback<Boolean>>any())).thenThrow(new org.springframework.dao.DataAccessResourceFailureException("test unavailable"));
        GrowthRecordSchema schema=new GrowthRecordSchema();ReflectionTestUtils.setField(schema,"jdbc",jdbc);
        BizException error=assertThrows(BizException.class,schema::ensureLongDescriptions);assertTrue(error.getMessage().contains("migrate_growth_record_description.sql"));
    }
}
