package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.AdminInfo;
import com.zhongjie.farm.service.AdminInfoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;

/**
 * 后台管理页面路由与登录接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Controller
@RequestMapping("/admin")
public class AdminPageController {

    /** 管理员信息业务层 */
    @Resource
    private AdminInfoService adminInfoService;

    /* ----- 页面路由 ----- */
    /**
     * 跳转登录页面
     *
     * @return 登录页面视图
     */
    @GetMapping("/login")
    public String login() { return "admin/login"; }

    /**
     * 处理登录表单提交
     *
     * @param account 登录账号
     * @param password 登录密码
     * @param session 会话对象
     * @param model 视图模型
     * @return 登录成功跳转首页，失败返回登录页
     */
    @PostMapping("/login")
    public String doLogin(@RequestParam String account,
                          @RequestParam String password,
                          HttpSession session, Model model) {
        try {
            AdminInfo admin = adminInfoService.loginCheck(account, password);
            session.setAttribute("webAdmin", admin);
            return "redirect:/admin/index";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "admin/login";
        }
    }

    /**
     * 数据总览页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 数据总览视图
     */
    @GetMapping("/index")
    public String index(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "数据总览");
        model.addAttribute("pageActive", "dashboard");
        model.addAttribute("pageContent", "admin/dashboard");
        return "admin/index";
    }

    /**
     * 农作物管理页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 农作物管理视图
     */
    @GetMapping("/crops")
    public String crops(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "农作物管理");
        model.addAttribute("pageActive", "crops");
        model.addAttribute("pageContent", "admin/crops");
        return "admin/index";
    }

    /**
     * 科普文章管理页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 科普文章管理视图
     */
    @GetMapping("/articles")
    public String articles(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "科普文章管理");
        model.addAttribute("pageActive", "articles");
        model.addAttribute("pageContent", "admin/articles");
        return "admin/index";
    }

    /**
     * 地块与实时数据页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 地块与实时数据视图
     */
    @GetMapping("/plots")
    public String plots(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "地块与实时数据");
        model.addAttribute("pageActive", "plots");
        model.addAttribute("pageContent", "admin/plots");
        return "admin/index";
    }

    /**
     * 农户管理页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 农户管理视图
     */
    @GetMapping("/users")
    public String users(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "农户管理");
        model.addAttribute("pageActive", "users");
        model.addAttribute("pageContent", "admin/users");
        return "admin/index";
    }

    /**
     * 认养审批页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 认养审批视图
     */
    @GetMapping("/adopts")
    public String adop(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "认养审批");
        model.addAttribute("pageActive", "adopts");
        model.addAttribute("pageContent", "admin/adopts");
        return "admin/index";
    }

    /**
     * 预警记录页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 预警记录视图
     */
    @GetMapping("/warns")
    public String warns(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "预警记录");
        model.addAttribute("pageActive", "warns");
        model.addAttribute("pageContent", "admin/warns");
        return "admin/index";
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
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "农事工单");
        model.addAttribute("pageActive", "orders");
        model.addAttribute("pageContent", "admin/orders");
        return "admin/index";
    }

    /**
     * 溯源记录页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 溯源记录视图
     */
    @GetMapping("/growths")
    public String growths(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "溯源记录");
        model.addAttribute("pageActive", "growths");
        model.addAttribute("pageContent", "admin/growths");
        return "admin/index";
    }

    /**
     * AI智能方案页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return AI智能方案视图
     */
    @GetMapping("/plans")
    public String plans(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "AI智能方案");
        model.addAttribute("pageActive", "plans");
        model.addAttribute("pageContent", "admin/plans");
        return "admin/index";
    }

    /**
     * 线下活动管理页面
     *
     * @param model 视图模型
     * @param session 会话对象
     * @return 线下活动管理视图
     */
    @GetMapping("/activities")
    public String activities(Model model, HttpSession session) {
        if (session.getAttribute("webAdmin") == null) return "redirect:/admin/login";
        model.addAttribute("pageTitle", "线下活动管理");
        model.addAttribute("pageActive", "activities");
        model.addAttribute("pageContent", "admin/activities");
        return "admin/index";
    }

    /* ----- 登录/登出 API ----- */
    /**
     * 管理员登录接口
     *
     * @param account 登录账号
     * @param password 登录密码
     * @param session 会话对象
     * @return 登录成功后的管理员信息
     */
    @PostMapping("/api/login")
    @ResponseBody
    public FarmResponse<AdminInfo> apiLogin(@RequestParam String account,
                                            @RequestParam String password,
                                            HttpSession session) {
        AdminInfo admin = adminInfoService.loginCheck(account, password);
        session.setAttribute("webAdmin", admin);
        admin.setLoginPass(null);
        return FarmResponse.okMsg("登录成功", admin);
    }

    /**
     * 退出登录
     *
     * @param session 会话对象
     * @return 跳转登录页面
     */
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("webAdmin");
        return "redirect:/admin/login";
    }
}
