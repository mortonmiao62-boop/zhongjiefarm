package com.zhongjie.farm.controller.web;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.service.LandPlotService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class AdminManagementTest {
 @Test void dashboardUsesPublicAssetRedirectAfterAdminCheck() throws Exception {
  org.springframework.test.web.servlet.MockMvc mvc=MockMvcBuilders.standaloneSetup(new AdminPageController()).build();
  mvc.perform(get("/admin/overview")).andExpect(redirectedUrl("/admin/login"));
  MockHttpSession session=new MockHttpSession();session.setAttribute("webAdmin",new AdminInfo());
  mvc.perform(get("/admin/overview").session(session)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/ai/admin-screen.html"));
 }
 @Test void administratorCannotCreateReassignOrChangeCropButCanCorrectCoordinates(){
  WebLandPlotController controller=new WebLandPlotController();LandPlotService plots=mock(LandPlotService.class);ReflectionTestUtils.setField(controller,"landPlotService",plots);
  assertThrows(BizException.class,()->controller.add(new LandPlot()));verifyNoInteractions(plots);
  LandPlot old=new LandPlot();old.setPlotId(1L);old.setFarmerId(7L);old.setCropId(4L);old.setPlotCode("番茄田");old.setPlotStatus(1);old.setPlotArea(BigDecimal.ONE);when(plots.fetchById(1L)).thenReturn(old);
  LandPlot update=new LandPlot();update.setPlotId(1L);update.setFarmerId(8L);assertThrows(BizException.class,()->controller.modify(update));
  update.setFarmerId(null);update.setCropId(2L);assertThrows(BizException.class,()->controller.modify(update));update.setCropId(null);
  update.setPlotLng(new BigDecimal("181"));update.setPlotLat(new BigDecimal("36"));assertThrows(BizException.class,()->controller.modify(update));
  update.setPlotLng(new BigDecimal("119"));controller.modify(update);
  verify(plots).modifyLandPlot(argThat(p->p.getFarmerId().equals(7L)&&p.getCropId().equals(4L)&&p.getPlotCode().equals("番茄田")));
 }
}
