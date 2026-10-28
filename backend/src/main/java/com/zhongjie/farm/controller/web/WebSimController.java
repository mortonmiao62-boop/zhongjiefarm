package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.SimWeather;
import com.zhongjie.farm.mapper.SimWeatherMapper;
import com.zhongjie.farm.service.SimWeatherService;
import com.zhongjie.farm.service.WeatherSchema;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 模拟环境数据接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/sim")
public class WebSimController {

    /** 模拟气象业务层 */
    @Resource
    private SimWeatherService simWeatherService;
    /** 模拟气象数据访问层 */
    @Resource
    private SimWeatherMapper simWeatherMapper;
    @Resource
    private WeatherSchema weatherSchema;

    /**
     * 分页查询模拟气象数据
     *
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param plotId 地块编号
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 模拟气象数据列表
     */
    @AdminOnly
    @GetMapping("/page")
    public FarmResponse<List<SimWeather>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) Long plotId,
                                                @RequestParam(required = false) String startTime,
                                                @RequestParam(required = false) String endTime) {
        List<SimWeather> list = simWeatherService.fetchPage(plotId, startTime, endTime, pageNum, pageSize);
        return FarmResponse.ok(list);
    }

    /**
     * 查询地块历史模拟数据
     *
     * @param plotId 地块编号
     * @param limit 返回条数上限
     * @return 模拟气象数据列表
     */
    @GetMapping("/plot/{plotId}")
    public FarmResponse<List<SimWeather>> historyByPlot(@PathVariable Long plotId,
                                                         @RequestParam(defaultValue = "168") int limit) {
        return FarmResponse.ok(simWeatherService.fetchByPlotId(plotId, limit));
    }

    // 数据总览趋势图：近 N 天日均温湿度
    /**
     * 查询趋势数据
     *
     * @param days 统计天数
     * @return 日均温湿度趋势数据
     */
    @AdminOnly
    @GetMapping("/trend")
    public FarmResponse<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "7") int days) {
        weatherSchema.ensure();
        return FarmResponse.ok(simWeatherMapper.selectDailyTrend(days));
    }
}
