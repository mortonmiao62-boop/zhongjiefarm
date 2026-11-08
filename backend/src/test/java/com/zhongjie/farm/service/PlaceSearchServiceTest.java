package com.zhongjie.farm.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PlaceSearchServiceTest {
 @Test void onlyUsableChinaCoordinatesAreReturned() throws Exception {
  PlaceSearchService service=new PlaceSearchService();
  java.util.List<java.util.Map<String,Object>> rows=service.parse(new ObjectMapper().readTree("{\"results\":[{\"name\":\"潍坊\",\"country_code\":\"CN\",\"longitude\":119.16,\"latitude\":36.71},{\"country_code\":\"US\",\"longitude\":10,\"latitude\":20},{\"country_code\":\"CN\",\"longitude\":999,\"latitude\":20},{\"country_code\":\"CN\",\"longitude\":\"119\",\"latitude\":20}]}"));
  assertEquals(1,rows.size());assertEquals(119.16,rows.get(0).get("longitude"));assertEquals("潍坊",rows.get(0).get("name"));
  assertThrows(com.zhongjie.farm.common.BizException.class,()->service.search(""));
 }
}
