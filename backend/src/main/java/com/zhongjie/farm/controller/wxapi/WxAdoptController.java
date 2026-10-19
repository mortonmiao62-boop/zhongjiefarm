package com.zhongjie.farm.controller.wxapi;

import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.AdoptRequest;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.mapper.LandPlotMapper;
import com.zhongjie.farm.service.AdoptRequestService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;

/**
 * 小程序认养接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/wxapi/adopt")
public class WxAdoptController {

    /** 认养申请业务层 */
    @Resource private AdoptRequestService adoptRequestService;
    /** 地块数据访问层 */
    @Resource private LandPlotMapper landPlotMapper;

    /**
     * 查询空闲地块列表
     *
     * @return 空闲地块列表
     */
    @GetMapping("/idle")
    public FarmResponse<List<LandPlot>> idlePlots() {
        return FarmResponse.ok(landPlotMapper.selectIdlePlots());
    }

    /**
     * 查询农户认养申请记录
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 认养申请列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<AdoptRequest>> myReqs(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(adoptRequestService.myRequests(farmerId));
    }

    /**
     * 提交认养申请
     *
     * @param body 请求体，包含地块编号和作物编号
     * @param session 会话对象
     * @return 新增认养申请的编号
     */
    @FarmerOnly
    @PostMapping("/submit")
    public FarmResponse<Long> submit(@RequestBody Map<String, Long> body, HttpSession session) {
        Long farmerId = Auths.requireFarmerId(session);
        Long plotId = body.get("plotId");
        Long cropId = body.get("cropId");
        if (plotId == null || cropId == null)
            return FarmResponse.fail(400, "参数不全");
        Long id = adoptRequestService.submit(farmerId, plotId, cropId);
        return FarmResponse.okMsg("申请已提交，等待管理员审批", id);
    }
}
