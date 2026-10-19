package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.AdminInfo;
import com.zhongjie.farm.service.AdminInfoService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;

/**
 * 管理员登录相关接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/web")
public class WebLoginController {

    /** 管理员信息业务层 */
    @Resource
    private AdminInfoService adminInfoService;

    /**
     * 管理员登录
     *
     * @param account 登录账号
     * @param password 登录密码
     * @param session 会话对象
     * @return 登录成功后的管理员信息
     */
    @PostMapping("/login")
    public FarmResponse<AdminInfo> login(@RequestParam String account,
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
     * @return 操作结果
     */
    @PostMapping("/logout")
    public FarmResponse<Void> logout(HttpSession session) {
        session.removeAttribute("webAdmin");
        return FarmResponse.okMsg("已退出登录");
    }
}
