package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import javax.annotation.Resource;
import java.util.*;
import java.util.function.Function;

/** One InnoDB row is both the audit journal and the idempotency key for confirmation. */
@Repository
public class AgentRunStore {
    @Resource private JdbcTemplate jdbc;
    @Resource private TransactionTemplate transactions;
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile boolean ready;

    private synchronized void init() {
        if (ready) return;
        // A pre-migrated deployment only needs DML privileges, not CREATE TABLE.
        try { jdbc.queryForList("SELECT id FROM ai_agent_run WHERE 1=0"); ready = true; return; }
        catch (org.springframework.jdbc.BadSqlGrammarException missingTable) { /* First use: additive schema only. */ }
        jdbc.execute("CREATE TABLE IF NOT EXISTS ai_agent_run (id VARCHAR(36) PRIMARY KEY, farmer_id BIGINT NOT NULL, status VARCHAR(32) NOT NULL, created_at BIGINT NOT NULL, updated_at BIGINT NOT NULL, payload LONGTEXT NOT NULL, INDEX idx_agent_farmer (farmer_id, created_at)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        ready = true;
    }
    public void insert(AgentRun run) {
        init();
        if(run.previousRunId!=null) {
            transactions.execute(tx -> {read(run.previousRunId,run.farmerId,true);insertRow(run);return null;});
        } else insertRow(run);
    }
    private void insertRow(AgentRun run) {
        jdbc.update("INSERT INTO ai_agent_run(id,farmer_id,status,created_at,updated_at,payload) VALUES(?,?,?,?,?,?)", run.id, run.farmerId, run.status, run.createdAt, run.updatedAt, encode(run));
    }
    public void insertReview(AgentRun run,String previousId) {
        init();
        transactions.execute(tx -> {
            AgentRun previous=read(previousId,run.farmerId,true);
            insert(run);
            if(previous.reviewReminderAt>0){previous.reviewReminderAt=0;save(previous);}
            return null;
        });
    }
    public void save(AgentRun run) {
        run.updatedAt = System.currentTimeMillis();
        jdbc.update("UPDATE ai_agent_run SET status=?,updated_at=?,payload=? WHERE id=? AND farmer_id=?", run.status, run.updatedAt, encode(run), run.id, run.farmerId);
    }
    public AgentRun get(String id, Long farmerId) {
        init();
        return read(id, farmerId, false);
    }
    public AgentRun findOwned(String id,Long farmerId) {
        init();if(id==null || !id.matches("[a-f0-9-]{36}"))throw BizException.wrongParam("无效提交编号");
        List<AgentRun> rows=jdbc.query("SELECT payload FROM ai_agent_run WHERE id=? AND farmer_id=?",(rs,n)->decode(rs.getString(1)),id,farmerId);return rows.isEmpty()?null:rows.get(0);
    }
    public List<AgentRun> recent(Long farmerId) {return recent(farmerId,20);}
    public List<String> deleteBranch(String id, Long farmerId) {
        init();
        if(id==null || !id.matches("[a-f0-9-]{36}"))throw BizException.wrongParam("无效任务编号");
        return transactions.execute(tx -> {
            List<AgentRun> owned=jdbc.query("SELECT payload FROM ai_agent_run WHERE farmer_id=? FOR UPDATE",(rs,n)->decode(rs.getString(1)),farmerId);
            if(owned.stream().noneMatch(r->id.equals(r.id)))throw BizException.notFound("任务");
            Set<String> removed=new HashSet<>();removed.add(id);
            boolean changed;
            do {changed=false;for(AgentRun r:owned)if(removed.contains(r.previousRunId)&&removed.add(r.id))changed=true;} while(changed);
            if(owned.stream().anyMatch(r->removed.contains(r.id)&&("queued".equals(r.status)||"running".equals(r.status))))
                throw new BizException(409,"这条对话或后续追问仍在分析，请停止分析后再删除");
            for(String runId:removed)jdbc.update("DELETE FROM ai_agent_run WHERE id=? AND farmer_id=?",runId,farmerId);
            return new ArrayList<>(removed);
        });
    }
    public List<AgentRun> reminderCandidates(Long farmerId) {
        init();
        return jdbc.query("SELECT payload FROM ai_agent_run WHERE farmer_id=? AND payload LIKE ? AND payload NOT LIKE ?",
            (rs,n)->decode(rs.getString(1)),farmerId,"%\"reviewReminderAt\":%","%\"reviewReminderAt\":0%");
    }
    public List<AgentRun> recent(Long farmerId,int limit) {
        init();return jdbc.query("SELECT payload FROM ai_agent_run WHERE farmer_id=? ORDER BY created_at DESC LIMIT ?", (rs,n)->decode(rs.getString(1)),farmerId,Math.min(200,Math.max(1,limit)));
    }
    public AgentRun locked(String id, Long farmerId, Function<AgentRun, AgentRun> action) {
        init();
        return transactions.execute(tx -> {
            AgentRun run = action.apply(read(id, farmerId, true));
            save(run);
            return run;
        });
    }
    private AgentRun read(String id, Long farmerId, boolean lock) {
        if (id == null || !id.matches("[a-f0-9-]{36}")) throw BizException.wrongParam("无效任务编号");
        List<AgentRun> rows = jdbc.query("SELECT payload FROM ai_agent_run WHERE id=? AND farmer_id=?" + (lock ? " FOR UPDATE" : ""), (rs, n) -> decode(rs.getString(1)), id, farmerId);
        if (rows.isEmpty()) throw BizException.notFound("任务");
        return rows.get(0);
    }
    private String encode(AgentRun run) {
        try { return mapper.writeValueAsString(run); }
        catch (Exception e) { throw new IllegalStateException("任务记录序列化失败", e); }
    }
    private AgentRun decode(String json) {
        try { return mapper.readValue(json, AgentRun.class); }
        catch (Exception e) { throw new IllegalStateException("任务记录读取失败", e); }
    }
}
