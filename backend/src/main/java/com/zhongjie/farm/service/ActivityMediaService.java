package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.ActivityMedia;
import java.util.List;

/**
 * 活动媒体资源业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface ActivityMediaService {

    /**
     * 查询活动媒体资源
     *
     * @param activityId 活动ID
     * @return 活动媒体资源列表
     */
    List<ActivityMedia> media(Long activityId);

    /**
     * 新增活动媒体资源
     *
     * @param m 活动媒体资源信息
     * @return 新增后的媒体资源ID
     */
    Long add(ActivityMedia m);

    /**
     * 删除活动媒体资源
     *
     * @param mediaId 媒体资源ID
     */
    void remove(Long mediaId);
}
