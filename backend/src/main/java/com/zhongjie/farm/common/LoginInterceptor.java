package com.zhongjie.farm.common;

import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.lang.annotation.Annotation;

/**
 * 登录拦截器
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public class LoginInterceptor implements HandlerInterceptor {

    /**
     * 请求前置处理：按路径与角色注解校验登录状态
     *
     * @param req 请求
     * @param resp 响应
     * @param handler 处理器
     * @return 是否放行
     * @throws Exception 处理异常
     */
    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        String path = req.getRequestURI();

        // 1) 公开页面与静态资源
        if (isPublicPage(path)) return true;

        HttpSession session = req.getSession();
        Object admin = session.getAttribute("webAdmin");
        Object farmer = session.getAttribute("farmerUser");

        // 2) 管理后台页面
        if (path.startsWith("/admin")) {
            if (path.equals("/admin/login") || path.equals("/admin/api/login") || path.equals("/admin/logout")) {
                return true;
            }
            if (admin == null) {
                if (path.startsWith("/admin/api/")) return json401(resp, "请先登录管理员账号");
                resp.sendRedirect("/admin/login");
                return false;
            }
            return true;
        }

        // 3) 后端接口（/web/**, /wxapi/**）——按注解判定角色
        if (path.startsWith("/web/") || path.startsWith("/wxapi/")) {
            boolean adminOnly = hasAnnotation(handler, AdminOnly.class);
            boolean farmerOnly = hasAnnotation(handler, FarmerOnly.class);
            if (adminOnly && admin == null) return json401(resp, "无管理员权限");
            if (farmerOnly && farmer == null) return json401(resp, "请先登录");
            return true;
        }

        // 4) 其余页面（如 /profile）需农户登录
        if (farmer == null) {
            resp.sendRedirect("/login");
            return false;
        }
        return true;
    }

    /**
     * 判断路径是否为公开页面或静态资源
     *
     * @param path 请求路径
     * @return 是否公开
     */
    private boolean isPublicPage(String path) {
        return path.equals("/") || path.startsWith("/home")
                || path.startsWith("/crops") || path.startsWith("/knowledge")
                || path.startsWith("/simdata") || path.startsWith("/warns")
                || path.startsWith("/adopt") || path.startsWith("/activity")
                || path.startsWith("/orders") || path.startsWith("/trace")
                || path.startsWith("/plans")
                || path.startsWith("/login") || path.startsWith("/register")
                || path.startsWith("/logout")
                || path.startsWith("/css/") || path.startsWith("/js/")
                || path.startsWith("/images/") || path.startsWith("/uploads/");
    }

    /**
     * 判断处理器方法或类是否标注了指定注解
     *
     * @param handler 处理器
     * @param ann 注解类型
     * @return 是否标注
     */
    private boolean hasAnnotation(Object handler, Class<? extends Annotation> ann) {
        if (!(handler instanceof HandlerMethod)) return false;
        HandlerMethod hm = (HandlerMethod) handler;
        return hm.hasMethodAnnotation(ann) || hm.getBeanType().isAnnotationPresent(ann);
    }

    /**
     * 返回 401 JSON 响应
     *
     * @param resp 响应
     * @param msg 提示消息
     * @return 始终返回 false
     * @throws java.io.IOException 输出异常
     */
    private boolean json401(HttpServletResponse resp, String msg) throws java.io.IOException {
        resp.setStatus(401);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"code\":401,\"msg\":\"" + msg + "\",\"farmData\":null}");
        return false;
    }
}
