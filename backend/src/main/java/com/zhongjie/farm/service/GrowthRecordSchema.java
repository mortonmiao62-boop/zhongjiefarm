package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.sql.ResultSet;

/** Compatibility for databases created with the original 300-character description column. */
@Component
public class GrowthRecordSchema {
    @Resource private JdbcTemplate jdbc;
    private volatile boolean ready;
    public synchronized void ensureLongDescriptions() {
        if(ready)return;
        try {
            Boolean sufficient=jdbc.execute((ConnectionCallback<Boolean>)connection->{
                for(String table:new String[]{"growth_record","GROWTH_RECORD"}) {
                    try(ResultSet columns=connection.getMetaData().getColumns(connection.getCatalog(),null,table,null)) {
                        while(columns.next())if("description".equalsIgnoreCase(columns.getString("COLUMN_NAME")))return columns.getInt("COLUMN_SIZE")>=1000;
                    }
                }
                throw new java.sql.SQLException("growth_record.description metadata unavailable");
            });
            if(!Boolean.TRUE.equals(sufficient))jdbc.execute("ALTER TABLE growth_record MODIFY COLUMN description TEXT NULL");
            ready=true;
        } catch(org.springframework.dao.DataAccessException error) {
            throw new BizException(503,"农事记录字段升级未完成，请由数据库管理员执行 backend/sql/migrate_growth_record_description.sql 后重试；输入尚未保存");
        }
    }
}
