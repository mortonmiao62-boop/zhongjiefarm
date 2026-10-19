package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.AdminOnly;
import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.Activity;
import com.zhongjie.farm.entity.ActivityMedia;
import com.zhongjie.farm.entity.ActivitySignup;
import com.zhongjie.farm.service.ActivityMediaService;
import com.zhongjie.farm.service.ActivityService;
import com.zhongjie.farm.service.ActivitySignupService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 线下活动接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web/activity")
public class WebActivityController {

    /** 活动业务层 */
    @Resource private ActivityService activityService;
    /** 活动报名业务层 */
    @Resource private ActivitySignupService signupService;
    /** 活动影像业务层 */
    @Resource private ActivityMediaService mediaService;

    /**
     * 分页查询活动列表
     *
     * @param status 活动状态
     * @return 活动列表
     */
    @GetMapping("/page")
    public FarmResponse<List<Activity>> page(@RequestParam(required = false) Integer status) {
        return FarmResponse.ok(activityService.list(status));
    }

    /**
     * 查询活动详情
     *
     * @param id 活动编号
     * @return 活动详情
     */
    @GetMapping("/{id}")
    public FarmResponse<Activity> detail(@PathVariable Long id) {
        return FarmResponse.ok(activityService.detail(id));
    }

    /**
     * 发布活动
     *
     * @param body 请求体，包含活动字段
     * @return 新增活动的编号
     */
    @AdminOnly
    @PostMapping("/add")
    public FarmResponse<Long> add(@RequestBody Map<String, Object> body) {
        return FarmResponse.okMsg("已发布活动", activityService.add(buildActivity(body)));
    }

    /**
     * 修改活动
     *
     * @param body 请求体，包含活动字段
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody Map<String, Object> body) {
        Activity a = buildActivity(body);
        a.setActivityId(toLong(body.get("activityId")));
        activityService.modify(a);
        return FarmResponse.okMsg("已更新活动");
    }

    /**
     * 结束活动
     *
     * @param id 活动编号
     * @return 操作结果
     */
    @AdminOnly
    @PutMapping("/end/{id}")
    public FarmResponse<Void> end(@PathVariable Long id) {
        activityService.end(id);
        return FarmResponse.okMsg("活动已结束");
    }

    /**
     * 活动报名
     *
     * @param body 请求体，包含活动编号
     * @param session 会话对象
     * @return 报名记录编号
     */
    @FarmerOnly
    @PostMapping("/signup")
    public FarmResponse<Long> signup(@RequestBody Map<String, Object> body, HttpSession session) {
        Long fid = Auths.requireFarmerId(session);
        return FarmResponse.okMsg("报名成功", signupService.signup(toLong(body.get("activityId")), fid));
    }

    /**
     * 查询活动报名列表
     *
     * @param activityId 活动编号
     * @return 报名记录列表
     */
    @AdminOnly
    @GetMapping("/signups/{activityId}")
    public FarmResponse<List<ActivitySignup>> signups(@PathVariable Long activityId) {
        return FarmResponse.ok(signupService.signups(activityId));
    }

    /**
     * 查询农户报名记录
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 报名记录列表
     */
    @FarmerOnly
    @GetMapping("/my/{farmerId}")
    public FarmResponse<List<ActivitySignup>> mySignups(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(signupService.mySignups(farmerId));
    }

    /**
     * 查询活动影像
     *
     * @param activityId 活动编号
     * @return 活动影像列表
     */
    @GetMapping("/media/{activityId}")
    public FarmResponse<List<ActivityMedia>> media(@PathVariable Long activityId) {
        return FarmResponse.ok(mediaService.media(activityId));
    }

    /**
     * 新增活动影像
     *
     * @param body 请求体，包含活动影像字段
     * @return 新增影像的编号
     */
    @AdminOnly
    @PostMapping("/media")
    public FarmResponse<Long> addMedia(@RequestBody Map<String, Object> body) {
        ActivityMedia m = new ActivityMedia();
        m.setActivityId(toLong(body.get("activityId")));
        m.setMediaType(toInt(body.get("mediaType")));
        m.setMediaUrl((String) body.get("mediaUrl"));
        m.setCaption((String) body.get("caption"));
        return FarmResponse.okMsg("已添加活动影像", mediaService.add(m));
    }

    /**
     * 删除活动影像
     *
     * @param mediaId 影像编号
     * @return 操作结果
     */
    @AdminOnly
    @DeleteMapping("/media/{mediaId}")
    public FarmResponse<Void> removeMedia(@PathVariable Long mediaId) {
        mediaService.remove(mediaId);
        return FarmResponse.okMsg("已删除影像");
    }

    /**
     * 活动签到
     *
     * @param signupId 报名记录编号
     * @param session 会话对象
     * @return 操作结果
     */
    @PutMapping("/checkin/{signupId}")
    public FarmResponse<Void> checkin(@PathVariable Long signupId, HttpSession session) {
        if (Auths.isAdmin(session)) {
            signupService.checkin(signupId);
        } else {
            Long fid = Auths.requireFarmerId(session);
            ActivitySignup s = signupService.detail(signupId);
            if (s == null) throw BizException.notFound("报名记录");
            Auths.checkOwner(fid, s.getFarmerId());
            signupService.checkin(signupId);
        }
        return FarmResponse.okMsg("已签到");
    }

    /**
     * 构建活动对象
     *
     * @param b 请求体参数
     * @return 活动对象
     */
    private Activity buildActivity(Map<String, Object> b) {
        Activity a = new Activity();
        a.setTitle((String) b.get("title"));
        a.setContent((String) b.get("content"));
        a.setActivityTime(parseDate((String) b.get("activityTime")));
        a.setEndTime(parseDate((String) b.get("endTime")));
        a.setLocation((String) b.get("location"));
        a.setCapacity(toInt(b.get("capacity")));
        a.setCoverImage((String) b.get("coverImage"));
        return a;
    }

    /**
     * 解析日期字符串
     *
     * @param s 日期字符串
     * @return 解析后的日期对象
     */
    private Date parseDate(String s) {
        if (s == null || s.isEmpty()) return null;
        String[] fmts = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd"};
        for (String f : fmts) {
            try { return new SimpleDateFormat(f).parse(s); } catch (Exception ignored) {}
        }
        return null;
    }

    /**
     * 对象转换为长整型
     *
     * @param o 待转换对象
     * @return 转换后的长整型值
     */
    private Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).longValue();
        return Long.valueOf(o.toString());
    }

    /**
     * 对象转换为整型
     *
     * @param o 待转换对象
     * @return 转换后的整型值
     */
    private Integer toInt(Object o) {
        if (o == null) return null;
        if (o instanceof Number) return ((Number) o).intValue();
        return Integer.valueOf(o.toString());
    }
}
