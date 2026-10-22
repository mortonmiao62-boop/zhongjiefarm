var app=getApp(),api=require('../../utils/api')
Page({
  data:{phone:'',password:'',error:''},
  onPhone(e){this.setData({phone:e.detail.value,error:''})},
  goRegister(){wx.navigateTo({url:'/pages/register/register'})},
  onPass(e){this.setData({password:e.detail.value,error:''})},
  doLogin(){
    var ph=this.data.phone.trim(),pw=this.data.password.trim(),that=this
    if(!ph){this.setData({error:'请输入手机号'});return}
    if(!pw){this.setData({error:'请输入密码'});return}
    if(!/^1[3-9]\d{9}$/.test(ph)){this.setData({error:'手机号格式不正确'});return}
    api.doLogin(ph,pw,function(d){
      if(d&&d.code===200){app.globalData.farmerInfo=d.farmData;wx.setStorageSync('farmerInfo',d.farmData);wx.showToast({title:'登录成功',icon:'success'});setTimeout(function(){wx.switchTab({url:'/pages/index/index'})},1000)}
      else{that.setData({error:d?d.msg:'登录失败'})}
    })
  }
})
