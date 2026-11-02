package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.AdminInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import javax.annotation.Resource;
import java.util.*;
import static com.zhongjie.farm.service.AdminScreenService.map;

/** An append-only administrator journal; completion does not assert crop recovery. */
@Service
public class AdminAlertService {
    @Resource private JdbcTemplate jdbc;
    @Resource private org.springframework.transaction.PlatformTransactionManager transactionManager;

    public static class Update {
        public String state, note;
        public Long expectedVersion;
    }

    public void decorate(List<Map<String,Object>> alerts) {
        Map<Long,Map<String,Object>> latest = new HashMap<>();
        if (!alerts.isEmpty() && AdminScreenService.hasTable(jdbc,"admin_warn_followup")) {
            String ids=String.join(",",Collections.nCopies(alerts.size(),"?"));
            Object[] parameters=alerts.stream().map(a->a.get("id")).toArray();
            jdbc.query("SELECT f.warn_id,f.id,f.state FROM admin_warn_followup f " +
                "JOIN (SELECT warn_id,MAX(id) id FROM admin_warn_followup WHERE warn_id IN ("+ids+") GROUP BY warn_id) x ON f.id=x.id",
                r -> { latest.put(r.getLong("warn_id"),map("state",r.getString("state"),"version",r.getLong("id"))); },parameters);
        }
        for (Map<String,Object> alert : alerts) {
            Map<String,Object> entry = latest.get(((Number)alert.get("id")).longValue());
            boolean closed = ((Number)alert.get("dealFlag")).intValue() != 0;
            alert.put("state",closed?"processed":entry==null?"waiting":entry.get("state"));
            alert.put("version",entry==null?0L:entry.get("version"));
        }
    }

    public Map<String,Object> history(long id) {
        List<Map<String,Object>> warnings = jdbc.query("SELECT warn_id,deal_flag,deal_time,deal_remark FROM warn_record WHERE warn_id=?",
            (r,n)->map("id",r.getLong("warn_id"),"dealFlag",r.getInt("deal_flag"),"legacyTime",r.getTimestamp("deal_time"),"legacyNote",r.getString("deal_remark")),id);
        if (warnings.isEmpty()) throw BizException.notFound("提醒");
        List<Map<String,Object>> entries = new ArrayList<>();
        if (AdminScreenService.hasTable(jdbc,"admin_warn_followup")) {
            entries = jdbc.query("SELECT id,state,note,admin_name,created_at FROM admin_warn_followup WHERE warn_id=? ORDER BY id DESC LIMIT 50",
                (r,n)->map("id",r.getLong("id"),"state",r.getString("state"),"note",r.getString("note"),"operator",r.getString("admin_name"),"time",r.getLong("created_at")),id);
        }
        Map<String,Object> warning=warnings.get(0);
        boolean closed=((Number)warning.get("dealFlag")).intValue()!=0;
        String state=closed?"processed":entries.isEmpty()?"waiting":(String)entries.get(0).get("state");
        return map("state",state,"version",entries.isEmpty()?0L:entries.get(0).get("id"),"entries",entries,
            "limited",entries.size()==50,"legacyNote",warning.get("legacyNote"),"legacyTime",warning.get("legacyTime"));
    }

    public Map<String,Object> update(long id, Update input, AdminInfo admin) {
        if (admin==null || admin.getAdminId()==null) throw new BizException(401,"请重新登录管理员账号");
        if (input==null || !Arrays.asList("contacted","processed").contains(input.state)) throw BizException.wrongParam("请选择已联系或已处理");
        String note=input.note==null?"":input.note.trim();
        if (note.isEmpty() || note.length()>500) throw BizException.wrongParam("请填写1至500字的实际跟进备注");
        if (input.expectedVersion==null || input.expectedVersion<0) throw BizException.wrongParam("请重新打开提醒后提交");
        ensureTable(); // MySQL DDL must finish before the transaction starts.
        return new TransactionTemplate(transactionManager).execute(status -> {
            List<Long> locked=jdbc.query("SELECT warn_id FROM warn_record WHERE warn_id=? FOR UPDATE",(r,n)->r.getLong(1),id);
            if (locked.isEmpty()) throw BizException.notFound("提醒");
            Map<String,Object> current=history(id);
            if (((Number)current.get("version")).longValue()!=input.expectedVersion) throw new BizException(409,"其他管理员已更新，请刷新跟进记录后再提交");
            if ("processed".equals(current.get("state")) && !"processed".equals(input.state)) throw new BizException(409,"已处理的提醒不能退回已联系");
            jdbc.update("INSERT INTO admin_warn_followup(warn_id,state,note,admin_id,admin_name,created_at) VALUES(?,?,?,?,?,?)",
                id,input.state,note,admin.getAdminId(),admin.getAdminName()==null?"管理员":admin.getAdminName(),System.currentTimeMillis());
            String legacyNote=note.length()>180?note.substring(0,180)+"…（完整备注见跟进记录）":note;
            if ("processed".equals(input.state)) jdbc.update("UPDATE warn_record SET deal_flag=1,deal_time=CURRENT_TIMESTAMP,deal_remark=? WHERE warn_id=?",legacyNote,id);
            return history(id);
        });
    }

    private synchronized void ensureTable() {
        if (AdminScreenService.hasTable(jdbc,"admin_warn_followup")) return;
        try {
            jdbc.execute("CREATE TABLE IF NOT EXISTS admin_warn_followup (id BIGINT AUTO_INCREMENT PRIMARY KEY,warn_id BIGINT NOT NULL,state VARCHAR(20) NOT NULL,note VARCHAR(500) NOT NULL,admin_id BIGINT NOT NULL,admin_name VARCHAR(100) NOT NULL,created_at BIGINT NOT NULL,INDEX idx_admin_warn(warn_id,id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        } catch (RuntimeException failure) {
            throw new BizException(503,"跟进表尚未初始化，请执行 backend/sql/migrate_admin_followup.sql 后重试；原提醒未修改");
        }
    }
}
