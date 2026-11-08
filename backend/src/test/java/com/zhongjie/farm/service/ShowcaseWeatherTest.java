package com.zhongjie.farm.service;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ShowcaseWeatherTest {
 private ShowcaseWeather service(LandPlotMapper plots,FarmerUserMapper farmers){ShowcaseWeather service=new ShowcaseWeather();ReflectionTestUtils.setField(service,"plots",plots);ReflectionTestUtils.setField(service,"farmers",farmers);ReflectionTestUtils.setField(service,"phone","showcase-fixture");return service;}
 @Test void loginNeverAddsMissingCropsOrRestoresDeletedPlots(){
  LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);ShowcaseWeather service=service(plots,farmers);
  FarmerUser owner=new FarmerUser();owner.setFarmerId(7L);owner.setPhone("showcase-fixture");
  LandPlot tomato=new LandPlot();tomato.setCropId(4L);tomato.setPlotStatus(1);
  when(plots.selectByFarmerId(7L)).thenReturn(Collections.singletonList(tomato),Collections.emptyList());
  service.prepare(owner);assertEquals(1,owner.getPlotCount());service.prepare(owner);assertEquals(0,owner.getPlotCount());
  verify(plots,never()).insertOne(any());verify(farmers).updatePlotCount(7L,1);verify(farmers).updatePlotCount(7L,0);
 }
 @Test void everyShowcaseFieldHasItsOwnStableSeriesAndHistoricalRainDoesNotMoveWithWindowSize(){
  LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);ShowcaseWeather service=service(plots,farmers);
  FarmerUser owner=new FarmerUser();owner.setFarmerId(7L);owner.setPhone("showcase-fixture");when(farmers.selectById(7L)).thenReturn(owner);
  LandPlot plot=new LandPlot();plot.setFarmerId(7L);plot.setPlotStatus(1);when(plots.selectById(anyLong())).thenReturn(plot);
  List<SimWeather> first=service.readings(1L,24), second=service.readings(2L,24), longer=service.readings(1L,48);
  assertNotEquals(first.get(0).getTemperature(),second.get(0).getTemperature());assertNotEquals(first.get(0).getHumidity(),second.get(0).getHumidity());
  for(int i=0;i<24;i++){assertEquals(1L,first.get(i).getPlotId());assertEquals(first.get(i).getTemperature(),longer.get(i).getTemperature());assertEquals(first.get(i).getRainfall(),longer.get(i).getRainfall());assertFalse(WeatherEvidence.usable(first.get(i),"temperature"));assertEquals("simulated",first.get(i).getDataSource());}
  int localHour=first.get(0).getSimTime().toInstant().atZone(java.time.ZoneId.of("Asia/Shanghai")).getHour();if(localHour<6||localHour>=18)assertEquals(0,first.get(0).getLightVal());
 }
 @Test void anotherAccountNeverReceivesShowcaseData(){
  LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);ShowcaseWeather service=service(plots,farmers);
  LandPlot plot=new LandPlot();plot.setFarmerId(8L);when(plots.selectById(1L)).thenReturn(plot);FarmerUser owner=new FarmerUser();owner.setPhone("ordinary-user");when(farmers.selectById(8L)).thenReturn(owner);assertNull(service.readings(1L,24));
 }
}
