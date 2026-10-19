package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.SimWeather;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

/**
 * 模拟气象数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface SimWeatherMapper {
    /**
     * 根据气象ID查询单条气象数据
     *
     * @param weatherId 气象ID
     * @return 气象数据
     */
    SimWeather selectById(@Param("weatherId") Long weatherId);
    /**
     * 查询指定地块最新一条气象数据
     *
     * @param plotId 地块ID
     * @return 气象数据
     */
    SimWeather selectLatestByPlot(@Param("plotId") Long plotId);
    /**
     * 查询指定地块最近若干条气象数据
     *
     * @param plotId 地块ID
     * @param limit 返回条数
     * @return 气象数据列表
     */
    List<SimWeather> selectByPlotId(@Param("plotId") Long plotId,
                                     @Param("limit") Integer limit);
    /**
     * 根据地块ID和时间范围分页条件查询气象数据
     *
     * @param plotId 地块ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 气象数据列表
     */
    List<SimWeather> selectPage(@Param("plotId") Long plotId,
                                @Param("startTime") String startTime,
                                @Param("endTime") String endTime);
    /**
     * 新增单条气象数据
     *
     * @param weather 气象数据
     * @return 影响行数
     */
    int insertOne(SimWeather weather);
    /**
     * 批量新增气象数据
     *
     * @param list 气象数据列表
     * @return 影响行数
     */
    int insertBatch(@Param("list") List<SimWeather> list);
    /**
     * 更新气象预警等级
     *
     * @param weatherId 气象ID
     * @param warnLevel 预警等级
     * @return 影响行数
     */
    int updateWarnLevel(@Param("weatherId") Long weatherId,
                        @Param("warnLevel") Integer warnLevel);
    /**
     * 统计最近 N 天内的环境数据条数
     *
     * @param days 统计天数
     * @return 数据条数
     */
    int countRecent(@Param("days") Integer days);
    /**
     * 清空全部环境数据
     *
     * @return 影响行数
     */
    int deleteAll();
    /**
     * 查询按日聚合的环境趋势数据
     *
     * @param days 统计天数
     * @return 环境趋势数据列表
     */
    List<Map<String, Object>> selectDailyTrend(@Param("days") Integer days);
}
