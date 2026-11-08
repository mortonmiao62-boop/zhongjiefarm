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
    @Resource private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Resource private org.springframework.transaction.support.TransactionTemplate transactions;
    @Resource private GrowthRecordSchema schema;
    @Resource private FieldNameSchema names;
    @Resource private com.zhongjie.farm.task.WeatherSimTask weather;
    @Resource private CropTypeService cropTypes;
    @Resource private com.zhongjie.farm.service.ServiceOrderService orders;

    @FarmerOnly @PostMapping("/{id}/weather")
    public FarmResponse<Void> refreshWeather(@PathVariable Long id, HttpSession session) {
        LandPlot plot = own(id, Auths.requireFarmerId(session));
        try {
            weather.refreshPlot(plot);
            return FarmResponse.okMsg("天气已更新", null);
        } catch (Exception failure) {
            throw new BizException(503, "天气同步失败，请稍后重试");
        }
    }

    private void validatePlantableCrop(Long cropId) {
        if (cropId == null) return;
        CropType crop = cropTypes.fetchById(cropId);
        if (crop == null || crop.getCropName() == null || !crop.getCropName().matches(".*(番茄|西红柿|小麦|玉米).*"))
            throw BizException.wrongParam("目前支持种植番茄、小麦和玉米");
    }

    public static class FinishInput { public Long cropId; public boolean confirmed; public String note; }
    @FarmerOnly @PostMapping("/{id}/finish")
    public FarmResponse<Void> finish(@PathVariable Long id,@RequestBody FinishInput input,HttpSession session) {
        Long fid=Auths.requireFarmerId(session);
        if(input==null || !input.confirmed)throw BizException.wrongParam("请确认本茬已结束、田块恢复休耕");
        String note=text(input.note,200,"结束说明");
        schema.ensureLongDescriptions();
        transactions.execute(tx->{
            jdbc.queryForList("SELECT plot_id FROM land_plot WHERE plot_id=? FOR UPDATE",id);
            LandPlot plot=own(id,fid);
            if(plot.getCropId()==null && Integer.valueOf(0).equals(plot.getPlotStatus())) {
                java.util.List<GrowthRecord> journal=growth.byPlot(id);
                if(journal!=null && journal.stream().filter(r->"本茬结束".equals(r.getStage()))
                    .max(java.util.Comparator.comparing(GrowthRecord::getRecordId)).filter(r->java.util.Objects.equals(input.cropId,r.getCropId()) && note.equals(r.getDescription()) && ("农户自报#"+fid).equals(r.getOperator())).isPresent())return null;
            }
            if(!java.util.Objects.equals(plot.getCropId(),input.cropId) || !Integer.valueOf(1).equals(plot.getPlotStatus()))
                throw new BizException(409,"当前种植已变化，请刷新田块后再确认");
            growth.add(id,plot.getCropId(),"本茬结束",note,null,"农户自报#"+fid);
            plot.setCropId(null);plot.setPlotStatus(0);
            // MyBatis selective updates cannot write a null crop_id.
            jdbc.update("UPDATE land_plot SET crop_id=NULL,plot_status=0 WHERE plot_id=? AND farmer_id=?",id,fid);
            conditions.resetForCropChange(id,fid,null);
            return null;
        });
        return FarmResponse.okMsg("本茬已结束，历史记录保留",null);
    }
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
    public static class RecordInput { public String stage, description, sourceRunId; public Integer actionIndex; public Long occurredAt; public boolean requestInspection; }
    @FarmerOnly @PostMapping
    public synchronized FarmResponse<Long> create(@RequestBody FieldInput input, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        names.ensureDisplayNames();
        if (input == null || input.area == null) throw BizException.wrongParam("请填写面积");
        validatePlantableCrop(input.cropId);
        LandPlot plot = new LandPlot();
        plot.setPlotCode(text(input.name, 40, "地块名称"));
        plot.setSoilType(text(input.soil, 40, "土壤类型"));
        plot.setPlotArea(input.area); plot.setCropId(input.cropId);
        plot.setFarmerId(fid); plot.setPlotStatus(input.cropId == null ? 0 : 1);
        return FarmResponse.ok(plots.saveLandPlot(plot));
    }
    @FarmerOnly @PostMapping("/{id}")
    public FarmResponse<Void> update(@PathVariable Long id, @RequestBody FieldInput input, HttpSession session) {
        names.ensureDisplayNames();
        schema.ensureLongDescriptions();
        return transactions.execute(tx->{
        jdbc.queryForList("SELECT plot_id FROM land_plot WHERE plot_id=? FOR UPDATE",id);
        LandPlot plot = own(id, Auths.requireFarmerId(session));
        if (input == null || input.area == null) throw BizException.wrongParam("请填写面积");
        boolean cropChanged=!java.util.Objects.equals(plot.getCropId(), input.cropId);
        if (cropChanged) validatePlantableCrop(input.cropId);
        if (cropChanged && !input.confirmCropChange)
            throw new BizException(409, "修改作物会影响后续分析，请明确确认作物变更");
        plot.setPlotCode(text(input.name,40,"地块名称")); plot.setSoilType(text(input.soil,40,"土壤类型"));
        plot.setPlotArea(input.area); plot.setCropId(input.cropId); plot.setPlotStatus(input.cropId == null ? 0 : 1);
        plots.modifyLandPlot(plot);
        if(input.cropId==null)jdbc.update("UPDATE land_plot SET crop_id=NULL WHERE plot_id=?",id);
        if(cropChanged)conditions.resetForCropChange(id,Auths.requireFarmerId(session),input.cropId);
        return FarmResponse.okMsg("地块信息已更新，旧任务保留原分析", null);
        });
    }
    @FarmerOnly @PostMapping("/{id}/records/{recordId}/correction")
    public FarmResponse<Void> correct(@PathVariable Long id, @PathVariable Long recordId, @RequestBody RecordInput input, HttpSession session) {
        Long fid=Auths.requireFarmerId(session); own(id,fid);
        List<GrowthRecord> records=growth.byPlot(id);
        GrowthRecord original=records==null?null:records.stream().filter(r->recordId.equals(r.getRecordId())).findFirst().orElse(null);
        if(original==null || !("农户自报#"+fid).equals(original.getOperator())) throw BizException.notFound("本人填写的农事记录");
        if(java.util.Arrays.asList(FieldConditions.RECORD_STAGE,"记录更正","本茬开始","本茬结束").contains(original.getStage()))throw BizException.wrongParam("请更正实际农事记录；田块条件请通过专用入口维护");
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
    @org.springframework.transaction.annotation.Transactional
    public FarmResponse<Void> record(@PathVariable Long id, @RequestBody RecordInput input, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        LandPlot plot = own(id, fid);
        if (input == null) throw BizException.wrongParam("请填写农事记录");
        if(java.util.Arrays.asList(FieldConditions.RECORD_STAGE,"本茬开始","本茬结束","记录更正").contains(input.stage==null?null:input.stage.trim()))throw BizException.wrongParam("请通过对应专用入口维护条件、更正或种植状态");
        long occurred=input.occurredAt==null?System.currentTimeMillis():input.occurredAt;
        if(occurred>System.currentTimeMillis()+300000 || occurred<System.currentTimeMillis()-366L*86400000)throw BizException.wrongParam("请选择最近一年内实际发生的时间");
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
        java.util.List<GrowthRecord> journal=growth.byPlot(id);
        java.util.Optional<GrowthRecord> cycleStart=journal==null?java.util.Optional.empty():journal.stream().filter(r->"本茬开始".equals(r.getStage()))
            .max(java.util.Comparator.comparing(GrowthRecord::getRecordId));
        if(cycleStart.isPresent() && cycleStart.get().getRecordTime()!=null && occurred<cycleStart.get().getRecordTime().getTime())
            throw BizException.wrongParam("该时间早于本茬播种，请核对日期；历史农事请在原记录中补充更正");
        String stage = text(input.stage, 30, "记录类型或阶段");
        growth.addAt(id, plot.getCropId(), stage,
            description, null, "农户自报#" + fid,new java.util.Date(occurred));
        if (input.requestInspection) {
            String remark = "人工协助请求（" + stage + "）：" + input.description.trim();
            if (remark.length() > 200) remark = remark.substring(0, 199) + "…";
            orders.submit(fid, id, "人工协助", remark);
            return FarmResponse.okMsg("记录已保存，人工协助请求已提交；回复可在本页查看，不承诺上门或响应时限", null);
        }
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
