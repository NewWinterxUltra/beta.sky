/* SkyToken (isolated): карточка в профиле, значок у чужих, кошелёк (пополнение, переводы, QR, второй кошелёк).
   Начисляет и переводит только сервер (RPC sky_*); здесь — интерфейс. */
(function(){
 try{
  var BASE='https://newwinterxultra.github.io/beta.sky/';
  var API='https://ivvklbhmmzenpsowwhyk.supabase.co/rest/v1/',KEY='sb_publishable_GddmUPNM1xlB9o5VNj62Sg_jBX1z5V6';
  var cache={},uid=0,WAL=null;
  function e(v){return v==null?'':String(v).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;').replace(/'/g,'&#39;');}
  function token(){try{var j=JSON.parse(localStorage.getItem('sb-ivvklbhmmzenpsowwhyk-auth-token')||'null');return (j&&j.access_token)||'';}catch(x){return '';}}
  function me(){try{var u=JSON.parse(localStorage.getItem('anon_net_user')||'null');return (u&&!u.guest&&u.username)||'';}catch(x){return '';}}
  function logged(){return !!(me()&&token());}
  async function rpc(fn,body,auth){var h={apikey:KEY,'Content-Type':'application/json',Accept:'application/json'};
   if(auth){var t=token();if(!t)throw new Error('Войди в аккаунт');h.Authorization='Bearer '+t;}
   var r=await fetch(API+'rpc/'+fn,{method:'POST',headers:h,body:JSON.stringify(body||{})}),j=null;try{j=await r.json();}catch(x){}
   if(!r.ok){var m=(j&&(j.message||j.msg))||('Ошибка '+r.status);if(/JWT/i.test(m))m='Сессия устарела — обнови страницу';throw new Error(m);}return j;}
  async function wallet(u,force){var c=cache[u];if(c&&!force&&Date.now()-c.t<30000)return c.w;var w=await rpc('sky_wallet',{p_username:u});cache[u]={w:w,t:Date.now()};return w;}
  async function awards(u){var r=await fetch(API+'sky_awards?select=amount,note,kind,created_at&username=eq.'+encodeURIComponent(u)+'&order=created_at.desc&limit=60',{headers:{apikey:KEY,Accept:'application/json'}});return r.ok?r.json():[];}
  function parts(n){var v=(Math.round((+n||0)*100)/100).toFixed(2).split('.');return {i:v[0].replace(/\B(?=(\d{3})+(?!\d))/g,' '),d:v[1]};}
  function amt(n){var neg=+n<0,p=parts(Math.abs(+n||0));return (neg?'−':'')+p.i+(p.d!=='00'?','+p.d:'');}
  function txn(n){return '№ '+String(n||0).padStart(6,'0');}
  function grp(c){return c?String(c).match(/.{1,4}/g).join(' '):'';}
  function hashCode(u){var A='ABCDEFGHJKLMNPQRSTUVWXYZ23456789',h=2166136261,out='FSKY';for(var i=0;i<u.length;i++){h^=u.charCodeAt(i);h=Math.imul(h,16777619)>>>0;}
   var x=h;for(var k=0;k<20;k++){x=Math.imul(x^(x>>>15),2246822519)>>>0;x=(x+k*2654435761)>>>0;out+=A[x%A.length];}return out;}
  function star(cls){var g='skg'+(++uid);return '<svg class="'+(cls||'')+'" viewBox="0 0 64 64" aria-hidden="true"><defs><linearGradient id="'+g+'a" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset=".55" stop-color="#cfe6ff"/><stop offset="1" stop-color="#8ec2ff"/></linearGradient>'+
   '<linearGradient id="'+g+'b" x1="1" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e9f4ff"/><stop offset="1" stop-color="#6fa8ff"/></linearGradient></defs>'+
   '<path d="M32 2 L38 26 L62 32 L38 38 L32 62 L26 38 L2 32 L26 26 Z" fill="url(#'+g+'a)"/>'+
   '<path d="M32 2 L38 26 L32 32 Z M62 32 L38 38 L32 32 Z M32 62 L26 38 L32 32 Z M2 32 L26 26 L32 32 Z" fill="url(#'+g+'b)" opacity=".55"/>'+
   '<circle cx="32" cy="32" r="3.2" fill="#fff"/></svg>';}
  var SPK='<svg viewBox="0 0 20 20"><path d="M10 0 L12 8 L20 10 L12 12 L10 20 L8 12 L0 10 L8 8 Z" fill="currentColor"/></svg>';
  var QRI='<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><path d="M14 14h.01M17.5 14h.01M14 17.5h.01M17 17l4 4M21 14v.01"/></svg>';
  var CHEV='<svg class="chev" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg>';
  var SPARKS=[[62,30],[49,68],[70,62],[77,80],[38,58],[56,14]];
  function weekText(w){var n=+w.week||0;if(n>0)return '+'+amt(n)+' за эту неделю';return (+w.balance>0)?'Новых поступлений за неделю нет':'Получай SkyToken за достижения';}
  function cardHTML(w){var p=parts(w.balance),who=(w.is_main===false)?(w.name||'Кошелёк'):(w.owner||'');
   return '<div class="skc" role="button" tabindex="0" aria-label="SkyToken: баланс '+e(p.i+','+p.d)+'">'+
    SPARKS.map(function(s,i){return '<span class="spk" style="left:'+s[0]+'%;top:'+s[1]+'%;animation-delay:'+(i*.55)+'s">'+SPK+'</span>';}).join('')+
    '<div class="bal">'+star()+'<span class="num" data-v="'+(+w.balance||0)+'">'+p.i+'<small>.'+p.d+'</small></span><span class="unit">SkyToken</span></div>'+
    '<div class="wk">'+e(weekText(w))+'</div><div class="who">'+e(who)+'</div>'+
    '<button class="chip" type="button" aria-label="QR-код для перевода">'+QRI+'</button><div class="code">'+e(grp(w.code||hashCode(w.owner||'')))+'</div></div>';}
  function fit(card){if(!card)return;var bal=card.querySelector('.bal');if(!bal)return;var W=card.clientWidth;if(!W)return;var max=W*(1-.065-.165),k=1;card.style.setProperty('--k','1');
   for(var n=0;n<12&&bal.scrollWidth>max;n++){k-=.05;card.style.setProperty('--k',k.toFixed(2));}}
  function prep(card){fit(card);if(document.fonts&&document.fonts.ready)document.fonts.ready.then(function(){fit(card);});
   if(window.ResizeObserver){var ro=new ResizeObserver(function(){fit(card);});ro.observe(card);}}
  function countUp(card){var num=card&&card.querySelector('.num');if(!num)return;var to=+num.dataset.v||0;if(!to||matchMedia('(prefers-reduced-motion: reduce)').matches)return;
   var t0=performance.now(),D=900;(function f(t){var k=Math.min(1,(t-t0)/D),v=to*(1-Math.pow(1-k,3)),p=parts(v);num.innerHTML=p.i+'<small>.'+p.d+'</small>';if(k<1)requestAnimationFrame(f);else fit(card);})(t0);}
  function tilt(card){card.addEventListener('pointermove',function(ev){if(ev.pointerType==='touch'&&card.closest('.skw-cards'))return;var r=card.getBoundingClientRect(),x=(ev.clientX-r.left)/r.width,y=(ev.clientY-r.top)/r.height;
    card.classList.add('tilt');card.style.setProperty('--ry',((x-.5)*10).toFixed(2)+'deg');card.style.setProperty('--rx',((.5-y)*8).toFixed(2)+'deg');
    card.style.setProperty('--gx',(x*100).toFixed(1)+'%');card.style.setProperty('--gy',(y*100).toFixed(1)+'%');});
   ['pointerleave','pointerup','pointercancel'].forEach(function(n){card.addEventListener(n,function(){card.classList.remove('tilt');card.style.setProperty('--rx','0deg');card.style.setProperty('--ry','0deg');});});}

  /* ===== листы ===== */
  function sheet(title,html){var m=document.createElement('div');m.className='skm';
   m.innerHTML='<div class="box" role="dialog" aria-label="'+e(title)+'"><div class="hd"><b>'+e(title)+'</b><button class="x" type="button" aria-label="Закрыть">✕</button></div><div class="body">'+html+'</div></div>';
   document.body.appendChild(m);m.addEventListener('click',function(ev){if(ev.target===m||ev.target.closest('.hd .x'))close(m);});return m;}
  function close(m){if(!m||!m.parentNode||m.classList.contains('fx-out'))return;if(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches){m.remove();return;}m.classList.add('fx-out');setTimeout(function(){if(m.parentNode)m.remove();},270);}
  function topLayer(){var l=document.querySelectorAll('.skm:not(.fx-out),.skw:not(.fx-out)');return l.length?l[l.length-1]:null;}
  document.addEventListener('keydown',function(ev){if(ev.key==='Escape'){var t=topLayer();if(t)close(t);}});
  function needLogin(){sheet('SkyToken','<div class="empty">Войди в аккаунт, чтобы пользоваться кошельком и переводить SkyToken.</div>');}
  function msg(m,t,ok){var b=m.querySelector('.skmsg');if(!b){b=document.createElement('div');m.querySelector('.body').appendChild(b);}b.className='skmsg'+(ok?' ok':' bad');b.textContent=t;}

  /* ===== QR ===== */
  var qrP=null;
  function loadQR(){if(window.qrcode)return Promise.resolve(window.qrcode);if(!qrP)qrP=new Promise(function(res,rej){var s=document.createElement('script');
   s.src='https://cdn.jsdelivr.net/npm/qrcode-generator@1.4.4/qrcode.min.js';s.onload=function(){window.qrcode?res(window.qrcode):rej(new Error('qr'));};s.onerror=function(){qrP=null;rej(new Error('qr'));};document.head.appendChild(s);});return qrP;}
  function payLink(code){return BASE+'#pay='+encodeURIComponent(code);}
  function openReceive(w){var code=w.code,link=payLink(code);
   var m=sheet('Получить SkyToken','<div class="qrbox"><div class="qr" aria-label="QR-код для перевода">'+star('qrstar')+'</div></div>'+
    '<p class="qrtxt">Пусть друг отсканирует код камерой телефона — откроется перевод на '+(w.is_main===false?'кошелёк «'+e(w.name)+'»':'твой кошелёк')+'.</p>'+
    '<div class="codebox"><small>Номер кошелька</small><b>'+e(grp(code))+'</b></div>'+
    '<div class="btns"><button class="skbtn" data-a="copy" type="button">Скопировать номер</button><button class="skbtn p" data-a="share" type="button">Поделиться ссылкой</button></div>');
   loadQR().then(function(q){var g=q(0,'H');g.addData(link);g.make();var box=m.querySelector('.qr');if(box)box.insertAdjacentHTML('afterbegin',g.createSvgTag({cellSize:8,margin:0,scalable:true}));})
    .catch(function(){var box=m.querySelector('.qr');if(box)box.innerHTML='<div class="empty">QR-код не загрузился. Можно отправить ссылку или номер.</div>';});
   m.addEventListener('click',async function(ev){var b=ev.target.closest('[data-a]');if(!b)return;
    if(b.dataset.a==='copy'){try{await navigator.clipboard.writeText(code);msg(m,'Номер скопирован',true);}catch(x){msg(m,code,true);}}
    if(b.dataset.a==='share'){var txt='Переведи мне SkyToken в Friends.Sky';try{if(navigator.share){await navigator.share({title:'Friends.Sky',text:txt,url:link});}else{await navigator.clipboard.writeText(link);msg(m,'Ссылка скопирована',true);}}catch(x){}}});}

  /* ===== перевод ===== */
  async function myWallets(){return await rpc('sky_my_wallets',{},true);}
  async function openSend(opt){opt=opt||{};if(!logged()){needLogin();return;}
   var m=sheet('Перевести SkyToken','<div class="empty">Загружаем кошельки…</div>'),ws;
   try{ws=await myWallets();}catch(x){m.querySelector('.body').innerHTML='<div class="empty">'+e(x.message)+'</div>';return;}
   var from=(opt.from&&ws.filter(function(w){return w.id===opt.from;})[0])||ws[0];
   function srcHTML(){return ws.length>1?'<div class="lbl">Откуда</div><div class="seg2">'+ws.map(function(w){return '<button type="button" data-src="'+e(w.id)+'" class="'+(w.id===from.id?'on':'')+'">'+e(w.name)+'<small>'+amt(w.balance)+'</small></button>';}).join('')+'</div>'
    :'<div class="lbl">Откуда</div><div class="srcone">'+e(from.name)+' · <b>'+amt(from.balance)+'</b> SkyToken</div>';}
   function ownChips(){return ws.filter(function(w){return w.id!==from.id;}).map(function(w){return '<button type="button" class="chipbtn" data-own="'+e(w.code)+'">На мой «'+e(w.name)+'»</button>';}).join('');}
   var body=m.querySelector('.body');
   body.innerHTML='<div class="src">'+srcHTML()+'</div>'+
    (opt.locked?'<div class="lbl">Кому</div><div class="dst"><b>'+e(grp(opt.to))+'</b><span id="skWho" class="who2"></span></div><input type="hidden" id="skTo" value="'+e(opt.to)+'">'
     :'<div class="lbl">Номер кошелька получателя</div><input class="skin mono" id="skTo" placeholder="FSKY XXXX XXXX XXXX XXXX XXXX" maxlength="29" autocomplete="off" autocapitalize="characters" spellcheck="false" value="'+e(grp(opt.to||''))+'"><div class="own">'+ownChips()+'</div><div class="who2" id="skWho"></div>')+
    '<div class="lbl">Сколько</div><div class="amtrow"><input class="skin big" id="skAmt" inputmode="decimal" placeholder="0,00" autocomplete="off"><button type="button" class="chipbtn" data-a="all">Всё</button></div>'+
    '<div class="lbl">Комментарий</div><input class="skin" id="skNote" maxlength="80" placeholder="необязательно">'+
    '<button class="skbtn p w" data-a="send" type="button">Перевести</button>';
   var to=body.querySelector('#skTo'),am=body.querySelector('#skAmt'),note=body.querySelector('#skNote'),who=body.querySelector('#skWho'),rt=0;
   function raw(){return to.value.toUpperCase().replace(/[^A-Z0-9]/g,'');}
   async function resolve(){var v=raw();var my=++rt;if(!v){who.textContent='';return;}
    if(!/^FSKY[A-Z0-9]{20}$/.test(v)){who.className='who2';who.textContent=v.length<24?'Номер: FSKY и ещё 20 символов ('+Math.max(0,24-v.length)+' осталось)':'Слишком длинный номер';return;}
    try{var r=await rpc('sky_resolve',{p_to:v});if(my!==rt)return;
     who.className='who2 '+(r?'ok':'bad');who.textContent=r?('→ @'+r.owner+(r.owner===me()?' · твой кошелёк «'+r.name+'»':' · кошелёк «'+r.name+'»')):'Кошелёк с таким номером не найден';}catch(x){}}
   var deb=0;if(!opt.locked)to.addEventListener('input',function(){var c=to.selectionStart===to.value.length;to.value=grp(raw()).slice(0,29);if(c)to.selectionStart=to.selectionEnd=to.value.length;clearTimeout(deb);deb=setTimeout(resolve,300);});if(to.value)resolve();
   body.addEventListener('click',async function(ev){var b=ev.target.closest('button');if(!b)return;
    if(b.dataset.src){from=ws.filter(function(w){return w.id===b.dataset.src;})[0]||from;body.querySelector('.src').innerHTML=srcHTML();body.querySelector('.own').innerHTML=ownChips();return;}
    if(b.dataset.own){to.value=grp(b.dataset.own);resolve();return;}
    if(b.dataset.a==='all'){am.value=String((+from.balance||0).toFixed(2)).replace('.',',');return;}
    if(b.dataset.a==='send'){var v=parseFloat(String(am.value).replace(/\s/g,'').replace(',','.'));
     if(!/^FSKY[A-Z0-9]{20}$/.test(raw())){msg(m,'Введи номер кошелька: FSKY и ещё 20 символов');if(!opt.locked)to.focus();return;}
     if(!(v>=0.01)){msg(m,'Введи сумму от 0,01');am.focus();return;}
     if(v>+from.balance){msg(m,'Недостаточно SkyToken: в кошельке '+amt(from.balance));return;}
     b.disabled=true;b.textContent='Переводим…';
     try{var r=await rpc('sky_transfer',{p_from:from.id,p_to:raw(),p_amount:Math.round(v*100)/100,p_note:note.value.trim()||null},true);
      body.innerHTML='<div class="done">'+star('donestar')+'<b>'+amt(r.amount)+' SkyToken</b><span>переведено '+(r.to===me()?'на кошелёк «'+e(r.to_name)+'»':'@'+e(r.to))+'</span><small>Операция '+txn(r.tx)+' · на '+e(grp(r.to_code))+'</small><small>Осталось: '+amt(r.balance)+'</small></div><button class="skbtn p w" data-a="ok" type="button">Готово</button>';
      cache={};refreshAll();}
     catch(x){b.disabled=false;b.textContent='Перевести';msg(m,x.message);}return;}
    if(b.dataset.a==='ok')close(m);});}

  /* ===== новый кошелёк ===== */
  function openNew(){var m=sheet('Новый кошелёк','<p class="qrtxt" style="text-align:left">Второй кошелёк со своим номером — например, копилка. Награды по-прежнему приходят на основной.</p>'+
    '<div class="lbl">Название</div><input class="skin" id="skWN" maxlength="24" value="Копилка"><button class="skbtn p w" data-a="mk" type="button">Открыть кошелёк</button>');
   m.addEventListener('click',async function(ev){var b=ev.target.closest('[data-a=mk]');if(!b)return;b.disabled=true;
    try{var w=await rpc('sky_open_wallet',{p_name:m.querySelector('#skWN').value.trim()||null},true);close(m);openWallet(w.id);}catch(x){b.disabled=false;msg(m,x.message);}});}

  /* ===== пополнить ===== */
  var RULES=[['❤️','Лайк на твой пост или видео','от другого человека','+0,25'],['💬','Комментарий к твоему посту','','+0,5'],['👤','Новый подписчик','','+2'],
   ['✍️','Первый пост, первое видео','первая история — +5','+10'],['🔥','Пост набрал 5 лайков','10 лайков — ещё +15','+5'],['🏆','Самый популярный пост дня','итоги в 00:05 по Москве','+10'],['👑','Самый популярный пост недели','по понедельникам','+50']];
  function rulesHTML(){return RULES.map(function(r){return '<div class="row"><i>'+r[0]+'</i><div>'+e(r[1])+(r[2]?'<small>'+e(r[2])+'</small>':'')+'</div><b>'+r[3]+'</b></div>';}).join('');}
  function openTopup(w){var m=sheet('Пополнить','<button class="opt" data-a="earn" type="button"><i>⚡</i><span><b>Выполнить действие</b><small>SkyToken за лайки, подписчиков и популярные посты</small></span>'+CHEV+'</button>'+
    '<button class="opt" data-a="ask" type="button"><i>🤝</i><span><b>Попросить перевод</b><small>Покажи QR-код или отправь ссылку другу</small></span>'+CHEV+'</button><div class="rules"></div>');
   m.addEventListener('click',function(ev){var b=ev.target.closest('[data-a]');if(!b)return;
    if(b.dataset.a==='earn'){var r=m.querySelector('.rules');r.innerHTML=r.innerHTML?'':'<h4>Как заработать</h4>'+rulesHTML()+(w.is_main===false?'<p class="qrtxt">Награды приходят на основной кошелёк — потом их можно перевести сюда.</p>':'');}
    if(b.dataset.a==='ask'){close(m);openReceive(w);}});}

  /* ===== экран кошелька ===== */
  function icon(k){return {like:'❤️',comment:'💬',follower:'👤',first:'✍️',hot5:'🔥',hot10:'🔥',top_day:'🏆',top_week:'👑',in:'💸',out:'↗️',shop:'🛍',boost:'🚀',gift:'🎁',gift_sold:'🎁',giveaway:'🎉',refund:'↩️'}[k]||'✦';}
  function when(t){var d=new Date(t);return isNaN(d)?'':d.toLocaleString('ru-RU',{day:'numeric',month:'long',hour:'2-digit',minute:'2-digit'});}
  function histRow(a){var title=a.note||'Награда',sub=when(a.created_at);
   var tail=a.code?' · …'+String(a.code).slice(-4):'';
   if(a.t==='in'){title=a.who&&a.who.indexOf('self:')===0?'С кошелька «'+a.who.slice(5)+'»':'Перевод от @'+a.who;sub=txn(a.tx)+tail+' · '+sub+(a.note?' · '+a.note:'');}
   if(a.t==='out'){title=a.who&&a.who.indexOf('self:')===0?'На кошелёк «'+a.who.slice(5)+'»':'Перевод @'+a.who;sub=txn(a.tx)+tail+' · '+sub+(a.note?' · '+a.note:'');}
   return '<div class="row"><i>'+icon(a.t==='award'||a.t==='spend'||!a.t?a.kind:a.t)+'</i><div>'+e(title)+'<small>'+e(sub)+'</small></div><b class="'+(+a.amount<0?'neg':'')+'">'+(+a.amount<0?'':'+')+amt(a.amount)+'</b></div>';}
  async function openWallet(selId){if(!logged()){needLogin();return;}
   var old=document.getElementById('skyWallet');if(old){old.id='';old.remove();}
   var m=document.createElement('div');m.className='skw';m.id='skyWallet';
   m.innerHTML='<div class="skw-top"><button class="x" type="button" aria-label="Назад">‹</button><b>Кошелёк</b><span></span></div><div class="skw-in"><div class="empty">Загружаем…</div></div>';
   document.body.appendChild(m);m.querySelector('.skw-top .x').addEventListener('click',function(){close(m);});
   WAL={m:m,sel:selId||null};await drawWallet();}
  async function drawWallet(){if(!WAL||!WAL.m.parentNode)return;var m=WAL.m,inn=m.querySelector('.skw-in'),ws;
   try{ws=await myWallets();}catch(x){inn.innerHTML='<div class="empty">'+e(x.message)+'</div>';return;}
   WAL.ws=ws;var idx=Math.max(0,ws.findIndex(function(w){return w.id===WAL.sel;}));WAL.sel=ws[idx].id;
   inn.innerHTML='<div class="skw-cards">'+ws.map(function(w){w.owner=me();return '<div class="skw-slide" data-id="'+e(w.id)+'">'+cardHTML(w)+'</div>';}).join('')+'</div>'+
    (ws.length>1?'<div class="skw-dots">'+ws.map(function(w,i){return '<i class="'+(i===idx?'on':'')+'"></i>';}).join('')+'</div>':'')+
    '<div class="skw-acts">'+
     '<button type="button" data-a="top"><span>＋</span>Пополнить</button>'+
     '<button type="button" data-a="send"><span>↗</span>Перевести</button>'+
     '<button type="button" data-a="qr"><span>'+QRI+'</span>Получить</button>'+
     (ws.length<2?'<button type="button" data-a="new"><span>❖</span>Новый кошелёк</button>':'')+
    '</div><div class="skw-tiles"><button type="button" data-t="shop"><span>🛍</span><b>Магазин</b><small>рамки, цвета, значки</small></button><button type="button" data-t="gifts"><span>🎁</span><b>Подарки</b><small>купить и подарить</small></button><button type="button" data-t="gw"><span>🎉</span><b>Розыгрыши</b><small>разыграй SkyToken</small></button></div><h4 class="skw-h">История · <span id="skwName"></span></h4><div class="skw-hist"><div class="empty">Загружаем…</div></div>';
   var cards=inn.querySelector('.skw-cards');
   inn.querySelectorAll('.skc').forEach(function(c){prep(c);tilt(c);c.querySelector('.chip').addEventListener('click',function(ev){ev.stopPropagation();openReceive(cur());});});
   var slide=cards.children[idx];if(slide)cards.scrollLeft=slide.offsetLeft-cards.offsetLeft;countUp(slide&&slide.querySelector('.skc'));
   var st=0;cards.addEventListener('scroll',function(){clearTimeout(st);st=setTimeout(function(){var i=Math.round(cards.scrollLeft/Math.max(1,cards.clientWidth));i=Math.max(0,Math.min(ws.length-1,i));
     if(ws[i].id!==WAL.sel){WAL.sel=ws[i].id;inn.querySelectorAll('.skw-dots i').forEach(function(d,k){d.classList.toggle('on',k===i);});loadHist();}},90);});
   inn.querySelector('.skw-acts').addEventListener('click',function(ev){var b=ev.target.closest('[data-a]');if(!b)return;var w=cur();
    if(b.dataset.a==='top')openTopup(w);if(b.dataset.a==='send')openSend({from:w.id});if(b.dataset.a==='qr')openReceive(w);if(b.dataset.a==='new')openNew();});
   inn.querySelector('.skw-tiles').addEventListener('click',function(ev){var b=ev.target.closest('[data-t]');if(!b)return;if(b.dataset.t==='shop')openShop();if(b.dataset.t==='gifts')openMyGifts();if(b.dataset.t==='gw')openGiveaways();});
   loadHist();}
  function cur(){return WAL.ws.filter(function(w){return w.id===WAL.sel;})[0]||WAL.ws[0];}
  async function loadHist(){var w=cur(),box=WAL.m.querySelector('.skw-hist'),nm=WAL.m.querySelector('#skwName');if(nm)nm.textContent=w.name;
   try{var h=await rpc('sky_history',{p_wallet:w.id},true);if(cur().id!==w.id)return;
    box.innerHTML=(h&&h.length)?h.map(histRow).join(''):'<div class="empty">Пока пусто. '+(w.is_main?'Награды за достижения появятся здесь.':'Переведи сюда SkyToken с основного кошелька.')+'</div>';}
   catch(x){box.innerHTML='<div class="empty">'+e(x.message)+'</div>';}}
  function refreshAll(){if(WAL&&WAL.m.parentNode)drawWallet();renderOwn(true);}

  /* ===== своя карточка в профиле ===== */
  var own=document.getElementById('skyCard');
  function profName(){var n=document.getElementById('pName'),ed=document.getElementById('pEdit');if(!n||!ed||ed.style.display==='none')return '';var mm=(n.textContent||'').trim().match(/^@?([A-Za-z0-9_.\-]+)/),u=mm?mm[1]:'';return (u&&u!=='anon'&&u!=='guest')?u:'';}
  var ownBusy=false;
  async function renderOwn(force){if(!own||ownBusy)return;var u=profName(),v=document.getElementById('v-profile');
   if(!u){own.hidden=true;own.dataset.u='';return;}
   if(!force&&own.dataset.u===u&&Date.now()-(+own.dataset.t||0)<30000)return;
   if(!force&&v&&!v.classList.contains('on')&&own.dataset.u===u)return;
   ownBusy=true;try{var w=await wallet(u,true),p=parts(w.balance);
    own.innerHTML='<button class="skypill" type="button" aria-label="Открыть кошелёк">Баланс: '+star('st')+'<b>'+p.i+'<small>,'+p.d+'</small></b>'+CHEV+'</button>';
    own.hidden=false;own.dataset.u=u;own.dataset.t=Date.now();own.firstChild.addEventListener('click',function(){openWallet();});}
   catch(x){if(!own.innerHTML)own.hidden=true;}ownBusy=false;}

  /* ===== значок и окно у чужого профиля ===== */
  function fillPills(){var l=document.querySelectorAll('.skypill-slot:not([data-done])');for(var i=0;i<l.length;i++)(function(slot){slot.setAttribute('data-done','1');var u=slot.getAttribute('data-sky');if(!u)return;
   wallet(u).then(function(w){var p=parts(w.balance);slot.innerHTML='<button class="skypill" type="button">Баланс: '+star('st')+'<b>'+p.i+'<small>,'+p.d+'</small></b>'+CHEV+'</button>';
    slot.firstChild.addEventListener('click',function(){openOther(u);});}).catch(function(){});})(l[i]);}
  async function openOther(u){if(u===me()){openWallet();return;}
   var m=sheet('SkyToken · @'+u,'<div class="empty">Загружаем…</div>');
   try{var w=await wallet(u,true),h=await awards(u),p=parts(w.balance);
    m.querySelector('.body').innerHTML='<div class="bigbal">'+star()+'<span class="n">'+p.i+'<small>,'+p.d+'</small></span><span class="u">SkyToken</span></div>'+
     '<div class="ogifts"></div>'+
     '<p class="qrtxt">Чтобы перевести SkyToken, попроси у @'+e(u)+' номер кошелька или QR-код.</p>'+
     '<h4>Награды</h4>'+(h.length?h.map(function(a){return histRow({t:'award',kind:a.kind,note:a.note,amount:a.amount,created_at:a.created_at});}).join(''):'<div class="empty">Пока ни одной награды.</div>');

    giftsOf(u).then(function(l){var og=m.querySelector('.ogifts');if(og&&l.length)og.innerHTML='<h4>Подарки · '+l.length+'</h4><div class="gfwall">'+l.slice(0,12).map(function(g){return giftCard(g,false);}).join('')+'</div>';}).catch(function(){});}
   catch(x){m.querySelector('.body').innerHTML='<div class="empty">Не удалось загрузить. Проверь интернет.</div>';}}

  /* ===== кнопки «Кошелёк» ===== */
  ['sideWallet','btnWallet'].forEach(function(idn){var b=document.getElementById(idn);if(!b)return;b.addEventListener('click',function(){openWallet();});
   b.addEventListener('keydown',function(ev){if(ev.key==='Enter'){openWallet();}});});
  function syncButtons(){var on=logged();['sideWallet','btnWallet'].forEach(function(idn){var b=document.getElementById(idn);if(b)b.style.display=on?'':'none';});}

  /* ===== ссылка из QR: #pay=НОМЕР ===== */
  function payFromHash(){var mm=(location.hash||'').match(/[#&]pay=@?([A-Za-z0-9_.\-]{2,40})/);if(!mm)return;var to=decodeURIComponent(mm[1]);
   try{history.replaceState(null,'',location.pathname+location.search);}catch(x){}
   try{sessionStorage.setItem('sky_pay',to);}catch(x){}
   var t0=Date.now();(function wait(){if(window.__OK&&logged()){pendingPay();return;}
    if(Date.now()-t0>15000||(window.__OK&&Date.now()-t0>4000&&!logged())){sheet('Перевод SkyToken','<div class="empty">Войди в аккаунт — сразу после входа откроется перевод.</div>');return;}setTimeout(wait,400);})();}
  function pendingPay(){var to='';try{to=sessionStorage.getItem('sky_pay')||'';}catch(x){}if(!to||!logged()||!window.__OK)return;try{sessionStorage.removeItem('sky_pay');}catch(x){}
   document.querySelectorAll('.skm').forEach(function(m){close(m);});confirmPay(to);}
  async function confirmPay(code){var c=String(code).toUpperCase().replace(/[^A-Z0-9]/g,'');
   var m=sheet('Перевод по QR-коду','<div class="empty">Проверяем кошелёк…</div>'),body=m.querySelector('.body');
   var r=null;try{if(/^FSKY[A-Z0-9]{20}$/.test(c))r=await rpc('sky_resolve',{p_to:c});}catch(x){}
   if(!r){body.innerHTML='<div class="empty">Кошелёк из этого QR-кода не найден.</div>';return;}
   if(r.owner===me()&&r.is_main){body.innerHTML='<div class="empty">Это QR-код твоего собственного кошелька.</div>';return;}
   body.innerHTML='<div class="done">'+star('donestar')+'<span>Перевести SkyToken</span><b>@'+e(r.owner)+'</b><small>кошелёк «'+e(r.name)+'»</small><small class="mono">'+e(grp(r.code))+'</small></div>'+
    '<div class="btns" style="margin-top:14px"><button class="skbtn" data-a="no" type="button">Отмена</button><button class="skbtn p" data-a="yes" type="button">Перевести</button></div>';
   body.addEventListener('click',function(ev){var b=ev.target.closest('[data-a]');if(!b)return;close(m);if(b.dataset.a==='yes')openSend({to:r.code,locked:true});});}
  addEventListener('hashchange',payFromHash);payFromHash();

  /* ===== магазин, подарки, розыгрыши (всё списание — на сервере) ===== */
  var ITEMS=null,STY={},OWN=null,MYSTY=null,BO=null,BOt=0;
  async function rest(path,auth){var h={apikey:KEY,Accept:'application/json'};if(auth&&token())h.Authorization='Bearer '+token();var r=await fetch(API+path,{headers:h});return r.ok?r.json():[];}
  async function items(){if(!ITEMS){var l=await rest('sky_items?select=code,kind,name,price,data&order=sort');if(l&&l.length)ITEMS=l;}return ITEMS||[];}
  function item(code){return (ITEMS||[]).filter(function(i){return i.code===code;})[0];}
  async function owned(force){if(!OWN||force)OWN=(await rest('sky_owned?select=item_code&username=eq.'+encodeURIComponent(me()))).map(function(x){return x.item_code;});return OWN;}
  async function myStyle(force){if(!MYSTY||force){var l=await rest('sky_style?select=username,frame,color,badge&username=eq.'+encodeURIComponent(me()));MYSTY=l[0]||{frame:null,color:null,badge:null};STY[me()]=MYSTY;}return MYSTY;}
  async function payFrom(){var ws=await myWallets(),w=(WAL&&WAL.ws&&WAL.m&&WAL.m.parentNode)?cur():null;return (w&&ws.filter(function(x){return x.id===w.id;})[0])||ws[0];}
  function closeSheetMain(){var sc=document.querySelector('#sheet.on:not(.fx-ghost) .scrim');if(sc)sc.click();}
  /* подтверждение оплаты: fn(walletId) выполняет покупку на сервере */
  async function pay(title,line,price,fn,done){if(!logged()){needLogin();return;}
   var m=sheet(title,'<div class="empty">Загружаем кошелёк…</div>'),b=m.querySelector('.body'),w;
   try{w=await payFrom();}catch(x){b.innerHTML='<div class="empty">'+e(x.message)+'</div>';return;}
   var enough=+w.balance>=+price;
   b.innerHTML='<div class="done">'+line+'<b>'+amt(price)+' SkyToken</b><small>с кошелька «'+e(w.name)+'» · на балансе '+amt(w.balance)+'</small></div>'+
    (enough?'':'<div class="skmsg bad">Не хватает '+amt(price-w.balance)+' SkyToken. Пополни кошелёк: награды за действия или перевод от друга.</div>')+
    '<div class="btns" style="margin-top:14px"><button class="skbtn" data-a="no" type="button">Отмена</button><button class="skbtn p" data-a="yes" type="button"'+(enough?'':' disabled')+'>Оплатить</button></div>';
   b.addEventListener('click',async function(ev){var t=ev.target.closest('[data-a]');if(!t)return;if(t.dataset.a==='no'){close(m);return;}if(t.dataset.a!=='yes'||m.getAttribute('data-paid'))return;
    m.setAttribute('data-paid','1');t.disabled=true;t.textContent='Оплачиваем…';try{var r=await fn(w.id);cache={};if(done)done(r,m);else{close(m);}refreshAll();}catch(x){m.removeAttribute('data-paid');t.disabled=false;t.textContent='Оплатить';msg(m,x.message);}});}

  /* ---------- магазин ---------- */
  var KINDS=[['frame','Рамка аватарки'],['color','Цвет ника'],['badge','Значок у ника']];
  function preview(it){var u=me()||'you';
   if(it.kind==='frame')return '<div class="shpv"><div class="av a40 skf-'+e(it.code)+'" style="background:linear-gradient(135deg,#8b7cf6,#5b8def)">'+e(u.charAt(0).toUpperCase())+'</div></div>';
   if(it.kind==='color')return '<div class="shpv"><b class="skn-'+e(it.code)+'">@'+e(u)+'</b></div>';
   return '<div class="shpv em">'+e((it.data&&it.data.emoji)||'✦')+'</div>';}
  async function openShop(tab){if(!logged()){needLogin();return;}tab=tab||'look';
   var m=sheet('Магазин SkyToken','<div class="empty">Загружаем…</div>'),b=m.querySelector('.body');
   async function draw(){var L=await items(),O=await owned(true),S=await myStyle(true);
    var h='<div class="seg2 shtabs"><button type="button" data-tab="look" class="'+(tab==='look'?'on':'')+'">Оформление</button><button type="button" data-tab="boost" class="'+(tab==='boost'?'on':'')+'">Продвижение</button><button type="button" data-tab="react" class="'+(tab==='react'?'on':'')+'">Реакции</button></div>';
    if(tab==='look'){KINDS.forEach(function(k){h+='<h4>'+k[1]+'</h4><div class="shgrid">'+L.filter(function(i){return i.kind===k[0];}).map(function(i){var own=O.indexOf(i.code)>=0,on=S[k[0]]===i.code;
      return '<button type="button" class="shi'+(on?' on':'')+'" data-code="'+e(i.code)+'" data-kind="'+k[0]+'">'+preview(i)+'<span>'+e(i.name)+'</span><small>'+(on?'Надето ✓':(own?'Надеть':star('st')+amt(i.price)))+'</small></button>';}).join('')+'</div>';});
     h+='<p class="qrtxt">Купленное видно всем: в Ленте, в чатах и в профиле. Нажми на надетое ещё раз, чтобы снять.</p>';}
    if(tab==='boost'){var bi=item('boost_24'),posts=await rest('posts?select=id,content,image,created_at,repost_from&author_username=eq.'+encodeURIComponent(me())+'&order=created_at.desc&limit=12'),bo=await rest('sky_boosts?select=post_id,until&username=eq.'+encodeURIComponent(me()));
     var bmap={};bo.forEach(function(x){bmap[x.post_id]=x.until;});
     h+='<p class="qrtxt" style="text-align:left">Поднятый пост 24 часа показывается первым в Ленте с пометкой «🚀 Продвигается». Цена — '+amt(bi?bi.price:10)+' SkyToken.</p>';
     h+=posts.length?posts.map(function(p){var t=(p.content||'').trim()||(p.image?'📷 Фото':'Пост');var u=bmap[p.id];
      return '<div class="row"><i>'+(u?'🚀':'📝')+'</i><div>'+e(t.length>70?t.slice(0,70)+'…':t)+'<small>'+(u?'Поднят до '+new Date(u).toLocaleString('ru-RU',{day:'numeric',month:'short',hour:'2-digit',minute:'2-digit'}):new Date(p.created_at).toLocaleDateString('ru-RU',{day:'numeric',month:'long'}))+'</small></div><button class="chipbtn" type="button" data-boost="'+e(p.id)+'">'+(u?'Продлить':'Поднять')+'</button></div>';}).join(''):'<div class="empty">У тебя пока нет постов.</div>';}
    if(tab==='react'){var ri=item('reactions_pack'),has=O.indexOf('reactions_pack')>=0;
     h+='<div class="rxgrid">'+((ri&&ri.data&&ri.data.emojis)||[]).map(function(x){return '<span>'+e(x)+'</span>';}).join('')+'</div>'+
      '<p class="qrtxt">10 особых реакций для сообщений в чатах, группах и каналах. Они появятся в списке реакций под обычными.</p>'+
      (has?'<div class="skmsg ok">Набор куплен — реакции уже доступны ✓</div>':'<button class="skbtn p w" data-buy="reactions_pack" type="button">Купить за '+amt(ri?ri.price:15)+' SkyToken</button>');}
    b.innerHTML=h;}
   b.addEventListener('click',async function(ev){var t=ev.target.closest('button');if(!t)return;
    if(t.dataset.tab){tab=t.dataset.tab;b.innerHTML='<div class="empty">Загружаем…</div>';draw();return;}
    var code=t.dataset.code||t.dataset.buy;
    if(code){var it=item(code),O=OWN||[],S=MYSTY||{};if(!it)return;
     if(O.indexOf(code)<0){pay('Покупка',preview(it)+'<span>«'+e(it.name)+'»</span>',it.price,function(w){return rpc('sky_buy',{p_wallet:w,p_item:code},true);},function(r,pm){close(pm);restyleMe();draw();});return;}
     if(t.dataset.kind){t.disabled=true;try{await rpc('sky_equip',{p_kind:t.dataset.kind,p_item:S[t.dataset.kind]===code?null:code},true);restyleMe();await draw();}catch(x){msg(m,x.message);t.disabled=false;}}return;}
    if(t.dataset.boost){var pid=t.dataset.boost,bi=item('boost_24');pay('Поднять пост','<span style="font-size:40px">🚀</span><span>Поднять пост на 24 часа</span>',bi?bi.price:10,function(w){return rpc('sky_boost',{p_wallet:w,p_post:pid},true);},function(r,pm){close(pm);BO=null;boostFeed();draw();});}});
   draw().catch(function(x){b.innerHTML='<div class="empty">'+e(x.message||'Ошибка')+'</div>';});}

  /* ---------- оформление на сайте ---------- */
  function restyleMe(){delete STY[me()];MYSTY=null;document.querySelectorAll('[data-skd]').forEach(function(n){n.removeAttribute('data-skd');});decorate();}
  var pendSty={};
  async function loadStyles(list){var need=list.filter(function(u){return u&&!(u in STY)&&!pendSty[u];});if(!need.length)return false;
   need.forEach(function(u){pendSty[u]=1;});
   try{var rows=await rest('sky_style?select=username,frame,color,badge&username=in.('+need.map(function(u){return '"'+u.replace(/["\\]/g,'')+'"';}).join(',')+')');
    need.forEach(function(u){STY[u]=null;});rows.forEach(function(r){STY[r.username]=r;});}catch(x){}
   need.forEach(function(u){delete pendSty[u];});return true;}
  function setAv(el,st){if(!el)return;Array.prototype.slice.call(el.classList).forEach(function(c){if(c.indexOf('skf-')===0)el.classList.remove(c);});if(st&&st.frame)el.classList.add('skf-'+st.frame);}
  function setName(el,st){if(!el)return;Array.prototype.slice.call(el.classList).forEach(function(c){if(c.indexOf('skn-')===0)el.classList.remove(c);});
   var old=el.querySelector('.skb');if(old)old.remove();if(!st)return;if(st.color)el.classList.add('skn-'+st.color);
   var it=st.badge&&item(st.badge);if(it&&it.data&&it.data.emoji){var s=document.createElement('span');s.className='skb';s.textContent=it.data.emoji;s.title=it.name;el.appendChild(s);}}
  function targets(){var out=[];
   document.querySelectorAll('article.post .ph').forEach(function(ph){var w=ph.querySelector('[data-act=uprofile][data-id]');if(w)out.push([w.dataset.id,ph.querySelector('.av'),ph.querySelector('.who b')]);});
   document.querySelectorAll('.urow[data-act=dm][data-id]').forEach(function(r){out.push([r.dataset.id,r.querySelector('.av'),r.querySelector('.mid b')]);});
   document.querySelectorAll('.skypill-slot[data-sky]').forEach(function(sl){var hd=sl.previousElementSibling;if(hd)out.push([sl.dataset.sky,hd.querySelector('.av'),hd.querySelector('b')]);});
   var pn=profName();if(pn)out.push([pn,document.getElementById('pAv'),document.getElementById('pName')]);
   var rn=document.getElementById('roomName'),rm=document.getElementById('room');if(rn&&rm&&rm.classList.contains('on')){var mm=(rn.textContent||'').match(/^@([A-Za-z0-9_.\-]+)/);if(mm)out.push([mm[1],document.getElementById('roomAv'),rn]);}
   return out;}
  var decBusy=false;
  async function decorate(){if(decBusy)return;decBusy=true;try{await items();var t=targets();await loadStyles(t.map(function(x){return x[0];}));
   t.forEach(function(x){var st=STY[x[0]];var key=x[0]+'|'+(st?[st.frame,st.color,st.badge].join(','):'-');
    [[x[1],setAv],[x[2],setName]].forEach(function(p){var el=p[0];if(!el)return;var has=el.getAttribute('data-skd')===key&&(!st||!st.badge||el.querySelector('.skb'));if(has)return;p[1](el,st);el.setAttribute('data-skd',key);});});}
   catch(x){}decBusy=false;}

  /* ---------- поднятые посты: первыми в Ленте ---------- */
  async function boostFeed(){var fl=document.getElementById('feedList');if(!fl)return;
   if(!BO||Date.now()-BOt>60000){BOt=Date.now();try{BO=(await rest('sky_boosts?select=post_id,until&order=until.desc')).map(function(x){return x.post_id;});}catch(x){BO=BO||[];}}
   var ids=(BO||[]).filter(function(id){return fl.querySelector('article.post[data-post="'+id+'"]');});
   ids.slice().reverse().forEach(function(id){var a=fl.querySelector('article.post[data-post="'+id+'"]');if(!a)return;
    if(!a.querySelector('.skboost'))a.insertAdjacentHTML('afterbegin','<div class="skboost">🚀 Продвигается</div>');});
   var ok=true;for(var i=0;i<ids.length;i++){var c=fl.children[i];if(!c||c.getAttribute('data-post')!==ids[i]){ok=false;break;}}
   if(!ok)ids.slice().reverse().forEach(function(id){var a=fl.querySelector('article.post[data-post="'+id+'"]');if(a)fl.insertBefore(a,fl.firstChild);});
   fl.querySelectorAll('.skboost').forEach(function(tg){var a=tg.closest('article.post');if(a&&ids.indexOf(a.getAttribute('data-post'))<0)tg.remove();});}

  /* ---------- меню своего поста: «Поднять» ---------- */
  function injectPostMenu(){var sb=document.querySelector('#sheet.on:not(.fx-ghost) #sheetBody');if(!sb||sb.querySelector('.skrow'))return;
   var del=sb.querySelector('button[data-act=delpost][data-id]');if(!del||!logged())return;var pid=del.dataset.id;
   var bt=document.createElement('button');bt.type='button';bt.className='row skrow';bt.innerHTML='<span class="skrowi">🚀</span><span style="flex:1">Поднять пост<small>первым в Ленте на 24 часа · 10 SkyToken</small></span>';
   del.parentNode.insertBefore(bt,del);
   bt.addEventListener('click',function(ev){ev.stopPropagation();ev.preventDefault();closeSheetMain();var bi=item('boost_24');
    pay('Поднять пост','<span style="font-size:40px">🚀</span><span>Поднять пост на 24 часа</span>',bi?bi.price:10,function(w){return rpc('sky_boost',{p_wallet:w,p_post:pid},true);},function(r,pm){close(pm);BO=null;boostFeed();});},true);}

  /* ---------- особые реакции в чатах ---------- */
  async function injectReactions(){var pk=document.querySelector('#sheet.on:not(.fx-ghost) .react-picker');if(!pk||pk.getAttribute('data-sk'))return;pk.setAttribute('data-sk','1');
   var first=pk.querySelector('.react-choice[data-id]');if(!first||!logged())return;var mid=first.dataset.id;await items();var ri=item('reactions_pack');if(!ri)return;
   var has=(await owned()).indexOf('reactions_pack')>=0;
   if(has){(ri.data.emojis||[]).forEach(function(x){var bt=document.createElement('button');bt.className='react-choice skprem';bt.setAttribute('data-act','react');bt.setAttribute('data-id',mid);bt.setAttribute('data-emoji',x);bt.textContent=x;pk.appendChild(bt);});}
   else{var bt=document.createElement('button');bt.type='button';bt.className='react-choice sklock';bt.innerHTML='🔒<small>+10</small>';bt.title='Особые реакции — в магазине SkyToken';pk.appendChild(bt);
    bt.addEventListener('click',function(ev){ev.stopPropagation();closeSheetMain();openShop('react');},true);}}

  /* ---------- подарки ---------- */
  /* подарки: сначала покупаешь в кошельке, потом даришь из «Моих подарков» */
  async function stock(){return await rpc('sky_my_gift_stock',{},true);}
  function groupStock(l){var g={},o=[];l.forEach(function(s){if(!g[s.item]){g[s.item]={item:s.item,name:s.name,emoji:s.emoji,price:s.price,ids:[]};o.push(g[s.item]);}g[s.item].ids.push(s.id);});return o;}
  /* окно «подарить»: from — id купленного подарка (или null — выбрать), to — ник (или пусто) */
  async function openGive(opt){opt=opt||{};if(!logged()){needLogin();return;}
   var m=sheet(opt.to?'Подарок для @'+opt.to:'Подарить подарок','<div class="empty">Загружаем…</div>'),b=m.querySelector('.body'),L,sel=null;
   try{L=groupStock(await stock());}catch(x){b.innerHTML='<div class="empty">'+e(x.message)+'</div>';return;}
   if(!L.length){b.innerHTML='<div class="done"><span class="gfbig">🎁</span><b>У тебя пока нет подарков</b><span>Сначала купи подарок в кошельке — потом его можно будет подарить</span></div><button class="skbtn p w" data-a="shop" type="button">Купить подарок</button>';
    b.querySelector('[data-a=shop]').addEventListener('click',function(){close(m);openMyGifts('buy');});return;}
   b.innerHTML='<div class="lbl">Какой подарок</div><div class="gfgrid">'+L.map(function(g){return '<button type="button" class="gfi" data-st="'+g.ids[0]+'"><span>'+e(g.emoji)+'</span><b>'+e(g.name)+'</b><small>×'+g.ids.length+'</small></button>';}).join('')+'</div>'+
    (opt.to?'':'<div class="lbl">Кому</div><input class="skin" id="gvTo" placeholder="@ник друга" autocomplete="off" autocapitalize="off">')+
    '<div class="lbl">Подпись</div><input class="skin" id="gfMsg" maxlength="120" placeholder="необязательно">'+
    '<label class="gfanon"><input type="checkbox" id="gfAnon"> Анонимно — имя увидит только получатель</label>'+
    '<p class="qrtxt">Подарок появится в профиле получателя. Он сможет обменять его на 80% стоимости.</p>'+
    '<button class="skbtn p w" data-a="give" type="button" disabled>Выбери подарок</button>';
   var gb=b.querySelector('[data-a=give]');
   function pick(id){sel=null;L.forEach(function(g){if(g.ids.indexOf(+id)>=0)sel=g;});b.querySelectorAll('.gfi').forEach(function(x){x.classList.toggle('on',sel&&+x.dataset.st===sel.ids[0]);});if(sel){gb.disabled=false;gb.textContent='Подарить «'+sel.name+'»';}}
   if(opt.from)pick(opt.from);else if(L.length===1)pick(L[0].ids[0]);
   b.addEventListener('click',async function(ev){var t=ev.target.closest('[data-st]');if(t){pick(t.dataset.st);return;}
    if(!ev.target.closest('[data-a=give]')||!sel)return;
    var to=opt.to||(b.querySelector('#gvTo').value||'').trim().replace(/^@/,'');if(!to){msg(m,'Напиши ник друга');return;}if(to===me()){msg(m,'Себе подарить нельзя');return;}
    gb.disabled=true;gb.textContent='Дарим…';var g=sel;
    try{var r=await rpc('sky_give_gift',{p_stock:g.ids[0],p_to:to,p_message:(b.querySelector('#gfMsg').value||'').trim()||null,p_anonymous:b.querySelector('#gfAnon').checked},true);
     b.innerHTML='<div class="done"><span class="gfbig pop">'+e(g.emoji)+'</span><b>Подарок отправлен!</b><span>@'+e(r.to||to)+' увидит его в профиле</span></div><button class="skbtn p w" data-a="ok" type="button">Готово</button>';
     b.querySelector('[data-a=ok]').addEventListener('click',function(){close(m);if(opt.done)opt.done();});}
    catch(x){gb.disabled=false;gb.textContent='Подарить «'+g.name+'»';msg(m,x.message);}});}
  function openGiftPicker(to){if(to===me())return;openGive({to:to});}
  function giftCard(g,mine){var from=g.anonymous&&!g.from?'Анонимно':(g.from?'от @'+g.from+(g.anonymous?' · анонимно':''):'');
   return '<div class="gfc"><span class="gfe">'+e(g.emoji)+'</span><b>'+e(g.name)+'</b><small>'+e(from)+'</small>'+(g.message?'<i>«'+e(g.message)+'»</i>':'')+
    (mine&&g.sell?'<button class="chipbtn" type="button" data-sell="'+e(g.id)+'">Обменять на '+amt(g.sell)+'</button>':'')+'</div>';}
  async function giftsOf(u){return await rpc('sky_user_gifts',{p_username:u},logged());}
  /* раздел «Подарки» в кошельке: Купить · Мои · Полученные */
  async function openMyGifts(tab){if(!logged()){needLogin();return;}tab=tab||'buy';
   var m=sheet('Подарки','<div class="empty">Загружаем…</div>'),b=m.querySelector('.body');
   async function draw(){var h='<div class="seg2 shtabs"><button type="button" data-tab="buy" class="'+(tab==='buy'?'on':'')+'">Купить</button><button type="button" data-tab="mine" class="'+(tab==='mine'?'on':'')+'">Мои</button><button type="button" data-tab="got" class="'+(tab==='got'?'on':'')+'">Полученные</button></div>';
    if(tab==='buy'){var L=(await items()).filter(function(i){return i.kind==='gift';});
     h+='<p class="qrtxt" style="text-align:left;margin-top:10px">Купленный подарок попадёт во вкладку «Мои». Оттуда его можно подарить любому другу.</p><div class="gfgrid">'+
      L.map(function(i){return '<button type="button" class="gfi" data-buyg="'+e(i.code)+'"><span>'+e(i.data.emoji)+'</span><b>'+e(i.name)+'</b><small>'+star('st')+amt(i.price)+'</small></button>';}).join('')+'</div>';}
    if(tab==='mine'){var S=groupStock(await stock());
     h+=S.length?'<div class="gfwall">'+S.map(function(g){return '<div class="gfc"><span class="gfe">'+e(g.emoji)+'</span><b>'+e(g.name)+(g.ids.length>1?' ×'+g.ids.length:'')+'</b><button class="chipbtn" type="button" data-give="'+g.ids[0]+'">Подарить</button></div>';}).join('')+'</div>'
      :'<div class="empty">Пока пусто. Купи подарок во вкладке «Купить».</div>';}
    if(tab==='got'){var l=await giftsOf(me());
     h+=l.length?'<div class="gfwall">'+l.map(function(g){return giftCard(g,true);}).join('')+'</div>':'<div class="empty">Тебе пока ничего не дарили.</div>';}
    b.innerHTML=h;}
   b.addEventListener('click',async function(ev){var t=ev.target.closest('button');if(!t)return;
    if(t.dataset.tab){tab=t.dataset.tab;b.innerHTML='<div class="empty">Загружаем…</div>';draw().catch(function(x){b.innerHTML='<div class="empty">'+e(x.message)+'</div>';});return;}
    if(t.dataset.buyg){var it=item(t.dataset.buyg);if(!it)return;
     pay('Покупка подарка','<span class="gfbig">'+e(it.data.emoji)+'</span><span>«'+e(it.name)+'»</span>',it.price,function(w){return rpc('sky_buy_gift',{p_wallet:w,p_item:it.code},true);},
      function(r,pm){pm.querySelector('.body').innerHTML='<div class="done"><span class="gfbig pop">'+e(it.data.emoji)+'</span><b>Подарок куплен!</b><span>Он лежит во вкладке «Мои» — можно подарить сейчас или позже</span></div><div class="btns"><button class="skbtn" data-a="later" type="button">Позже</button><button class="skbtn p" data-a="now" type="button">Подарить</button></div>';
       pm.querySelector('[data-a=later]').addEventListener('click',function(){close(pm);tab='mine';draw();});
       pm.querySelector('[data-a=now]').addEventListener('click',function(){close(pm);openGive({from:r.id,done:function(){tab='mine';draw();}});});});return;}
    if(t.dataset.give){openGive({from:+t.dataset.give,done:function(){draw();}});return;}
    if(t.dataset.sell){t.disabled=true;try{var r=await rpc('sky_sell_gift',{p_gift:+t.dataset.sell},true);msg(m,'Обменяно: +'+amt(r.amount)+' SkyToken на основной кошелёк',true);cache={};refreshAll();await draw();}catch(x){t.disabled=false;msg(m,x.message);}}});
   draw().catch(function(x){b.innerHTML='<div class="empty">'+e(x.message)+'</div>';});}

  /* ---------- розыгрыши ---------- */
  function left(t){var s=(new Date(t)-Date.now())/1000;if(s<=0)return 'подводим итоги…';if(s<3600)return 'осталось '+Math.ceil(s/60)+' мин';if(s<86400)return 'осталось '+Math.floor(s/3600)+' ч '+Math.floor(s%3600/60)+' мин';return 'осталось '+Math.floor(s/86400)+' дн';}
  async function openGiveaways(){var m=sheet('Розыгрыши SkyToken','<div class="empty">Загружаем…</div>'),b=m.querySelector('.body');
   async function draw(){var l=await rpc('sky_giveaways_list',{},logged());var me0=me();
    b.innerHTML=(logged()?'<button class="skbtn p w" style="margin-top:0" data-a="new" type="button">🎉 Устроить розыгрыш</button>':'')+
     (l.length?l.map(function(g){var r=g.result||{},ws=r.winners||[];
      return '<div class="gwc'+(g.active?' act':'')+'"><div class="gwh"><b>'+e(g.title)+'</b><span>'+amt(g.prize)+' '+star('st')+'</span></div>'+
       '<small>от @'+e(g.creator)+' · победителей: '+g.winners+' · участников: '+g.entries+'</small>'+
       (g.active?'<div class="gwf"><span>⏳ '+e(left(g.ends_at))+'</span>'+(g.creator===me0?'<em>твой розыгрыш</em>':(g.joined?'<em>ты участвуешь ✓</em>':(logged()?'<button class="chipbtn" type="button" data-join="'+g.id+'">Участвовать</button>':'')))+'</div>'
        :'<div class="gwf"><span>🏁 '+(ws.length?'Победители: '+ws.map(function(w){return '@'+e(w);}).join(', ')+' · по '+amt(r.share):'Участников не было — фонд вернулся')+'</span></div>')+'</div>';}).join(''):'<div class="empty">Пока нет розыгрышей. Устрой первый!</div>');}
   b.addEventListener('click',async function(ev){var j=ev.target.closest('[data-join]');if(j){j.disabled=true;try{await rpc('sky_giveaway_join',{p_id:+j.dataset.join},true);await draw();}catch(x){j.disabled=false;msg(m,x.message);}return;}
    if(ev.target.closest('[data-a=new]')){close(m);openGwNew();}});
   draw().catch(function(x){b.innerHTML='<div class="empty">'+e(x.message)+'</div>';});}
  function openGwNew(){if(!logged()){needLogin();return;}var hrs=24;
   var m=sheet('Новый розыгрыш','<div class="lbl">Название</div><input class="skin" id="gwT" maxlength="80" placeholder="Например: «Разыгрываю 10 SkyToken»">'+
    '<div class="lbl">Призовой фонд</div><input class="skin big" id="gwP" inputmode="decimal" placeholder="0,00">'+
    '<div class="lbl">Победителей</div><div class="seg2" id="gwW">'+[1,2,3,5,10].map(function(n){return '<button type="button" data-w="'+n+'" class="'+(n===1?'on':'')+'">'+n+'</button>';}).join('')+'</div>'+
    '<div class="lbl">Длительность</div><div class="seg2" id="gwH">'+[[1,'1 ч'],[6,'6 ч'],[24,'1 день'],[72,'3 дня'],[168,'7 дней']].map(function(x){return '<button type="button" data-h="'+x[0]+'" class="'+(x[0]===24?'on':'')+'">'+x[1]+'</button>';}).join('')+'</div>'+
    '<p class="qrtxt">Фонд спишется сразу. Когда время выйдет, сервер случайно выберет победителей и разделит приз поровну. Если никто не участвовал — фонд вернётся.</p>'+
    '<button class="skbtn p w" data-a="go" type="button">Дальше</button>'),b=m.querySelector('.body'),wn=1;
   b.addEventListener('click',function(ev){var t=ev.target.closest('button');if(!t)return;
    if(t.dataset.w){wn=+t.dataset.w;b.querySelectorAll('#gwW button').forEach(function(x){x.classList.toggle('on',x===t);});return;}
    if(t.dataset.h){hrs=+t.dataset.h;b.querySelectorAll('#gwH button').forEach(function(x){x.classList.toggle('on',x===t);});return;}
    if(t.dataset.a==='go'){var title=b.querySelector('#gwT').value.trim(),pr=parseFloat(String(b.querySelector('#gwP').value).replace(/\s/g,'').replace(',','.'));
     if(!title){msg(m,'Придумай название');return;}if(!(pr>=1)){msg(m,'Призовой фонд — минимум 1 SkyToken');return;}pr=Math.round(pr*100)/100;close(m);
     pay('Розыгрыш','<span style="font-size:40px">🎉</span><span>«'+e(title)+'» · победителей: '+wn+'</span>',pr,function(w){return rpc('sky_giveaway_create',{p_wallet:w,p_title:title,p_prize:pr,p_winners:wn,p_hours:hrs},true);},function(r,pm){close(pm);openGiveaways();});}});}

  /* ===== следим за профилями ===== */
  var pend=false;function tick(){if(pend)return;pend=true;requestAnimationFrame(function(){pend=false;fillPills();renderOwn(false);syncButtons();pendingPay();decorate();boostFeed();injectPostMenu();injectReactions();});}
  new MutationObserver(tick).observe(document.body,{childList:true,subtree:true,characterData:true,attributes:true,attributeFilter:['class']});
  document.addEventListener('visibilitychange',function(){if(!document.hidden)renderOwn(true);});
  addEventListener('storage',syncButtons);
  tick();
 }catch(err){}
})();
