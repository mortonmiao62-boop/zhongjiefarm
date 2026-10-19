package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.service.FarmAgentService;
import com.zhongjie.farm.service.VisionService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 农事管家 / 拍照识病 接口控制器
 *
 * @author 茫茫然
 * @date 2026-10-05
 */
@RestController
@RequestMapping("/web/ai")
public class FarmAgentController {

    @Resource private FarmAgentService farmAgentService;
    @Resource private VisionService visionService;

    /**
     * AI 农事管家对话（多轮 + 工具调用）
     *
     * @param body    请求体，含 messages:[{role,content}]
     * @param session 会话对象
     * @return Agent 回复（回答 + 工具轨迹）
     */
    @FarmerOnly
    @PostMapping("/agent")
    public FarmResponse<FarmAgentService.AgentReply> agent(@RequestBody Map<String, Object> body, HttpSession session) {
        List<Map<String, String>> messages = new ArrayList<>();
        Object msgs = body == null ? null : body.get("messages");
        if (msgs instanceof List) {
            for (Object o : (List<?>) msgs) {
                if (o instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) o;
                    String role = m.get("role") == null ? null : m.get("role").toString();
                    String content = m.get("content") == null ? null : m.get("content").toString();
                    if (role != null && content != null) {
                        Map<String, String> mm = new HashMap<>();
                        mm.put("role", role);
                        mm.put("content", content);
                        messages.add(mm);
                    }
                }
            }
        }
        return FarmResponse.ok(farmAgentService.chat(session, messages));
    }

    /**
     * 拍照识病（多模态）
     *
     * @param body    请求体，含 imageBase64
     * @param session 会话对象
     * @return 诊断文本
     */
    @FarmerOnly
    @PostMapping("/diagnose")
    public FarmResponse<String> diagnose(@RequestBody Map<String, String> body, HttpSession session) {
        Auths.requireFarmerId(session);
        String b64 = body == null ? null : body.get("imageBase64");
        if (b64 == null || b64.trim().isEmpty()) return FarmResponse.fail(400, "请先上传作物照片");
        String r = visionService.diagnose(b64);
        if (r == null) return FarmResponse.fail(500, "AI 识别服务暂不可用，请稍后重试");
        return FarmResponse.ok(r);
    }
}
