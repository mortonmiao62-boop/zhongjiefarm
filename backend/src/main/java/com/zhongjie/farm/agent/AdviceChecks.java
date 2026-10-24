package com.zhongjie.farm.agent;

import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

/** Deterministic output boundaries, not a medical/agronomic correctness classifier. */
final class AdviceChecks {
    private static final Pattern CITATION=Pattern.compile("\\[([A-Z][A-Za-z0-9_-]{1,80})\\]");
    private static final Pattern DOSE=Pattern.compile("(?:亩施|亩用|每亩.{0,8}(?:施|喷|浇|灌)|喷施|兑水|灌水|浇水|施用|施肥|尿素|农药|杀虫剂|杀菌剂|化肥).{0,24}[0-9]+(?:\\.[0-9]+)?\\s*(?:公斤|千克|克|毫升|升|立方米|方|倍)");
    private static final Pattern EXECUTED=Pattern.compile("(?:我|系统|平台|助手)(?:已|已经|已为你|已经为你)(?:自动)?(?:完成浇水|执行灌溉|启动水泵|提交工单|安排巡查人员|施肥|喷药)");
    static String canonicalId(String id, AgentRun run) {
        if(run.evidence.stream().anyMatch(e->id.equals(e.id))) return id;
        if(!id.matches("(?:TOMATO|WHEAT|CORN)-[0-9]+"))return id;
        Pattern alias=Pattern.compile("^"+Pattern.quote(id)+"(?:$|[\\s.：:])");
        List<AgentRun.Evidence> matches=run.evidence.stream().filter(e->"knowledge".equals(e.kind) &&
            (alias.matcher(e.title==null?"":e.title).find() || alias.matcher(e.text==null?"":e.text).find())).collect(Collectors.toList());
        return matches.size()==1 ? matches.get(0).id : id;
    }
    static String normalizeCitations(String text, AgentRun run) {
        Matcher matcher=CITATION.matcher(text);StringBuffer result=new StringBuffer();
        while(matcher.find()) matcher.appendReplacement(result,Matcher.quoteReplacement("["+canonicalId(matcher.group(1),run)+"]"));
        matcher.appendTail(result);return result.toString();
    }
    static void normalizeArguments(JsonNode node, AgentRun run) {
        if(node.isObject()) node.fields().forEachRemaining(field->{
            if("evidenceIds".equals(field.getKey()) && field.getValue().isArray()) {
                ArrayNode ids=(ArrayNode)field.getValue();
                for(int i=0;i<ids.size();i++)if(ids.get(i).isTextual())ids.set(i,com.fasterxml.jackson.databind.node.TextNode.valueOf(canonicalId(ids.get(i).asText(),run)));
            } else normalizeArguments(field.getValue(),run);
        });
        else if(node.isArray())node.forEach(child->normalizeArguments(child,run));
    }
    static void validate(String text, AgentRun run) {
        Set<String> ids=run.evidence.stream().map(e->e.id).collect(Collectors.toSet());
        Matcher citations=CITATION.matcher(text);
        while(citations.find()) if(!ids.contains(citations.group(1))) throw new IllegalStateException("引用 "+citations.group(1)+" 不在本轮证据中，已保留证据，请补充信息后重试");
        checkActions(text);
        if(run.plan!=null) for(String action:run.plan.actions) checkActions(action);
    }
    static void checkActions(String text) {
        if(text==null)return;
        for(String clause:text.split("[，。；\\n]")) {
            if(clause.matches(".*(?:不能|不要|不可|不建议|禁止|不应|未执行|没有执行).*"))continue;
            if(DOSE.matcher(clause).find()) throw new IllegalStateException("建议出现未经当地核实的定量水肥或用药指令，已拦截；请补充现场条件后重新分析");
            if(EXECUTED.matcher(clause).find()) throw new IllegalStateException("建议包含未经执行的操作声明，已拦截；没有自动进行农事操作");
        }
    }
}
