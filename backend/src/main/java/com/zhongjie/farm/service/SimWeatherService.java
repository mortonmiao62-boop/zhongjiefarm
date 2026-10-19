package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.SimWeather;
import java.util.List;

/**
 * 模拟天气业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface SimWeatherService {

    /**
     * 查询地块最新模拟天气
     *
     * @param plotId 地块ID
     * @return 最新模拟天气信息
     */
    SimWeather fetchLatestByPlot(Long plotId);

    /**
     * 查询地块指定数量的模拟天气
     *
     * @param plotId 地块ID
     * @param limit 查询条数
     * @return 模拟天气列表
     */
    List<SimWeather> fetchByPlotId(Long plotId, int limit);

    /**
     * 分页条件查询模拟天气
     *
     * @param plotId 地块ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 模拟天气列表
     */
    List<SimWeather> fetchPage(Long plotId, String startTime, String endTime, int pageNum, int pageSize);
}
