package com.zhongjie.farm.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.HttpsURLConnection;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * 阿里云灵积 DashScope（OpenAI 兼容接口）客户端
 * <p>提供大模型对话（含 Function Calling 工具调用）与视觉模型（qwen-vl）两种能力。
 * 与 {@link BailianAiService}（百炼应用级 RAG 问答）并存，各司其职。</p>
 *
 * @author 茫茫然
 * @date 2026-10-05
 */
@Service
public class DashScopeClient {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(DashScopeClient.class);
    /** OpenAI 兼容 chat/completions 接口地址 */
    private static final String ENDPOINT = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";

    /** DashScope API Key */
    @Value("${ai.dashscope.api-key:}")
    private String apiKey;
    /** 对话模型 */
    @Value("${ai.dashscope.chat-model:qwen-plus}")
    private String chatModel;
    /** 视觉模型 */
    @Value("${ai.vision.model:${ai.dashscope.vision-model:qwen-vl-plus}}")
    private String visionModel;
    @Value("${ai.chat.endpoint:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}")
    private String chatEndpoint;
    @Value("${ai.chat.api-key:${ai.dashscope.api-key:}}")
    private String chatApiKey;
    @Value("${ai.chat.model:${ai.dashscope.chat-model:qwen-plus}}")
    private String agentModel;
    @Value("${ai.vision.api-key:${ai.dashscope.api-key:}}")
    private String visionApiKey;
    @Value("${ai.vision.endpoint:https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions}")
    private String visionEndpoint;

    /** JSON 解析器 */
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * 发起对话请求（可携带工具定义）
     *
     * @param messages 消息列表（元素为 Map 或 JsonNode，含 system/user/assistant/tool）
     * @param tools    工具定义列表，可为 null
     * @return 接口响应 JSON，未配置或调用失败返回 null
     */
    public JsonNode chat(List<Object> messages, List<Map<String, Object>> tools) {
        if (blank(chatApiKey)) { log.info("Agent 文本模型未配置 API Key，AI 功能降级"); return null; }
        try {
            return post(agentModel, messages, tools, chatEndpoint, chatApiKey);
        } catch (Exception e) {
            log.error("DashScope 对话调用失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 调用视觉模型识别图片
     *
     * @param imageBase64 图片 base64（可含 data:image/...;base64, 前缀）
     * @param prompt      提示词
     * @return 模型回答文本，失败返回 null
     */
    public String vision(String imageBase64, String prompt) {
        if (blank(visionApiKey)) { log.info("千问视觉未配置 API Key"); return null; }
        try {
            String b64 = imageBase64;
            int comma = b64.indexOf(',');
            if (comma >= 0) b64 = b64.substring(comma + 1);

            List<Object> content = new ArrayList<>();
            Map<String, Object> textPart = new HashMap<>();
            textPart.put("type", "text");
            textPart.put("text", prompt);
            Map<String, Object> imgPart = new HashMap<>();
            imgPart.put("type", "image_url");
            Map<String, Object> url = new HashMap<>();
            url.put("url", "data:image/jpeg;base64," + b64);
            imgPart.put("image_url", url);
            content.add(textPart);
            content.add(imgPart);

            List<Object> messages = new ArrayList<>();
            Map<String, Object> user = new HashMap<>();
            user.put("role", "user");
            user.put("content", content);
            messages.add(user);

            JsonNode resp = post(visionModel, messages, null, visionEndpoint, visionApiKey);
            return extractContent(resp);
        } catch (Exception e) {
            log.error("DashScope 视觉调用失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 发送 HTTP 请求并解析响应
     *
     * @param model    模型名
     * @param messages 消息列表
     * @param tools    工具定义
     * @return 响应 JSON，非 200 返回 null
     */
    private JsonNode post(String model, List<Object> messages, List<Map<String, Object>> tools, String endpoint, String key) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        if (tools != null && !tools.isEmpty()) body.put("tools", tools);
        body.put("temperature", 0.3);
        if (new URL(endpoint).getHost().equals("api.deepseek.com"))
            body.put("thinking", java.util.Collections.singletonMap("type", "disabled"));
        String json = mapper.writeValueAsString(body);

        HttpsURLConnection c = (HttpsURLConnection) new URL(endpoint).openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        c.setConnectTimeout(5000);
        c.setReadTimeout(30000);
        try (OutputStream os = c.getOutputStream()) { os.write(json.getBytes("UTF-8")); }

        int code = c.getResponseCode();
        if (code != 200) {
            log.warn("模型接口 HTTP {}，请检查对应平台的密钥、模型名及额度", code);
            return null;
        }
        return mapper.readTree(read(c.getInputStream()));
    }

    /**
     * 从响应中提取首条消息的文本内容
     *
     * @param resp 响应 JSON
     * @return 文本内容，失败返回 null
     */
    private String extractContent(JsonNode resp) {
        if (resp == null) return null;
        JsonNode content = resp.path("choices").path(0).path("message").path("content");
        return content.isTextual() ? content.asText() : null;
    }

    /**
     * 读取输入流为字符串
     *
     * @param is 输入流
     * @return 字符串内容
     */
    private String read(InputStream is) {
        if (is == null) return "";
        try (Scanner s = new Scanner(is, "UTF-8")) {
            return s.useDelimiter("\\A").hasNext() ? s.next() : "";
        }
    }

    /**
     * 判断字符串是否为空或未配置
     *
     * @param s 待判断字符串
     * @return 是否为空
     */
    private boolean blank(String s) {
        return s == null || s.trim().isEmpty() || s.startsWith("YOUR");
    }
}
