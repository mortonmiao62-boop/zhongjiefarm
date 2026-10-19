package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.service.BailianAiService;
import com.zhongjie.farm.service.FarmAiService;
import com.zhongjie.farm.service.RealWeatherService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.Map;

/**
 * 农业AI问答接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/ai")
public class FarmAiController {

    /** 本地农业AI业务层 */
    @Resource private FarmAiService farmAiService;
    /** 百炼AI业务层 */
    @Resource private BailianAiService bailianAiService;
    /** 实时天气业务层 */
    @Resource private RealWeatherService realWeatherService;

    /**
     * AI问答
     *
     * @param body 请求体，包含提问内容
     * @return AI回答内容
     */
    @PostMapping("/ask")
    public FarmResponse<String> ask(@RequestBody Map<String,String> body) {
        String q = body != null ? body.get("question") : null;
        if (q == null || q.isEmpty()) return FarmResponse.fail("问题不能为空");
        // 优先百炼RAG, 失败降级本地知识库
        String answer = bailianAiService.ask(q);
        if (answer == null) answer = farmAiService.ask(q);
        return FarmResponse.ok(answer);
    }

    /**
     * 测试实时天气接口
     *
     * @return 实时天气信息
     */
    @AdminOnly
    @GetMapping("/weather-test")
    public FarmResponse<String> testWeather() {
        RealWeatherService.WeatherNow w = realWeatherService.fetchNow();
        if (w != null) return FarmResponse.ok("成功: " + w.temp + "℃ " + w.humidity + "% " + w.text);
        return FarmResponse.fail("API不通，看后端日志");
    }
}
