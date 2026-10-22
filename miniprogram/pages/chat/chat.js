var app=getApp()
var STORAGE_KEY='farm_conv_list'

function fmtTime(){
  var d=new Date();return (d.getMonth()+1)+'/'+d.getDate()+' '+d.getHours()+':'+String(d.getMinutes()).padStart(2,'0')
}

Page({
  data:{msgs:[],input:'',lastId:'',showHistory:false,convList:[],curConvId:'',curConvType:'standard'},

  onLoad(){this.loadConvs()},

  /* === 对话管理 === */
  loadConvs(){
    try{var list=wx.getStorageSync(STORAGE_KEY)||[]}catch(e){list=[]}
    if(!list.length){list=[{id:'d'+Date.now(),title:'新对话',msgs:[],time:fmtTime()}]}
    this.setData({convList:list,curConvId:list[0].id,msgs:list[0].msgs||[]})
  },

  saveConvs(){
    var id=this.data.curConvId,msgs=this.data.msgs,list=this.data.convList
    for(var i=0;i<list.length;i++){if(list[i].id===id){list[i].msgs=msgs;list[i].title=msgs.length>0?msgs[0].text.substring(0,12):'新对话';list[i].time=fmtTime();break}}
    this.setData({convList:list});wx.setStorageSync(STORAGE_KEY,list)
  },

  newChat(){
    var c={id:'d'+Date.now(),title:'新对话',msgs:[],time:fmtTime()}
    var list=[c].concat(this.data.convList)
    this.setData({convList:list,curConvId:c.id,msgs:[],showHistory:false});wx.setStorageSync(STORAGE_KEY,list)
  },

  switchConv(e){
    var id=e.currentTarget.dataset.id,list=this.data.convList
    for(var i=0;i<list.length;i++){if(list[i].id===id){this.setData({curConvId:id,msgs:list[i].msgs||[],showHistory:false});break}}
  },

  delConv(e){
    var id=e.currentTarget.dataset.id,that=this
    wx.showModal({title:'删除对话',content:'确定删除这条对话记录？',success:function(r){
      if(!r.confirm)return
      var list=that.data.convList.filter(function(c){return c.id!==id})
      if(!list.length)list=[{id:'d'+Date.now(),title:'新对话',msgs:[],time:fmtTime()}]
      that.setData({convList:list,curConvId:list[0].id,msgs:list[0].msgs||[],showHistory:false});wx.setStorageSync(STORAGE_KEY,list)
    }})
  },

  toggleHistory(){this.setData({showHistory:!this.data.showHistory})},

  /* === 聊天 === */
  onInput(e){this.setData({input:e.detail.value})},

  quickAsk(e){this.setData({input:e.currentTarget.dataset.q});this.askAi()},

  askAi(){
    var q=this.data.input.trim();if(!q)return
    var ms=this.data.msgs.slice();ms.push({id:Date.now(),role:'user',text:q});this.setData({msgs:ms,input:'',lastId:'msgEnd'});this.saveConvs()
    var that=this
    wx.request({url:app.globalData.base+'/web/ai/ask',method:'POST',data:{question:q},header:{'content-type':'application/json'},
      success:function(r){
        var a=r.data&&r.data.farmData?r.data.farmData:'抱歉，请换个问法。'
        var ms2=that.data.msgs.slice();ms2.push({id:Date.now()+1,role:'bot',text:a});that.setData({msgs:ms2,lastId:'msgEnd'});that.saveConvs()
      },
      fail:function(){
        var ms2=that.data.msgs.slice();ms2.push({id:Date.now()+1,role:'bot',text:'网络异常，请稍后重试。'});that.setData({msgs:ms2,lastId:'msgEnd'});that.saveConvs()
      }
    })
  }
})
