var app=getApp()
Page({
  data:{plots:[],farmer:null},
  onShow(){
    var f=app.globalData.farmerInfo;this.setData({farmer:f})
    if(!f){this.setData({plots:[]});return}var that=this
    app.get('/web/crop/all',function(cd){
      var cmap={};if(cd&&cd.code===200&&cd.farmData)cd.farmData.forEach(function(c){cmap[c.cropId]=c.cropName})
      app.get('/wxapi/plot/my/'+f.farmerId,function(d){
        if(d&&d.code===200){var ps=d.farmData||[];ps.forEach(function(p){p.cropName=cmap[p.cropId]||'未种植';if(p.plotImage&&p.plotImage.indexOf('http')!==0)p.plotImage='http://localhost:8088'+p.plotImage});that.setData({plots:ps})}
      })
    })
  },
  goLogin(){wx.navigateTo({url:'/pages/login/login'})},
  goDetail(e){wx.navigateTo({url:'/pages/detail/detail?plotId='+e.currentTarget.dataset.id})}
})
