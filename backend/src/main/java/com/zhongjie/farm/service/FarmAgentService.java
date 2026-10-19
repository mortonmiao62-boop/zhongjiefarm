package com.zhongjie.farm.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.CropType;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.PlantPlan;
import com.zhongjie.farm.entity.ServiceOrder;
import com.zhongjie.farm.entity.SimWeather;
import com.zhongjie.farm.entity.WarnRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AI 农事管家 Agent 业务层
 * <p>基于 DashScope Function Calling 实现多轮对话 + 工具调用：
 * Agent 自主规划并调用地块/环境/预警/方案/工单等工具，完成对农户的智能服务。
 * 所有工具均以当前登录农户身份强校验归属，越权访问会被拒绝。</p>
 *
 * @author 茫茫然
 * @date 2026-10-05
 */
@Service
public class FarmAgentService {

    /** 日志记录器 */
    private static final Logger log = LoggerFactory.getLogger(FarmAgentService.class);
    /** 单次对话最大工具调用步数，防止无限循环 */
    private static final int MAX_STEPS = 6;

    @Resource private DashScopeClient dashScopeClient;
    @Resource private LandPlotService landPlotService;
    @Resource private SimWeatherService simWeatherService;
    @Resource private WarnRecordService warnRecordService;
    @Resource private CropTypeService cropTypeService;
    @Resource private PlantPlanService plantPlanService;
    @Resource private ServiceOrderService serviceOrderService;

