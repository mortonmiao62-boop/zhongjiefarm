var app=getApp()
Page({
  data:{warns:[],hasFarmer:false},
  onShow(){
    var f=app.globalData.farmerInfo;this.setData({hasFarmer:!!f})
    if(!f)return;var that=this
    app.get('/wxapi/warn/my/'+f.farmerId,function(d){if(d&&d.code===200)that.setData({warns:d.farmData||[]})})
  },
  doAck(e){
    var id=e.currentTarget.dataset.id,that=this
    wx.request({url:app.globalData.base+'/wxapi/warn/ack/'+id,method:'PUT',header:app.cookieHeader(),success:function(){
      var ws=that.data.warns.map(function(w){if(w.warnId===id)w.farmerAck=1;return w});that.setData({warns:ws})
    }})
  },
  showDetail(e){
    var w=this.data.warns[e.currentTarget.dataset.id];
    var tips={'高温':'建议：检查灌溉系统，适当增加浇水频次，覆盖遮阳网降低地温。','低温':'建议：覆盖地膜保温，大棚及时闭棚，必要时开启增温设备。','高湿':'建议：加强通风排湿，减少浇水，预防真菌性病害。','低湿':'建议：适当喷雾增湿，保持土壤含水量。','干旱':'建议：启动滴灌或喷灌系统，优先保证作物关键生长期用水。','洪涝':'建议：开挖排水沟，水泵抽排积水，雨后及时松土透气。','光照异常':'建议：检查遮阳设施，大棚调节遮阳网开合。','综合':'建议：多种不利条件同时出现，请立即联系农场技术员到现场查看。'};
    var tip=tips[w.warnKind]||'请关注地块环境变化，必要时采取防护措施。'
    wx.showModal({title:w.warnKind+'预警 · 处理建议',content:'触发值：'+w.triggerVal+'\n实际值：'+w.realVal+'\n等级：'+(w.warnGrade===3?'严重':w.warnGrade===2?'中等':'轻微')+'\n\n📋 '+tip,showCancel:false,confirmText:'我知道了'})
  },
  goLogin(){wx.navigateTo({url:'/pages/login/login'})}
})
