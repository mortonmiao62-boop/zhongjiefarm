package com.zhongjie.farm.common;

import com.zhongjie.farm.entity.AdminInfo;
import com.zhongjie.farm.entity.FarmerUser;

import javax.servlet.http.HttpSession;

/**
 * 会话身份工具：读取当前登录管理员/农户，并做归属校验
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public final class Auths {
    /** 私有构造方法 */
    private Auths() {}

    /**
     * 读取当前登录农户
     *
     * @param session 会话
     * @return 登录农户，未登录返回 null
     */
    public static FarmerUser farmer(HttpSession session) {
        if (session == null) return null;
        Object o = session.getAttribute("farmerUser");
        return o instanceof FarmerUser ? (FarmerUser) o : null;
    }

    /**
     * 判断当前会话是否为管理员
     *
     * @param session 会话
     * @return 是否管理员
     */
    public static boolean isAdmin(HttpSession session) {
        if (session == null) return false;
        return session.getAttribute("webAdmin") instanceof AdminInfo;
    }

    /**
     * 获取当前登录农户 ID
     *
     * @param session 会话
     * @return 农户 ID，未登录返回 null
     */
    public static Long farmerId(HttpSession session) {
        FarmerUser f = farmer(session);
        return f == null ? null : f.getFarmerId();
    }

    /**
     * 获取当前登录农户 ID，未登录则抛出 401 异常
     *
     * @param session 会话
     * @return 农户 ID
     */
    public static Long requireFarmerId(HttpSession session) {
        Long id = farmerId(session);
        if (id == null) throw new BizException(401, "请先登录");
        return id;
    }

    /**
     * 校验目标农户 ID 是否属于当前登录农户
     *
     * @param sessionFid 当前登录农户 ID
     * @param targetFid 目标农户 ID
     */
    public static void checkOwner(Long sessionFid, Long targetFid) {
        if (sessionFid == null) throw new BizException(401, "请先登录");
        if (targetFid != null && !sessionFid.equals(targetFid))
            throw new BizException(403, "无权访问他人数据");
    }
}
