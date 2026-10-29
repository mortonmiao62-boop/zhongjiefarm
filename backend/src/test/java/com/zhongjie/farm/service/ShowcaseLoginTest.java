package com.zhongjie.farm.service;
import com.zhongjie.farm.entity.FarmerUser;
import com.zhongjie.farm.mapper.FarmerUserMapper;
import com.zhongjie.farm.service.impl.FarmerUserServiceImpl;
import com.zhongjie.farm.common.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ShowcaseLoginTest {
 @Test void optionalDemoFailureMustNotBlockAValidLogin(){
  FarmerUserServiceImpl service=new FarmerUserServiceImpl();FarmerUserMapper users=mock(FarmerUserMapper.class);ShowcaseWeather showcase=mock(ShowcaseWeather.class);
  ReflectionTestUtils.setField(service,"farmerUserMapper",users);ReflectionTestUtils.setField(service,"showcase",showcase);
  FarmerUser farmer=new FarmerUser();farmer.setFarmerId(7L);farmer.setFarmerStatus(1);farmer.setLoginPass(PasswordUtil.encode("fixture-password"));when(users.selectByPhone("fixture-phone")).thenReturn(farmer);doThrow(new IllegalStateException("fixture demo unavailable")).when(showcase).prepare(any());
  FarmerUser loggedIn=assertDoesNotThrow(()->service.loginByPhone("fixture-phone","fixture-password"));assertEquals(7L,loggedIn.getFarmerId());assertNull(loggedIn.getLoginPass());verify(showcase).prepare(farmer);
 }
}
