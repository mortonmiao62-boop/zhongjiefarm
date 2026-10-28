package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.sql.*;
import java.util.*;

/** Additive provenance migration. Historical values are retained with an unknown source. */
@Component
public class WeatherSchema {
    @Resource private JdbcTemplate jdbc;
    private volatile boolean ready;
    public synchronized void ensure() {
        if(ready)return;
        try {
            Map<String,Boolean> columns=jdbc.execute((ConnectionCallback<Map<String,Boolean>>)connection->{
                Map<String,Boolean> result=new HashMap<>();
                for(String table:new String[]{"sim_weather","SIM_WEATHER"})try(ResultSet rows=connection.getMetaData().getColumns(connection.getCatalog(),null,table,null)){
                    while(rows.next())if("sim_weather".equalsIgnoreCase(rows.getString("TABLE_NAME")))result.put(rows.getString("COLUMN_NAME").toLowerCase(Locale.ROOT),rows.getInt("NULLABLE")!=DatabaseMetaData.columnNoNulls);
                }
                return result;
            });
            if(columns==null||columns.isEmpty())throw new IllegalStateException("环境表尚未初始化");
            if(!columns.containsKey("data_source"))jdbc.execute("ALTER TABLE sim_weather ADD COLUMN data_source VARCHAR(32) DEFAULT 'legacy_unknown'");
            if(!columns.containsKey("source_info"))jdbc.execute("ALTER TABLE sim_weather ADD COLUMN source_info TEXT NULL");
            if(!Boolean.TRUE.equals(columns.get("temperature")))jdbc.execute("ALTER TABLE sim_weather MODIFY COLUMN temperature DECIMAL(5,2) NULL");
            if(!Boolean.TRUE.equals(columns.get("humidity")))jdbc.execute("ALTER TABLE sim_weather MODIFY COLUMN humidity DECIMAL(5,2) NULL");
            if(!Boolean.TRUE.equals(columns.get("light_val")))jdbc.execute("ALTER TABLE sim_weather MODIFY COLUMN light_val INT NULL");
            // Explicit null inserts are used for absent rain, including on databases with a legacy zero default.
            if(!Boolean.TRUE.equals(columns.get("rainfall")))jdbc.execute("ALTER TABLE sim_weather MODIFY COLUMN rainfall DECIMAL(6,2) NULL DEFAULT NULL");
            ready=true;
        } catch(RuntimeException failure){throw new BizException(503,"环境数据字段需兼容升级，请执行 backend/sql/migrate_weather_provenance.sql 的缺失项后重试；原历史未清空");}
    }
}
