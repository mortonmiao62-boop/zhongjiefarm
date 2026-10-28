package com.zhongjie.farm.task;
import com.zhongjie.farm.entity.*;
import com.zhongjie.farm.mapper.*;
import com.zhongjie.farm.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeatherSimTaskTest {
    WeatherSimTask task=new WeatherSimTask();
    RealWeatherService.FetchResult reference(){RealWeatherService.WeatherNow now=new RealWeatherService.WeatherNow();now.temp=new BigDecimal("20.35");now.observedAt=new Date();now.location="泰安";return new RealWeatherService.FetchResult(now,"");}
    CropType crop(){CropType crop=new CropType();crop.setCropId(4L);crop.setTempMin(new BigDecimal("10"));crop.setTempMax(new BigDecimal("30"));crop.setHumidityMin(new BigDecimal("40"));crop.setHumidityMax(new BigDecimal("80"));crop.setDroughtThreshold(new BigDecimal("3"));return crop;}
    @Test void unavailableIsAGapAndWeatherValuesAreNotPerturbed() throws Exception {
        SimWeather gap=task.collect(1L,new RealWeatherService.FetchResult(null,"接口不可用"),false);assertEquals("unavailable",gap.getDataSource());assertNull(gap.getTemperature());assertNull(gap.getRainfall());
        SimWeather actual=task.collect(1L,reference(),false);assertEquals(new BigDecimal("20.35"),actual.getTemperature());assertNull(actual.getHumidity());assertNull(actual.getLightVal());assertNull(actual.getRainfall());assertTrue(actual.getSourceInfo().contains("weather_api"));
    }
    @Test void noRainAndSimulatedValuesCannotProduceDroughtOrRealWarnings() throws Exception {
        SimWeather actual=task.collect(1L,reference(),false);actual.setRainfall(BigDecimal.ZERO);assertTrue(task.checkWarn(actual,crop()).isEmpty());
        SimWeather demo=task.collect(1L,new RealWeatherService.FetchResult(null,"测试"),true);demo.setTemperature(new BigDecimal("40"));assertEquals("simulated",demo.getDataSource());assertTrue(task.checkWarn(demo,crop()).isEmpty());
    }
    @Test void onlyFreshTimeVerifiedMetricsCanTriggerReferenceAlerts() throws Exception {
        RealWeatherService.FetchResult result=reference();result.weather.temp=new BigDecimal("40");SimWeather actual=task.collect(1L,result,false);
        assertEquals(1,task.checkWarn(actual,crop()).size());assertTrue(task.checkWarn(actual,crop()).get(0).getWarnKind().endsWith("（参考）"));
        actual.setSimTime(new Date(System.currentTimeMillis()-4*3600000L));assertTrue(task.checkWarn(actual,crop()).isEmpty());
        result.weather.observedAt=null;assertTrue(task.checkWarn(task.collect(1L,result,false),crop()).isEmpty());
    }
    @Test void repeatedObservationIsNotInsertedAgainAndHistoryIsNeverDeleted() throws Exception {
        LandPlotMapper plots=mock(LandPlotMapper.class);SimWeatherMapper weather=mock(SimWeatherMapper.class);RealWeatherService api=mock(RealWeatherService.class);WeatherSchema schema=mock(WeatherSchema.class);CropTypeMapper crops=mock(CropTypeMapper.class);WarnRecordMapper warnings=mock(WarnRecordMapper.class);
        LandPlot plot=new LandPlot();plot.setPlotId(1L);plot.setCropId(4L);plot.setPlotLat(new BigDecimal("36"));plot.setPlotLng(new BigDecimal("117"));when(plots.selectActivePlots()).thenReturn(Collections.singletonList(plot));
        RealWeatherService.FetchResult response=reference();when(api.fetch(anyString())).thenReturn(response);when(crops.selectById(4L)).thenReturn(crop());
        ReflectionTestUtils.setField(task,"landPlotMapper",plots);ReflectionTestUtils.setField(task,"simWeatherMapper",weather);ReflectionTestUtils.setField(task,"realWeather",api);ReflectionTestUtils.setField(task,"schema",schema);ReflectionTestUtils.setField(task,"cropTypeMapper",crops);ReflectionTestUtils.setField(task,"warnRecordMapper",warnings);
        when(weather.selectLatestByPlot(1L)).thenReturn(null,task.collect(1L,response,false));task.hourlySimulate();task.hourlySimulate();verify(weather,times(1)).insertOne(any());verify(weather,never()).deleteAll();verifyNoInteractions(warnings);
    }
}
