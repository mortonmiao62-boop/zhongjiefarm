package com.zhongjie.farm.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TomatoKnowledgeTest {
    @Test void emptyCloudFallsBackWithoutPretendingCloudEvidenceWasFound() throws Exception {
        TomatoKnowledge knowledge=new TomatoKnowledge(){@Override java.util.List<Entry> cloudSearch(String query){return java.util.Collections.emptyList();}};
        knowledge.load();org.springframework.test.util.ReflectionTestUtils.setField(knowledge,"cloudEnabled",true);
        TomatoKnowledge.SearchResult result=knowledge.lookupForCrop("小麦 播种 品种","小麦");
        assertTrue(result.fallback);assertEquals("local_fallback",result.outcome);assertFalse(result.matches.isEmpty());
        assertTrue(result.matches.stream().allMatch(e->e.publisher.startsWith("本地兜底")));
        assertEquals("empty",knowledge.lookupForCrop("xyz毫无相关主题","小麦").outcome);
    }
    @Test void localResultsAreBoundToRequestedCrop() throws Exception {
        knowledge.load();
        for (String crop : new String[]{"番茄", "小麦", "玉米"}) {
            TomatoKnowledge.SearchResult result = knowledge.lookupForCrop(crop + " 发黄 浇水 规划", crop);
            assertFalse(result.matches.isEmpty(), crop);
            assertTrue(result.matches.stream().allMatch(e -> TomatoKnowledge.appliesTo(e, crop)));
        }
    }
    @Test void cloudHeadersAndDocumentIdentityPreserveCropAndSource() throws Exception {
        String text = "CORN-08 玉米收获\n作物：玉米\n地区与适用范围：北京，需当地核实\n发布机构：官方农技机构\n原始链接：https://example.org/source\n来源核对日期：2026-10-23\n下茬冬小麦需要衔接";
        String payload = json.writeValueAsString(java.util.Collections.singletonMap("data", java.util.Collections.singletonMap("nodes", java.util.Collections.singletonList(java.util.Collections.singletonMap("text", text)))));
        TomatoKnowledge.Entry entry = knowledge.parseCloud(json.readTree(payload)).get(0);
        assertTrue(TomatoKnowledge.appliesTo(entry, "玉米"));
        assertFalse(TomatoKnowledge.appliesTo(entry, "小麦"));
        assertEquals("https://example.org/source", entry.url);
        assertEquals("官方农技机构", entry.publisher);
        assertTrue(entry.scope.contains("北京"));
        String fragment = "{\"data\":{\"nodes\":[{\"text\":\"下茬冬小麦需要衔接\",\"metadata\":{\"doc_name\":\"CORN-08.txt\"}}]}}";
        assertTrue(TomatoKnowledge.appliesTo(knowledge.parseCloud(json.readTree(fragment)).get(0), "玉米"));
    }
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
