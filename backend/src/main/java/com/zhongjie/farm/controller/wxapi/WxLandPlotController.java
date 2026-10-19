package com.zhongjie.farm.controller.wxapi;

import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.service.LandPlotService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;

/**
 * 小程序地块接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/wxapi/plot")
public class WxLandPlotController {

    /** 地块业务层 */
    @Resource private LandPlotService landPlotService;

    /**
     * 查询农户名下地块
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 地块列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<LandPlot>> myPlots(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(landPlotService.fetchByFarmerId(farmerId));
    }
}
