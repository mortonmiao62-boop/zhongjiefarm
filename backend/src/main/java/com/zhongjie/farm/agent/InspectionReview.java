package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhongjie.farm.common.BizException;
import java.util.*;
import java.util.stream.Collectors;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Validates user observations and model assessments independently. No order or land writes. */
final class InspectionReview {
    static final List<String> DEFAULT_CHECKS=Arrays.asList("观察叶片部位和形态","查看根区积水及土壤表面情况","查看叶背可见虫害线索");
    static void checkTime(long value,String label) {
        long now=System.currentTimeMillis();
        if(value<now-30L*86400000 || value>now+300000)throw BizException.wrongParam(label+"需为最近30天内，不能填写未来时间");
    }
    static AgentRun.InspectionFeedback validate(AgentRun previous,AgentRun.ObservationInput input,List<AgentRun.PhotoInput> photos) {
        if(previous==null || "planting".equals(previous.mode) || !Arrays.asList("needs_input","awaiting_confirmation","completed","review_ready","care_saved").contains(previous.status))
            throw BizException.wrongParam("请从已完成分析的诊断或复核任务记录现场情况");
        if(input==null)throw BizException.wrongParam("请填写现场记录");
        checkTime(input.observedAt,"观察时间");
        AgentRun.InspectionFeedback out=new AgentRun.InspectionFeedback();out.observedAt=input.observedAt;out.submittedAt=System.currentTimeMillis();
        out.symptomPart=choice(input.symptomPart,Arrays.asList("下部老叶","上部新叶","全株","果实","其他","未检查"),"症状部位");
        out.rootZone=choice(input.rootZone,Arrays.asList("有积水","偏干（用户观察）","湿润（用户观察）","未检查","无法判断"),"根区情况");
        out.pestSigns=choice(input.pestSigns,Arrays.asList("发现可见线索","未见可见线索","未检查","无法判断"),"虫害线索");
        out.trend=choice(input.trend,Arrays.asList("改善","无明显变化","加重","首次记录","无法判断"),"症状变化");
        out.notes=input.notes==null?"":input.notes.trim();if(out.notes.length()>1000)throw BizException.wrongParam("现场补充最多1000字");
        List<String> actions=previous.plan!=null && !previous.plan.actions.isEmpty()?previous.plan.actions:
            previous.review!=null && !previous.review.actionReviews.isEmpty()?previous.review.actionReviews.stream().map(c->c.nextAction).collect(Collectors.toList()):
            previous.review!=null && !previous.review.nextActions.isEmpty()?previous.review.nextActions:
            previous.feedback!=null?previous.feedback.checks.stream().map(c->c.action).collect(Collectors.toList()):DEFAULT_CHECKS;
        if(actions.isEmpty())actions=DEFAULT_CHECKS;
        for(String action:actions){AgentRun.InspectionCheck c=new AgentRun.InspectionCheck();c.action=action;c.result="未检查";c.note="";out.checks.add(c);}
        if(input.checks==null || input.checks.size()>actions.size())throw BizException.wrongParam("巡查步骤无效");
        Set<Integer> seen=new HashSet<>();
        for(AgentRun.CheckInput item:input.checks) {
            if(item==null || item.index<0 || item.index>=actions.size() || !seen.add(item.index))throw BizException.wrongParam("巡查步骤编号无效");
            AgentRun.InspectionCheck c=out.checks.get(item.index);c.result=choice(item.result,Arrays.asList("已观察","未检查","无法判断"),"巡查结果");
            c.note=item.note==null?"":item.note.trim();if(c.note.length()>200)throw BizException.wrongParam("每项观察备注最多200字");
        }
        if(photos==null || photos.size()>3)throw BizException.wrongParam("每次最多补拍3张照片");
        for(AgentRun.PhotoInput photo:photos)InspectionPhotoStore.validate(photo);
        if(out.notes.isEmpty() && photos.isEmpty() && "未检查".equals(out.symptomPart) && "未检查".equals(out.rootZone) && "未检查".equals(out.pestSigns) && out.checks.stream().noneMatch(c->"已观察".equals(c.result)))
            throw BizException.wrongParam("请至少记录一项实际观察、补充文字或照片");
        if(previous.feedback!=null)out.priorHypotheses.addAll(previous.feedback.priorHypotheses);
        else if(previous.plan!=null)out.priorHypotheses.addAll(previous.plan.hypotheses);
        return out;
    }
    private static String choice(String value,List<String> options,String label){if(!options.contains(value))throw BizException.wrongParam(label+"选项无效");return value;}
    static Map<String,Object> tool() {
        Map<String,Object> str=map("type","string","maxLength",400),list=map("type","array","items",str,"maxItems",8);
        Map<String,Object> refs=map("type","array","items",str,"minItems",1,"maxItems",8);
        Map<String,Object> assessment=map("type","object","additionalProperties",false,"required",Arrays.asList("index","status","reason","evidenceIds"),
            "properties",map("index",map("type","integer","minimum",0),"status",map("type","string","enum",Arrays.asList("more_supported","less_supported","uncertain","needs_expert")),"reason",str,"evidenceIds",refs));
        Map<String,Object> props=map("facts",list,"changes",list,"whenToReview",str,"hypotheses",map("type","array","items",assessment,"maxItems",5),"missingInfo",list,"nextActions",list,"escalation",list,"evidenceIds",refs);
        Map<String,Object> action=map("index",map("type","integer","minimum",0),"decision",map("type","string","enum",Arrays.asList("keep","adjust","pause","verify")),"nextAction",str,"reason",str,"evidenceIds",refs);
        props.put("actionReviews",map("type","array","maxItems",8,"description","逐项对照OBSERVATION中的checks，index为其从0开始的序号；未检查或无法判断的步骤用verify或pause，不能标keep。写明新步骤和证据原因，必须引用OBSERVATION。", "items",map("type","object","additionalProperties",false,"required",new ArrayList<>(action.keySet()),"properties",action)));
        return map("type","function","function",map("name","draft_review_assessment","description","基于本轮现场自报、照片线索与资料复核原有假设。index对应原假设序号，从0开始；不要新增或确诊假设。无原假设时hypotheses为空。必须引用OBSERVATION；不能声称问题已解决或工单已完成。",
            "parameters",map("type","object","additionalProperties",false,"required",new ArrayList<>(props.keySet()),"properties",props)));
    }
    static Object assess(AgentRun run,JsonNode args) {
        if(!"review".equals(run.mode) || run.feedback==null || run.review!=null)throw BizException.wrongParam("本轮不能重复或跨类型生成复核");
        TomatoAgentService.fields(args,"facts","changes","whenToReview","hypotheses","missingInfo","nextActions","escalation","evidenceIds","actionReviews");
        AgentRun.ReviewAssessment out=new AgentRun.ReviewAssessment();
        out.facts=strings(args,"facts",true);out.missingInfo=strings(args,"missingInfo",false);out.nextActions=strings(args,"nextActions",true);out.escalation=strings(args,"escalation",false);
        out.evidenceIds=refs(run,args);
        if(args.has("changes"))out.changes=strings(args,"changes",true);
        if(args.has("whenToReview"))out.whenToReview=text(args,"whenToReview");
        for(String action:out.nextActions)AdviceChecks.checkActions(action);
        AdviceBasis.requireUsable(run,out.nextActions);
        if(!out.evidenceIds.contains("OBSERVATION"))throw BizException.wrongParam("复核必须引用本轮现场记录");
        if(args.has("actionReviews")) {
            JsonNode actions=args.path("actionReviews");
            if(!actions.isArray() || actions.size()!=run.feedback.checks.size())throw BizException.wrongParam("请逐项对照上一轮建议步骤");
            Set<Integer> indices=new HashSet<>();
            for(JsonNode row:actions) {
                TomatoAgentService.fields(row,"index","decision","nextAction","reason","evidenceIds");
                if(!row.path("index").isIntegralNumber() || !row.path("index").canConvertToInt())throw BizException.wrongParam("建议步骤编号无效");
                int index=row.path("index").asInt(-1);
                if(index<0 || index>=run.feedback.checks.size() || !indices.add(index))throw BizException.wrongParam("建议步骤编号无效");
                AgentRun.InspectionCheck check=run.feedback.checks.get(index);
                AgentRun.ActionReview item=new AgentRun.ActionReview();item.previousAction=check.action;
                item.observation=check.result+(check.note==null || check.note.isEmpty()?"":"："+check.note);
                item.decision=choice(row.path("decision").asText(),Arrays.asList("keep","adjust","pause","verify"),"建议调整方式");
                if(!"已观察".equals(check.result) && "keep".equals(item.decision))throw BizException.wrongParam("未检查或无法判断的步骤应先核实，不能当作已验证后直接保留");
                item.nextAction=text(row,"nextAction");AdviceChecks.checkActions(item.nextAction);item.reason=text(row,"reason");item.evidenceIds=refs(run,row);
                if(!item.evidenceIds.contains("OBSERVATION"))throw BizException.wrongParam("建议调整必须引用本轮现场记录");
                out.actionReviews.add(item);
            }
        }
        JsonNode rows=args.path("hypotheses");if(!rows.isArray() || rows.size()!=run.feedback.priorHypotheses.size())throw BizException.wrongParam("请逐项复核全部原假设，不可遗漏或增加");
        Set<Integer> seen=new HashSet<>();
        for(JsonNode row:rows) {
            TomatoAgentService.fields(row,"index","status","reason","evidenceIds");
            if(!row.path("index").isIntegralNumber() || !row.path("index").canConvertToInt())throw BizException.wrongParam("原假设编号无效");int index=row.path("index").asInt(-1);
            if(index<0 || index>=run.feedback.priorHypotheses.size() || !seen.add(index))throw BizException.wrongParam("原假设编号无效");
            AgentRun.HypothesisAssessment h=new AgentRun.HypothesisAssessment();h.hypothesis=run.feedback.priorHypotheses.get(index);
            h.status=choice(row.path("status").asText(),Arrays.asList("more_supported","less_supported","uncertain","needs_expert"),"复核状态");h.reason=text(row,"reason");h.evidenceIds=refs(run,row);out.hypotheses.add(h);
        }
        run.review=out;return map("status","review_draft","assessment",out,"limitation","非确诊；未修改工单状态、种植记录或设备");
    }
    private static String text(JsonNode a,String key){JsonNode v=a.path(key);if(!v.isTextual() || v.asText().trim().isEmpty() || v.asText().length()>400)throw BizException.wrongParam(key+"内容无效");return v.asText().trim();}
    private static List<String> strings(JsonNode a,String key,boolean required){JsonNode list=a.path(key);if(!list.isArray() || list.size()>8 || (required && list.size()==0))throw BizException.wrongParam(key+"列表无效");List<String> out=new ArrayList<>();for(JsonNode v:list){if(!v.isTextual() || v.asText().trim().isEmpty() || v.asText().length()>400)throw BizException.wrongParam(key+"内容无效");out.add(v.asText().trim());}return out;}
    private static List<String> refs(AgentRun run,JsonNode args){List<String> refs=strings(args,"evidenceIds",true);Set<String> known=run.evidence.stream().map(e->e.id).collect(Collectors.toSet());if(!known.containsAll(refs))throw BizException.wrongParam("复核引用了本轮未获取的证据");return refs;}
}
