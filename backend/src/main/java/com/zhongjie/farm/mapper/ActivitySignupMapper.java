package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.ActivitySignup;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 活动报名数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ActivitySignupMapper {
    /**
     * 新增单条活动报名记录
     *
     * @param signup 活动报名记录
     * @return 影响行数
     */
    int insertOne(ActivitySignup signup);
    /**
     * 根据活动ID和农户ID查询报名记录
     *
     * @param activityId 活动ID
     * @param farmerId 农户ID
     * @return 活动报名记录
     */
    ActivitySignup selectByActivityAndFarmer(@Param("activityId") Long activityId,
                                             @Param("farmerId") Long farmerId);
    /**
     * 查询指定活动的报名记录列表
     *
     * @param activityId 活动ID
     * @return 活动报名记录列表
     */
    List<ActivitySignup> selectByActivityId(@Param("activityId") Long activityId);
    /**
     * 查询指定农户的报名记录列表
     *
     * @param farmerId 农户ID
     * @return 活动报名记录列表
     */
    List<ActivitySignup> selectByFarmerId(@Param("farmerId") Long farmerId);
    /**
     * 根据报名ID查询单条报名记录
     *
     * @param signupId 报名ID
     * @return 活动报名记录
     */
    ActivitySignup selectById(@Param("signupId") Long signupId);
    /**
     * 取消活动报名
     *
     * @param signupId 报名ID
     * @return 影响行数
     */
    int cancel(@Param("signupId") Long signupId);
    /**
     * 活动报名签到
     *
     * @param signupId 报名ID
     * @return 影响行数
     */
    int checkin(@Param("signupId") Long signupId);
}
