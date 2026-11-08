package com.zhongjie.farm.service;

import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.ServiceOrder;
import com.zhongjie.farm.mapper.ServiceOrderMapper;
import com.zhongjie.farm.service.impl.ServiceOrderServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServiceOrderServiceTest {
    @Test void assistanceNeedsActualReplyAndCannotCompleteBeforeBeingAcceptedOrReopenAfterward() {
        ServiceOrderMapper mapper=mock(ServiceOrderMapper.class);
        ServiceOrderServiceImpl service=new ServiceOrderServiceImpl();ReflectionTestUtils.setField(service,"serviceOrderMapper",mapper);
        ServiceOrder order=new ServiceOrder();order.setOrderId(1L);order.setOrderStatus(0);order.setServiceType("人工协助");when(mapper.selectById(1L)).thenReturn(order);
        assertThrows(BizException.class,()->service.process(1L,2,"直接结束"));
        assertThrows(BizException.class,()->service.process(1L,1,""));
        verify(mapper,never()).updateStatus(any(),any(),any(),any());
        service.process(1L,1,"已阅读，请补充症状照片");
        verify(mapper).updateStatus(eq(1L),eq(1),eq("已阅读，请补充症状照片"),any());
        order.setOrderStatus(1);service.process(1L,2,"已提供核实建议，请继续记录变化");
        order.setOrderStatus(2);assertThrows(BizException.class,()->service.process(1L,1,"重新处理中"));
        service.process(1L,2,"网络重试");
        verify(mapper,times(2)).updateStatus(any(),any(),any(),any());
    }
}
