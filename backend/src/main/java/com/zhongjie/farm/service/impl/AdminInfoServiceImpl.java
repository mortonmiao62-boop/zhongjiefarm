package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.PasswordUtil;
import com.zhongjie.farm.entity.AdminInfo;
import com.zhongjie.farm.mapper.AdminInfoMapper;
import com.zhongjie.farm.service.AdminInfoService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;

/**
 * 管理员信息业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class AdminInfoServiceImpl implements AdminInfoService {

    /** 管理员信息数据访问层 */
    @Resource private AdminInfoMapper mapper;

    /**
     * 校验管理员登录账号与密码
     *
     * @param account 账号
     * @param raw 明文密码
     * @return 登录成功的管理员信息
     */
    @Override
    public AdminInfo loginCheck(String account, String raw) {
        AdminInfo a = mapper.selectByAccount(account);
        if (a == null || a.getLoginPass() == null || !PasswordUtil.matches(raw, a.getLoginPass()))
            throw BizException.wrongParam("账号或密码错误");
        return a;
    }

    /**
     * 根据主键查询管理员信息
     *
     * @param id 管理员ID
     * @return 管理员信息
     */
    @Override
    public AdminInfo fetchById(Long id) {
        AdminInfo a = mapper.selectById(id);
        if (a == null) throw BizException.notFound("管理员");
        return a;
    }
}
