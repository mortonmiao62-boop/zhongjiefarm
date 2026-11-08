package com.zhongjie.farm.service;
import com.zhongjie.farm.common.BizException;
import com.zhongjie.farm.entity.LandPlot;
import com.zhongjie.farm.mapper.*;
import com.zhongjie.farm.service.impl.LandPlotServiceImpl;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class LandPlotDeletionTest {
 JdbcTemplate jdbc;LandPlotServiceImpl service;LandPlotMapper plots;FarmerUserMapper farmers;TransactionTemplate tx;
 @BeforeEach void setup(){
  DriverManagerDataSource source=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");jdbc=new JdbcTemplate(source);tx=new TransactionTemplate(new DataSourceTransactionManager(source));
  jdbc.execute("CREATE TABLE land_plot(plot_id BIGINT PRIMARY KEY)");jdbc.execute("CREATE TABLE sim_weather(weather_id BIGINT PRIMARY KEY,plot_id BIGINT REFERENCES land_plot(plot_id))");jdbc.execute("CREATE TABLE warn_record(warn_id BIGINT PRIMARY KEY,plot_id BIGINT REFERENCES land_plot(plot_id),weather_id BIGINT REFERENCES sim_weather(weather_id))");
  jdbc.execute("CREATE TABLE admin_warn_followup(id BIGINT PRIMARY KEY,warn_id BIGINT REFERENCES warn_record(warn_id))");jdbc.execute("CREATE TABLE service_order(order_id BIGINT PRIMARY KEY,plot_id BIGINT REFERENCES land_plot(plot_id))");jdbc.execute("CREATE TABLE service_flow(id BIGINT PRIMARY KEY,order_id BIGINT REFERENCES service_order(order_id))");jdbc.execute("CREATE TABLE growth_record(id BIGINT PRIMARY KEY,plot_id BIGINT REFERENCES land_plot(plot_id))");jdbc.execute("CREATE TABLE ai_agent_run(id VARCHAR(36),payload TEXT,status VARCHAR(30))");
  jdbc.update("INSERT INTO land_plot VALUES(1),(2)");jdbc.update("INSERT INTO sim_weather VALUES(1,1),(2,2)");jdbc.update("INSERT INTO warn_record VALUES(1,1,1),(2,2,2)");jdbc.update("INSERT INTO admin_warn_followup VALUES(1,1),(2,2)");jdbc.update("INSERT INTO service_order VALUES(1,1),(2,2)");jdbc.update("INSERT INTO service_flow VALUES(1,1),(2,2)");jdbc.update("INSERT INTO growth_record VALUES(1,1),(2,2)");jdbc.update("INSERT INTO ai_agent_run VALUES('one','{\"plotId\":1}','completed'),('two','{\"plotId\":2}','completed')");
  plots=mock(LandPlotMapper.class);farmers=mock(FarmerUserMapper.class);service=new LandPlotServiceImpl();ReflectionTestUtils.setField(service,"landPlotMapper",plots);ReflectionTestUtils.setField(service,"farmerUserMapper",farmers);ReflectionTestUtils.setField(service,"jdbc",jdbc);
  LandPlot plot=new LandPlot();plot.setPlotId(1L);plot.setFarmerId(0L);when(plots.selectById(1L)).thenReturn(plot);doAnswer(i->{jdbc.update("DELETE FROM land_plot WHERE plot_id=?",(Long)i.getArgument(0));return 1;}).when(plots).deleteById(anyLong());
 }
 @Test void orphanCanBeDeletedWithLinkedRowsWithoutRemovingAnotherFieldsHistory(){
  tx.execute(status->{service.removeLandPlot(1L);return null;});
  for(String table:Arrays.asList("land_plot","sim_weather","warn_record","admin_warn_followup","service_order","service_flow","growth_record","ai_agent_run"))assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM "+table,Integer.class),table);
  verifyNoInteractions(farmers);
 }
 @Test void runningAnalysisBlocksDeletionBeforeAnyChildIsRemoved(){
  jdbc.update("UPDATE ai_agent_run SET status='running' WHERE id='one'");
  assertThrows(BizException.class,()->tx.execute(status->{service.removeLandPlot(1L);return null;}));
  assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM land_plot",Integer.class));assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM growth_record",Integer.class));verify(plots,never()).deleteById(anyLong());
 }
}
