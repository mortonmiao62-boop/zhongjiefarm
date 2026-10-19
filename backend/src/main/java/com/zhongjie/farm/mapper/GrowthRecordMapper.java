package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.GrowthRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 生长记录数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface GrowthRecordMapper {
    /**
     * 新增单条生长记录
     *
     * @param record 生长记录
     * @return 影响行数
     */
    int insertOne(GrowthRecord record);
    /**
     * 查询指定地块的生长记录列表
     *
     * @param plotId 地块ID
     * @return 生长记录列表
     */
    List<GrowthRecord> selectByPlotId(@Param("plotId") Long plotId);
    /**
     * 根据地块ID和生长阶段分页条件查询生长记录
     *
     * @param plotId 地块ID
     * @param stage 生长阶段
     * @return 生长记录列表
     */
    List<GrowthRecord> selectPage(@Param("plotId") Long plotId,
                                  @Param("stage") String stage);
    /**
     * 根据记录ID更新生长记录
     *
     * @param record 生长记录
     * @return 影响行数
     */
    int updateById(GrowthRecord record);
    /**
     * 根据记录ID删除生长记录
     *
     * @param recordId 记录ID
     * @return 影响行数
     */
    int deleteById(@Param("recordId") Long recordId);
}
