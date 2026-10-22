var app = getApp()
function isImg(s) { return !!s && (/^https?:\/\//.test(s) || s.indexOf('/uploads/') === 0) }
Page({
  data: { acts: [] },
  onShow() { this.load() },
  load() {
    var that = this, f = app.globalData.farmerInfo
    app.get('/web/activity/page', function (d) {
      if (d && d.code === 200) {
        var acts = d.farmData || []
        acts.forEach(function (a) {
          a.time = (a.activityTime || '').substring(0, 16).replace('T', ' ')
          a.full = a.capacity > 0 && (a.signupCount || 0) >= a.capacity
          a.signed = false
          a.isImg = isImg(a.coverImage)
          a.cover = a.isImg ? (app.globalData.base + a.coverImage) : (a.coverImage || '🎪')
        })
        that.setData({ acts: acts })
        if (f) that.markSigned()
      }
    })
  },
  markSigned() {
    var that = this, f = app.globalData.farmerInfo
    app.get('/web/activity/my/' + f.farmerId, function (d) {
      if (d && d.code === 200 && d.farmData) {
        var set = {}
        d.farmData.forEach(function (s) { if (s.signupStatus === 0) set[s.activityId] = true })
        var acts = that.data.acts.map(function (a) { a.signed = !!set[a.activityId]; return a })
        that.setData({ acts: acts })
      }
    })
  },
  goDetail(e) { wx.navigateTo({ url: '/pages/activity-detail/activity-detail?id=' + e.currentTarget.dataset.id }) },
  signup(e) {
    var that = this, f = app.globalData.farmerInfo
    if (!f) { wx.navigateTo({ url: '/pages/login/login' }); return }
    var id = e.currentTarget.dataset.id
    app.post('/web/activity/signup', { activityId: id, farmerId: f.farmerId }, function (d) {
      if (d && d.code === 200) { wx.showToast({ title: '报名成功', icon: 'success' }); that.load() }
      else wx.showToast({ title: d ? d.msg : '报名失败', icon: 'none' })
    })
  }
})
