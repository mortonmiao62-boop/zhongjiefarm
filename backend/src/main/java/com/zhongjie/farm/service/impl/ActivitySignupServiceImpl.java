package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.Activity;
import com.zhongjie.farm.entity.ActivitySignup;
import com.zhongjie.farm.mapper.ActivityMapper;
import com.zhongjie.farm.mapper.ActivitySignupMapper;
import com.zhongjie.farm.service.ActivitySignupService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 活动报名业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class ActivitySignupServiceImpl implements ActivitySignupService {

    /** 活动报名数据访问层 */
    @Resource private ActivitySignupMapper signupMapper;
    /** 活动数据访问层 */
    @Resource private ActivityMapper activityMapper;

    /**
     * 报名活动
     *
     * @param activityId 活动ID
     * @param farmerId 农户ID
     * @return 报名记录ID
     */
    @Override
    @Transactional
    public Long signup(Long activityId, Long farmerId) {
        Activity a = activityMapper.selectById(activityId);
        if (a == null) throw BizException.notFound("活动");
        if (a.getActivityStatus() != null && a.getActivityStatus() == 1)
            throw BizException.wrongParam("活动已结束");
        int cnt = a.getSignupCount() == null ? 0 : a.getSignupCount();
        if (a.getCapacity() != null && a.getCapacity() > 0 && cnt >= a.getCapacity())
            throw BizException.overLimit("报名名额已满");
        ActivitySignup old = signupMapper.selectByActivityAndFarmer(activityId, farmerId);
        if (old != null && old.getSignupStatus() == 0) throw BizException.wrongParam("您已报名该活动，请勿重复报名");
        ActivitySignup s = new ActivitySignup();
        s.setActivityId(activityId);
        s.setFarmerId(farmerId);
        signupMapper.insertOne(s);
        activityMapper.incrSignupCount(activityId);
        return s.getSignupId();
    }

    /**
     * 查询活动的报名记录列表
     *
     * @param activityId 活动ID
     * @return 报名记录列表
     */
    @Override
    public List<ActivitySignup> signups(Long activityId) {
        return signupMapper.selectByActivityId(activityId);
    }

    /**
     * 查询农户的报名记录列表
     *
     * @param farmerId 农户ID
     * @return 报名记录列表
     */
    @Override
    public List<ActivitySignup> mySignups(Long farmerId) {
        return signupMapper.selectByFarmerId(farmerId);
    }

    /**
     * 查询报名记录详情
     *
     * @param signupId 报名记录ID
     * @return 报名记录信息
     */
    @Override
    public ActivitySignup detail(Long signupId) {
        return signupMapper.selectById(signupId);
    }

    /**
     * 活动签到
     *
     * @param signupId 报名记录ID
     */
    @Override
    public void checkin(Long signupId) {
        ActivitySignup s = signupMapper.selectById(signupId);
        if (s == null) throw BizException.notFound("报名记录");
        if (s.getSignupStatus() != null && s.getSignupStatus() == 1)
            throw BizException.wrongParam("已签到，请勿重复签到");
        Activity a = activityMapper.selectById(s.getActivityId());
        if (a != null) {
            Date now = new Date();
            if (a.getActivityTime() != null && now.before(a.getActivityTime()))
                throw BizException.wrongParam("活动尚未开始，暂不能签到");
            if (a.getEndTime() != null && now.after(a.getEndTime()))
                throw BizException.wrongParam("活动已结束，无法签到");
        }
        signupMapper.checkin(signupId);
    }
}
