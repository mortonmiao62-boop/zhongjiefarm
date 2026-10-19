package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.Activity;
import java.util.List;

/**
 * 活动业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface ActivityService {

    /**
     * 查询活动列表
     *
     * @param status 活动状态
     * @return 活动列表
     */
    List<Activity> list(Integer status);

    /**
     * 查询活动详情
     *
     * @param activityId 活动ID
     * @return 活动信息
     */
    Activity detail(Long activityId);

    /**
     * 新增活动
     *
     * @param activity 活动信息
     * @return 新增后的活动ID
     */
    Long add(Activity activity);

    /**
     * 修改活动信息
     *
     * @param activity 活动信息
     */
    void modify(Activity activity);

    /**
     * 结束活动
     *
     * @param activityId 活动ID
     */
    void end(Long activityId);
}
