package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.LandPlot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 土地地块数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface LandPlotMapper {
    /**
     * 根据地块ID查询单条地块
     *
     * @param plotId 地块ID
     * @return 地块
     */
    LandPlot selectById(@Param("plotId") Long plotId);
    /**
     * 根据地块编号查询地块
     *
     * @param plotCode 地块编号
     * @return 地块
     */
    LandPlot selectByCode(@Param("plotCode") String plotCode);
    /**
     * 根据地块编号和农户ID分页条件查询地块
     *
     * @param plotCode 地块编号
     * @param farmerId 农户ID
     * @return 地块列表
     */
    List<LandPlot> selectPage(@Param("plotCode") String plotCode,
                              @Param("farmerId") Long farmerId, @Param("showcaseOnly") boolean showcaseOnly, @Param("showcasePhone") String showcasePhone);
    /**
     * 查询指定农户名下的地块列表
     *
     * @param farmerId 农户ID
     * @return 地块列表
     */
    List<LandPlot> selectByFarmerId(@Param("farmerId") Long farmerId);
    /**
     * 查询空闲地块列表
     *
     * @return 地块列表
     */
    List<LandPlot> selectIdlePlots();
    /**
     * 查询启用中的地块列表
     *
     * @return 地块列表
     */
    List<LandPlot> selectActivePlots();
    /**
     * 统计指定农户的地块数量
     *
     * @param farmerId 农户ID
     * @return 地块数量
     */
    int countByFarmerId(@Param("farmerId") Long farmerId);
    /**
     * 新增单条地块
     *
     * @param plot 地块
     * @return 影响行数
     */
    int insertOne(LandPlot plot);
    /**
     * 根据地块ID更新地块
     *
     * @param plot 地块
     * @return 影响行数
     */
    int updateById(LandPlot plot);
    /**
     * 根据地块ID删除地块
     *
     * @param plotId 地块ID
     * @return 影响行数
     */
    int deleteById(@Param("plotId") Long plotId);
}
