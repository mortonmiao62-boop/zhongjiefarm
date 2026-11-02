package com.zhongjie.farm.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import java.util.*;

/** plot_id is identity; the farmer-facing name is not a global identifier. */
@Component
public class FieldNameSchema {
    @Resource private JdbcTemplate jdbc;
    private volatile boolean ready;
    public synchronized void ensureDisplayNames() {
        if(ready)return;
        try {
        Map<String,List<String>> indexes=new HashMap<>();
        for(Map<String,Object> row:jdbc.queryForList("SHOW INDEX FROM land_plot")) {
            if(((Number)row.get("Non_unique")).intValue()!=0)continue;
            String key=String.valueOf(row.get("Key_name"));
            indexes.computeIfAbsent(key,k->new ArrayList<>()).add(String.valueOf(row.get("Column_name")));
        }
        for(Map.Entry<String,List<String>> index:indexes.entrySet()) {
            if(index.getValue().size()==1 && "plot_code".equalsIgnoreCase(index.getValue().get(0)) && index.getKey().matches("[A-Za-z0-9_]+"))
                jdbc.execute("ALTER TABLE land_plot DROP INDEX `"+index.getKey()+"`");
        }
        if(!indexes.values().stream().anyMatch(columns->columns.size()==2 && columns.contains("farmer_id") && columns.contains("plot_code")))
            jdbc.execute("ALTER TABLE land_plot ADD UNIQUE INDEX uk_plot_owner_name (farmer_id,plot_code)");
        ready=true;
        } catch(org.springframework.dao.DataAccessException error) {
            throw new com.zhongjie.farm.common.BizException(503,"田块名称规则升级未完成，请检查数据库结构修改权限与本人同名田块；原记录未删除");
        }
    }
}
