var app = getApp();

function getData(path, done) {
  wx.request({
    url: app.globalData.base + path,
    header: app.cookieHeader(),
    success: function (res) {
      app.saveSession(res);
      if (res.statusCode === 200 && done) done(res.data);
      else if (done) done(null);
    },
    fail: function () { if (done) done(null); }
  });
}

function sendData(method, path, payload, done) {
  wx.request({
    url: app.globalData.base + path,
    method: method,
    data: payload,
    header: Object.assign({ 'content-type': 'application/json' }, app.cookieHeader()),
    success: function (res) {
      app.saveSession(res);
      if (res.statusCode === 200 && done) done(res.data);
      else if (done) done(null);
    },
    fail: function () { if (done) done(null); }
  });
}

module.exports = {
  doLogin: function (phone, pass, cb) {
    sendData('POST', '/wxapi/farmer/login?phone=' + encodeURIComponent(phone) + '&password=' + encodeURIComponent(pass || ''), null, cb);
  },
  fetchMyPlots: function (fid, cb) { getData('/wxapi/plot/my/' + fid, cb); },
  fetchLatestWeather: function (pid, cb) { getData('/wxapi/sim/latest/' + pid, cb); },
  fetchTrend: function (pid, days, cb) { getData('/wxapi/sim/trend/' + pid + '?days=' + (days || 7), cb); },
  fetchMyWarns: function (fid, cb) { getData('/wxapi/warn/my/' + fid, cb); },
  fetchUnreadCount: function (fid, cb) { getData('/wxapi/warn/unhandled/' + fid, cb); }
};
