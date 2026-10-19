package com.zhongjie.farm.common;

/**
 * 业务异常类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public class BizException extends RuntimeException {
    /** 错误码 */
    private final int errCode;
    /**
     * 以默认错误码构造业务异常
     *
     * @param m 异常消息
     */
    public BizException(String m) { super(m); this.errCode = 500; }
    /**
     * 以指定错误码构造业务异常
     *
     * @param c 错误码
     * @param m 异常消息
     */
    public BizException(int c, String m) { super(m); this.errCode = c; }
    /** 获取错误码 */
    public int getErrCode() { return errCode; }

    /**
     * 构建参数错误异常
     *
     * @param h 参数错误提示
     * @return 业务异常
     */
    public static BizException wrongParam(String h) { return new BizException(400, h); }
    /**
     * 构建资源不存在异常
     *
     * @param w 资源名称
     * @return 业务异常
     */
    public static BizException notFound(String w) { return new BizException(404, w + " 不存在"); }
    /**
     * 构建资源已存在异常
     *
     * @param w 资源名称
     * @return 业务异常
     */
    public static BizException alreadyExists(String w) { return new BizException(409, w + " 已存在"); }
    /**
     * 构建超出限制异常
     *
     * @param w 限制提示
     * @return 业务异常
     */
    public static BizException overLimit(String w) { return new BizException(422, w); }
}
