package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.CropType;
import java.util.List;

/**
 * 作物类型业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface CropTypeService {

    /**
     * 根据ID查询作物类型
     *
     * @param cropId 作物类型ID
     * @return 作物类型信息
     */
    CropType fetchById(Long cropId);

    /**
     * 查询全部作物类型
     *
     * @return 作物类型列表
     */
    List<CropType> fetchAll();

    /**
     * 分页条件查询作物类型
     *
     * @param cropName 作物名称
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 作物类型列表
     */
    List<CropType> fetchPage(String cropName, int pageNum, int pageSize);

    /**
     * 新增作物类型
     *
     * @param crop 作物类型信息
     * @return 新增后的作物类型ID
     */
    Long saveCrop(CropType crop);

    /**
     * 修改作物类型信息
     *
     * @param crop 作物类型信息
     */
    void modifyCrop(CropType crop);

    /**
     * 删除作物类型
     *
     * @param cropId 作物类型ID
     */
    void removeCrop(Long cropId);
}
