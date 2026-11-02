package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.AdminInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AdminAlertServiceTest {
    private JdbcTemplate jdbc;
    private AdminAlertService service;
    private AdminInfo admin;
    @BeforeEach void setup() {
        DriverManagerDataSource source=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");
        jdbc=new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE warn_record(warn_id BIGINT PRIMARY KEY,deal_flag INT DEFAULT 0,deal_time TIMESTAMP,deal_remark VARCHAR(200))");
        jdbc.update("INSERT INTO warn_record(warn_id) VALUES(1)");
        service=new AdminAlertService();ReflectionTestUtils.setField(service,"jdbc",jdbc);
        ReflectionTestUtils.setField(service,"transactionManager",new DataSourceTransactionManager(source));
        admin=new AdminInfo();admin.setAdminId(3L);admin.setAdminName("测试管理员");
    }
    private AdminAlertService.Update input(String state,String note,long version) {
        AdminAlertService.Update request=new AdminAlertService.Update();request.state=state;request.note=note;request.expectedVersion=version;return request;
    }
    @Test void followupRetainsAuditHistoryAndUpdatesLegacyCompletionOnlyAtEnd() {
        assertFalse(AdminScreenService.hasTable(jdbc,"admin_warn_followup"));assertEquals(0L,service.history(1).get("version"));
        assertFalse(AdminScreenService.hasTable(jdbc,"admin_warn_followup"),"Reading does not create a table");
        Map<String,Object> contacted=service.update(1,input("contacted","已向农户核实情况",0),admin);
        assertEquals("contacted",contacted.get("state"));assertEquals(0,jdbc.queryForObject("SELECT deal_flag FROM warn_record",Integer.class));
        long version=((Number)contacted.get("version")).longValue();
        BizException conflict=assertThrows(BizException.class,()->service.update(1,input("processed","旧页面提交",0),admin));assertEquals(409,conflict.getErrCode());
        String full=String.join("",Collections.nCopies(300,"备"));
        Map<String,Object> complete=service.update(1,input("processed",full,version),admin);
        assertEquals(1,jdbc.queryForObject("SELECT deal_flag FROM warn_record",Integer.class));
        List<?> entries=(List<?>)complete.get("entries");assertEquals(2,entries.size());assertEquals(full,((Map<?,?>)entries.get(0)).get("note"));assertEquals("测试管理员",((Map<?,?>)entries.get(0)).get("operator"));
        assertTrue(jdbc.queryForObject("SELECT deal_remark FROM warn_record",String.class).length()<=200);
        assertThrows(BizException.class,()->service.update(1,input("contacted","不能回退",((Number)complete.get("version")).longValue()),admin));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM admin_warn_followup",Integer.class));
    }
    @Test void invalidOrMissingWarningNeverCreatesAnAuditEntry() {
        assertThrows(BizException.class,()->service.update(1,input("processed","",0),admin));
        assertThrows(BizException.class,()->service.update(1,input("processed","备注",0),null));
        assertThrows(BizException.class,()->service.update(404,input("processed","备注",0),admin));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM admin_warn_followup",Integer.class));
        assertEquals(0,jdbc.queryForObject("SELECT deal_flag FROM warn_record",Integer.class));
    }
}
