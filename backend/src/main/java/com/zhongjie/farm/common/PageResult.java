package com.zhongjie.farm.common;

import java.util.List;

/**
 * 分页结果封装类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public class PageResult<T> {
    /** 数据列表 */
    private List<T> list;
    /** 总记录数 */
    private long total;

    /**
     * 全参构造方法
     *
     * @param list 数据列表
     * @param total 总记录数
     */
    public PageResult(List<T> list, long total) {
        this.list = list;
        this.total = total;
    }

    /** 获取数据列表 */
    public List<T> getList() { return list; }
    /** 获取总记录数 */
    public long getTotal() { return total; }
}
