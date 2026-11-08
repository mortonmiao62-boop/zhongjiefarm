package com.zhongjie.farm.service;

import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.LandPlot;
import java.util.List;

/**
 * 地块业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface LandPlotService {

    /**
     * 根据ID查询地块
     *
     * @param plotId 地块ID
     * @return 地块信息
     */
    LandPlot fetchById(Long plotId);

    /**
     * 分页条件查询地块
     *
     * @param plotCode 地块编号
     * @param farmerId 农户ID
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 地块分页结果
     */
    PageResult<LandPlot> fetchPage(String plotCode, Long farmerId, int pageNum, int pageSize, boolean showcaseOnly);

    /**
     * 查询农户全部地块
     *
     * @param farmerId 农户ID
     * @return 地块列表
     */
    List<LandPlot> fetchByFarmerId(Long farmerId);

    /**
     * 新增地块
     *
     * @param plot 地块信息
     * @return 新增后的地块ID
     */
    Long saveLandPlot(LandPlot plot);

    /**
     * 修改地块信息
     *
     * @param plot 地块信息
     */
    void modifyLandPlot(LandPlot plot);

    /**
     * 删除地块
     *
     * @param plotId 地块ID
     */
    void removeLandPlot(Long plotId);
}
