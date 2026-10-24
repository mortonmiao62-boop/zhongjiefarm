package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ModelStreamTest {
    final DashScopeClient client=new DashScopeClient();
    final ObjectMapper json=new ObjectMapper();
    InputStream input(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
    String event(String delta,String finish){return "data: {\"choices\":[{\"delta\":"+delta+",\"finish_reason\":"+finish+"}]}\n\n";}
    @Test void forwardsRealTextAndRequiresACompleteFinish() throws Exception {
        List<String> seen=new ArrayList<>();
        String data=event("{\"content\":\"先看\"}","null")+event("{\"content\":\"依据\"}","null")+event("{}","\"stop\"")+"data: [DONE]\n";
        JsonNode result=client.readStream(input(data),seen::add);
        assertEquals(Arrays.asList("先看","先看依据"),seen);assertEquals("先看依据",result.at("/choices/0/message/content").asText());
        assertThrows(IllegalStateException.class,()->client.readStream(input(event("{\"content\":\"不完整\"}","null")),s->{}));
    }
    @Test void assemblesFragmentedFunctionArguments() throws Exception {
        String one="{\"tool_calls\":[{\"index\":0,\"id\":\"call-1\",\"function\":{\"name\":\"request_\",\"arguments\":\"{\\\"questions\\\":\"}}]}";
        String two="{\"tool_calls\":[{\"index\":0,\"function\":{\"name\":\"follow_up\",\"arguments\":\"[]}\"}}]}";
        JsonNode message=client.readStream(input(event(one,"null")+event(two,"null")+event("{}","\"tool_calls\"")),s->{}).at("/choices/0/message");
        assertEquals("request_follow_up",message.at("/tool_calls/0/function/name").asText());
        assertTrue(json.readTree(message.at("/tool_calls/0/function/arguments").asText()).path("questions").isArray());
    }
    @Test void preservesUsageAfterTheFinalContentChunk() throws Exception {
        String data=event("{\"content\":\"建议\"}","null")+event("{}","\"stop\"")
            +"data: {\"choices\":[],\"usage\":{\"prompt_tokens\":23,\"completion_tokens\":7}}\n\ndata: [DONE]\n";
        JsonNode result=client.readStream(input(data),s->{});
        assertEquals(23,result.at("/usage/prompt_tokens").asInt());
        assertEquals(7,result.at("/usage/completion_tokens").asInt());
        assertEquals("建议",result.at("/choices/0/message/content").asText());
    }
    @Test void rejectsTruncationAndExcessiveTools() {
        assertThrows(IllegalStateException.class,()->client.readStream(input(event("{}","\"length\"")),s->{}));
        assertThrows(IllegalStateException.class,()->client.readStream(input(event("{\"tool_calls\":[{\"index\":9}]}","null")),s->{}));
    }
}
