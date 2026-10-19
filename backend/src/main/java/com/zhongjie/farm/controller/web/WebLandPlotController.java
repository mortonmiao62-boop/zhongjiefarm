package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.service.LandPlotService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 地块管理接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/plot")
public class WebLandPlotController {

    /** 地块业务层 */
    @Resource
    private LandPlotService landPlotService;

    /**
     * 分页查询地块列表
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param plotCode 地块编码
     * @param farmerId 农户编号
     * @return 地块分页列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<LandPlot>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              @RequestParam(required = false) String plotCode,
                                              @RequestParam(required = false) Long farmerId) {
        PageResult<LandPlot> pr = landPlotService.fetchPage(plotCode, farmerId, pageNum, pageSize);
        return FarmResponse.okPage(pr.getList(), pr.getTotal());
    }

    /**
     * 查询地块详情
     *
     * @param plotId 地块编号
     * @return 地块信息
     */
    @AdminOnly
    @GetMapping("/{plotId}")
    public FarmResponse<LandPlot> detail(@PathVariable Long plotId) {
        return FarmResponse.ok(landPlotService.fetchById(plotId));
    }

    /**
     * 查询农户名下的地块
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 地块列表
     */
    @FarmerOnly
    @GetMapping("/field/{farmerId}")
    public FarmResponse<List<LandPlot>> plotsByFarmer(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(landPlotService.fetchByFarmerId(farmerId));
    }

    /**
     * 录入地块
     *
     * @param plot 地块对象
     * @return 新增地块的编号
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody LandPlot plot) {
        Long id = landPlotService.saveLandPlot(plot);
        return FarmResponse.okMsg("地块录入成功", id);
    }

    /**
     * 修改地块信息
     *
     * @param plot 地块对象
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody LandPlot plot) {
        landPlotService.modifyLandPlot(plot);
        return FarmResponse.okMsg("地块信息已更新");
    }

    /**
     * 删除地块
     *
     * @param plotId 地块编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/remove/{plotId}")
    public FarmResponse<Void> remove(@PathVariable Long plotId) {
        landPlotService.removeLandPlot(plotId);
        return FarmResponse.okMsg("地块已删除");
    }
}
