package com.zhongjie.farm.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import javax.annotation.PostConstruct;
import java.io.InputStream;
import java.util.*;
import java.util.stream.Collectors;

/** Small, inspectable lexical retrieval corpus. No invented vector search or confidence scores. */
@Service
public class TomatoKnowledge {
    public static class Entry {
        public String id, title, url, publisher, scope, text, reviewedAt;
        public List<String> keywords;
    }
    private List<Entry> entries = Collections.emptyList();
    @PostConstruct
    public void load() throws Exception {
        try (InputStream in = new ClassPathResource("agent/tomato-knowledge.json").getInputStream()) {
            entries = new ObjectMapper().readValue(in, new TypeReference<List<Entry>>() {});
        }
    }
    public List<Entry> search(String query) {
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT);
        return entries.stream().filter(e -> score(e, q) > 0)
            .sorted(Comparator.<Entry>comparingInt(e -> score(e, q)).reversed().thenComparing(e -> e.id))
            .limit(3).collect(Collectors.toList());
    }
    private int score(Entry e, String q) {
        return (int)e.keywords.stream().filter(q::contains).count();
    }
}
