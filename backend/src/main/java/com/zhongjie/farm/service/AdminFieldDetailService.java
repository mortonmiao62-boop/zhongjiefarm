package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.agent.FieldConditions;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.LandPlotMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;
import static com.zhongjie.farm.service.AdminScreenService.map;

@Service
public class AdminFieldDetailService {
    @Resource private JdbcTemplate jdbc;
    @Resource private LandPlotMapper plots;
    @Resource private GrowthRecordService growth;
    @Resource private FieldConditions conditions;
    private final ObjectMapper json=new ObjectMapper();

    public Map<String,Object> detail(long id) {
        LandPlot plot=plots.selectById(id);
        if (plot==null) throw BizException.notFound("田块");
        List<GrowthRecord> rows=growth.byPlot(id);
        if (rows==null) rows=Collections.emptyList();
        FieldConditions.Snapshot context=conditions.read(rows,plot.getFarmerId(),plot.getCropId());
        List<Map<String,Object>> recent=rows.stream()
            .filter(r->Objects.equals(plot.getCropId(),r.getCropId()) && !FieldConditions.RECORD_STAGE.equals(r.getStage()))
            .sorted(Comparator.comparing(GrowthRecord::getRecordTime,Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(GrowthRecord::getRecordId,Comparator.nullsLast(Comparator.reverseOrder())))
            .limit(5).map(r->map("id",r.getRecordId(),"stage",r.getStage(),"description",clip(r.getDescription(),1200),
                "time",r.getRecordTime()==null?null:r.getRecordTime().toInstant().toString())).collect(Collectors.toList());
        return map("plotId",id,"growthStage",context==null?null:context.growthStage,
            "conditionsUpdatedAt",context==null?null:context.updatedAt,"records",recent,"latestAgent",latestAgent(plot));
    }

    private Map<String,Object> latestAgent(LandPlot plot) {
        if (plot.getFarmerId()==null || !AdminScreenService.hasTable(jdbc,"ai_agent_run")) return null;
        // Inspect a bounded recent history; never return raw payloads, photos or another crop's analysis.
        List<String> candidates=jdbc.query("SELECT payload FROM ai_agent_run WHERE farmer_id=? ORDER BY created_at DESC LIMIT 100",
            (r,n)->r.getString("payload"),plot.getFarmerId());
        for (String payload:candidates) {
            try {
                JsonNode run=json.readTree(payload);
                if (run.path("plotId").asLong(-1)!=plot.getPlotId() || run.path("cropId").asLong(-1)!=(plot.getCropId()==null?-2:plot.getCropId())) continue;
                if (Arrays.asList("queued","running","failed","cancelled").contains(run.path("status").asText())) continue;
                String answer=run.path("answer").asText("");
                if (answer.trim().isEmpty()) continue;
                return map("question",clip(run.path("question").asText(),300),"answer",clip(answer,6000),
                    "status",run.path("status").asText(),"updatedAt",run.path("updatedAt").asLong(),"partial",answer.length()>6000);
            } catch (Exception malformed) { /* Skip an invalid historical row; no generated replacement. */ }
        }
        return null;
    }

    private String clip(String text,int limit) {
        return text==null?"":text.length()<=limit?text:text.substring(0,limit)+"…";
    }
}
