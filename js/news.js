/* news tab (isolated): reads public.news_items, filled server-side from BBC Russian RSS */
(function(){
 try{
  var view=document.getElementById('v-feed'),seg=document.getElementById('newsSeg'),list=document.getElementById('newsList'),more=document.getElementById('newsMore');
  if(!view||!seg||!list)return;
  /* anonymous read-only REST call: no second auth client, so the login session is untouched */
  var API='https://ivvklbhmmzenpsowwhyk.supabase.co/rest/v1/news_items',KEY='sb_publishable_GddmUPNM1xlB9o5VNj62Sg_jBX1z5V6';
  var PAGE=20,offset=0,busy=false,loadedAt=0;
  function e(v){return v==null?'':String(v).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;').replace(/'/g,'&#39;');}
  function when(t){var d=new Date(t),s=(Date.now()-d.getTime())/1000;if(isNaN(s))return '';if(s<60)return 'только что';if(s<3600)return Math.floor(s/60)+' мин назад';if(s<86400)return Math.floor(s/3600)+' ч назад';return d.toLocaleDateString('ru-RU',{day:'numeric',month:'long'});}
  function safeLink(u){return /^https:\/\/(www\.)?bbc\.(co\.uk|com)\//i.test(u||'')?u:'';}
  function card(n){var u=safeLink(n.link);return (u?'<a class="nitem" href="'+e(u)+'" target="_blank" rel="noopener noreferrer">':'<div class="nitem">')+
   '<div class="nm">'+e(n.source||'BBC')+' · '+e(when(n.published_at))+'</div><b>'+e(n.title)+'</b>'+(n.summary?'<p>'+e(n.summary)+'</p>':'')+
   (u?'<span class="nl">Читать полностью на BBC (может понадобиться VPN)</span></a>':'</div>');}
  async function load(reset){
   if(busy)return;busy=true;
   if(reset){offset=0;list.innerHTML='<div class="nempty">Загружаем новости…</div>';more.style.display='none';}
   try{
    var res=await fetch(API+'?select=id,title,summary,link,source,published_at&order=published_at.desc,id.desc&offset='+offset+'&limit='+PAGE,{headers:{apikey:KEY,Accept:'application/json'}});
    if(!res.ok)throw new Error('HTTP '+res.status);
    var rows=await res.json();if(!Array.isArray(rows))rows=[];
    if(reset)list.innerHTML='';
    if(reset&&!rows.length)list.innerHTML='<div class="nempty">Новостей пока нет. Загляни чуть позже.</div>';
    list.insertAdjacentHTML('beforeend',rows.map(card).join(''));
    offset+=rows.length;loadedAt=Date.now();
    more.style.display=rows.length===PAGE?'':'none';
   }catch(x){if(reset)list.innerHTML='<div class="nempty">Не удалось загрузить новости. Попробуй ещё раз.</div>';}
   busy=false;
  }
  function setMode(news){
   view.classList.toggle('newsmode',news);
   Array.prototype.forEach.call(seg.querySelectorAll('button'),function(b){b.classList.toggle('on',(b.dataset.nv==='news')===news);});
   if(news&&(offset===0||Date.now()-loadedAt>5*60*1000))load(true);
   view.scrollTop=0;
  }
  Array.prototype.forEach.call(seg.querySelectorAll('button'),function(b){b.addEventListener('click',function(){setMode(b.dataset.nv==='news');});});
  more.addEventListener('click',function(){load(false);});
 }catch(err){}
})();
