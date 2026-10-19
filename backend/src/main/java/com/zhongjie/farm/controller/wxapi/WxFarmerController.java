package com.zhongjie.farm.controller.wxapi;

import com.zhongjie.farm.common.Auths;
import com.zhongjie.farm.common.FarmerOnly;
import com.zhongjie.farm.common.FarmResponse;
import com.zhongjie.farm.entity.FarmerUser;
import com.zhongjie.farm.service.FarmerUserService;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.Map;

/**
 * 小程序农户接口控制器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@RestController
@RequestMapping("/wxapi/farmer")
public class WxFarmerController {

    /** 农户业务层 */
    @Resource
    private FarmerUserService farmerUserService;

    /**
     * 登录
     *
     * @param phone 手机号
     * @param password 登录密码
     * @param session 会话对象
     * @return 登录成功后的农户信息
     */
    @PostMapping("/login")
    public FarmResponse<FarmerUser> login(@RequestParam String phone,
                                           @RequestParam(defaultValue = "") String password,
                                           HttpSession session) {
        FarmerUser farmer = farmerUserService.loginByPhone(phone, password);
        session.setAttribute("farmerUser", farmer);
        return FarmResponse.okMsg("登录成功", farmer);
    }

    /**
     * 退出登录
     *
     * @param session 会话对象
     * @return 操作结果
     */
    @PostMapping("/logout")
    public FarmResponse<Void> logout(HttpSession session) {
        session.removeAttribute("farmerUser");
        return FarmResponse.okMsg("已退出");
    }

    /**
     * 查询农户信息
     *
     * @param farmerId 农户编号
     * @param session 会话对象
     * @return 农户信息
     */
    @FarmerOnly
    @GetMapping("/info/{farmerId}")
    public FarmResponse<FarmerUser> info(@PathVariable Long farmerId, HttpSession session) {
        Auths.checkOwner(Auths.farmerId(session), farmerId);
        return FarmResponse.ok(farmerUserService.fetchById(farmerId));
    }

    /**
     * 查询当前登录农户信息（供前端 SPA 获取会话身份）
     *
     * @param session 会话对象
     * @return 当前登录农户信息（已剔除密码）
     */
    @FarmerOnly
    @GetMapping("/me")
    public FarmResponse<FarmerUser> me(HttpSession session) {
        FarmerUser farmer = Auths.farmer(session);
        if (farmer != null) farmer.setLoginPass(null);
        return FarmResponse.ok(farmer);
    }

    // 忘记密码：手机号直接重置（无短信/邮箱服务）
    /**
     * 重置密码
     *
     * @param body 请求体，包含手机号和新密码
     * @return 操作结果
     */
    @PostMapping("/reset")
    public FarmResponse<Void> reset(@RequestBody Map<String, String> body) {
        String phone = body == null ? null : body.get("phone");
        String newPassword = body == null ? null : body.get("newPassword");
        if (phone == null || phone.trim().isEmpty()) return FarmResponse.fail(400, "请输入手机号");
        farmerUserService.resetPassword(phone.trim(), newPassword);
        return FarmResponse.okMsg("密码已重置，请用新密码登录");
    }

    // 个人资料编辑（姓名/地区，手机号不允许自改）
    /**
     * 修改个人资料
     *
     * @param farmer 农户对象
     * @param session 会话对象
     * @return 操作结果
     */
    @FarmerOnly
    @PutMapping("/modify")
    public FarmResponse<Void> modify(@RequestBody FarmerUser farmer, HttpSession session) {
        Long fid = Auths.farmerId(session);
        farmer.setFarmerId(fid);
        farmer.setPhone(null);
        farmer.setLoginPass(null);
        farmerUserService.modifyFarmer(farmer);
        session.setAttribute("farmerUser", farmerUserService.fetchById(fid));
        return FarmResponse.okMsg("资料已更新");
    }

    // 修改密码（需验证原密码）
    /**
     * 修改密码
     *
     * @param body 请求体，包含原密码和新密码
     * @param session 会话对象
     * @return 操作结果
     */
    @FarmerOnly
    @PutMapping("/password")
    public FarmResponse<Void> password(@RequestBody Map<String, String> body, HttpSession session) {
        Long fid = Auths.farmerId(session);
        String oldPassword = body == null ? null : body.get("oldPassword");
        String newPassword = body == null ? null : body.get("newPassword");
        farmerUserService.changePassword(fid, oldPassword, newPassword);
        return FarmResponse.okMsg("密码已修改");
    }
}
