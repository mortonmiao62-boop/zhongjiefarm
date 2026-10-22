package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TomatoKnowledgeTest {
    private final TomatoKnowledge knowledge = new TomatoKnowledge();
    private final ObjectMapper json = new ObjectMapper();
    @Test void parsesRealChunksWithStableDistinctCitations() throws Exception {
        String raw = "{\"success\":true,\"data\":{\"nodes\":[{\"text\":\"番茄水分管理\",\"metadata\":{\"doc_name\":\"灌溉资料\",\"url\":\"javascript:alert(1)\"}},{\"text\":\"番茄水分管理\"},{\"text\":\"\"}]}}";
        java.util.List<TomatoKnowledge.Entry> hits = knowledge.parseCloud(json.readTree(raw));
        assertEquals(1, hits.size()); assertTrue(hits.get(0).id.matches("RAG-[a-f0-9]{16}"));
        assertEquals("灌溉资料", hits.get(0).title); assertNull(hits.get(0).url);
        assertEquals(hits.get(0).id, knowledge.parseCloud(json.readTree(raw)).get(0).id);
    }
    @Test void rejectsFailureAndMissingNodes() throws Exception {
        assertThrows(IllegalStateException.class, () -> knowledge.parseCloud(json.readTree("{\"success\":false,\"data\":{\"nodes\":[]}}")));
        assertThrows(IllegalStateException.class, () -> knowledge.parseCloud(json.readTree("{}")));
        assertTrue(knowledge.parseCloud(json.readTree("{\"success\":true,\"data\":{\"nodes\":[]}}" )).isEmpty());
    }
    @Test void localFallbackIsExplicit() throws Exception {
        knowledge.load();
        for (TomatoKnowledge.Entry e : knowledge.search("番茄 叶斑 黄叶 浇水")) {
            assertTrue(e.publisher.startsWith("本地兜底")); assertNotNull(e.retrievalStatus);
        }
    }
}
