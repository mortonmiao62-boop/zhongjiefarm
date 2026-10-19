package com.zhongjie.farm.service;

import com.zhongjie.farm.common.PageResult;
import com.zhongjie.farm.entity.WarnRecord;
import java.util.List;

/**
 * 预警记录业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface WarnRecordService {

    /**
     * 根据ID查询预警记录
     *
     * @param warnId 预警记录ID
     * @return 预警记录信息
     */
    WarnRecord fetchById(Long warnId);

    /**
     * 分页条件查询预警记录
     *
     * @param plotId 地块ID
     * @param warnKind 预警类型
     * @param dealFlag 处理标志
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @return 预警记录分页结果
     */
    PageResult<WarnRecord> fetchPage(Long plotId, String warnKind, Integer dealFlag, int pageNum, int pageSize);

    /**
     * 查询农户地块预警记录
     *
     * @param plotIdArr 地块ID数组
     * @return 预警记录列表
     */
    List<WarnRecord> fetchByFarmerPlots(List<Long> plotIdArr);

    /**
     * 统计未处理预警数量
     *
     * @param plotIdArr 地块ID数组
     * @return 未处理预警数量
     */
    int countUnhandled(List<Long> plotIdArr);

    /**
     * 完成预警处理
     *
     * @param warnId 预警记录ID
     */
    void finishWarn(Long warnId);

    /**
     * 农户确认预警
     *
     * @param warnId 预警记录ID
     */
    void farmerAck(Long warnId);
}
