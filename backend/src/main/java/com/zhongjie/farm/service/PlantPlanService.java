package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.PlantPlan;
import java.util.List;

/**
 * 种植方案业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface PlantPlanService {

    /**
     * 查询地块种植方案
     *
     * @param plotId 地块ID
     * @return 种植方案列表
     */
    List<PlantPlan> list(Long plotId);

    /**
     * 查询农户种植方案
     *
     * @param farmerId 农户ID
     * @return 种植方案列表
     */
    List<PlantPlan> listByFarmer(Long farmerId);

    /**
     * 查询公开种植方案
     *
     * @return 种植方案列表
     */
    List<PlantPlan> listPublic();

    /**
     * 查询种植方案详情
     *
     * @param planId 方案ID
     * @return 种植方案信息
     */
    PlantPlan detail(Long planId);

    /**
     * 生成种植方案
     *
     * @param plotId 地块ID
     * @param qualityFlag 品质标志
     * @param publicFlag 公开标志
     * @return 种植方案信息
     */
    PlantPlan generate(Long plotId, Integer qualityFlag, Integer publicFlag);

    /**
     * 删除种植方案
     *
     * @param planId 方案ID
     */
    void remove(Long planId);
}
