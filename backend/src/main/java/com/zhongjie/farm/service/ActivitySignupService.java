package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.ActivitySignup;
import java.util.List;

/**
 * 活动报名业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface ActivitySignupService {

    /**
     * 报名活动
     *
     * @param activityId 活动ID
     * @param farmerId 农户ID
     * @return 报名ID
     */
    Long signup(Long activityId, Long farmerId);

    /**
     * 查询活动报名列表
     *
     * @param activityId 活动ID
     * @return 活动报名列表
     */
    List<ActivitySignup> signups(Long activityId);

    /**
     * 查询我的活动报名
     *
     * @param farmerId 农户ID
     * @return 活动报名列表
     */
    List<ActivitySignup> mySignups(Long farmerId);

    /**
     * 查询报名详情
     *
     * @param signupId 报名ID
     * @return 活动报名信息
     */
    ActivitySignup detail(Long signupId);

    /**
     * 报名签到
     *
     * @param signupId 报名ID
     */
    void checkin(Long signupId);
}
