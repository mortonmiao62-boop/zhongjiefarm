package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.common.LoginInterceptor;
import com.zhongjie.farm.service.AdminScreenService;
import com.zhongjie.farm.service.AdminAlertService;
import com.zhongjie.farm.service.AdminFieldDetailService;
import com.zhongjie.farm.entity.AdminInfo;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.Collections;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminScreenControllerTest {
    @Test void onlyAdministratorCanReadDashboardData() throws Exception {
        AdminScreenController controller=new AdminScreenController();AdminScreenService service=mock(AdminScreenService.class);
        ReflectionTestUtils.setField(controller,"screen",service);when(service.snapshot("all","")).thenReturn(Collections.singletonMap("updatedAt",1L));
        MockMvc mvc=MockMvcBuilders.standaloneSetup(controller).addInterceptors(new LoginInterceptor()).build();
        mvc.perform(get("/web/admin/screen")).andExpect(status().isUnauthorized());
        mvc.perform(get("/web/admin/screen").sessionAttr("farmerUser",new Object())).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
        mvc.perform(get("/web/admin/screen").sessionAttr("webAdmin",new Object())).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$.farmData.updatedAt").value(1));
        verify(service).snapshot("all","");
    }
    @Test void administratorRoutesSeparateManagementAndDashboard() throws Exception {
        MockMvc mvc=MockMvcBuilders.standaloneSetup(new AdminPageController()).build();
        mvc.perform(get("/admin/index")).andExpect(redirectedUrl("/admin/plots"));
        mvc.perform(get("/admin/plots")).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(get("/admin/overview")).andExpect(redirectedUrl("/admin/login"));
        mvc.perform(get("/admin/overview").sessionAttr("webAdmin",new Object())).andExpect(redirectedUrl("/ai/admin-screen.html"));
    }
    @Test void fieldDetailsAndFollowupWritesRequireAdministratorAndUseSessionIdentity() throws Exception {
        AdminScreenController controller=new AdminScreenController();AdminFieldDetailService fields=mock(AdminFieldDetailService.class);AdminAlertService alerts=mock(AdminAlertService.class);
        ReflectionTestUtils.setField(controller,"fields",fields);ReflectionTestUtils.setField(controller,"followUps",alerts);
        when(fields.detail(1)).thenReturn(Collections.singletonMap("plotId",1L));when(alerts.history(1)).thenReturn(Collections.singletonMap("version",0L));
        when(alerts.update(eq(1L),any(),any())).thenReturn(Collections.singletonMap("version",1L));
        MockMvc mvc=MockMvcBuilders.standaloneSetup(controller).addInterceptors(new LoginInterceptor()).build();
        mvc.perform(get("/web/admin/fields/1").sessionAttr("farmerUser",new Object())).andExpect(status().isUnauthorized());
        mvc.perform(get("/web/admin/alerts/1/followups")).andExpect(status().isUnauthorized());
        mvc.perform(post("/web/admin/alerts/1/followups").contentType("application/json").content("{\"state\":\"processed\",\"note\":\"测试\",\"expectedVersion\":0}").sessionAttr("farmerUser",new Object())).andExpect(status().isUnauthorized());
        verifyNoInteractions(fields,alerts);
        AdminInfo admin=new AdminInfo();admin.setAdminId(9L);admin.setAdminName("真实会话管理员");
        mvc.perform(get("/web/admin/fields/1").sessionAttr("webAdmin",admin)).andExpect(status().isOk()).andExpect(jsonPath("$.farmData.plotId").value(1));
        mvc.perform(post("/web/admin/alerts/1/followups").sessionAttr("webAdmin",admin).contentType("application/json").content("{\"state\":\"contacted\",\"note\":\"已核实\",\"expectedVersion\":0,\"adminId\":666}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.farmData.version").value(1));
        verify(alerts).update(eq(1L),argThat(r->"contacted".equals(r.state)&&r.expectedVersion==0),same(admin));
    }
}
