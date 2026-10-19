package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.service.GrowthRecordService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 溯源记录接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/growth")
public class WebGrowthController {

    /** 溯源记录业务层 */
    @Resource private GrowthRecordService growthRecordService;

    /**
     * 按地块查询溯源记录
     *
     * @param plotId 地块编号
     * @return 溯源记录列表
     */
    @GetMapping("/plot/{plotId}")
    public FarmResponse<List<GrowthRecord>> byPlot(@PathVariable Long plotId) {
        return FarmResponse.ok(growthRecordService.byPlot(plotId));
    }

    /**
     * 分页查询溯源记录
     *
     * @param plotId 地块编号
     * @param stage 生长阶段
     * @return 溯源记录列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<GrowthRecord>> page(@RequestParam(required = false) Long plotId,
                                                 @RequestParam(required = false) String stage) {
        return FarmResponse.ok(growthRecordService.listPage(plotId, stage));
    }

    /**
     * 新增溯源记录
     *
     * @param body 请求体，包含溯源记录字段
     * @return 操作结果
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Void> add(@RequestBody Map<String, Object> body) {
        growthRecordService.add(
                toLong(body.get("plotId")),
                toLong(body.get("cropId")),
                (String) body.get("stage"),
                (String) body.get("description"),
                (String) body.get("image"),
                (String) body.get("operator"));
        return FarmResponse.okMsg("已添加溯源记录");
    }

    /**
     * 修改溯源记录
     *
     * @param body 请求体，包含溯源记录字段
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody Map<String, Object> body) {
        growthRecordService.modify(
                toLong(body.get("recordId")),
                toLong(body.get("plotId")),
                toLong(body.get("cropId")),
                (String) body.get("stage"),
                (String) body.get("description"),
                (String) body.get("image"),
                (String) body.get("operator"));
        return FarmResponse.okMsg("已更新溯源记录");
    }

    /**
     * 删除溯源记录
     *
     * @param id 溯源记录编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/remove/{id}")
    public FarmResponse<Void> remove(@PathVariable Long id) {
        growthRecordService.remove(id);
        return FarmResponse.okMsg("已删除");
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
}
