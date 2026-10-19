package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.Activity;
import com.zhongjie.farm.mapper.ActivityMapper;
import com.zhongjie.farm.service.ActivityService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.List;

/**
 * 活动业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class ActivityServiceImpl implements ActivityService {

    /** 活动数据访问层 */
    @Resource private ActivityMapper activityMapper;

    /**
     * 查询活动列表
     *
     * @param status 活动状态
     * @return 活动列表
     */
    @Override
    public List<Activity> list(Integer status) {
        return activityMapper.selectPage(status);
    }

    /**
     * 查询活动详情
     *
     * @param activityId 活动ID
     * @return 活动信息
     */
    @Override
    public Activity detail(Long activityId) {
        return activityMapper.selectById(activityId);
    }

    /**
     * 新增活动
     *
     * @param a 活动信息
     * @return 新增后的活动ID
     */
    @Override
    public Long add(Activity a) {
        if (a == null || a.getTitle() == null || a.getTitle().isEmpty())
            throw BizException.wrongParam("请填写活动标题");
        activityMapper.insertOne(a);
        return a.getActivityId();
    }

    /**
     * 修改活动信息
     *
     * @param a 活动信息
     */
    @Override
    public void modify(Activity a) {
        if (a == null || a.getActivityId() == null) throw BizException.wrongParam("缺少活动ID");
        activityMapper.updateOne(a);
    }

    /**
     * 结束活动
     *
     * @param activityId 活动ID
     */
    @Override
    public void end(Long activityId) {
        activityMapper.updateStatus(activityId, 1);
    }
}
