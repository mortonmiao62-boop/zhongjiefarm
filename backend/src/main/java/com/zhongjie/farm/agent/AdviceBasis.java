package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhongjie.farm.common.BizException;
import java.util.*;
import java.util.stream.Collectors;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Stores inspectable model assessments, not a claim of independent agronomic verification. */
final class AdviceBasis {
    static Map<String,Object> tool() {
        Map<String,Object> str=map("type","string","minLength",1,"maxLength",400);
        Map<String,Object> row=map("suggestion",str,"applicability",map("type","string","enum",Arrays.asList("supported","conditional","insufficient","conflicting")),
            "reason",str,"conflict",str,"verify",str,"evidenceIds",map("type","array","items",str,"minItems",1,"maxItems",8));
        Map<String,Object> props=map("items",map("type","array","minItems",1,"maxItems",6,"items",map("type","object","additionalProperties",false,"required",new ArrayList<>(row.keySet()),"properties",row)),
            "missingConditions",map("type","array","items",str,"maxItems",8));
        return map("type","function","function",map("name","review_advice_basis","description","起草管理建议前逐条核对证据。结合已登记、自报的地区、生育期、露地/设施与水源；未知条件不能推断。资料不一致时写明差异和核实方法；无冲突写未发现明确冲突，不能声称已排除所有冲突。supported也只是模型判断。", "parameters",map("type","object","additionalProperties",false,"required",new ArrayList<>(props.keySet()),"properties",props)));
    }
    static Object assess(AgentRun run,JsonNode args) {
        TomatoAgentService.fields(args,"items","missingConditions");
        AgentRun.AdviceBasis result=new AgentRun.AdviceBasis();
        JsonNode rows=args.path("items");
        if(!rows.isArray() || rows.size()<1 || rows.size()>6)throw BizException.wrongParam("请核对1至6项建议的依据");
        Set<String> known=run.evidence.stream().map(e->e.id).collect(Collectors.toSet());
        for(JsonNode row:rows) {
            TomatoAgentService.fields(row,"suggestion","applicability","reason","conflict","verify","evidenceIds");
            AgentRun.BasisItem item=new AgentRun.BasisItem();item.suggestion=text(row,"suggestion");item.applicability=text(row,"applicability");
            if(!Arrays.asList("supported","conditional","insufficient","conflicting").contains(item.applicability))throw BizException.wrongParam("依据适用状态无效");
            item.reason=text(row,"reason");item.conflict=text(row,"conflict");item.verify=text(row,"verify");item.evidenceIds=list(row,"evidenceIds",true);
            if(!known.containsAll(item.evidenceIds))throw BizException.wrongParam("依据核对引用了本轮未获取的资料");
            if("supported".equals(item.applicability) && run.evidence.stream().noneMatch(e->item.evidenceIds.contains(e.id)&&"knowledge".equals(e.kind)))
                throw BizException.wrongParam("没有农技资料支持的建议不能标记为有依据");
            AdviceChecks.checkActions(item.suggestion);result.items.add(item);
        }
        result.missingConditions=list(args,"missingConditions",false);run.adviceBasis=result;
        return map("assessment",result,"limitation","模型对已检索资料的适用性判断，未经农技人员审核；conditional须先核实前提，insufficient/conflicting不可直接作为操作依据");
    }
    static void requireUsable(AgentRun run,List<String> actions) {
        if(run.adviceBasis==null)return; // Older persisted tasks remain readable.
        for(AgentRun.BasisItem item:run.adviceBasis.items) {
            if(Arrays.asList("insufficient","conflicting").contains(item.applicability) && actions.contains(item.suggestion))
                throw BizException.wrongParam("存在依据不足或冲突的建议，请改为核实步骤，不能直接放入执行清单");
        }
    }
    private static String text(JsonNode node,String key){JsonNode value=node.path(key);if(!value.isTextual()||value.asText().trim().isEmpty()||value.asText().length()>400)throw BizException.wrongParam(key+"内容无效");return value.asText().trim();}
    private static List<String> list(JsonNode node,String key,boolean required){JsonNode rows=node.path(key);if(!rows.isArray()||rows.size()>8||(required&&rows.size()==0))throw BizException.wrongParam(key+"列表无效");List<String> result=new ArrayList<>();for(JsonNode value:rows){if(!value.isTextual()||value.asText().trim().isEmpty()||value.asText().length()>400)throw BizException.wrongParam(key+"内容无效");result.add(value.asText().trim());}return result;}
}
