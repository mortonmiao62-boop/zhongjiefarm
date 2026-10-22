App({
  globalData: {
    base: 'http://localhost:8088',
    farmerInfo: null,
    myPlots: []
  },
  onLaunch() {
    var f = wx.getStorageSync('farmerInfo')
    if (f) this.globalData.farmerInfo = f
  },
  // 小程序不会自动维持会话 Cookie，需手动从缓存读取 JSESSIONID 拼进请求头
  cookieHeader() {
    var sid = wx.getStorageSync('jsessionid')
    return sid ? { 'Cookie': 'JSESSIONID=' + sid } : {}
  },
  // 从响应头抓取 JSESSIONID 并缓存，登录后后续请求才能保持同一会话
  saveSession(res) {
    if (!res || !res.header) return
    var sc = res.header['Set-Cookie'] || res.header['set-cookie'] || ''
    var m = sc.match(/JSESSIONID=([^;]+)/)
    if (m) { wx.setStorageSync('jsessionid', m[1]); return }
    var cks = res.cookies || []
    for (var i = 0; i < cks.length; i++) { if (cks[i].name === 'JSESSIONID') { wx.setStorageSync('jsessionid', cks[i].value); return } }
  },
  get(url, cb) {
    var that = this
    wx.request({
      url: that.globalData.base + url,
      header: that.cookieHeader(),
      success: function(r) { that.saveSession(r); cb && cb(r.statusCode === 200 ? r.data : null) },
      fail: function() { cb && cb(null) }
    })
  },
  post(url, data, cb) {
    var that = this
    wx.request({
      url: that.globalData.base + url,
      method: 'POST',
      data: data,
      header: Object.assign({ 'content-type': 'application/json' }, that.cookieHeader()),
      success: function(r) { that.saveSession(r); cb && cb(r.statusCode === 200 ? r.data : null) },
      fail: function() { cb && cb(null) }
    })
  }
})
