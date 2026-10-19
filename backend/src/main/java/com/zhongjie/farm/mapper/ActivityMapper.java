package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.Activity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 活动数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ActivityMapper {
    /**
     * 新增单条活动
     *
     * @param activity 活动
     * @return 影响行数
     */
    int insertOne(Activity activity);
    /**
     * 根据活动ID查询单条活动
     *
     * @param activityId 活动ID
     * @return 活动
     */
    Activity selectById(@Param("activityId") Long activityId);
    /**
     * 根据活动状态分页条件查询活动
     *
     * @param status 活动状态
     * @return 活动列表
     */
    List<Activity> selectPage(@Param("status") Integer status);
    /**
     * 更新单条活动
     *
     * @param activity 活动
     * @return 影响行数
     */
    int updateOne(Activity activity);
    /**
     * 更新活动状态
     *
     * @param activityId 活动ID
     * @param status 活动状态
     * @return 影响行数
     */
    int updateStatus(@Param("activityId") Long activityId,
                     @Param("status") Integer status);
    /**
     * 增加活动报名人数
     *
     * @param activityId 活动ID
     * @return 影响行数
     */
    int incrSignupCount(@Param("activityId") Long activityId);
    /**
     * 减少活动报名人数
     *
     * @param activityId 活动ID
     * @return 影响行数
     */
    int decrSignupCount(@Param("activityId") Long activityId);
}
