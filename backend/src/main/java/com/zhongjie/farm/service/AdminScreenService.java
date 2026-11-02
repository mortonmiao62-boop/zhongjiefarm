package com.zhongjie.farm.service;

import com.zhongjie.farm.entity.SimWeather;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.*;

/** Dashboard projections. No estimates are substituted for absent observations. */
@Service
public class AdminScreenService {
    @Resource private JdbcTemplate jdbc;
    @Resource private WeatherSchema schema;
    @Resource private ShowcaseWeather showcase;
    @Resource private AdminAlertService followUps;

    public Map<String,Object> snapshot() {
        return snapshot("all", "");
    }

    public Map<String,Object> snapshot(String crop,String query) {
        schema.ensure();
        AdminScreenScope scope=new AdminScreenScope(crop,query);
        long now=System.currentTimeMillis();
        Map<String,Object> stats=jdbc.queryForObject("SELECT COUNT(*) total, COALESCE(SUM(p.plot_area),0) area, COALESCE(SUM(CASE WHEN p.plot_status=1 THEN 1 ELSE 0 END),0) planted, COALESCE(SUM(CASE WHEN p.plot_status=0 THEN 1 ELSE 0 END),0) fallow FROM land_plot p LEFT JOIN crop_type c ON c.crop_id=p.crop_id WHERE "+scope.sql,
            (r,n)->map("plots",r.getLong("total"),"area",r.getBigDecimal("area"),"planted",r.getLong("planted"),"fallow",r.getLong("fallow")),scope.args());
        stats.put("farmers",jdbc.queryForObject("SELECT COUNT(*) FROM farmer_user",Long.class));
        stats.put("pendingOrders",jdbc.queryForObject("SELECT COUNT(*) FROM service_order WHERE order_status IN (0,1)",Long.class));
        List<Map<String,Object>> fields=jdbc.query("SELECT p.plot_id,p.plot_code,p.plot_area,p.plot_status,p.crop_id,p.farmer_id,p.soil_type,c.crop_name,w.weather_id,w.sim_time,w.temperature,w.humidity,w.light_val,w.rainfall,w.data_source,w.source_info FROM land_plot p LEFT JOIN crop_type c ON c.crop_id=p.crop_id LEFT JOIN sim_weather w ON w.weather_id=(SELECT sw.weather_id FROM sim_weather sw WHERE sw.plot_id=p.plot_id ORDER BY sw.create_time DESC,sw.weather_id DESC LIMIT 1) WHERE "+scope.sql+" ORDER BY p.plot_status DESC,p.plot_id LIMIT 300",(r,n)->{
            Long id=r.getLong("plot_id");
            Map<String,Object> field=map("id",id,"name",r.getString("plot_code"),"area",r.getBigDecimal("plot_area"),"status",r.getInt("plot_status"),"cropId",r.getObject("crop_id"),"cropName",r.getString("crop_name"),"soil",r.getString("soil_type"),"assigned",r.getLong("farmer_id")>0);
            SimWeather reading=r.getObject("weather_id")==null?null:reading(r);
            List<SimWeather> demo=showcase.readings(id,1);
            if(demo!=null&&!demo.isEmpty())reading=demo.get(0);
            field.put("environment",reading==null?null:environment(reading));return field;
        },scope.args());
        List<Map<String,Object>> crops=jdbc.query("SELECT COALESCE(c.crop_name,'未登记') name,COUNT(*) plots,COALESCE(SUM(p.plot_area),0) area FROM land_plot p LEFT JOIN crop_type c ON c.crop_id=p.crop_id WHERE p.plot_status=1 AND "+scope.sql+" GROUP BY c.crop_name ORDER BY plots DESC",(r,n)->map("name",r.getString("name"),"plots",r.getLong("plots"),"area",r.getBigDecimal("area")),scope.args());
        List<Map<String,Object>> alerts=jdbc.query("SELECT a.warn_id,a.plot_id,a.warn_kind,a.real_val,a.warn_grade,a.deal_flag,p.plot_code,w.sim_time FROM warn_record a JOIN land_plot p ON p.plot_id=a.plot_id LEFT JOIN crop_type c ON c.crop_id=p.crop_id JOIN sim_weather w ON w.weather_id=a.weather_id WHERE w.data_source='weather_api' AND w.source_info LIKE '%\"timeVerified\":true%' AND a.warn_kind LIKE '%（参考）' AND w.sim_time>=? AND w.sim_time<=? AND "+scope.sql+" ORDER BY a.deal_flag ASC,a.create_time DESC,a.warn_id DESC LIMIT 100",(r,n)->map("id",r.getLong("warn_id"),"plotId",r.getLong("plot_id"),"plotName",r.getString("plot_code"),"kind",r.getString("warn_kind"),"value",r.getBigDecimal("real_val"),"grade",r.getInt("warn_grade"),"dealFlag",r.getInt("deal_flag"),"time",iso(r.getTimestamp("sim_time"))),scope.args(new Timestamp(now-7*24*3600000L),new Timestamp(now+300000)));
        followUps.decorate(alerts);
        List<SimWeather> weather=jdbc.query("SELECT w.sim_time,w.temperature,w.humidity,w.light_val,w.rainfall,w.data_source,w.source_info FROM sim_weather w JOIN land_plot p ON p.plot_id=w.plot_id LEFT JOIN crop_type c ON c.crop_id=p.crop_id WHERE w.data_source='weather_api' AND w.sim_time>=? AND w.sim_time<=? AND "+scope.sql+" ORDER BY w.sim_time DESC LIMIT 2000",(r,n)->reading(r),scope.args(new Timestamp(now-24*3600000L),new Timestamp(now)));
        List<Map<String,Object>> trend=trend(weather);
        String trendSource=trend.isEmpty()?"unavailable":"weather_api";
        if(trend.isEmpty())for(Map<String,Object> field:fields){
            Map<?,?> env=(Map<?,?>)field.get("environment");
            if(env!=null&&"simulated".equals(env.get("dataSource"))){
                List<SimWeather> demo=showcase.readings(((Number)field.get("id")).longValue(),24);
                if(demo!=null){for(int i=demo.size()-1;i>=0;i--){SimWeather w=demo.get(i);trend.add(map("time",iso(w.getSimTime()),"temperature",w.getTemperature(),"humidity",w.getHumidity()));}trendSource="simulated";break;}
            }
        }
        List<Map<String,Object>> records=jdbc.query("SELECT g.record_id,g.stage,g.record_time,p.plot_code FROM growth_record g JOIN land_plot p ON p.plot_id=g.plot_id LEFT JOIN crop_type c ON c.crop_id=p.crop_id WHERE "+scope.sql+" ORDER BY g.record_time DESC,g.record_id DESC LIMIT 6",(r,n)->map("id",r.getLong("record_id"),"stage",r.getString("stage"),"plotName",r.getString("plot_code"),"time",iso(r.getTimestamp("record_time"))),scope.args());
        Map<String,Object> agent=map("available",false,"total",null,"running",null,"needsInput",null,"failed",null);
        Boolean exists=hasTable(jdbc,"ai_agent_run");
        if(Boolean.TRUE.equals(exists))agent=jdbc.queryForObject("SELECT COUNT(*) total,COALESCE(SUM(CASE WHEN status IN ('queued','running') THEN 1 ELSE 0 END),0) running,COALESCE(SUM(CASE WHEN status='needs_input' THEN 1 ELSE 0 END),0) needs_input,COALESCE(SUM(CASE WHEN status='failed' THEN 1 ELSE 0 END),0) failed FROM ai_agent_run WHERE created_at>=?",(r,n)->map("available",true,"total",r.getLong("total"),"running",r.getLong("running"),"needsInput",r.getLong("needs_input"),"failed",r.getLong("failed")),now-7*24*3600000L);
        return map("updatedAt",now,"scope",map("crop",scope.crop,"query",scope.query),"stats",stats,"fields",fields,"fieldsLimited",((Number)stats.get("plots")).longValue()>fields.size(),"crops",crops,"alerts",alerts,"alertsLimited",alerts.size()==100,"trend",trend,"trendSource",trendSource,"records",records,"agent",agent);
    }

