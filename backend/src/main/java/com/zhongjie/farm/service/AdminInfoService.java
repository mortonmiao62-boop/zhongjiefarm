package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.AdminInfo;

/**
 * 管理员业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface AdminInfoService {

    /**
     * 校验登录账号和密码
     *
     * @param loginAccount 登录账号
     * @param rawPass 原始密码
     * @return 管理员信息
     */
    AdminInfo loginCheck(String loginAccount, String rawPass);

    /**
     * 根据ID查询管理员
     *
     * @param adminId 管理员ID
     * @return 管理员信息
     */
    AdminInfo fetchById(Long adminId);
}
