package com.zhongjie.farm.common;

import java.util.List;

/**
 * 分页结果封装类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public class FarmPageResult<T> {
    /** 总记录数 */
    private long totalCount;
    /** 总页数 */
    private int totalPages;
    /** 当前页码 */
    private int currentPage;
    /** 每页条数 */
    private int pageSize;
    /** 数据列表 */
    private List<T> recordArr;

    /**
     * 全参构造方法
     *
     * @param totalCount 总记录数
     * @param totalPages 总页数
     * @param currentPage 当前页码
     * @param pageSize 每页条数
     * @param recordArr 数据列表
     */
    public FarmPageResult(long totalCount, int totalPages, int currentPage, int pageSize, List<T> recordArr) {
        this.totalCount = totalCount;
        this.totalPages = totalPages;
        this.currentPage = currentPage;
        this.pageSize = pageSize;
        this.recordArr = recordArr;
    }

    /** 获取总记录数 */
    public long getTotalCount() { return totalCount; }
    /** 设置总记录数 */
    public void setTotalCount(long totalCount) { this.totalCount = totalCount; }
    /** 获取总页数 */
    public int getTotalPages() { return totalPages; }
    /** 设置总页数 */
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }
    /** 获取当前页码 */
    public int getCurrentPage() { return currentPage; }
    /** 设置当前页码 */
    public void setCurrentPage(int currentPage) { this.currentPage = currentPage; }
    /** 获取每页条数 */
    public int getPageSize() { return pageSize; }
    /** 设置每页条数 */
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }
    /** 获取数据列表 */
    public List<T> getRecordArr() { return recordArr; }
    /** 设置数据列表 */
    public void setRecordArr(List<T> recordArr) { this.recordArr = recordArr; }
}
