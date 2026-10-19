package com.zhongjie.farm.mapper;

import com.zhongjie.farm.entity.AdoptRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Date;
import java.util.List;

/**
 * 认养申请数据访问层 Mapper 接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Mapper
public interface AdoptRequestMapper {
    /**
     * 根据申请ID查询单条认养申请
     *
     * @param requestId 申请ID
     * @return 认养申请
     */
    AdoptRequest selectById(@Param("requestId") Long requestId);
    /**
     * 查询指定农户的认养申请列表
     *
     * @param farmerId 农户ID
     * @return 认养申请列表
     */
    List<AdoptRequest> selectByFarmerId(@Param("farmerId") Long farmerId);
    /**
     * 连表查询农户的认养申请详情
     *
     * @param farmerId 农户ID
     * @return 认养申请详情列表
     */
    List<AdoptRequest> selectByFarmerDetail(@Param("farmerId") Long farmerId);
    /**
     * 根据农户ID和申请状态分页条件查询认养申请
     *
     * @param farmerId 农户ID
     * @param status 申请状态
     * @return 认养申请列表
     */
    List<AdoptRequest> selectPage(@Param("farmerId") Long farmerId,
                                   @Param("status") Integer status);
    /**
     * 新增单条认养申请
     *
     * @param req 认养申请
     * @return 影响行数
     */
    int insertOne(AdoptRequest req);
    /**
     * 更新认养申请状态
     *
     * @param requestId 申请ID
     * @param status 申请状态
     * @param remark 处理备注
     * @param dealTime 处理时间
     * @return 影响行数
     */
    int updateStatus(@Param("requestId") Long requestId,
                     @Param("status") Integer status,
                     @Param("remark") String remark,
                     @Param("dealTime") Date dealTime);
}
