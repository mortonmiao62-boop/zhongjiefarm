package com.zhongjie.farm.service;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ShowcaseWeatherTest {
 @Test void optInOwnerOnlyAndAlwaysLabeled(){
  ShowcaseWeather service=new ShowcaseWeather();LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);
  ReflectionTestUtils.setField(service,"plots",plots);ReflectionTestUtils.setField(service,"farmers",farmers);
  assertNull(service.readings(1L,24));verifyNoInteractions(plots);
  ReflectionTestUtils.setField(service,"phone","fixture-showcase");LandPlot plot=new LandPlot();plot.setFarmerId(7L);plot.setPlotStatus(1);when(plots.selectById(1L)).thenReturn(plot);
  FarmerUser farmer=new FarmerUser();farmer.setPhone("another-account");when(farmers.selectById(7L)).thenReturn(farmer);assertNull(service.readings(1L,24));
  farmer.setPhone("fixture-showcase");java.util.List<SimWeather> rows=service.readings(1L,48);assertEquals(48,rows.size());assertEquals("simulated",rows.get(0).getDataSource());assertNotNull(rows.get(0).getRainfall());assertNotEquals(rows.get(0).getTemperature(),rows.get(6).getTemperature());assertFalse(WeatherEvidence.usable(rows.get(0),"temperature"));
  plot.setPlotStatus(0);assertNull(service.readings(1L,24));
 }
}
