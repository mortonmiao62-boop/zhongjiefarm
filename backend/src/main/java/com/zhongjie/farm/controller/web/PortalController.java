package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.entity.FarmerUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import javax.servlet.http.HttpSession;

/**
 * 门户网站页面路由控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Controller
public class PortalController {

    /**
     * 首页
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 首页视图
     */
    @GetMapping("/")
    public String home() {
        return "redirect:/ai/index.html";
    }

    /**
     * 首页
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 首页视图
     */
    @GetMapping("/home")
    public String homeAuth() {
        return "redirect:/ai/index.html";
    }

    /** Spring 静态资源不会自动解析子目录下的 index.html，显式兼容简短入口。 */
    @GetMapping({"/ai", "/ai/"})
    public String aiWorkspace() {
        return "redirect:/ai/index.html";
    }

    /**
     * 农作物展示页面
     *
     * @param model 视图模型
     * @return 农作物展示视图
     */
    @GetMapping("/crops")
    public String crops(Model model) {
        model.addAttribute("pageActive", "crops");
        return "portal/crops";
    }

    /**
     * 科普知识页面
     *
     * @param model 视图模型
     * @return 科普知识视图
     */
    @GetMapping("/knowledge")
    public String knowledge(Model model) {
        model.addAttribute("pageActive", "knowledge");
        return "portal/knowledge";
    }

    /**
     * 登录页面
     *
     * @param session 会话对象
     * @return 登录页面视图
     */
    @GetMapping("/login")
    public String login(HttpSession session) {
        session.removeAttribute("farmerUser");
        return "portal/login";
    }

    /**
     * 注册页面
     *
     * @param session 会话对象
     * @return 注册页面视图
     */
    @GetMapping("/register")
    public String register(HttpSession session) {
        session.removeAttribute("farmerUser");
        return "portal/register";
    }

    /**
     * 认养页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 认养页面视图
     */
    @GetMapping("/adopt")
    public String adopt(Model model, HttpSession session) {
        model.addAttribute("pageActive", "adopt");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/adopt";
    }

    /**
     * 预警页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 预警页面视图
     */
    @GetMapping("/warns")
    public String warns(Model model, HttpSession session) {
        model.addAttribute("pageActive", "warns");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/warns";
    }

    /**
     * 退出登录
     *
     * @param session 会话对象
     * @return 跳转首页
     */
    @GetMapping("/logout")
    public String logoutPortal(HttpSession session) {
        session.removeAttribute("farmerUser");
        return "redirect:/";
    }

    /**
     * 个人中心页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 个人中心视图
     */
    @GetMapping("/profile")
    public String profile(Model model, HttpSession session) {
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        if (farmer == null) return "redirect:/login";
        model.addAttribute("pageActive", "profile");
        model.addAttribute("fid", farmer.getFarmerId());
        return "portal/profile";
    }

    /**
     * 模拟数据页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 模拟数据视图
     */
    @GetMapping("/simdata")
    public String simdata(Model model, HttpSession session) {
        model.addAttribute("pageActive", "simdata");
        model.addAttribute("farmer", session.getAttribute("farmerUser"));
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/simdata";
    }

    /**
     * 线下活动列表页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 活动列表视图
     */
    @GetMapping("/activity")
    public String activity(Model model, HttpSession session) {
        model.addAttribute("pageActive", "activity");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("farmer", farmer);
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/activity";
    }

    /**
     * 活动详情页面
     *
     * @param id 活动编号
     * @param model 视图模型
     * @param session 会话对象
     * @return 活动详情视图
     */
    @GetMapping("/activity/{id}")
    public String activityDetail(@PathVariable Long id, Model model, HttpSession session) {
        model.addAttribute("pageActive", "activity");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("farmer", farmer);
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        model.addAttribute("activityId", id != null ? id : 0);
        return "portal/activity-detail";
    }

    /**
     * 农事工单页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 农事工单视图
     */
    @GetMapping("/orders")
    public String orders(Model model, HttpSession session) {
        model.addAttribute("pageActive", "orders");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("farmer", farmer);
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/orders";
    }

    /**
     * 溯源查询页面
     *
     * @param plotId 地块编号
     * @param model 视图模型
     * @param session 会话对象
     * @return 溯源查询视图
     */
    @GetMapping("/trace")
    public String trace(@RequestParam(required = false) Long plotId, Model model, HttpSession session) {
        model.addAttribute("pageActive", "trace");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("farmer", farmer);
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        model.addAttribute("plotId", plotId != null ? plotId : 0);
        return "portal/trace";
    }

    /**
     * AI方案页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return AI方案视图
     */
    @GetMapping("/plans")
    public String plans(Model model, HttpSession session) {
        model.addAttribute("pageActive", "plans");
        FarmerUser farmer = (FarmerUser) session.getAttribute("farmerUser");
        model.addAttribute("fid", farmer != null ? farmer.getFarmerId() : 0);
        return "portal/plans";
    }
}
