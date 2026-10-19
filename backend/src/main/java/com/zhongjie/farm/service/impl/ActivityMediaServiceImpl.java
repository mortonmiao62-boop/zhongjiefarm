package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.ActivityMedia;
import com.zhongjie.farm.mapper.ActivityMediaMapper;
import com.zhongjie.farm.service.ActivityMediaService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.List;

/**
 * 活动媒体业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class ActivityMediaServiceImpl implements ActivityMediaService {

    /** 活动媒体数据访问层 */
    @Resource private ActivityMediaMapper activityMediaMapper;

    /**
     * 查询活动的媒体资源列表
     *
     * @param activityId 活动ID
     * @return 媒体资源列表
     */
    @Override
    public List<ActivityMedia> media(Long activityId) {
        return activityMediaMapper.selectByActivityId(activityId);
    }

    /**
     * 新增活动媒体资源
     *
     * @param m 媒体资源信息
     * @return 新增后的媒体资源ID
     */
    @Override
    public Long add(ActivityMedia m) {
        if (m == null || m.getActivityId() == null) throw BizException.wrongParam("缺少活动ID");
        if (m.getMediaUrl() == null || m.getMediaUrl().isEmpty()) throw BizException.wrongParam("请上传图片或视频");
        if (m.getMediaType() == null) m.setMediaType(0);
        activityMediaMapper.insertOne(m);
        return m.getMediaId();
    }

    /**
     * 删除活动媒体资源
     *
     * @param mediaId 媒体资源ID
     */
    @Override
    public void remove(Long mediaId) {
        activityMediaMapper.deleteById(mediaId);
    }
}
