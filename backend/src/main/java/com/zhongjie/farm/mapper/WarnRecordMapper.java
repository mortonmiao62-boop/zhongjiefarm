package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.WarnRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Date;
import java.util.List;

/**
 * 预警记录数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface WarnRecordMapper {
    /**
     * 根据预警ID查询单条预警记录
     *
     * @param warnId 预警ID
     * @return 预警记录
     */
    WarnRecord selectById(@Param("warnId") Long warnId);
    /**
     * 根据地块ID、预警类型和处理状态分页条件查询预警记录
     *
     * @param plotId 地块ID
     * @param warnKind 预警类型
     * @param dealFlag 处理状态
     * @return 预警记录列表
     */
    List<WarnRecord> selectPage(@Param("plotId") Long plotId,
                                @Param("warnKind") String warnKind,
                                @Param("dealFlag") Integer dealFlag);
    /**
     * 查询指定地块列表的预警记录
     *
     * @param plotIdArr 地块ID列表
     * @return 预警记录列表
     */
    List<WarnRecord> selectByPlotIds(@Param("plotIdArr") List<Long> plotIdArr);
    /**
     * 统计指定地块列表的未处理预警数量
     *
     * @param plotIdArr 地块ID列表
     * @return 未处理预警数量
     */
    int selectUnhandledCount(@Param("plotIdArr") List<Long> plotIdArr);
    /**
     * 农户确认预警
     *
     * @param warnId 预警ID
     * @param ack 确认状态
     * @return 影响行数
     */
    int ackByFarmer(@Param("warnId") Long warnId, @Param("ack") Integer ack);
    /**
     * 统计同一地块同一预警类型下未解除（deal_flag != 3）的记录数，用于查重
     */
    int countActiveByPlotKind(@Param("plotId") Long plotId, @Param("warnKind") String warnKind);
    /**
     * 新增单条预警记录
     *
     * @param record 预警记录
     * @return 影响行数
     */
    int insertOne(WarnRecord record);
    /**
     * 批量新增预警记录
     *
     * @param list 预警记录列表
     * @return 影响行数
     */
    int insertBatch(@Param("list") List<WarnRecord> list);
    /**
     * 更新预警处理状态
     *
     * @param warnId 预警ID
     * @param dealFlag 处理状态
     * @param dealTime 处理时间
     * @param remark 处理备注
     * @return 影响行数
     */
    int updateDealFlag(@Param("warnId") Long warnId,
                       @Param("dealFlag") Integer dealFlag,
                       @Param("dealTime") Date dealTime,
                       @Param("remark") String remark);
}
