package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.*;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.List;
import com.zhongjie.farm.agent.AgentRun;
import com.zhongjie.farm.agent.AgentRunStore;
import com.zhongjie.farm.agent.FieldConditions;

/** Farmer-entered context; never accepts ownership or operator identity from the client. */
@RestController
@RequestMapping("/web/ai/fields")
public class FarmerNotebookController {
    @Resource private LandPlotService plots;
    @Resource private GrowthRecordService growth;
    @Resource private AgentRunStore runs;
    @Resource private FieldConditions conditions;
    @FarmerOnly @GetMapping("/{id}/conditions")
    public FarmResponse<FieldConditions.Snapshot> conditions(@PathVariable Long id,HttpSession session) {
        Long fid=Auths.requireFarmerId(session);LandPlot plot=own(id,fid);
        return FarmResponse.ok(conditions.read(id,fid,plot.getCropId()));
    }
    @FarmerOnly @PostMapping("/{id}/conditions")
    public FarmResponse<FieldConditions.Snapshot> saveConditions(@PathVariable Long id,@RequestBody FieldConditions.Input input,HttpSession session) {
        Long fid=Auths.requireFarmerId(session);LandPlot plot=own(id,fid);
        return FarmResponse.ok(conditions.save(id,fid,plot.getCropId(),input));
    }
    public static class FieldInput {
        public String name, soil;
        public BigDecimal area;
        public Long cropId;
        public boolean confirmCropChange;
    }
    public static class RecordInput { public String stage, description, sourceRunId; public Integer actionIndex; }
    @FarmerOnly @PostMapping
    public FarmResponse<Long> create(@RequestBody FieldInput input, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        if (input == null || input.area == null) throw BizException.wrongParam("请填写面积");
        LandPlot plot = new LandPlot();
        plot.setPlotCode(text(input.name, 40, "地块名称"));
        plot.setSoilType(text(input.soil, 40, "土壤类型"));
        plot.setPlotArea(input.area); plot.setCropId(input.cropId);
        plot.setFarmerId(fid); plot.setPlotStatus(input.cropId == null ? 0 : 1);
        return FarmResponse.ok(plots.saveLandPlot(plot));
    }
    @FarmerOnly @PostMapping("/{id}")
    @org.springframework.transaction.annotation.Transactional
    public FarmResponse<Void> update(@PathVariable Long id, @RequestBody FieldInput input, HttpSession session) {
        LandPlot plot = own(id, Auths.requireFarmerId(session));
        if (input == null || input.area == null) throw BizException.wrongParam("请填写面积");
        boolean cropChanged=!java.util.Objects.equals(plot.getCropId(), input.cropId);
        if (cropChanged && !input.confirmCropChange)
            throw new BizException(409, "修改作物会影响后续分析，请明确确认作物变更");
        plot.setPlotCode(text(input.name,40,"地块名称")); plot.setSoilType(text(input.soil,40,"土壤类型"));
        plot.setPlotArea(input.area); plot.setCropId(input.cropId); plot.setPlotStatus(input.cropId == null ? 0 : 1);
        plots.modifyLandPlot(plot);
        if(cropChanged)conditions.resetForCropChange(id,Auths.requireFarmerId(session),input.cropId);
        return FarmResponse.okMsg("地块信息已更新，旧任务保留原分析", null);
    }
    @FarmerOnly @PostMapping("/{id}/records/{recordId}/correction")
    public FarmResponse<Void> correct(@PathVariable Long id, @PathVariable Long recordId, @RequestBody RecordInput input, HttpSession session) {
        Long fid=Auths.requireFarmerId(session); own(id,fid);
        List<GrowthRecord> records=growth.byPlot(id);
        GrowthRecord original=records==null?null:records.stream().filter(r->recordId.equals(r.getRecordId())).findFirst().orElse(null);
        if(original==null || !("农户自报#"+fid).equals(original.getOperator())) throw BizException.notFound("本人填写的农事记录");
        if(input==null) throw BizException.wrongParam("请填写更正说明");
        growth.add(id,original.getCropId(),"记录更正","更正记录 #"+recordId+"（原记录保留）："+text(input.description,900,"更正说明"),null,"农户自报#"+fid);
        return FarmResponse.okMsg("更正说明已追加，原记录和旧分析仍保留",null);
    }
    @FarmerOnly @GetMapping("/{id}/records")
    public FarmResponse<List<GrowthRecord>> records(@PathVariable Long id, HttpSession session) {
        own(id, Auths.requireFarmerId(session));
        return FarmResponse.ok(growth.byPlot(id));
    }
    @FarmerOnly @PostMapping("/{id}/records")
    public FarmResponse<Void> record(@PathVariable Long id, @RequestBody RecordInput input, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        LandPlot plot = own(id, fid);
        if (input == null) throw BizException.wrongParam("请填写农事记录");
        if(FieldConditions.RECORD_STAGE.equals(input.stage==null?null:input.stage.trim()))throw BizException.wrongParam("田块条件请通过专用入口更新");
        String description=text(input.description, 1000, "实际发生的情况");
        if(input.sourceRunId!=null) {
            AgentRun source=runs.get(input.sourceRunId,fid);
            if(!id.equals(source.plotId) || !java.util.Objects.equals(plot.getCropId(),source.cropId))
                throw BizException.wrongParam("建议所属地块或作物已变化，请重新分析后记录");
            if(source.plan==null || !java.util.Arrays.asList("awaiting_confirmation","care_saved","completed").contains(source.status)
                || input.actionIndex==null || input.actionIndex<0 || input.actionIndex>=source.plan.actions.size())
                throw BizException.wrongParam("关联建议步骤无效");
            description="[关联建议任务 "+source.id+"，步骤"+(input.actionIndex+1)+"："+source.plan.actions.get(input.actionIndex)+"；建议不代表已执行] 实际自报："+description;
            if(description.length()>1000)throw BizException.wrongParam("关联建议后记录过长，请缩短实际情况描述");
        } else if(input.actionIndex!=null)throw BizException.wrongParam("缺少关联建议任务");
        growth.add(id, plot.getCropId(), text(input.stage, 30, "记录类型或阶段"),
            description, null, "农户自报#" + fid);
        return FarmResponse.okMsg("农事记录已保存", null);
    }
    private LandPlot own(Long id, Long fid) {
        LandPlot plot = plots.fetchById(id);
        if (plot == null || !fid.equals(plot.getFarmerId())) throw BizException.notFound("地块");
        return plot;
    }
    private String text(String value, int max, String label) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > max)
            throw BizException.wrongParam(label + "需填写1～" + max + "字");
        return value.trim();
    }
}
