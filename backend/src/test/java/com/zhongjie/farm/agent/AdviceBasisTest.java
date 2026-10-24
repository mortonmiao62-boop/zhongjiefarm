package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhongjie.farm.common.BizException;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

class AdviceBasisTest {
    private final ObjectMapper json=new ObjectMapper();
    private AgentRun run(){AgentRun run=new AgentRun();AgentRun.Evidence e=new AgentRun.Evidence();e.id="WHEAT-01";e.kind="knowledge";run.evidence.add(e);return run;}
    private com.fasterxml.jackson.databind.JsonNode input(String status,String ref){return json.valueToTree(map("items",Collections.singletonList(map("suggestion","清理排水沟","applicability",status,"reason","需结合现场条件","conflict","资料的地区范围不同","verify","先确认田间是否积水","evidenceIds",Collections.singletonList(ref))),"missingConditions",Collections.singletonList("地区和生育期")));}
    @Test void unknownReferencesDoNotCreateAssessment(){AgentRun run=run();assertThrows(BizException.class,()->AdviceBasis.assess(run,input("supported","FAKE")));assertNull(run.adviceBasis);}
    @Test void observationsAloneCannotBeDeclaredAgronomicSupport(){AgentRun run=run();run.evidence.get(0).kind="field";assertThrows(BizException.class,()->AdviceBasis.assess(run,input("supported","WHEAT-01")));}
    @Test void conflictingAdviceCannotBeCopiedIntoActions(){AgentRun run=run();AdviceBasis.assess(run,input("conflicting","WHEAT-01"));assertThrows(BizException.class,()->AdviceBasis.requireUsable(run,Collections.singletonList("清理排水沟")));assertDoesNotThrow(()->AdviceBasis.requireUsable(run,Collections.singletonList("先记录田间有无积水")));}
    @Test void conditionalAdviceKeepsItsMissingPrerequisites(){AgentRun run=run();AdviceBasis.assess(run,input("conditional","WHEAT-01"));assertEquals("地区和生育期",run.adviceBasis.missingConditions.get(0));assertEquals("先确认田间是否积水",run.adviceBasis.items.get(0).verify);}
}
