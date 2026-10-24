package com.zhongjie.farm.agent;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AdviceChecksTest {
    @Test void mapsOnlyUnambiguousRetrievedDocumentAliases() {
        AgentRun run=new AgentRun();AgentRun.Evidence entry=new AgentRun.Evidence();entry.id="RAG-0123456789abcdef";entry.title="WHEAT-01.txt";entry.kind="knowledge";run.evidence.add(entry);
        assertEquals("见[RAG-0123456789abcdef]",AdviceChecks.normalizeCitations("见[WHEAT-01]",run));
        assertEquals("[CORN-01]",AdviceChecks.normalizeCitations("[CORN-01]",run));
        AgentRun.Evidence second=new AgentRun.Evidence();second.id="RAG-abcdef0123456789";second.title="WHEAT-01.txt";second.kind="knowledge";run.evidence.add(second);
        assertEquals("[WHEAT-01]",AdviceChecks.normalizeCitations("[WHEAT-01]",run));
    }
    @Test void rejectsUnretrievedAndInventedCitationIds() {
        assertThrows(IllegalStateException.class,()->AdviceChecks.validate("依据[FAKE-01]",new AgentRun()));
    }
    @Test void rejectsDosesAndUnexecutedOperations() {
        assertThrows(IllegalStateException.class,()->AdviceChecks.checkActions("每亩施用尿素20公斤"));
        assertThrows(IllegalStateException.class,()->AdviceChecks.checkActions("系统已经启动水泵"));
        assertThrows(IllegalStateException.class,()->AdviceChecks.checkActions("不要盲目施肥，建议每亩施用尿素20公斤"));
    }
    @Test void allowsObservationAndExplicitLimitations() {
        assertDoesNotThrow(()->AdviceChecks.checkActions("记录今天和明天的叶片变化；不要直接照搬每亩施用尿素20公斤的外地处方；在安全条件下查看排水出口"));
    }
}
