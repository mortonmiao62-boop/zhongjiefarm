var app = getApp()
function isImg(s) { return !!s && (/^https?:\/\//.test(s) || s.indexOf('/uploads/') === 0) }
Page({
  data: { a: null, signed: false },
  onLoad(opts) { this.id = parseInt(opts.id) || 0 },
  onShow() { this.load() },
  load() {
    var that = this, f = app.globalData.farmerInfo
    app.get('/web/activity/' + this.id, function (d) {
      if (!d || d.code !== 200 || !d.farmData) { that.setData({ a: null }); return }
      var a = d.farmData
      a.time = (a.activityTime || '').substring(0, 16).replace('T', ' ')
      a.full = a.capacity > 0 && (a.signupCount || 0) >= a.capacity
      a.left = a.capacity > 0 ? (a.capacity - (a.signupCount || 0)) : 0
      a.capText = a.capacity > 0 ? (' / 名额 ' + a.capacity + ' 人') : ''
      a.leftText = a.capacity > 0 ? (a.left > 0 ? ('剩余 ' + a.left + ' 个名额') : '已报满') : '名额不限'
      a.isImg = isImg(a.coverImage)
      a.cover = a.isImg ? (app.globalData.base + a.coverImage) : (a.coverImage || '🎪')
      that.setData({ a: a })
      if (f) that.markSigned()
    })
  },
  markSigned() {
    var that = this, f = app.globalData.farmerInfo
    app.get('/web/activity/my/' + f.farmerId, function (d) {
      if (d && d.code === 200 && d.farmData) {
        var set = {}
        d.farmData.forEach(function (s) { if (s.signupStatus === 0) set[s.activityId] = true })
        that.setData({ signed: !!set[that.id] })
      }
    })
  },
  signup() {
    var that = this, f = app.globalData.farmerInfo
    if (!f) { wx.navigateTo({ url: '/pages/login/login' }); return }
    app.post('/web/activity/signup', { activityId: this.id, farmerId: f.farmerId }, function (d) {
      if (d && d.code === 200) { wx.showToast({ title: '报名成功', icon: 'success' }); that.load() }
      else wx.showToast({ title: d ? d.msg : '报名失败', icon: 'none' })
    })
  }
})
