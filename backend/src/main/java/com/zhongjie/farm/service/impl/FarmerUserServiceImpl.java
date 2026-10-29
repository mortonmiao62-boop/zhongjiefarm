package com.zhongjie.farm.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.common.PasswordUtil;
import com.zhongjie.farm.entity.FarmerUser;
import com.zhongjie.farm.mapper.FarmerUserMapper;
import com.zhongjie.farm.mapper.LandPlotMapper;
import com.zhongjie.farm.service.FarmerUserService;
import com.zhongjie.farm.service.ShowcaseWeather;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import javax.annotation.Resource;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 农户用户业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class FarmerUserServiceImpl implements FarmerUserService {

    /** 农户用户数据访问层 */
    @Resource private FarmerUserMapper farmerUserMapper;
    /** 地块数据访问层 */
    @Resource private LandPlotMapper landPlotMapper;
    @Resource private ShowcaseWeather showcase;
    /** 手机号正则校验规则 */
    private static final Pattern PH = Pattern.compile("^1[3-9]\\d{9}$");

    /**
     * 农户手机号密码登录校验
     *
     * @param phone 手机号
     * @param password 密码
     * @return 登录成功的农户信息
     */
    @Override
    public FarmerUser loginByPhone(String phone, String password) {
        FarmerUser f = farmerUserMapper.selectByPhone(phone);
        if (f == null || f.getFarmerStatus() == 0) throw BizException.wrongParam("农户不存在或账号已停用");
        if (password == null || password.isEmpty()) throw BizException.wrongParam("请输入密码");
        if (f.getLoginPass() == null || !PasswordUtil.matches(password, f.getLoginPass()))
            throw BizException.wrongParam("密码错误");
        f.setLoginPass(null);
        f.setShowcase(showcase.enabled(f));
        try {
            showcase.prepare(f);
        } catch (RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger(FarmerUserServiceImpl.class).warn("展示资料补充未完成（{}），保留正常登录", failure.getClass().getSimpleName());
        }
        return f;
    }

    /**
     * 根据主键查询农户信息
     *
     * @param id 农户ID
     * @return 农户信息
     */
    @Override
    public FarmerUser fetchById(Long id) {
        FarmerUser f = farmerUserMapper.selectById(id);
        if (f == null) throw BizException.notFound("农户");
        f.setLoginPass(null);
        return f;
    }

    /**
     * 分页查询农户列表
     *
     * @param kw 关键字
     * @param st 状态
     * @param pn 页码
     * @param ps 每页条数
     * @return 农户分页结果
     */
    @Override
    public PageResult<FarmerUser> fetchPage(String kw, Integer st, int pn, int ps) {
        PageHelper.startPage(pn, ps);
        PageInfo<FarmerUser> pi = new PageInfo<>(farmerUserMapper.selectPage(kw, st));
        for (FarmerUser f : pi.getList()) f.setLoginPass(null);
        return new PageResult<>(pi.getList(), pi.getTotal());
    }

    /**
     * 新增农户
     *
     * @param farmer 农户信息
     * @return 新增后的农户ID
     */
    @Override @Transactional
    public Long saveFarmer(FarmerUser farmer) {
        if (!PH.matcher(farmer.getPhone()).matches()) throw BizException.wrongParam("手机号不合法");
        if (farmerUserMapper.selectByPhone(farmer.getPhone()) != null)
            throw BizException.alreadyExists("手机号");
        if (farmer.getLoginPass() == null || farmer.getLoginPass().isEmpty())
            throw BizException.wrongParam("请设置密码");
        farmer.setLoginPass(PasswordUtil.encode(farmer.getLoginPass()));
        if (farmer.getPlotCount() == null) farmer.setPlotCount(0);
        if (farmer.getFarmerStatus() == null) farmer.setFarmerStatus(1);
        farmerUserMapper.insertOne(farmer);
        return farmer.getFarmerId();
    }

    /**
     * 修改农户信息
     *
     * @param farmer 农户信息
     */
    @Override
    public void modifyFarmer(FarmerUser farmer) {
        FarmerUser old = fetchById(farmer.getFarmerId());
        if (farmer.getPhone() != null && !farmer.getPhone().equals(old.getPhone())) {
            if (!PH.matcher(farmer.getPhone()).matches()) throw BizException.wrongParam("手机号不合法");
            FarmerUser dup = farmerUserMapper.selectByPhone(farmer.getPhone());
            if (dup != null && !dup.getFarmerId().equals(farmer.getFarmerId()))
                throw BizException.alreadyExists("手机号");
        }
        // 仅在明文新密码时加密，已加密的（$2a$...）不重复加密
        if (farmer.getLoginPass() != null && !farmer.getLoginPass().isEmpty()
                && !PasswordUtil.isBcrypt(farmer.getLoginPass())) {
            farmer.setLoginPass(PasswordUtil.encode(farmer.getLoginPass()));
        }
        farmerUserMapper.updateById(farmer);
    }

    /**
     * 停用农户
     *
     * @param id 农户ID
     */
    @Override @Transactional
    public void removeFarmer(Long id) {
        if (!landPlotMapper.selectByFarmerId(id).isEmpty())
            throw BizException.overLimit("请先解绑该农户名下地块");
        farmerUserMapper.updateStatus(id, 0);
    }

    /**
     * 增减农户名下地块数量
     *
     * @param fid 农户ID
     * @param d 增减数量
     */
    @Override
    public void incrPlotCount(Long fid, int d) {
        FarmerUser f = fetchById(fid);
        int n = f.getPlotCount() + d;
        if (n > 5) throw BizException.overLimit("最多5块");
        farmerUserMapper.updatePlotCount(fid, Math.max(n, 0));
    }

    /**
     * 重置农户密码
     *
     * @param phone 手机号
     * @param newPassword 新密码
     */
    @Override
    public void resetPassword(String phone, String newPassword) {
        FarmerUser f = farmerUserMapper.selectByPhone(phone);
        if (f == null) throw BizException.notFound("该手机号未注册");
        if (newPassword == null || newPassword.length() < 6) throw BizException.wrongParam("新密码至少6位");
        FarmerUser u = new FarmerUser();
        u.setFarmerId(f.getFarmerId());
        u.setLoginPass(PasswordUtil.encode(newPassword));
        farmerUserMapper.updateById(u);
    }

    /**
     * 修改农户密码
     *
     * @param farmerId 农户ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    @Override
    public void changePassword(Long farmerId, String oldPassword, String newPassword) {
        FarmerUser f = farmerUserMapper.selectById(farmerId);
        if (f == null) throw BizException.notFound("农户");
        if (f.getLoginPass() == null || !PasswordUtil.matches(oldPassword, f.getLoginPass()))
            throw BizException.wrongParam("原密码不正确");
        if (newPassword == null || newPassword.length() < 6) throw BizException.wrongParam("新密码至少6位");
        FarmerUser u = new FarmerUser();
        u.setFarmerId(farmerId);
        u.setLoginPass(PasswordUtil.encode(newPassword));
        farmerUserMapper.updateById(u);
    }
}
