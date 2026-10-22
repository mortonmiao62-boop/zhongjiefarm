var app=getApp()
Page({
  data:{
    loc:'定位·潍坊寒亭区',t:'--',h:'--',lx:'--',r:'--',pname:'',pc:0,wc:0,plots:[],
    menus:[
      {icon:'🏞️',label:'我的地块',action:'plot'},
      {icon:'🛠️',label:'农事服务',action:'orders'},
      {icon:'🔍',label:'溯源查询',action:'trace'},
      {icon:'🎉',label:'活动公告',action:'activity'},
      {icon:'🌍',label:'认养农田',action:'adopt'},
      {icon:'⚠️',label:'预警消息',action:'warn'},
      {icon:'📚',label:'作物百科',action:'crops'},
      {icon:'📝',label:'种植科普',action:'know'}
    ]
  },
  onShow(){this.load()},
  onLoad(){this.load()},
  load(){
    var f=app.globalData.farmerInfo,that=this
    // 尝试获取真实位置
    wx.getLocation({type:'wgs84',success:function(res){that.setData({loc:'经度'+res.longitude.toFixed(2)+' 纬度'+res.latitude.toFixed(2)})},fail:function(){}})
    if(!f){this.setData({plots:[],pc:0,pname:'',t:'--',h:'--',lx:'--',r:'--',wc:0});return}
    app.get('/web/crop/all',function(cd){
      var cmap={};if(cd&&cd.code===200&&cd.farmData)cd.farmData.forEach(function(c){cmap[c.cropId]=c.cropName})
      app.get('/wxapi/plot/my/'+f.farmerId,function(d){
        if(d&&d.code===200&&d.farmData){
          var ps=d.farmData;ps.forEach(function(p){p.cropName=cmap[p.cropId]||'未种植';if(p.plotImage&&p.plotImage.indexOf('http')!==0)p.plotImage='http://localhost:8088'+p.plotImage});
          that.setData({plots:ps,pc:ps.length})
          if(ps.length>0){that.setData({pname:ps[0].plotCode});that.loadWeather(ps[0].plotId)}
        }
      })
    })
    app.get('/wxapi/warn/unhandled/'+f.farmerId,function(d){if(d&&d.code===200)that.setData({wc:d.farmData||0})})
  },
  loadWeather:function(pid){
    var that=this
    app.get('/wxapi/sim/latest/'+pid,function(d){
      if(d&&d.code===200&&d.farmData){var w=d.farmData;that.setData({t:w.temperature,h:w.humidity,lx:w.lightVal,r:w.rainfall})}
    })
  },
  goMenu(e){
    var a=e.currentTarget.dataset.action
    if(a==='plot'){wx.switchTab({url:'/pages/plot/plot'});return}
    var map={orders:'/pages/orders/orders',trace:'/pages/trace/trace',activity:'/pages/activity/activity',adopt:'/pages/adopt/adopt',warn:'/pages/warn/warn',crops:'/pages/crops/crops',know:'/pages/knowledge/knowledge'}
    if(map[a])wx.navigateTo({url:map[a]})
  }
})
