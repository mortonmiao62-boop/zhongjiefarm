package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.CropType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 作物类型数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface CropTypeMapper {
    /**
     * 根据作物ID查询单条作物类型
     *
     * @param cropId 作物ID
     * @return 作物类型
     */
    CropType selectById(@Param("cropId") Long cropId);
    /**
     * 查询全部作物类型
     *
     * @return 作物类型列表
     */
    List<CropType> selectAll();
    /**
     * 根据作物名称分页条件查询作物类型
     *
     * @param cropName 作物名称
     * @return 作物类型列表
     */
    List<CropType> selectPage(@Param("cropName") String cropName);
    /**
     * 新增单条作物类型
     *
     * @param crop 作物类型
     * @return 影响行数
     */
    int insertOne(CropType crop);
    /**
     * 根据作物ID更新作物类型
     *
     * @param crop 作物类型
     * @return 影响行数
     */
    int updateById(CropType crop);
    /**
     * 根据作物ID删除作物类型
     *
     * @param cropId 作物ID
     * @return 影响行数
     */
    int deleteById(@Param("cropId") Long cropId);
}
