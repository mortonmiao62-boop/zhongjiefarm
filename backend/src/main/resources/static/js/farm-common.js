var FARM={};
FARM.formatDate=function(value){
    if(value==null||value==='')return '—';
    if(typeof value==='string'&&/^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}(:\d{2}(\.\d+)?)?$/.test(value)){
        value=value.replace(' ','T')+'+08:00';
    }
    var date=new Date(value);
    if(Number.isNaN(date.getTime()))return '—';
    return new Intl.DateTimeFormat('zh-CN',{timeZone:'Asia/Shanghai',month:'long',day:'numeric',hour:'2-digit',minute:'2-digit',hour12:false}).format(date);
};
FARM.get=function(u,d,c){d=d||{};var q=[];for(var k in d)q.push(k+'='+encodeURIComponent(d[k]));u=u+(q.length?'?'+q.join('&'):'');fetch(u).then(function(r){return r.json()}).then(function(j){c&&c(j)}).catch(function(){c&&c(null)})};
FARM.post=function(u,d,c){fetch(u,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(d||{})}).then(function(r){return r.json()}).then(function(j){c&&c(j)}).catch(function(){c&&c(null)})};
FARM.put=function(u,d,c){fetch(u,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify(d||{})}).then(function(r){return r.json()}).then(function(j){c&&c(j)}).catch(function(){c&&c(null)})};
FARM.del=function(u,c){fetch(u,{method:'DELETE'}).then(function(r){return r.json()}).then(function(j){c&&c(j)}).catch(function(){c&&c(null)})};
FARM.toast=function(m,e){var el=document.createElement('div');el.textContent=m;el.style.cssText='position:fixed;top:20px;right:20px;z-index:99999;max-width:340px;padding:11px 16px;border-radius:12px;color:#fff;font-size:14px;box-shadow:0 8px 24px rgba(0,0,0,.18);transition:opacity .3s;background:'+(e?'#dc2626':'#16a34a');document.body.appendChild(el);setTimeout(function(){el.style.opacity='0';setTimeout(function(){el.remove()},300)},2800)};
FARM.renderTable=function(id,cols,data,act){
    var h='';if(!data||!data.length){document.getElementById(id).innerHTML='<tr><td colspan="'+(cols.length+(act?1:0))+'" class="text-center text-muted py-3">暂无数据</td></tr>';return}
    data.forEach(function(r){h+='<tr>';cols.forEach(function(c){var v=r[c.field];if(c.render)v=c.render(v,r);h+='<td>'+(v!=null?v:'-')+'</td>'});if(act)h+='<td>'+act(r)+'</td>';h+='</tr>'});document.getElementById(id).innerHTML=h;
};
FARM.renderPager=function(id,cp,tp,fn){var ph='';for(var i=1;i<=tp;i++)ph+='<button class="btn btn-sm '+(i===cp?'btn-success':'btn-outline-secondary')+' me-1" onclick="'+fn+'('+i+')">'+i+'</button>';document.getElementById(id).innerHTML=ph};
FARM.modal=function(t,b,save){
    var m=document.getElementById('farmModalOverlay');if(!m){m=document.createElement('div');m.id='farmModalOverlay';m.className='modal fade';m.tabIndex=-1;
    m.innerHTML='<div class="modal-dialog modal-lg"><div class="modal-content"><div class="modal-header"><h6 class="modal-title text-success">'+t+'</h6><button class="btn-close" data-bs-dismiss="modal"></button></div><div class="modal-body" id="farmModalBody"></div><div class="modal-footer"><button class="btn btn-secondary btn-sm" data-bs-dismiss="modal">取消</button><button class="btn btn-success btn-sm" id="farmSaveBtn">保存</button></div></div></div>';document.body.appendChild(m)}
    m.querySelector('.modal-title').textContent=t;document.getElementById('farmModalBody').innerHTML=b;document.getElementById('farmSaveBtn').onclick=function(){if(save)save()};
    var bs=new bootstrap.Modal(m);bs.show();m._bsModal=bs;
};
FARM.closeModal=function(){var m=document.getElementById('farmModalOverlay');if(m&&m._bsModal)m._bsModal.hide()};
// 全局 fetch 兜底：网络异常统一弹提示，避免接口静默失败
(function(){var _f=window.fetch;window.fetch=function(){var p=_f.apply(this,arguments);if(p&&typeof p.then==='function'){p.catch(function(){FARM.toast('网络请求失败，请检查网络后重试',true)})}return p}})();
