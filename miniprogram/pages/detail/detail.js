var app=getApp()
Page({
  data:{pid:null,code:'',latest:null,trend:[],warns:[],days:7},
  onLoad(op){
    this.setData({pid:op.plotId,days:7})
    var ps=app.globalData.myPlots;if(ps){var p=ps.find(function(x){return x.plotId==op.plotId});if(p)this.setData({code:p.plotCode})}
    this.load()
  },
  load(){
    var that=this,d=this.data.days
    app.get('/wxapi/sim/latest/'+this.data.pid,function(r){if(r&&r.code===200)that.setData({latest:r.farmData})})
    app.get('/wxapi/sim/trend/'+this.data.pid+'?days='+d,function(r){if(r&&r.code===200&&r.farmData){that.setData({trend:r.farmData});setTimeout(function(){that.draw()},300)}})
    var f=app.globalData.farmerInfo
    if(f)app.get('/wxapi/warn/my/'+f.farmerId,function(r){if(r&&r.code===200&&r.farmData){var pw=r.farmData.filter(function(w){return w.plotId==that.data.pid});that.setData({warns:pw||[]})}})
  },
  chg(e){var d=parseInt(e.currentTarget.dataset.d);this.setData({days:d});this.load()},
  draw(){
    var data=this.data.trend;if(!data||!data.length)return
    var ctx=wx.createCanvasContext('c1',this),w=320,h=180,pad=28,ts=[],hs=[]
    data.forEach(function(d){ts.push(parseFloat(d.temperature));hs.push(parseFloat(d.humidity))})
    var mx=Math.max.apply(null,ts.concat(hs)),mn=Math.min.apply(null,ts.concat(hs))
    var yf=function(v){return h-pad-((v-mn)/(mx-mn||1))*(h-pad*2)}
    var xf=function(i){return pad+i*(w-pad*2)/Math.max(data.length-1,1)}
    ;[{c:'#f59e0b',d:ts},{c:'#0ea5e9',d:hs}].forEach(function(s){
      ctx.setStrokeStyle(s.c);ctx.setLineWidth(2);ctx.beginPath()
      s.d.forEach(function(v,i){var x=xf(i),y=yf(v);i===0?ctx.moveTo(x,y):ctx.lineTo(x,y)});ctx.stroke()
    })
    ctx.setStrokeStyle('#ddd');ctx.setLineWidth(1);ctx.beginPath();ctx.moveTo(pad,pad);ctx.lineTo(pad,h-pad);ctx.lineTo(w-pad,h-pad);ctx.stroke()
    ctx.setFillStyle('#999');ctx.setFontSize(10);ctx.fillText(mn.toFixed(1),2,h-pad);ctx.fillText(mx.toFixed(1),2,pad+10)
    ctx.draw()
  }
})