    static boolean hasTable(JdbcTemplate jdbc,String table) {
        return Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) connection->{
            for(String name:Arrays.asList(table,table.toUpperCase(Locale.ROOT))){
                try(ResultSet tables=connection.getMetaData().getTables(connection.getCatalog(),null,name,new String[]{"TABLE"})){
                    while(tables.next())if(table.equalsIgnoreCase(tables.getString("TABLE_NAME")))return true;
                }
            }
            return false;
        }));
    }
    private SimWeather reading(ResultSet r)throws SQLException{
        SimWeather w=new SimWeather();w.setSimTime(r.getTimestamp("sim_time"));w.setTemperature(r.getBigDecimal("temperature"));w.setHumidity(r.getBigDecimal("humidity"));w.setLightVal((Integer)r.getObject("light_val"));w.setRainfall(r.getBigDecimal("rainfall"));w.setDataSource(r.getString("data_source"));w.setSourceInfo(r.getString("source_info"));return w;
    }
    private Map<String,Object> environment(SimWeather w){return map("simTime",iso(w.getSimTime()),"temperature",w.getTemperature(),"humidity",w.getHumidity(),"lightVal",w.getLightVal(),"rainfall",w.getRainfall(),"dataSource",w.getDataSource(),"sourceInfo",w.getSourceInfo());}
    private List<Map<String,Object>> trend(List<SimWeather> rows){
        SortedMap<Long,double[]> hours=new TreeMap<>();
        for(SimWeather w:rows){
            if(w.getSimTime()==null)continue;
            boolean temp=w.getTemperature()!=null&&WeatherEvidence.usable(w,"temperature"),hum=w.getHumidity()!=null&&WeatherEvidence.usable(w,"humidity");if(!temp&&!hum)continue;
            long hour=w.getSimTime().getTime()/3600000L*3600000L;double[] bucket=hours.computeIfAbsent(hour,k->new double[4]);
            if(temp){bucket[0]+=w.getTemperature().doubleValue();bucket[1]++;}if(hum){bucket[2]+=w.getHumidity().doubleValue();bucket[3]++;}
        }
        List<Map<String,Object>> result=new ArrayList<>();for(Map.Entry<Long,double[]> e:hours.entrySet()){double[] b=e.getValue();result.add(map("time",iso(new Date(e.getKey())),"temperature",b[1]==0?null:Math.round(b[0]/b[1]*10)/10.0,"humidity",b[3]==0?null:Math.round(b[2]/b[3]*10)/10.0));}return result;
    }
    private String iso(Date value){return value==null?null:value.toInstant().toString();}
    static Map<String,Object> map(Object... values){Map<String,Object> result=new LinkedHashMap<>();for(int i=0;i<values.length;i+=2)result.put((String)values[i],values[i+1]);return result;}
}
