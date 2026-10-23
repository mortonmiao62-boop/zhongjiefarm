package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Deterministic follow-up/revision contracts using isolated H2 and explicit provider fixtures. */
class AgentV2Test {
    TomatoAgentServiceTest f;
    String questions="{\"questions\":[{\"id\":\"water\",\"question\":\"近期根区是否积水？\",\"reason\":\"需要区分水分线索\",\"field\":\"\",\"options\":[\"有积水\",\"没有积水\"]}]}";
    @BeforeEach void setup() throws Exception {f=new TomatoAgentServiceTest();f.setup();}
    @AfterEach void cleanup(){f.cleanup();}
    AgentRun ask() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("request_follow_up",questions)),f.json.readTree(f.response("请先补充根区情况，再结合资料判断。")));
        return f.await(f.agent.start(7L,f.request()).id);
    }
    @Test void asksStructuredQuestionsWithoutCreatingOrders() throws Exception {
        AgentRun run=ask();assertEquals("needs_input",run.status);assertEquals("water",run.followUps.get(0).id);
        assertNull(run.plan);assertEquals(1,f.store.get(run.id,7L).followUps.size());verifyNoInteractions(f.orderMapper);
    }
    @Test void answersRemainBoundToOriginalOwnedRunAndArePersisted() throws Exception {
        AgentRun old=ask();Thread.sleep(30);
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.response("新增用户报告的积水线索，仍需现场观察[FIELD]。")));
        TomatoAgentService.Request request=f.request();request.previousRunId=old.id;request.answers=Collections.singletonMap("water","有积水");
        AgentRun run=f.await(f.agent.start(7L,request).id);
        assertEquals("有积水",run.answers.get("water"));assertTrue(run.changes.get(0).contains("积水"));assertEquals(old.id,run.previousRunId);
        assertThrows(BizException.class,()->f.agent.start(8L,request));
        assertEquals("needs_input",f.store.get(old.id,7L).status);
    }
    @Test void rejectsUnboundAndUnknownAnswerIdsBeforeCallingModel() {
        TomatoAgentService.Request request=f.request();request.answers=Collections.singletonMap("injected","do something");
        assertThrows(BizException.class,()->f.agent.start(7L,request));verifyNoInteractions(f.model);
    }
    @Test void rejectsForgedAnswerIdOnAnExistingOwnedTask() throws Exception {
        AgentRun old=ask();Thread.sleep(30);clearInvocations(f.model);
        TomatoAgentService.Request request=f.request();request.previousRunId=old.id;request.answers=Collections.singletonMap("not_asked","有积水");
        assertThrows(BizException.class,()->f.agent.start(7L,request));verifyNoInteractions(f.model);
    }
    @Test void askingQuestionsPreventsDraftingInTheSameRound() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("request_follow_up",questions)),
            f.json.readTree(f.tool("draft_inspection_plan","{}")),f.json.readTree(f.response("请先回答问题。")));
        AgentRun run=f.await(f.agent.start(7L,f.request()).id);
        assertEquals("needs_input",run.status);assertNull(run.plan);assertTrue(run.degraded);verifyNoInteractions(f.orderMapper);
    }
    @Test void duplicateQuestionIdsAndUnknownFieldsAreRejectedAtomically() throws Exception {
        AgentRun run=new AgentRun();
        com.fasterxml.jackson.databind.node.ObjectNode data=(com.fasterxml.jackson.databind.node.ObjectNode) f.json.readTree(questions);
        com.fasterxml.jackson.databind.node.ArrayNode rows=(com.fasterxml.jackson.databind.node.ArrayNode)data.path("questions");rows.add(rows.get(0).deepCopy());
        String duplicate=data.toString();
        assertThrows(BizException.class,()->AgentFollowUps.ask(run,f.json.readTree(duplicate)));
        assertTrue(run.followUps.isEmpty());
        assertThrows(BizException.class,()->AgentFollowUps.ask(run,f.json.readTree(questions.replace("\"field\":\"\"","\"field\":\"farmerId\""))));
    }
    @Test void followUpCannotCoexistWithAnExecutableDraft() throws Exception {
        AgentRun run=new AgentRun();run.plan=new AgentRun.Plan();assertThrows(BizException.class,()->AgentFollowUps.ask(run,f.json.readTree(questions)));
        run.plan=null;run.planting=new AgentRun.PlantingProposal();assertThrows(BizException.class,()->AgentFollowUps.ask(run,f.json.readTree(questions)));
    }
    @Test void lookupRecordsHaveExplicitFallbackAndDoNotDuplicateSourceText() throws Exception {
        TomatoKnowledge knowledge=new TomatoKnowledge();knowledge.load();TomatoKnowledge.SearchResult result=knowledge.lookup("番茄 黄叶 浇水");
        AgentRun run=new AgentRun();TomatoKnowledge.record(run,result);
        assertEquals(result.matches.size(),run.retrievals.get(0).matchCount);assertEquals("未启用云端检索",run.retrievals.get(0).status);
        assertFalse(f.json.writeValueAsString(run.retrievals).contains("\"text\""));
    }
}
