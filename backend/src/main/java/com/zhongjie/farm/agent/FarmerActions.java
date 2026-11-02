package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.service.GrowthRecordService;
import com.zhongjie.farm.service.LandPlotService;
import com.zhongjie.farm.service.GrowthRecordSchema;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/** Farmer declarations, journaled atomically with the task; no farming operation is executed. */
@Service
public class FarmerActions {
    @Resource private AgentRunStore store;
    @Resource private LandPlotService plots;
    @Resource private GrowthRecordService growth;
    @Resource private GrowthRecordSchema schema;

    public static class Input {
        public String submissionId,result,note;
        public Integer actionIndex;
        public long observedAt;
    }
    public static class Reminder { public String id,plotCode; public Long plotId; public long dueAt; }
    public List<Reminder> due(Long farmerId) {
        List<Reminder> result=new ArrayList<>();long now=System.currentTimeMillis();
        for(AgentRun run:store.reminderCandidates(farmerId)) {
            if(run.reviewReminderAt<=0 || run.reviewReminderAt>now)continue;
            try {context(run,farmerId);}catch(BizException stale){continue;}
            Reminder reminder=new Reminder();reminder.id=run.id;reminder.plotId=run.plotId;reminder.plotCode=run.plotCode;reminder.dueAt=run.reviewReminderAt;result.add(reminder);
        }
        result.sort(Comparator.comparingLong(r->r.dueAt));return result;
    }

    public AgentRun record(String id,Long farmerId,Input input) {
        if(input==null || input.submissionId==null || !input.submissionId.matches("[a-f0-9-]{36}"))throw BizException.wrongParam("记录提交编号无效");
        if(input.actionIndex==null)throw BizException.wrongParam("请选择需要记录的建议步骤");
        if(!Arrays.asList("done","partial","not_done").contains(input.result))throw BizException.wrongParam("请选择实际执行情况");
        String note=input.note==null?"":input.note.trim();
        if(note.isEmpty() || note.length()>400)throw BizException.wrongParam("请填写1至400字的实际情况");
        long now=System.currentTimeMillis();
        if(input.observedAt<now-30L*24*3600000 || input.observedAt>now+300000)throw BizException.wrongParam("请选择最近30天内的实际发生时间，不能填写未来操作");
        context(store.get(id,farmerId),farmerId);
        schema.ensureLongDescriptions(); // Compatibility DDL must finish before locking the journal row.
        return store.locked(id,farmerId,run->{
            context(run,farmerId);
            for(AgentRun.ActionRecord existing:run.actionRecords)if(input.submissionId.equals(existing.submissionId)) {
                if(existing.actionIndex!=input.actionIndex || existing.observedAt!=input.observedAt || !existing.result.equals(input.result) || !existing.note.equals(note))
                    throw new BizException(409,"同一提交编号的内容已变化，请重新填写记录");
                return run;
            }
            List<String> actions=actions(run);
            if(input.actionIndex<0 || input.actionIndex>=actions.size())throw BizException.wrongParam("建议步骤已变化，请刷新后记录");
            if(run.actionRecords.size()>=100)throw BizException.overLimit("本轮记录已达100条，请补充现场情况开始下一轮复查");
            AgentRun.ActionRecord record=new AgentRun.ActionRecord();
            record.submissionId=input.submissionId;record.actionIndex=input.actionIndex;record.action=actions.get(input.actionIndex);
            record.result=input.result;record.note=note;record.observedAt=input.observedAt;record.submittedAt=now;
            String state="done".equals(input.result)?"自报已完成":"partial".equals(input.result)?"自报部分完成":"自报尚未执行";
            String description="[关联建议任务 "+run.id+"，步骤"+(input.actionIndex+1)+"："+record.action+"；建议不代表已执行] 实际自报："+state+
                "；用户填写发生时间："+Instant.ofEpochMilli(input.observedAt)+"；"+note;
            growth.addAt(run.plotId,run.cropId,"建议执行记录",description,null,"农户自报#"+farmerId,new Date(input.observedAt));
            run.actionRecords.add(record);
            return run;
        });
    }

    public AgentRun remind(String id,Long farmerId,long dueAt) {
        long now=System.currentTimeMillis();
        if(dueAt!=0 && (dueAt<=now || dueAt>now+90L*24*3600000))throw BizException.wrongParam("复查时间应在未来90天内");
        return store.locked(id,farmerId,run->{context(run,farmerId);run.reviewReminderAt=dueAt;return run;});
    }

    private void context(AgentRun run,Long farmerId) {
        if("planting".equals(run.mode) || !Arrays.asList("needs_input","awaiting_confirmation","care_saved","completed","review_ready").contains(run.status))
            throw BizException.wrongParam("请等待建议完成后再记录或设置复查");
        LandPlot plot=run.plotId==null?null:plots.fetchById(run.plotId);
        if(plot==null || !farmerId.equals(plot.getFarmerId()))throw BizException.notFound("本人田块");
        if(!Objects.equals(plot.getCropId(),run.cropId))throw new BizException(409,"田块作物已变化，请重新分析后记录");
        if(run.createdAt<CropJournal.currentSince(growth.byPlot(run.plotId)))throw new BizException(409,"该建议属于上一茬种植，请对当前作物重新分析");
    }

    static List<String> actions(AgentRun run) {
        if(run.plan!=null && !run.plan.actions.isEmpty())return run.plan.actions;
        if(run.review!=null && !run.review.actionReviews.isEmpty())return run.review.actionReviews.stream().map(a->a.nextAction).collect(Collectors.toList());
        if(run.review!=null)return run.review.nextActions;
        return Collections.emptyList();
    }
}
