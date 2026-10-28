package com.zhongjie.farm.controller.wxapi;

import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.SimWeather;
import com.zhongjie.farm.service.SimWeatherService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;

/**
 * 小程序模拟环境数据接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/wxapi/sim")
public class WxSimController {

    /** 模拟气象业务层 */
    @Resource private SimWeatherService simWeatherService;

    /**
     * 查询最新环境数据
     *
     * @param plotId 地块编号
     * @return 最新模拟气象数据
     */
    @GetMapping("/latest/{plotId}")
    public FarmResponse<SimWeather> latest(@PathVariable Long plotId) {
        return FarmResponse.ok(simWeatherService.fetchLatestByPlot(plotId));
    }

    /**
     * 查询趋势数据
     *
     * @param plotId 地块编号
     * @param days 统计天数
     * @return 模拟气象趋势数据列表
     */
    @GetMapping("/trend/{plotId}")
    public FarmResponse<List<SimWeather>> trend(@PathVariable Long plotId, @RequestParam(defaultValue = "7") int days) {
        if(days<1||days>30)throw com.zhongjie.farm.common.BizException.wrongParam("查询天数需为1至30天");
        long now=System.currentTimeMillis(),since=now-days*86400000L;
        return FarmResponse.ok(simWeatherService.fetchByPlotId(plotId,days*96).stream().filter(row->row.getSimTime()!=null&&row.getSimTime().getTime()>=since&&row.getSimTime().getTime()<=now).collect(java.util.stream.Collectors.toList()));
    }
}
