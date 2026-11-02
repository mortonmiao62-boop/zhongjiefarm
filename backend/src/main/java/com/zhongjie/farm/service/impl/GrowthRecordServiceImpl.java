package com.zhongjie.farm.service.impl;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.GrowthRecord;
import com.zhongjie.farm.mapper.GrowthRecordMapper;
import com.zhongjie.farm.service.GrowthRecordService;
import com.zhongjie.farm.service.GrowthRecordSchema;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.Date;
import java.util.List;

/**
 * 生长记录业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class GrowthRecordServiceImpl implements GrowthRecordService {

    /** 生长记录数据访问层 */
    @Resource private GrowthRecordMapper growthRecordMapper;
    @Resource private GrowthRecordSchema schema;

    /**
     * 新增生长记录
     *
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @param stage 生长阶段
     * @param description 描述
     * @param image 图片地址
     * @param operator 操作人
     */
    @Override
    public void add(Long plotId, Long cropId, String stage, String description, String image, String operator) {
        addAt(plotId,cropId,stage,description,image,operator,new Date());
    }
    @Override
    public void addAt(Long plotId, Long cropId, String stage, String description, String image, String operator, Date occurredAt) {
        if (plotId == null) throw BizException.wrongParam("请选择地块");
        if (stage == null || stage.isEmpty()) throw BizException.wrongParam("请选择生长阶段");
        if(description!=null && description.length()>300)schema.ensureLongDescriptions();
        GrowthRecord g = new GrowthRecord();
        g.setPlotId(plotId);
        g.setCropId(cropId);
        g.setStage(stage);
        g.setRecordTime(occurredAt);
        g.setDescription(description);
        g.setImage(image);
        g.setOperator(operator != null && !operator.isEmpty() ? operator : "管理员");
        growthRecordMapper.insertOne(g);
    }

    /**
     * 查询指定地块的生长记录列表
     *
     * @param plotId 地块ID
     * @return 生长记录列表
     */
    @Override
    public List<GrowthRecord> byPlot(Long plotId) {
        return growthRecordMapper.selectByPlotId(plotId);
    }

    /**
     * 分页查询生长记录列表
     *
     * @param plotId 地块ID
     * @param stage 生长阶段
     * @return 生长记录列表
     */
    @Override
    public List<GrowthRecord> listPage(Long plotId, String stage) {
        return growthRecordMapper.selectPage(plotId, stage);
    }

    /**
     * 修改生长记录
     *
     * @param recordId 记录ID
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @param stage 生长阶段
     * @param description 描述
     * @param image 图片地址
     * @param operator 操作人
     */
    @Override
    public void modify(Long recordId, Long plotId, Long cropId, String stage, String description, String image, String operator) {
        if (recordId == null) throw BizException.wrongParam("缺少记录ID");
        if (plotId == null) throw BizException.wrongParam("请选择地块");
        if (stage == null || stage.isEmpty()) throw BizException.wrongParam("请选择生长阶段");
        if(description!=null && description.length()>300)schema.ensureLongDescriptions();
        GrowthRecord g = new GrowthRecord();
        g.setRecordId(recordId);
        g.setPlotId(plotId);
        g.setCropId(cropId);
        g.setStage(stage);
        g.setDescription(description);
        g.setImage(image);
        g.setOperator(operator != null && !operator.isEmpty() ? operator : "管理员");
        growthRecordMapper.updateById(g);
    }

    /**
     * 删除生长记录
     *
     * @param recordId 记录ID
     */
    @Override
    public void remove(Long recordId) {
        growthRecordMapper.deleteById(recordId);
    }
}
