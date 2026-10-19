package com.zhongjie.farm.common;

/**
 * 统一响应结果封装类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public class FarmResponse<T> {
    /** 状态码 */
    private int code;
    /** 消息 */
    private String msg;
    /** 数据 */
    private T farmData;
    /** 总数 */
    private Long total;

    /** 私有无参构造方法 */
    private FarmResponse() {}
    /**
     * 私有构造方法
     *
     * @param c 状态码
     * @param m 消息
     * @param d 数据
     */
    private FarmResponse(int c, String m, T d) { this.code = c; this.msg = m; this.farmData = d; }

    /**
     * 构建成功响应
     *
     * @param d 响应数据
     * @param <T> 数据类型
     * @return 成功响应
     */
    public static <T> FarmResponse<T> ok(T d) { return new FarmResponse<>(200, "操作成功", d); }
    /**
     * 构建带自定义消息的成功响应
     *
     * @param m 消息
     * @param <T> 数据类型
     * @return 成功响应
     */
    public static <T> FarmResponse<T> okMsg(String m) { return new FarmResponse<>(200, m, null); }
    /**
     * 构建带自定义消息与数据的成功响应
     *
     * @param m 消息
     * @param d 响应数据
     * @param <T> 数据类型
     * @return 成功响应
     */
    public static <T> FarmResponse<T> okMsg(String m, T d) { return new FarmResponse<>(200, m, d); }
    /**
     * 构建带总数的分页成功响应
     *
     * @param d 分页数据
     * @param total 总记录数
     * @param <T> 数据类型
     * @return 成功响应
     */
    public static <T> FarmResponse<T> okPage(T d, Long total) { FarmResponse<T> r = ok(d); r.total = total; return r; }
    /**
     * 构建指定状态码的失败响应
     *
     * @param c 状态码
     * @param m 消息
     * @param <T> 数据类型
     * @return 失败响应
     */
    public static <T> FarmResponse<T> fail(int c, String m) { return new FarmResponse<>(c, m, null); }
    /**
     * 构建默认状态码的失败响应
     *
     * @param m 消息
     * @param <T> 数据类型
     * @return 失败响应
     */
    public static <T> FarmResponse<T> fail(String m) { return new FarmResponse<>(500, m, null); }

    /** 获取状态码 */
    public int getCode() { return code; }
    /** 设置状态码 */
    public void setCode(int code) { this.code = code; }
    /** 获取消息 */
    public String getMsg() { return msg; }
    /** 设置消息 */
    public void setMsg(String msg) { this.msg = msg; }
    /** 获取数据 */
    public T getFarmData() { return farmData; }
    /** 设置数据 */
    public void setFarmData(T d) { this.farmData = d; }
    /** 获取总数 */
    public Long getTotal() { return total; }
    /** 设置总数 */
    public void setTotal(Long total) { this.total = total; }
}
