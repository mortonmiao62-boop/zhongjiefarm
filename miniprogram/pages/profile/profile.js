var app=getApp()
Page({
  data:{f:null,pc:0,wc:0,wd:0},
  onShow(){
    var that=this,f=app.globalData.farmerInfo;
    // 每次打开个人中心都从服务器验证登录态
    if(!f){this.setData({f:null,pc:0,wc:0,wd:0});return}
    app.get('/wxapi/farmer/info/'+f.farmerId,function(d){
      if(!d||d.code!==200){that.setData({f:null,pc:0,wc:0,wd:0});app.globalData.farmerInfo=null;wx.removeStorageSync('farmerInfo');return}
      that.setData({f:d.farmData})
      app.get('/wxapi/plot/my/'+f.farmerId,function(pd){if(pd&&pd.code===200&&pd.farmData){var ps=pd.farmData;that.setData({pc:ps.length,wd:ps.length*56})}})
      app.get('/wxapi/warn/unhandled/'+f.farmerId,function(wd){if(wd&&wd.code===200)that.setData({wc:wd.farmData||0})})
    })
  },
  goLogin(){wx.navigateTo({url:'/pages/login/login'})},
  goPlot(){wx.switchTab({url:'/pages/plot/plot'})},
  goCrops(){wx.navigateTo({url:'/pages/crops/crops'})},
  goKnow(){wx.navigateTo({url:'/pages/knowledge/knowledge'})},
  goChat(){wx.navigateTo({url:'/pages/chat/chat'})},
  goAdopt(){wx.navigateTo({url:'/pages/adopt/adopt'})},
  goWarn(){wx.navigateTo({url:'/pages/warn/warn'})},
  goOrders(){wx.navigateTo({url:'/pages/orders/orders'})},
  goTrace(){wx.navigateTo({url:'/pages/trace/trace'})},
  goActivity(){wx.navigateTo({url:'/pages/activity/activity'})},
  goHome(){wx.switchTab({url:'/pages/index/index'})},
  doLogout(){
    wx.removeStorageSync('farmerInfo');wx.removeStorageSync('jsessionid');app.globalData.farmerInfo=null
    this.setData({f:null,pc:0,wc:0});wx.showToast({title:'已退出',icon:'none'})
    setTimeout(function(){wx.switchTab({url:'/pages/index/index'})},800)
  }
})
