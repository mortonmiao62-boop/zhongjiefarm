package com.zhongjie.farm.controller.wxapi;

import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.entity.WarnRecord;
import com.zhongjie.farm.service.LandPlotService;
import com.zhongjie.farm.service.WarnRecordService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 小程序预警接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/wxapi/warn")
public class WxWarnController {

    /** 预警记录业务层 */
    @Resource private WarnRecordService warnRecordService;
    /** 地块业务层 */
    @Resource private LandPlotService landPlotService;

    /**
     * 查询农户名下预警记录
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 预警记录列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<WarnRecord>> myWarns(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        List<LandPlot> plots = landPlotService.fetchByFarmerId(farmerId);
        if (plots == null || plots.isEmpty()) return FarmResponse.ok(Collections.emptyList());
        List<Long> pids = plots.stream().map(LandPlot::getPlotId).collect(Collectors.toList());
        return FarmResponse.ok(warnRecordService.fetchByFarmerPlots(pids));
    }

    /**
     * 查询未处理预警数量
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 未处理预警数量
     */
    @FarmerOnly
    @GetMapping("/unhandled/{farmerId}")
    public FarmResponse<Integer> unhandledCount(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        List<LandPlot> plots = landPlotService.fetchByFarmerId(farmerId);
        if (plots == null || plots.isEmpty()) return FarmResponse.ok(0);
        List<Long> pids = plots.stream().map(LandPlot::getPlotId).collect(Collectors.toList());
        return FarmResponse.ok(warnRecordService.countUnhandled(pids));
    }

    /**
     * 确认预警
     *
     * @param warnId 预警记录编号
     * @param session 会话对象
     * @return 操作结果
     */
    @FarmerOnly
    @PutMapping("/ack/{warnId}")
    public FarmResponse<Void> ack(@PathVariable Long warnId, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        WarnRecord w = warnRecordService.fetchById(warnId);
        if (w == null) throw BizException.notFound("预警");
        LandPlot plot = landPlotService.fetchById(w.getPlotId());
        if (plot == null || !fid.equals(plot.getFarmerId()))
            throw BizException.wrongParam("无权处理他人预警");
        warnRecordService.farmerAck(warnId);
        return FarmResponse.okMsg("已知晓");
    }
}
