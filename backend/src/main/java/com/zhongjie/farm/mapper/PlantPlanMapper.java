package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.PlantPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 种植计划数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface PlantPlanMapper {
    /**
     * 新增单条种植计划
     *
     * @param plan 种植计划
     * @return 影响行数
     */
    int insertOne(PlantPlan plan);
    /**
     * 根据计划ID查询单条种植计划
     *
     * @param planId 计划ID
     * @return 种植计划
     */
    PlantPlan selectById(@Param("planId") Long planId);
    /**
     * 根据地块ID分页条件查询种植计划
     *
     * @param plotId 地块ID
     * @return 种植计划列表
     */
    List<PlantPlan> selectPage(@Param("plotId") Long plotId);
    /**
     * 查询指定农户的种植计划列表
     *
     * @param farmerId 农户ID
     * @return 种植计划列表
     */
    List<PlantPlan> selectByFarmer(@Param("farmerId") Long farmerId);
    /**
     * 查询公开的种植计划列表
     *
     * @return 种植计划列表
     */
    List<PlantPlan> selectPublic();
    /**
     * 根据计划ID删除种植计划
     *
     * @param planId 计划ID
     * @return 影响行数
     */
    int deleteById(@Param("planId") Long planId);
}
