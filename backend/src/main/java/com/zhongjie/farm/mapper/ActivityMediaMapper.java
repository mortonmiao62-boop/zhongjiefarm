package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.ActivityMedia;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/**
 * 活动媒体数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface ActivityMediaMapper {
    /**
     * 新增单条活动媒体
     *
     * @param media 活动媒体
     * @return 影响行数
     */
    int insertOne(ActivityMedia media);
    /**
     * 查询指定活动的媒体列表
     *
     * @param activityId 活动ID
     * @return 活动媒体列表
     */
    List<ActivityMedia> selectByActivityId(@Param("activityId") Long activityId);
    /**
     * 根据媒体ID删除活动媒体
     *
     * @param mediaId 媒体ID
     * @return 影响行数
     */
    int deleteById(@Param("mediaId") Long mediaId);
}
