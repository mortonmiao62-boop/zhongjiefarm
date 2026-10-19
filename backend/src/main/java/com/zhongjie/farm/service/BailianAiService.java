package com.zhongjie.farm.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.HttpsURLConnection;
import java.io.OutputStream;
import java.net.URL;
import java.util.Scanner;

/**
 * 阿里云百炼平台 AI 接口（RAG农业知识库）
 * 接入步骤: https://bailian.console.aliyun.com
 * 1. 创建应用 → 获取 API Key
 * 2. 上传农业知识文档 → 构建知识库索引
 * 3. 替换下方 API_KEY 和 APP_ID
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class BailianAiService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(BailianAiService.class);
    /** 百炼平台接口地址 */
    private static final String ENDPOINT = "https://dashscope.aliyuncs.com/api/v1/apps/";

    /** 百炼平台 API Key */
    @Value("${ai.bailian.api-key:}")
    private String apiKey;
    /** 百炼平台应用 ID */
    @Value("${ai.bailian.app-id:}")
    private String appId;

    /**
     * 调用百炼平台问答接口
     *
     * @param question 用户问题
     * @return 回答内容，未配置或调用失败返回 null
     */
    public String ask(String question) {
        if (apiKey == null || apiKey.isEmpty() || apiKey.startsWith("YOUR") || appId == null || appId.isEmpty()) {
            log.info("百炼API未配置，降级到本地/规则引擎");
            return null; // 返回null时调用方降级
        }
        try {
            HttpsURLConnection c = (HttpsURLConnection) new URL(ENDPOINT + appId + "/completion").openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + apiKey);
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            c.setConnectTimeout(5000);
            c.setReadTimeout(30000);
            String body = "{\"input\":{\"prompt\":\"" + escapeJson(question) + "\"},\"parameters\":{}}";
            try (OutputStream os = c.getOutputStream()) { os.write(body.getBytes("UTF-8")); }
            if (c.getResponseCode() != 200) { log.warn("百炼API: {}", c.getResponseCode()); return null; }
            String resp = new Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A").next();
            return extractAnswer(resp);
        } catch (Exception e) { log.error("百炼API异常: {}", e.getMessage()); return null; }
    }

    /**
     * 对字符串进行 JSON 转义
     *
     * @param s 原字符串
     * @return 转义后的字符串
     */
    private String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    /**
     * 从响应 JSON 中提取回答文本
     *
     * @param json 响应 JSON
     * @return 回答文本，提取失败返回 null
     */
    private String extractAnswer(String json) {
        try {
            int start = json.indexOf("\"text\":\"") + 8;
            int end = json.indexOf("\"", start);
            return start > 7 ? json.substring(start, end).replace("\\n", "\n") : null;
        } catch (Exception e) { return null; }
    }
}
