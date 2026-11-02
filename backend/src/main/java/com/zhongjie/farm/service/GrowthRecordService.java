package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.GrowthRecord;
import java.util.List;

/**
 * 生长记录业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface GrowthRecordService {

    /**
     * 新增生长记录
     *
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @param stage 生长阶段
     * @param description 描述
     * @param image 图片
     * @param operator 操作人
     */
    void add(Long plotId, Long cropId, String stage, String description, String image, String operator);
    void addAt(Long plotId, Long cropId, String stage, String description, String image, String operator, java.util.Date occurredAt);

    /**
     * 修改生长记录
     *
     * @param recordId 记录ID
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @param stage 生长阶段
     * @param description 描述
     * @param image 图片
     * @param operator 操作人
     */
    void modify(Long recordId, Long plotId, Long cropId, String stage, String description, String image, String operator);

    /**
     * 查询地块生长记录
     *
     * @param plotId 地块ID
     * @return 生长记录列表
     */
    List<GrowthRecord> byPlot(Long plotId);

    /**
     * 分页条件查询生长记录
     *
     * @param plotId 地块ID
     * @param stage 生长阶段
     * @return 生长记录列表
     */
    List<GrowthRecord> listPage(Long plotId, String stage);

    /**
     * 删除生长记录
     *
     * @param recordId 记录ID
     */
    void remove(Long recordId);
}
