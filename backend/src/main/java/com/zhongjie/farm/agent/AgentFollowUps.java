package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhongjie.farm.common.BizException;
import java.util.*;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Structured questions are data, never executable actions. Answers are bound to an owned previous run. */
final class AgentFollowUps {
    private static final Set<String> FIELDS = new HashSet<>(Arrays.asList("", "region", "season", "soil", "irrigation", "previousCrop", "goal"));
    static Map<String,Object> tool() {
        Map<String,Object> str=map("type","string","maxLength",200);
        Map<String,Object> question=map("type","object","additionalProperties",false,
            "required",Arrays.asList("id","question","reason","field","options"),
            "properties",map("id",str,"question",str,"reason",str,"field",map("type","string","enum",new ArrayList<>(FIELDS)),
                "options",map("type","array","items",str,"minItems",2,"maxItems",5)));
        Map<String,Object> parameters=map("type","object","additionalProperties",false,"required",Collections.singletonList("questions"),
            "properties",map("questions",map("type","array","minItems",1,"maxItems",4,"items",question)));
        return map("type","function","function",map("name","request_follow_up",
            "description","缺少关键事实时提出1到4个问题，说明原因并提供选项。field用于种植条件字段，没有对应字段则为空。本轮追问后等待用户，不生成草案。",
            "parameters",parameters));
    }
    static Object ask(AgentRun run, JsonNode args) {
        TomatoAgentService.fields(args,"questions");
        if (run.plan != null || run.planting != null || !run.followUps.isEmpty()) throw BizException.wrongParam("本轮已有草案或追问，请总结后等待用户");
        JsonNode rows=args.path("questions");
        if(!rows.isArray() || rows.size()<1 || rows.size()>4) throw BizException.wrongParam("追问需为1到4项");
        List<AgentRun.FollowUp> result=new ArrayList<>(); Set<String> ids=new HashSet<>();
        for(JsonNode row:rows) {
            TomatoAgentService.fields(row,"id","question","reason","field","options");
            AgentRun.FollowUp q=new AgentRun.FollowUp(); q.id=text(row,"id",40);q.question=text(row,"question",200);q.reason=text(row,"reason",200);
            q.field=row.path("field").asText("");
            if(!q.id.matches("[a-zA-Z0-9_-]{1,40}") || !ids.add(q.id) || !FIELDS.contains(q.field)) throw BizException.wrongParam("追问编号或条件字段无效");
            JsonNode options=row.path("options");if(!options.isArray() || options.size()<2 || options.size()>5) throw BizException.wrongParam("追问选项需为2到5项");
            for(JsonNode option:options) {if(!option.isTextual() || option.asText().trim().isEmpty() || option.asText().length()>200) throw BizException.wrongParam("追问选项无效"); q.options.add(option.asText().trim());}
            result.add(q);
        }
        run.followUps=result; return map("status","needs_input","questions",result,"execution","仅收集信息，没有生成或执行方案");
    }
    static Map<String,String> validateAnswers(AgentRun previous, Map<String,String> input) {
        if(input==null || input.isEmpty()) return new LinkedHashMap<>();
        if(previous==null || input.size()>4) throw BizException.wrongParam("补充回答必须关联上一轮任务");
        Map<String,String> out=new LinkedHashMap<>();
        for(Map.Entry<String,String> item:input.entrySet()) {
            if(previous.followUps.stream().noneMatch(q->q.id.equals(item.getKey())) || item.getValue()==null || item.getValue().trim().isEmpty() || item.getValue().length()>200)
                throw BizException.wrongParam("补充回答包含无效编号或内容");
            out.put(item.getKey(),item.getValue().trim());
        }
        return out;
    }
    private static String text(JsonNode row,String name,int max){JsonNode v=row.path(name);if(!v.isTextual() || v.asText().trim().isEmpty() || v.asText().length()>max)throw BizException.wrongParam("追问字段无效："+name);return v.asText().trim();}
}
