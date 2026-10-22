var app=getApp()
Page({
  data:{crops:[],list:[],kw:''},
  onShow(){this.fetchCrops()},
  fetchCrops(){
    var that=this
    app.get('/web/crop/all',function(d){
      if(d&&d.code===200&&d.farmData){
        d.farmData.forEach(function(c){if(c.cropImage&&c.cropImage.indexOf('http')!==0)c.cropImage=app.globalData.base+c.cropImage})
        that.setData({crops:d.farmData,list:d.farmData})
      }
    })
  },
  onSearch(e){var v=e.detail.value.toLowerCase();this.setData({kw:v,list:this.data.crops.filter(function(c){return c.cropName.toLowerCase().indexOf(v)>=0})})},
  detail(e){
    var c=this.data.crops.find(function(x){return x.cropId===e.currentTarget.dataset.id})
    if(c)wx.showModal({title:c.cropName,content:'适宜温度:'+c.tempMin+'~'+c.tempMax+'℃\n适宜湿度:'+c.humidityMin+'~'+c.humidityMax+'%\n生长周期:'+c.growthDays+'天\n光照:'+c.lightMin+'~'+c.lightMax+'lx\n\n'+c.cropDesc,showCancel:false})
  }
})
