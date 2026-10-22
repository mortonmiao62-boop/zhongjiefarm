var app=getApp()
Page({
  data:{name:'',phone:'',pass:'',village:'',err:''},
  onName(e){this.setData({name:e.detail.value,err:''})},
  onPhone(e){this.setData({phone:e.detail.value,err:''})},
  onPass(e){this.setData({pass:e.detail.value,err:''})},
  onVillage(e){this.setData({village:e.detail.value,err:''})},
  doReg(){
    var n=this.data.name.trim(),p=this.data.phone.trim(),pw=this.data.pass.trim(),v=this.data.village.trim(),that=this
    if(!n||!p||!pw){this.setData({err:'请填写完整信息'});return}
    if(!/^1[3-9]\d{9}$/.test(p)){this.setData({err:'手机号格式不正确'});return}
    var d={farmerName:n,phone:p,loginPass:pw,village:v}
    wx.request({url:app.globalData.base+'/web/farmer/add',method:'POST',data:d,header:{'content-type':'application/json'},
      success:function(r){
        if(r.data&&r.data.code===200){
          var fid=r.data.farmData; if(!fid)fid=d.farmerId;
          wx.request({url:app.globalData.base+'/wxapi/farmer/login?phone='+encodeURIComponent(p)+'&password='+encodeURIComponent(pw),method:'POST',
            success:function(r2){
              if(r2.data&&r2.data.code===200){app.globalData.farmerInfo=r2.data.farmData;wx.setStorageSync('farmerInfo',r2.data.farmData);wx.showToast({title:'注册成功'});setTimeout(function(){wx.reLaunch({url:'/pages/adopt/adopt'})},1000)}
              else{wx.showToast({title:'注册成功，请登录'});setTimeout(function(){wx.navigateBack()},1200)}
            }
          })
        }else{that.setData({err:r.data?r.data.msg:'注册失败'})}
      },
      fail:function(){that.setData({err:'网络异常'})}
    })
  },
  goLogin(){wx.navigateBack()}
})
