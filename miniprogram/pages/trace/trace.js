var app = getApp()
Page({
  data: { plots: [], records: [], cur: null, stageIcon: { '播种': '🌰', '出苗': '🌱', '生长': '🌿', '开花': '🌸', '结果': '🍅', '成熟': '🌾', '采摘': '🧺' } },
  onLoad(opts) { this.initPlot = opts.plotId ? parseInt(opts.plotId) : 0 },
  onShow() { this.load() },
  load() {
    var that = this, f = app.globalData.farmerInfo
    app.get('/web/crop/all', function (cd) {
      var cmap = {}
      if (cd && cd.code === 200 && cd.farmData) cd.farmData.forEach(function (c) { cmap[c.cropId] = c.cropName })
      var url = f ? ('/wxapi/plot/my/' + f.farmerId) : '/web/plot/page?pageNum=1&pageSize=500'
      app.get(url, function (d) {
        var ps = (d && d.code === 200 && d.farmData) ? d.farmData : []
        if (!f) ps = ps.filter(function (p) { return p.farmerId > 0 })
        ps.forEach(function (p) { p.cropName = cmap[p.cropId] || '未种植' })
        that.setData({ plots: ps })
        var pid = that.initPlot || (ps.length ? ps[0].plotId : 0)
        if (pid) that.loadTrace(pid)
      })
    })
  },
  pickPlot(e) { this.loadTrace(this.data.plots[e.detail.value].plotId) },
  loadTrace(pid) {
    var that = this
    app.get('/web/growth/plot/' + pid, function (d) {
      var rs = (d && d.code === 200 && d.farmData) ? d.farmData : []
      rs.forEach(function (r, i) { r.time = (r.recordTime || '').substring(0, 16).replace('T', ' '); r.icon = that.data.stageIcon[r.stage] || '🌱'; r.img = r.image ? app.globalData.base + r.image : ''; r.idx = i + 1 })
      that.setData({ records: rs, cur: rs.length ? rs[0] : null })
    })
  }
})