    /** JSON 解析器（日期格式化为可读字符串，便于模型理解） */
    private final ObjectMapper mapper = new ObjectMapper();
    {
        mapper.setDateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));
        mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
    }

    /**
     * 执行一轮 Agent 对话
     *
     * @param session        会话对象
     * @param clientMessages 前端传来的历史消息（role/content）
     * @return Agent 回复（含回答文本与工具调用轨迹）
     */
    public AgentReply chat(HttpSession session, List<Map<String, String>> clientMessages) {
        Long fid = Auths.requireFarmerId(session);

        List<Object> messages = new ArrayList<>();
        messages.add(systemMessage(fid));
        if (clientMessages != null) {
            for (Map<String, String> m : clientMessages) {
                String role = m.get("role");
                String content = m.get("content");
                if (("user".equals(role) || "assistant".equals(role)) && content != null && !content.trim().isEmpty()) {
                    Map<String, Object> mm = new HashMap<>();
                    mm.put("role", role);
                    mm.put("content", content);
                    messages.add(mm);
                }
            }
        }

        List<ToolStep> steps = new ArrayList<>();
        for (int i = 0; i < MAX_STEPS; i++) {
            JsonNode resp = dashScopeClient.chat(messages, tools());
            if (resp == null) {
                return new AgentReply("AI 服务暂时不可用，请稍后再试，或前往对应功能页面手动查看。", steps, true);
            }
            JsonNode msg = resp.path("choices").path(0).path("message");
            if (!msg.isObject()) return new AgentReply("模型响应无效，请重试。", steps, true);
            JsonNode toolCalls = msg.path("tool_calls");
            if (toolCalls.isArray() && toolCalls.size() > 0) {
                messages.add(msg);
                for (JsonNode tc : toolCalls) {
                    String id = tc.path("id").asText();
                    String name = tc.path("function").path("name").asText();
                    String argsJson = tc.path("function").path("arguments").asText();

                    ToolStep step = new ToolStep();
                    step.name = name;
                    step.args = argsJson;
                    String result;
                    try {
                        result = dispatch(name, argsJson, fid);
                        step.ok = true;
                        step.summary = summarize(name);
                    } catch (BizException e) {
                        result = "操作被拒绝：" + e.getMessage();
                        step.ok = false;
                        step.summary = e.getMessage();
                    } catch (Exception e) {
                        log.warn("工具 {} 执行异常: {}", name, e.getMessage());
                        result = "工具执行出错：" + e.getMessage();
                        step.ok = false;
                        step.summary = e.getMessage();
                    }
                    steps.add(step);

                    Map<String, Object> toolMsg = new HashMap<>();
                    toolMsg.put("role", "tool");
                    toolMsg.put("tool_call_id", id);
                    toolMsg.put("content", result);
                    messages.add(toolMsg);
                }
                continue;
            }
            String answer = msg.path("content").asText("");
            if (answer.trim().isEmpty()) answer = "（模型未返回内容，请换个方式问我）";
            return new AgentReply(answer, steps, false);
        }
        return new AgentReply("已达到单次对话最大思考步数，请换个更具体的问题。", steps, true);
    }

    /**
     * 根据工具名分发执行，返回喂回模型的 JSON 文本
     */
    private String dispatch(String name, String argsJson, Long fid) throws Exception {
        Map<String, Object> args = (argsJson == null || argsJson.trim().isEmpty())
                ? new HashMap<String, Object>()
                : mapper.readValue(argsJson, new TypeReference<Map<String, Object>>() {});

        switch (name) {
            case "list_my_plots":
                return toJson(landPlotService.fetchByFarmerId(fid));
            case "get_plot_env": {
                Long plotId = toLong(args.get("plotId"));
                LandPlot p = requireOwnPlot(plotId, fid);
                SimWeather latest = simWeatherService.fetchLatestByPlot(plotId);
                List<SimWeather> hist = simWeatherService.fetchByPlotId(plotId, 24);
                Map<String, Object> out = new HashMap<>();
                out.put("plotCode", p.getPlotCode());
                out.put("latest", latest);
                out.put("recent24h", hist);
                return toJson(out);
            }
            case "get_my_warnings":
                return toJson(warnRecordService.fetchByFarmerPlots(myPlotIds(fid)));
            case "get_unhandled_warning_count":
                return String.valueOf(warnRecordService.countUnhandled(myPlotIds(fid)));
            case "get_crop_info":
                return toJson(queryCrop(args));
            case "generate_planting_plan": {
                throw BizException.wrongParam("请使用新版农事助手生成可确认的巡查方案，旧对话不再直接写入方案");
            }
            case "create_service_order": {
                throw BizException.wrongParam("下单必须在新版农事助手中由用户确认，模型不能直接提交工单");
            }
            case "list_my_orders":
                return toJson(serviceOrderService.myOrders(fid));
            default:
                throw BizException.wrongParam("未知工具: " + name);
        }
    }

    /**
     * 查询作物百科信息
     */
    private List<CropType> queryCrop(Map<String, Object> args) {
        if (args.get("cropId") != null) {
            CropType c = cropTypeService.fetchById(toLong(args.get("cropId")));
            return c == null ? Collections.<CropType>emptyList() : Collections.singletonList(c);
        }
        List<CropType> all = cropTypeService.fetchAll();
        String name = args.get("cropName") == null ? null : args.get("cropName").toString();
        if (name != null && !name.trim().isEmpty()) {
            List<CropType> hit = all.stream()
                    .filter(c -> c.getCropName() != null && c.getCropName().contains(name))
                    .collect(Collectors.toList());
            return hit.isEmpty() ? all : hit;
        }
        return all;
    }

    /**
     * 校验并返回当前农户名下的地块
     */
    private LandPlot requireOwnPlot(Long plotId, Long fid) {
        if (plotId == null) throw BizException.wrongParam("请先选择地块");
        LandPlot p = landPlotService.fetchById(plotId);
        if (p == null) throw BizException.notFound("地块");
        if (p.getFarmerId() == null || !p.getFarmerId().equals(fid))
            throw new BizException(403, "无权访问他人地块");
        return p;
    }

    /**
     * 获取当前农户全部地块 ID
     */
    private List<Long> myPlotIds(Long fid) {
        List<LandPlot> plots = landPlotService.fetchByFarmerId(fid);
        if (plots == null || plots.isEmpty()) return Collections.emptyList();
        return plots.stream().map(LandPlot::getPlotId).collect(Collectors.toList());
    }

    /**
     * 构造系统提示词（含角色约束与当前农户地块上下文）
     */
    private Map<String, Object> systemMessage(Long fid) {
        Map<Long, String> cropMap = new HashMap<>();
        List<CropType> crops = cropTypeService.fetchAll();
        if (crops != null) for (CropType c : crops) cropMap.put(c.getCropId(), c.getCropName());

        StringBuilder sb = new StringBuilder();
        sb.append("你是「种界农田」平台的AI农事管家「农小帮」，服务当前登录的农户（farmerId=").append(fid).append("）。");
        sb.append("这是旧版只读助手，可查询地块、环境、预警和工单。需要安排巡查时请引导用户打开新版农事助手确认草案。");
        sb.append("规则：1) 涉及实时数据（地块/环境/预警/方案/工单）必须调用工具获取真实数据，禁止编造；");
        sb.append("2) 只能操作当前农户名下的地块，越权会被系统拒绝；");
        sb.append("3) 用通俗易懂的中文回答，可结合数据给出节水、节肥、减排的农事建议；");
        sb.append("4) 生成方案或下工单前，若地块不明确，先调用 list_my_plots 确认地块ID。");

        List<LandPlot> plots = landPlotService.fetchByFarmerId(fid);
        if (plots != null && !plots.isEmpty()) {
            sb.append("当前农户名下的地块：");
            for (LandPlot p : plots) {
                sb.append("[").append(p.getPlotCode()).append("(id=").append(p.getPlotId())
                  .append(",面积").append(p.getPlotArea()).append("亩");
                String cn = cropMap.get(p.getCropId());
                sb.append(cn != null ? ",种植" + cn : ",未种植").append("] ");
            }
        } else {
            sb.append("当前农户暂无地块。");
        }

        Map<String, Object> m = new HashMap<>();
        m.put("role", "system");
        m.put("content", sb.toString());
        return m;
    }

    /**
     * 工具定义列表（DashScope Function Calling 的 JSON Schema）
     */
    private List<Map<String, Object>> tools() {
        List<Map<String, Object>> tools = new ArrayList<>();
        tools.add(func("list_my_plots", "查询当前登录农户名下的全部地块（含地块ID、编号、面积、土壤、状态、种植作物）", null));
        tools.add(func("get_plot_env", "查询指定地块的最新环境数据和近24小时温湿度记录", props(
                req("plotId", "integer", "地块ID")
        )));
        tools.add(func("get_my_warnings", "查询当前农户所有地块的预警记录", null));
        tools.add(func("get_unhandled_warning_count", "统计当前农户未处理的预警数量", null));
        tools.add(func("get_crop_info", "查询作物百科信息（适宜温湿度、光照、生长周期、干旱洪涝阈值等）", props(
                opt("cropId", "integer", "作物ID"),
                opt("cropName", "string", "作物名称，如 冬小麦")
        )));
        tools.add(func("list_my_orders", "查询当前农户的农事工单列表", null));
        return tools;
    }

    /**
     * 组装单个工具定义
     */
    private Map<String, Object> func(String name, String desc, Map<String, Object> params) {
        Map<String, Object> f = new HashMap<>();
        f.put("name", name);
        f.put("description", desc);
        if (params == null) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("type", "object");
            empty.put("properties", new HashMap<String, Object>());
            f.put("parameters", empty);
        } else {
            params.put("type", "object");
            f.put("parameters", params);
        }
        Map<String, Object> t = new HashMap<>();
        t.put("type", "function");
        t.put("function", f);
        return t;
    }

    /**
     * 组装工具参数对象
     */
    private Map<String, Object> props(Map<String, Object>... fields) {
        Map<String, Object> properties = new HashMap<>();
        List<String> required = new ArrayList<>();
        for (Map<String, Object> f : fields) {
            String name = (String) f.get("name");
            properties.put(name, f.get("schema"));
            if (Boolean.TRUE.equals(f.get("required"))) required.add(name);
        }
        Map<String, Object> root = new HashMap<>();
        root.put("properties", properties);
        if (!required.isEmpty()) root.put("required", required);
        return root;
    }

    private Map<String, Object> req(String name, String type, String desc) {
        Map<String, Object> f = new HashMap<>();
        f.put("name", name);
        f.put("required", true);
        Map<String, Object> schema = new HashMap<>();
        schema.put("type", type);
        schema.put("description", desc);
        f.put("schema", schema);
        return f;
    }

    private Map<String, Object> opt(String name, String type, String desc) {
        Map<String, Object> f = req(name, type, desc);
        f.put("required", false);
        return f;
    }

    /**
     * 工具执行成功后的 UI 摘要
     */
    private String summarize(String name) {
        switch (name) {
            case "list_my_plots": return "已查询农户地块列表";
            case "get_plot_env": return "已获取地块环境数据";
            case "get_my_warnings": return "已查询预警记录";
            case "get_unhandled_warning_count": return "已统计未处理预警";
            case "get_crop_info": return "已查询作物百科";
            case "generate_planting_plan": return "已生成种植方案";
            case "create_service_order": return "已提交农事工单";
            case "list_my_orders": return "已查询工单列表";
            default: return "工具执行完成";
        }
    }

    private String toJson(Object o) {
        try { return mapper.writeValueAsString(o); }
        catch (Exception e) { return "{}"; }
    }

    private Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        try { return Long.valueOf(o.toString()); } catch (Exception e) { return null; }
    }

    /**
     * Agent 回复结果
     */
    public static class AgentReply {
        public String answer;
        public List<ToolStep> steps;
        public boolean degraded;

        public AgentReply() {}

        public AgentReply(String answer, List<ToolStep> steps, boolean degraded) {
            this.answer = answer;
            this.steps = steps;
            this.degraded = degraded;
        }
    }

    /**
     * 工具调用轨迹（供前端可视化展示）
     */
    public static class ToolStep {
        public String name;
        public String args;
        public boolean ok;
        public String summary;
    }
}
