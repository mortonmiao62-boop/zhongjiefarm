package com.zhongjie.farm.service;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ShowcaseWeatherTest {
 @Test void prepareAcceptsSeasonalNamesAndDoesNotDuplicatePlots(){
  ShowcaseWeather service=new ShowcaseWeather();LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);CropTypeMapper crops=mock(CropTypeMapper.class);
  ReflectionTestUtils.setField(service,"plots",plots);ReflectionTestUtils.setField(service,"farmers",farmers);ReflectionTestUtils.setField(service,"crops",crops);ReflectionTestUtils.setField(service,"phone","showcase-fixture");
  FarmerUser owner=new FarmerUser();owner.setFarmerId(7L);owner.setPhone("showcase-fixture");
  java.util.List<LandPlot> saved=new java.util.ArrayList<>();when(plots.selectByFarmerId(7L)).thenAnswer(i->new java.util.ArrayList<>(saved));doAnswer(i->{saved.add(i.getArgument(0));return 1;}).when(plots).insertOne(any());
  java.util.List<CropType> catalog=new java.util.ArrayList<>();long id=1;for(String name:java.util.Arrays.asList("西红柿","冬小麦","夏玉米")){CropType crop=new CropType();crop.setCropId(id++);crop.setCropName(name);catalog.add(crop);}when(crops.selectAll()).thenReturn(catalog);
  service.prepare(owner);service.prepare(owner);assertEquals(4,saved.size());verify(plots,times(4)).insertOne(any());assertEquals(3,saved.stream().filter(p->Integer.valueOf(1).equals(p.getPlotStatus())).count());
 }
 @Test void absentCropCatalogDoesNotPreventPreparation(){
  ShowcaseWeather service=new ShowcaseWeather();LandPlotMapper plots=mock(LandPlotMapper.class);FarmerUserMapper farmers=mock(FarmerUserMapper.class);CropTypeMapper crops=mock(CropTypeMapper.class);
  ReflectionTestUtils.setField(service,"plots",plots);ReflectionTestUtils.setField(service,"farmers",farmers);ReflectionTestUtils.setField(service,"crops",crops);ReflectionTestUtils.setField(service,"phone","showcase-fixture");when(plots.selectByFarmerId(7L)).thenReturn(java.util.Collections.emptyList());when(crops.selectAll()).thenReturn(java.util.Collections.emptyList());FarmerUser owner=new FarmerUser();owner.setFarmerId(7L);owner.setPhone("showcase-fixture");assertDoesNotThrow(()->service.prepare(owner));
 }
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
