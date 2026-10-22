var app = getApp()
Page({
  data: { myId: 0, plots: [], orders: [], types: ['浇水', '施肥', '驱虫', '采摘'], type: '浇水', plotId: 0, selectedPlot: '', remark: '' },
  onShow() { this.load() },
  load() {
    var that = this, f = app.globalData.farmerInfo
    if (!f) { this.setData({ myId: 0, orders: [], plots: [] }); return }
    this.setData({ myId: f.farmerId })
    app.get('/web/crop/all', function (cd) {
      var cmap = {}
      if (cd && cd.code === 200 && cd.farmData) cd.farmData.forEach(function (c) { cmap[c.cropId] = c.cropName })
      app.get('/wxapi/plot/my/' + f.farmerId, function (d) {
        if (d && d.code === 200 && d.farmData) {
          var ps = d.farmData
          ps.forEach(function (p) { p.cropName = cmap[p.cropId] || '未种植' })
          that.setData({ plots: ps })
        }
      })
      app.get('/web/order/my/' + f.farmerId, function (d) {
        if (d && d.code === 200 && d.farmData) {
          var os = d.farmData
          var st = { 0: '待处理', 1: '处理中', 2: '已完成', 3: '已取消' }
          var cls = { 0: ['#fef3c7', '#b45309'], 1: ['#dbeafe', '#1d4ed8'], 2: ['#dcfce7', '#16a34a'], 3: ['#f1f5f9', '#94a3b8'] }
          os.forEach(function (o) {
            o.time = (o.createTime || '').substring(0, 16).replace('T', ' ')
            o.stxt = st[o.orderStatus] || '待处理'
            var c = cls[o.orderStatus] || cls[0]
            o.sbg = c[0]; o.sc = c[1]
          })
          that.setData({ orders: os })
        }
      })
    })
  },
  pickPlot(e) { var p = this.data.plots[e.detail.value]; this.setData({ plotId: p.plotId, selectedPlot: p.plotCode }) },
  pickType(e) { this.setData({ type: this.data.types[e.detail.value] }) },
  onRemark(e) { this.setData({ remark: e.detail.value }) },
  submit() {
    var that = this, f = app.globalData.farmerInfo
    if (!f) { wx.navigateTo({ url: '/pages/login/login' }); return }
    if (!this.data.plotId) { wx.showToast({ title: '请选择地块', icon: 'none' }); return }
    app.post('/web/order/submit', { farmerId: f.farmerId, plotId: this.data.plotId, serviceType: this.data.type, remark: this.data.remark }, function (d) {
      if (d && d.code === 200) { wx.showToast({ title: '下单成功', icon: 'success' }); that.setData({ remark: '' }); that.load() }
      else wx.showToast({ title: d ? d.msg : '下单失败', icon: 'none' })
    })
  }
})
