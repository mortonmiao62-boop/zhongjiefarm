package com.zhongjie.farm.service.impl;

import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.CropType;
import com.zhongjie.farm.mapper.CropTypeMapper;
import com.zhongjie.farm.service.CropTypeService;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.List;

/**
 * 作物类型业务层实现类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Service
public class CropTypeServiceImpl implements CropTypeService {

    /** 作物类型数据访问层 */
    @Resource private CropTypeMapper cropTypeMapper;

    /**
     * 根据主键查询作物类型信息
     *
     * @param id 作物类型ID
     * @return 作物类型信息
     */
    @Override
    public CropType fetchById(Long id) {
        CropType c = cropTypeMapper.selectById(id);
        if (c == null) throw BizException.notFound("作物");
        return c;
    }

    /**
     * 查询全部作物类型列表
     *
     * @return 作物类型列表
     */
    @Override public List<CropType> fetchAll() { return cropTypeMapper.selectAll(); }

    /**
     * 分页查询作物类型列表
     *
     * @param kw 关键字
     * @param pn 页码
     * @param ps 每页条数
     * @return 作物类型列表
     */
    @Override
    public List<CropType> fetchPage(String kw, int pn, int ps) {
        PageHelper.startPage(pn, ps);
        return new PageInfo<>(cropTypeMapper.selectPage(kw)).getList();
    }

    /**
     * 新增作物类型
     *
     * @param c 作物类型信息
     * @return 新增后的作物类型ID
     */
    @Override
    public Long saveCrop(CropType c) {
        validate(c);
        cropTypeMapper.insertOne(c);
        return c.getCropId();
    }

    /**
     * 修改作物类型信息
     *
     * @param c 作物类型信息
     */
    @Override
    public void modifyCrop(CropType c) {
        CropType old = fetchById(c.getCropId());
        if (c.getTempMin() == null) c.setTempMin(old.getTempMin());
        if (c.getTempMax() == null) c.setTempMax(old.getTempMax());
        if (c.getHumidityMin() == null) c.setHumidityMin(old.getHumidityMin());
        if (c.getHumidityMax() == null) c.setHumidityMax(old.getHumidityMax());
        validate(c);
        cropTypeMapper.updateById(c);
    }

    /**
     * 删除作物类型
     *
     * @param id 作物类型ID
     */
    @Override
    public void removeCrop(Long id) { cropTypeMapper.deleteById(id); }

    /**
     * 校验作物类型参数合法性
     *
     * @param c 作物类型信息
     */
    private void validate(CropType c) {
        BigDecimal min10 = new BigDecimal("-10"), max40 = new BigDecimal("40");
        if (c.getTempMin().compareTo(min10) < 0 || c.getTempMax().compareTo(max40) > 0)
            throw BizException.wrongParam("温度范围须在-10~40℃");
        if (c.getTempMax().compareTo(c.getTempMin()) <= 0) throw BizException.wrongParam("最高温须大于最低温");

        if (c.getHumidityMin().compareTo(BigDecimal.ZERO) < 0 || c.getHumidityMax().compareTo(new BigDecimal("100")) > 0)
            throw BizException.wrongParam("湿度范围须在0~100%");
        if (c.getHumidityMax().compareTo(c.getHumidityMin()) <= 0) throw BizException.wrongParam("最高湿度须大于最低湿度");

        if (c.getGrowthDays() != null && c.getGrowthDays() < 1) throw BizException.wrongParam("生长周期需大于0");
        if (c.getDroughtThreshold() != null && c.getFloodThreshold() != null
                && c.getDroughtThreshold().compareTo(c.getFloodThreshold()) >= 0)
            throw BizException.wrongParam("干旱阈值须小于洪涝阈值");
        if (c.getLightMax() != null && c.getLightMin() != null && c.getLightMax() <= c.getLightMin())
            throw BizException.wrongParam("光照上限须大于下限");
    }
}
