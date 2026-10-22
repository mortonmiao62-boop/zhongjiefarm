var app=getApp()
Page({
  data:{f:null,tab:0,idlePlots:[],myReqs:[],crops:[],showCropModal:false,curPlotId:null},
  onShow(){
    var f=app.globalData.farmerInfo;this.setData({f:f})
    if(f){this.loadIdle();this.loadReqs();this.loadCrops()}
  },
  loadIdle(){
    var that=this
    app.get('/wxapi/adopt/idle',function(d){
      if(d&&d.code===200)that.setData({idlePlots:d.farmData||[]})
    })
  },
  loadReqs(){
    var that=this
    app.get('/wxapi/adopt/my/'+this.data.f.farmerId,function(d){if(d&&d.code===200)that.setData({myReqs:d.farmData||[]})})
  },
  loadCrops(){
    var that=this
    app.get('/web/crop/all',function(d){if(d&&d.code===200)that.setData({crops:d.farmData||[]})})
  },
  swTab(e){this.setData({tab:parseInt(e.currentTarget.dataset.t)});if(this.data.tab===1)this.loadReqs()},
  showCrops(e){this.setData({curPlotId:e.currentTarget.dataset.pid,showCropModal:true})},
  closeCropModal(){this.setData({showCropModal:false})},
  doSubmit(e){
    var that=this,cid=e.currentTarget.dataset.cid
    wx.showLoading({title:'提交中...'})
    wx.request({
      url:app.globalData.base+'/wxapi/adopt/submit',method:'POST',
      data:{farmerId:this.data.f.farmerId,plotId:this.data.curPlotId,cropId:cid},
      header:{'content-type':'application/json'},
      success:function(r){
        wx.hideLoading()
        if(r.data&&r.data.code===200){that.setData({showCropModal:false});that.loadIdle();that.loadReqs();wx.showToast({title:'申请已提交'})}
        else{wx.showToast({title:r.data?r.data.msg:'失败',icon:'none'})}
      }
    })
  },
  goLogin(){wx.navigateTo({url:'/pages/login/login'})}
})
