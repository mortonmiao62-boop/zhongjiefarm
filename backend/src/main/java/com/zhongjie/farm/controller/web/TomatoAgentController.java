package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.agent.*;
import com.zhongjie.farm.common.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;

@RestController
@RequestMapping("/web/ai/runs")
public class TomatoAgentController {
    @Resource private TomatoAgentService agent;
    @Resource private PlantingAdvisor planting;
    @FarmerOnly @PostMapping
    public FarmResponse<AgentRun> start(@RequestBody TomatoAgentService.Request request, HttpSession session) {
        return FarmResponse.ok(agent.start(Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @GetMapping
    public FarmResponse<List<AgentRun>> list(HttpSession session) { return FarmResponse.ok(agent.recent(Auths.requireFarmerId(session))); }
    @FarmerOnly @GetMapping("/{id}")
    public FarmResponse<AgentRun> get(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.get(id, Auths.requireFarmerId(session))); }
    @FarmerOnly @PostMapping("/{id}/confirm")
    public FarmResponse<AgentRun> confirm(@PathVariable String id, @RequestBody TomatoAgentService.Confirmation request, HttpSession session) {
        return FarmResponse.ok(agent.confirm(id, Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @PostMapping("/{id}/cancel")
    public FarmResponse<AgentRun> cancel(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.cancel(id, Auths.requireFarmerId(session))); }
    @FarmerOnly @PostMapping("/{id}/planting/confirm")
    public FarmResponse<AgentRun> confirmPlanting(@PathVariable String id, @RequestBody PlantingAdvisor.Confirmation request, HttpSession session) {
        return FarmResponse.ok(planting.confirm(id, Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @PostMapping("/{id}/order")
    public FarmResponse<AgentRun> order(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.refreshOrder(id, Auths.requireFarmerId(session))); }
}
