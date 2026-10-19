package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.AdoptRequest;
import java.util.List;

/**
 * 认养申请业务层接口
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public interface AdoptRequestService {

    /**
     * 查询我的认养申请
     *
     * @param farmerId 农户ID
     * @return 认养申请列表
     */
    List<AdoptRequest> myRequests(Long farmerId);

    /**
     * 查询待审批申请
     *
     * @return 待审批申请列表
     */
    List<AdoptRequest> pendingList();

    /**
     * 提交认养申请
     *
     * @param farmerId 农户ID
     * @param plotId 地块ID
     * @param cropId 作物类型ID
     * @return 申请ID
     */
    Long submit(Long farmerId, Long plotId, Long cropId);

    /**
     * 审批通过
     *
     * @param requestId 申请ID
     */
    void approve(Long requestId);

    /**
     * 审批拒绝
     *
     * @param requestId 申请ID
     * @param remark 审批备注
     */
    void reject(Long requestId, String remark);
}
