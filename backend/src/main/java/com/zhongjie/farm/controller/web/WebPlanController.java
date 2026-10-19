package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.PlantPlan;
import com.zhongjie.farm.service.LandPlotService;
import com.zhongjie.farm.service.PlantPlanService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * AI种植方案接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/plan")
public class WebPlanController {

    /** 种植方案业务层 */
    @Resource private PlantPlanService plantPlanService;
    /** 地块业务层 */
    @Resource private LandPlotService landPlotService;

    /**
     * 分页查询种植方案
     *
     * @param plotId 地块编号
     * @return 种植方案列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<PlantPlan>> page(@RequestParam(required = false) Long plotId) {
        return FarmResponse.ok(plantPlanService.list(plotId));
    }

    /**
     * 查询农户名下种植方案
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 种植方案列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<PlantPlan>> my(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(plantPlanService.listByFarmer(farmerId));
    }

    /**
     * 查询公开方案列表
     *
     * @return 公开种植方案列表
     */
    @GetMapping("/public")
    public FarmResponse<List<PlantPlan>> publicList() {
        return FarmResponse.ok(plantPlanService.listPublic());
    }

    /**
     * 查询方案详情
     *
     * @param planId 方案编号
     * @return 种植方案详情
     */
    @GetMapping("/{planId}")
    public FarmResponse<PlantPlan> detail(@PathVariable Long planId) {
        return FarmResponse.ok(plantPlanService.detail(planId));
    }

    /**
     * 生成AI种植方案
     *
     * @param body 请求体，包含地块编号及方案参数
     * @param session 会话对象
     * @return 生成的种植方案
     */
    @PostMapping("/generate")
    public FarmResponse<PlantPlan> generate(@RequestBody Map<String, Object> body, HttpSession session) {
        Long plotId = toLong(body.get("plotId"));
        if (Auths.isAdmin(session)) {
            return FarmResponse.okMsg("AI方案已生成", plantPlanService.generate(plotId, toInt(body.get("qualityFlag")), toInt(body.get("publicFlag"))));
        }
        Long fid = Auths.requireFarmerId(session);
        LandPlot plot = landPlotService.fetchById(plotId);
        if (plot == null || !fid.equals(plot.getFarmerId()))
            throw BizException.wrongParam("只能为自己名下的地块生成方案");
        return FarmResponse.okMsg("AI方案已生成", plantPlanService.generate(plotId, 0, 0));
    }

    /**
     * 删除种植方案
     *
     * @param planId 方案编号
     * @param session 会话对象
     * @return 操作结果
     */
    @DeleteMapping("/{planId}")
    public FarmResponse<Void> remove(@PathVariable Long planId, HttpSession session) {
        if (Auths.isAdmin(session)) {
            plantPlanService.remove(planId);
        } else {
            Long fid = Auths.requireFarmerId(session);
            PlantPlan p = plantPlanService.detail(planId);
            if (p == null) throw BizException.notFound("方案");
            LandPlot plot = landPlotService.fetchById(p.getPlotId());
            if (plot == null || !fid.equals(plot.getFarmerId()))
                throw BizException.wrongParam("无权删除他人方案");
            plantPlanService.remove(planId);
        }
        return FarmResponse.okMsg("已删除方案");
    }

    /**
     * 对象转换为长整型
     *
     * @param o 待转换对象
     * @return 转换后的长整型值
     */
    private Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        return Long.valueOf(o.toString());
    }

    /**
     * 对象转换为整型
     *
     * @param o 待转换对象
     * @return 转换后的整型值
     */
    private Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        return Integer.valueOf(o.toString());
    }
}
