(function(){
'use strict';
function id(x){return document.getElementById(x);}
function qs(s,r){return (r||document).querySelector(s);}
function qa(s,r){return Array.prototype.slice.call((r||document).querySelectorAll(s));}
function ic(n,c){return '<svg class="ic '+(c||'')+'"><use href="#i-'+n+'"/></svg>';}
if(!window.supabase||!window.supabase.createClient){id('boot').classList.add('on');id('bootMsg').textContent='Библиотека Supabase не загрузилась. Проверь интернет и обнови.';window.__OK=true;return;}
var sb=window.supabase.createClient('https://ivvklbhmmzenpsowwhyk.supabase.co','sb_publishable_GddmUPNM1xlB9o5VNj62Sg_jBX1z5V6',{auth:{persistSession:true,autoRefreshToken:true,detectSessionInUrl:true}});
var PAGE=12,NRE=/^[a-zA-Z0-9_]{3,20}$/;
var QUAL={eco:{w:256,h:192,fps:3,q:.36},normal:{w:320,h:240,fps:5,q:.42},high:{w:400,h:300,fps:7,q:.46}};
var replyTarget=null;var draftSaveTimer=null;var draftKey='';var selectedQuote='';
var S={user:null,tab:'feed',posts:[],page:0,done:false,filter:'all',q:'',likes:{},reposts:{},cc:{},
users:[],uhtml:'',blocked:[],online:{},peer:null,msgs:[],sig:'',last:{},unread:{},read:{},top:0,first:true,
videos:[],vlikes:{},vseen:{},vmute:true,vmode:'feed',stories:{},seen:{},my:[],myv:[],pt:'posts',
sound:localStorage.getItem('an_sound')!=='0',hap:localStorage.getItem('an_hap')!=='0',
net:{api:'',url:'',user:'',pass:''},call:{mode:'auto',q:'normal'},ice:null,iceAt:0,typAt:0,typT:null,
chatPoll:null,gPoll:null,lobby:null,self:null,drawer:null,cmts:[],roomOpen:false,space:null};
var C={pc:null,local:null,peer:null,video:false,inc:false,offer:null,inIce:[],outIce:[],can:false,state:'idle',mode:'p2p',mic:true,cam:true,spk:true,face:'user',ring:null,p2p:null,tick:null,t0:0,relayWait:false,fb:null};
var CH={},REC={stream:null,rec:null,chunks:[],t0:0,timer:null,face:'user',blob:null,dur:0,image:null},VREC={stream:null,rec:null,chunks:[],timer:null,cancelled:false},CREC={stream:null,rec:null,chunks:[],timer:null,cancelled:false};
function esc(v){return v==null?'':String(v).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;').replace(/'/g,'&#39;');}
function richText(t){return esc(t).replace(/(^|[^\p{L}\p{N}_&#])#([\p{L}\p{N}_]{2,30})/gu,function(m,p,n){return /^\d+$/.test(n)?m:p+'<a class="hashtag" data-act="tag" data-id="'+n+'">#'+n+'</a>';}).replace(/(^|[^\w&@])@([A-Za-z0-9_]{3,20})/g,function(m,p,n){return p+'<a class="mention" data-act="uprofile" data-id="'+n+'">@'+n+'</a>';});}
function linkify(v){return String(v||'').split(/(https?:\/\/[^\s<]+|www\.[^\s<]+)/gi).map(function(part){if(!/^(https?:\/\/|www\.)/i.test(part))return richText(part);var url=part.replace(/[),.!?;:]+$/,'');var tail=part.slice(url.length);var href=/^www\./i.test(url)?'https://'+url:url;return '<a class="textlink" href="'+esc(href)+'" target="_blank" rel="noopener noreferrer">'+esc(url)+'</a>'+esc(tail);}).join('');}
function me(){return S.user?S.user.username:'';}
function guest(){return !S.user||S.user.guest===true;}
function mob(){return window.innerWidth<900;}
function hap(n){if(S.hap&&navigator.vibrate){try{navigator.vibrate(n||8);}catch(e){}}}
function hs(s){var h=0,i;for(i=0;i<s.length;i++)h=(h*31+s.charCodeAt(i))|0;return Math.abs(h);}
function GR(){return ['var(--av1)','var(--av2)','var(--av3)','var(--av4)','var(--av5)','var(--av6)'];}
function grad(u){return GR()[hs(u||'?')%6];}
function av(u,a,c){return '<div class="av '+c+'" style="background:'+grad(u)+'">'+(a?'<img src="'+esc(a)+'" alt="">':esc((u||'?').charAt(0).toUpperCase()))+'</div>';}
function avp(el,u,a){if(!el)return;el.style.background=grad(u);el.innerHTML=a?'<img src="'+esc(a)+'" alt="">':esc((u||'?').charAt(0).toUpperCase());}
function ago(t){var d=new Date(t),s=(Date.now()-d.getTime())/1000;if(isNaN(s))return '';if(s<45)return 'только что';if(s<3600)return Math.floor(s/60)+' мин';if(s<86400)return Math.floor(s/3600)+' ч';if(s<172800)return 'вчера';return d.toLocaleDateString('ru-RU',{day:'2-digit',month:'short'});}
function hm(t){var d=new Date(t);return isNaN(d.getTime())?'':d.toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit'});}
function day(t){var d=new Date(t);return isNaN(d.getTime())?'':d.toLocaleDateString('ru-RU',{day:'2-digit',month:'long'});}
function num(n){n=n||0;return n>=1000?(n/1000).toFixed(1).replace('.0','')+'k':''+n;}
function dur(s){s=Math.round(s||0);return Math.floor(s/60)+':'+String(s%60).padStart(2,'0');}
function deb(f,ms){var t;return function(){var a=arguments,c=this;clearTimeout(t);t=setTimeout(function(){f.apply(c,a);},ms);};}
function cp(t){if(navigator.clipboard&&navigator.clipboard.writeText)return navigator.clipboard.writeText(t).then(function(){return true;}).catch(function(){return lc(t);});return Promise.resolve(lc(t));}
function lc(t){try{var a=document.createElement('textarea');a.value=t;a.style.cssText='position:fixed;opacity:0';document.body.appendChild(a);a.select();var ok=document.execCommand('copy');document.body.removeChild(a);return ok;}catch(e){return false;}}
function img(file,mw,q){mw=mw||1000;q=q||.74;return new Promise(function(res,rej){
if(!file||!/^image\//.test(file.type)){rej(new Error('img'));return;}
var r=new FileReader();r.onerror=function(){rej(new Error('read'));};
r.onload=function(e){var im=new Image();im.onerror=function(){rej(new Error('dec'));};im.onload=function(){try{
var w=im.width,h=im.height;if(w>mw){h=Math.round(h*mw/w);w=mw;}
var c=document.createElement('canvas');c.width=w;c.height=h;c.getContext('2d').drawImage(im,0,0,w,h);res(c.toDataURL('image/jpeg',q));}catch(x){rej(x);}};im.src=e.target.result;};
r.readAsDataURL(file);});}
var Snd={ctx:null,ri:null,
init:function(){if(this.ctx)return;try{var A=window.AudioContext||window.webkitAudioContext;if(A)this.ctx=new A();}catch(e){}},
res:function(){this.init();if(this.ctx&&this.ctx.state==='suspended')this.ctx.resume().catch(function(){});},
t:function(f,d,ty,v,dl){if(!S.sound)return;this.res();if(!this.ctx)return;try{var t0=this.ctx.currentTime+(dl||0),o=this.ctx.createOscillator(),g=this.ctx.createGain();
o.type=ty||'sine';o.frequency.setValueAtTime(f,t0);g.gain.setValueAtTime(.0001,t0);g.gain.exponentialRampToValueAtTime(v||.06,t0+.015);g.gain.exponentialRampToValueAtTime(.0001,t0+d);
o.connect(g);g.connect(this.ctx.destination);o.start(t0);o.stop(t0+d+.03);}catch(e){}},
send:function(){this.t(660,.09,'triangle',.05);this.t(990,.08,'triangle',.03,.05);},recv:function(){this.t(520,.11,'sine',.05);this.t(780,.09,'sine',.03,.06);},
like:function(){this.t(880,.07,'triangle',.05);this.t(1320,.06,'triangle',.028,.04);},ok:function(){this.t(523,.09,'sine',.05);this.t(784,.13,'sine',.04,.08);},
err:function(){this.t(190,.17,'sawtooth',.03);},hang:function(){this.t(400,.11,'sine',.05);this.t(250,.18,'sine',.04,.1);},
ring:function(k){this.stopRing();var s=this,p=function(){if(k==='in'){s.t(880,.17,'sine',.07);s.t(1174,.17,'sine',.05,.21);}else s.t(440,.33,'sine',.05);};p();this.ri=setInterval(p,k==='in'?1700:2600);},
stopRing:function(){if(this.ri){clearInterval(this.ri);this.ri=null;}}};
function paintSound(){var b=id('btnSound');b.innerHTML=ic(S.sound?'spk':'mute');b.classList.toggle('on',S.sound);}
function toast(m,k,al,af,ttl){var box=id('toasts'),t=document.createElement('div');t.className='toast '+(k||'info');
t.innerHTML='<span class="bar"></span><span>'+esc(m)+'</span>';
if(al&&af){var b=document.createElement('button');b.textContent=al;b.onclick=function(){try{af();}catch(e){}cl();};t.appendChild(b);}
box.appendChild(t);while(box.children.length>3)box.removeChild(box.firstChild);
var tm=setTimeout(cl,ttl||(al?7000:3600));
function cl(){clearTimeout(tm);if(!t.parentNode)return;t.classList.add('out');setTimeout(function(){if(t.parentNode)t.parentNode.removeChild(t);},300);}
if(k==='err')Snd.err();}
var dres=null;
function dlg(o){return new Promise(function(r){dres=r;id('dlgTitle').textContent=o.title||'';id('dlgText').textContent=o.text||'';
var i=id('dlgInput');if(o.input){i.classList.add('on');i.value=o.value||'';i.placeholder=o.ph||'';}else{i.classList.remove('on');i.value='';}
var ok=id('dlgOk');ok.textContent=o.ok||'ОК';ok.className='btn '+(o.danger?'d':'p');id('dlgCancel').textContent=o.cancel||'Отмена';id('dlgCancel').style.display=o.hideCancel?'none':'';
id('dlg').classList.add('on');hap();setTimeout(function(){if(o.input)i.focus();},80);});}
function dclose(v){id('dlg').classList.remove('on');var r=dres;dres=null;if(r)r(v);}
var recoveryBusy=false;
sb.auth.onAuthStateChange(function(event,session){
 if(event!=='PASSWORD_RECOVERY'||recoveryBusy)return;
 recoveryBusy=true;
 setTimeout(async function(){
  try{
   var d=await dlg({title:'Новый пароль',text:'Придумай новый пароль длиной не менее 8 символов.',input:true,ph:'Новый пароль',ok:'Сохранить'});
   if(!d||!d.ok){await sb.auth.signOut();bye(true);aerr('Сброс пароля отменён. Запроси новую ссылку.');return;}
   var np=String(d.value||'');
   if(np.length<8){aerr('Пароль должен быть не короче 8 символов. Запроси новую ссылку и повтори.');await sb.auth.signOut();bye(true);return;}
   var changed=await sb.auth.updateUser({password:np});
   if(changed.error)throw changed.error;
   await sb.auth.signOut();
   bye(true);
   aerr('Пароль изменён. Теперь войди с новым паролем.');
   toast('Пароль успешно изменён','ok');
  }catch(e){aerr('Не удалось изменить пароль. Запроси новую ссылку и попробуй снова.');}
  finally{recoveryBusy=false;}
 },250);
});
var sheetOn=false;
function sheet(title,html,onOpen){id('sheetTitle').textContent=title;id('sheetBody').innerHTML=html;id('sheetPanel').style.transform='';id('sheet').classList.add('on');sheetOn=true;hap();if(onOpen)onOpen(id('sheetBody'));}
function closeSheet(){if(!sheetOn)return;stopCircleRec(true);sheetOn=false;id('sheet').classList.remove('on');id('sheetBody').innerHTML='';S.drawer=null;}
function row(act,i,label,sub,icn,danger,tail){return '<button class="row'+(danger?' d':'')+'" data-act="'+act+'"'+(i?' data-id="'+esc(i)+'"':'')+'>'+ic(icn||'check')+'<span style="flex:1">'+esc(label)+(sub?'<small>'+esc(sub)+'</small>':'')+'</span>'+(tail||'')+'</button>';}
var amode='login';
function save(){try{var u=S.user?Object.assign({},S.user):null;if(u){delete u.password;delete u.auth_user_id;delete u.contact_email;}localStorage.setItem('anon_net_user',JSON.stringify(u));}catch(e){}}
function aerr(m){id('authErr').textContent=m||'';}
async function preview(){try{
var u=await sb.from('users').select('id',{count:'exact',head:true}),p=await sb.from('posts').select('*',{count:'exact',head:true}),v=await sb.from('videos').select('*',{count:'exact',head:true});
id('sUsers').textContent=(u.count||0).toLocaleString('ru-RU');id('sPosts').textContent=(p.count||0).toLocaleString('ru-RU');id('sVideos').textContent=(v.count||0).toLocaleString('ru-RU');}catch(e){}}
async function anon(){asGuest();}
async function finishInviteOtp(email,username,button,successText,password){var masked=email.replace(/^(.{2})[^@]*(@.*)$/,'$1••••$2');var ask=await dlg({title:'Код из письма',text:'Мы отправили код приглашения на '+masked+'. Введи 6 цифр из последнего письма.',input:true,ph:'123456',ok:'Подтвердить'});if(!ask||!ask.ok){aerr('Подтверждение не завершено. Попробуй войти и запросить код ещё раз.');button.disabled=false;return false;}var code=String(ask.value||'').replace(/\s/g,'');if(!/^\d{6}$/.test(code)){aerr('Код должен состоять из 6 цифр.');button.disabled=false;return false;}var verified=await sb.auth.verifyOtp({email,token:code,type:'invite'});if(verified.error||!verified.data||!verified.data.user){aerr('Код не подошёл. Введи код из последнего письма-приглашения.');button.disabled=false;return false;}if(password){var changed=await sb.auth.updateUser({password});if(changed.error){aerr('Email подтверждён, но пароль не удалось сохранить. Не выходи из аккаунта; попробуй изменить пароль в профиле.');button.disabled=false;return false;}}var profile=await sb.from('users').select('id,username,bio,avatar,created_at,music_url,music_title,ban_until,mute_until').ilike('username',username).maybeSingle();if(profile.error||!profile.data){aerr('Email подтверждён, но профиль не найден. Обратись к администратору.');button.disabled=false;return false;}S.user=Object.assign({},profile.data,{auth_user_id:verified.data.user.id,anon:false,guest:false});var role=await sb.from('account_roles').select('role').eq('auth_user_id',verified.data.user.id).maybeSingle();if(role.data)S.user.role=role.data.role;save();Snd.ok();toast(successText,'ok');await enter();button.disabled=false;return true;}
async function resetAdminPassword(){var email=id('authEmail').value.trim();if(!email){var d=await dlg({title:'Восстановление пароля',text:'Введи email, привязанный к аккаунту Friends.Sky.',input:true,ok:'Получить код'});if(!d||!d.ok)return;email=(d.value||'').trim();}email=email.toLowerCase();if(!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)){aerr('Укажи корректный email');return;}var b=id('authReset');b.disabled=true;try{var sent=await sb.auth.resetPasswordForEmail(email);if(sent.error)throw sent.error;var ask=await dlg({title:'Код восстановления',text:'Введи код из письма, отправленного на '+email+'.',input:true,ph:'12345678',ok:'Проверить код'});if(!ask||!ask.ok){aerr('Восстановление отменено.');b.disabled=false;return;}var code=String(ask.value||'').replace(/\s/g,'');if(!/^\d{6,8}$/.test(code)){aerr('Введи код из письма (6–8 цифр).');b.disabled=false;return;}var verified=await sb.auth.verifyOtp({email,token:code,type:'recovery'});if(verified.error||!verified.data||!verified.data.user)throw new Error('invalid_recovery_code');var pass=await dlg({title:'Новый пароль',text:'Придумай новый пароль длиной не менее 8 символов.',input:true,ph:'Новый пароль',ok:'Сохранить пароль'});if(!pass||!pass.ok){await sb.auth.signOut({scope:'local'});aerr('Смена пароля отменена.');b.disabled=false;return;}var next=String(pass.value||'');if(next.length<8){aerr('Пароль должен быть не короче 8 символов.');b.disabled=false;return;}var changed=await sb.auth.updateUser({password:next});if(changed.error)throw changed.error;await sb.auth.signOut({scope:'local'});aerr('Пароль успешно изменён. Теперь войди с новым паролем.');toast('Пароль обновлён','ok');}catch(e){aerr(e&&e.message==='invalid_recovery_code'?'Неверный или просроченный код. Запроси новый.':'Не удалось восстановить пароль. Проверь email и шаблон письма с кодом.');}b.disabled=false;}
async function login(){amode=(qs('.atab.on')||{}).dataset.m||amode;var u=id('authUser').value.trim().replace(/^@/,''),p=id('authPass').value,email=id('authEmail').value.trim();aerr('');
if(!u||!p){aerr('Введи ник и пароль');return;}if(!NRE.test(u)){aerr('Ник: 3–20 символов, латиница, цифры, _');return;}if(p.length<(amode==='reg'?8:4)){aerr(amode==='reg'?'Пароль должен быть не короче 8 символов':'Введи пароль');return;}
if(amode==='reg'&&(!email||!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))){aerr('Укажи корректный email — он обязателен для регистрации');return;}
var b=id('authGo');b.disabled=true;
try{
 var call=await sb.functions.invoke('anonet-auth',{body:{action:amode==='reg'?'register':'login',username:u,password:p,email:email||null}});
 if(call.data&&call.data.invited){await finishInviteOtp(email,u,b,'Аккаунт подтверждён',p);return;}if(call.error||!call.data||!call.data.session){var errBody=null;try{if(call.error&&call.error.context&&call.error.context.clone)errBody=await call.error.context.clone().json();}catch(e){}var code=(call.data&&call.data.error)||(errBody&&errBody.error);var httpStatus=call.error&&call.error.context&&call.error.context.status;aerr(httpStatus===429?'Слишком много попыток входа. Подожди 60 секунд и попробуй один раз снова.':code==='username_unavailable'?'Этот ник уже занят':code==='admin_setup_required'?'Администратор создаётся отдельно с подтверждением реального email':code==='admin_email_unverified'?'Для администратора нужен подтверждённый настоящий email':code==='admin_email_required'?'Укажи настоящий email администратора':code==='email_required'?'Для регистрации обязательно укажи email':code==='email_unverified'?'Сначала подтверди email по письму из Friends.Sky':code==='email_in_use_or_invite_failed'?'Этот email уже используется или письмо не удалось отправить':code==='admin_invite_failed'?'Не удалось отправить приглашение. Проверь настройки email в Supabase':code==='server_not_configured'?'Авторизация ещё не настроена на сервере':code==='account_link_failed'?'Не удалось безопасно привязать старый аккаунт':code==='legacy_password_reset_required'?'Старый пароль слишком короткий. Нужен безопасный сброс пароля через администратора':code==='password_too_short'?'Пароль должен быть не короче 8 символов':code==='rate_limited'?'Для этого email уже отправляли приглашение. Используй самое последнее письмо; повторный код можно запросить через час':code==='registration_failed'?'Не удалось создать аккаунт':code==='account_banned'?'Аккаунт заблокирован администратором':code==='invalid_credentials'?(u.toLowerCase()==='newwinterxultra'?'Старый пароль больше не действует. Нажми «Забыли пароль?» и задай новый через email.':'Неверный ник или пароль'):'Сервер авторизации недоступен');b.disabled=false;return;}
 var ss=call.data.session;S.mustChangePassword=!!call.data.must_change_password;if(S.mustChangePassword)localStorage.setItem('an_must_change_password','1');else localStorage.removeItem('an_must_change_password');var sr=await sb.auth.setSession({access_token:ss.access_token,refresh_token:ss.refresh_token});
 if(sr.error)throw sr.error;
 if(call.data.email_required){
  var ask=await dlg({title:'Подтверди почту',text:'Для продолжения всем аккаунтам Friends.Sky теперь нужна настоящая почта. Введи адрес — мы отправим приглашение для подтверждения. После перехода по ссылке войди с тем же ником и паролем.',input:true,ok:'Отправить письмо'});
  if(!ask||!ask.ok){await sb.auth.signOut();aerr('Без подтверждённой почты войти нельзя.');b.disabled=false;return;}
  var bindEmail=(ask.value||'').trim().toLowerCase();
  if(!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(bindEmail)){await sb.auth.signOut();aerr('Укажи корректный email.');b.disabled=false;return;}
  var bindPassword=p;
  if(bindPassword.length<8){
   var choosePass=await dlg({title:'Задай новый пароль',text:'Для привязанного email нужен пароль не короче 8 символов. Введи новый пароль — он будет использоваться при следующем входе.',input:true,ph:'Новый пароль',ok:'Продолжить'});
   if(!choosePass||!choosePass.ok){await sb.auth.signOut();aerr('Привязка почты отменена.');b.disabled=false;return;}
   bindPassword=String(choosePass.value||'');
   if(bindPassword.length<8){await sb.auth.signOut();aerr('Пароль должен быть не короче 8 символов.');b.disabled=false;return;}
  }
  var bind=await sb.functions.invoke('anonet-auth',{body:{action:'link_email',email:bindEmail,password:bindPassword}});
  await sb.auth.signOut();
  if(bind.error||!bind.data||!bind.data.invited){var bindCode=bind.data&&bind.data.error;aerr(bindCode==='email_in_use_or_invite_failed'?'Этот email уже используется или письмо не удалось отправить':'Не удалось привязать почту. Попробуй другой адрес или повтори позже.');b.disabled=false;return;}
  await finishInviteOtp(bindEmail,u,b,'Почта привязана, аккаунт готов к работе');return;
 }
 var otpEmail=String(ss.user&&ss.user.email||'').trim().toLowerCase();
 if(!otpEmail||otpEmail.endsWith('@accounts.anonet.invalid')||!ss.user.email_confirmed_at){await sb.auth.signOut({scope:'local'});aerr('Для входа нужна подтверждённая почта.');b.disabled=false;return;}
 await sb.auth.signOut({scope:'local'});
 var otpSend=await sb.auth.signInWithOtp({email:otpEmail,options:{shouldCreateUser:false}});
 if(otpSend.error){aerr(otpSend.error.message&&otpSend.error.message.toLowerCase().includes('rate')?'Код уже отправлялся недавно. Подожди минуту и попробуй снова.':'Не удалось отправить код на почту. Проверь настройки email в Supabase.');b.disabled=false;return;}
 var maskedEmail=otpEmail.replace(/^(.{2})[^@]*(@.*)$/,'$1••••$2');
 var otpAsk=await dlg({title:'Проверь почту',text:'Мы отправили одноразовый код на '+maskedEmail+'. Введи 6 цифр, чтобы завершить вход.',input:true,ph:'123456',ok:'Подтвердить код'});
 if(!otpAsk||!otpAsk.ok){aerr('Вход не завершён: введи код из письма.');b.disabled=false;return;}
 var otpCode=String(otpAsk.value||'').replace(/\s/g,'');
 if(!/^\d{6}$/.test(otpCode)){aerr('Код должен состоять из 6 цифр.');b.disabled=false;return;}
 var otpCheck=await sb.auth.verifyOtp({email:otpEmail,token:otpCode,type:'email'});
 if(otpCheck.error||!otpCheck.data||!otpCheck.data.user){aerr('Неверный или просроченный код. Запроси новый и попробуй ещё раз.');b.disabled=false;return;}
 ss=otpCheck.data;
 var pr=await sb.from('users').select('id,username,bio,avatar,created_at,music_url,music_title,ban_until,mute_until').ilike('username',u).maybeSingle();
 if(pr.error||!pr.data)throw new Error('profile_missing');
 S.user=Object.assign({},pr.data,{auth_user_id:ss.user.id,anon:false,guest:false});var roleRow=await sb.from('account_roles').select('role').eq('auth_user_id',ss.user.id).maybeSingle();if(roleRow.data)S.user.role=roleRow.data.role;save();Snd.ok();toast(amode==='reg'?'Аккаунт создан':'С возвращением, @'+u,'ok');await enter();
}catch(e){aerr('Не удалось выполнить вход. Проверь соединение и попробуй снова.');}
b.disabled=false;}
function asGuest(){S.user={id:null,username:'guest',bio:'Гость',avatar:'',guest:true,anon:false};enter();toast('Гостевой режим: только просмотр','info');}
function need(){if(S.mustChangePassword){toast('Сначала задай новый пароль','warn');editProfile(true);return false;}if(S.user&&S.user.ban_until&&new Date(S.user.ban_until).getTime()>Date.now()){toast('Аккаунт заблокирован администратором','err');return false;}if(S.user&&S.user.mute_until&&new Date(S.user.mute_until).getTime()>Date.now()){toast('На аккаунте действует мут до '+new Date(S.user.mute_until).toLocaleString('ru-RU'),'warn');return false;}if(!guest())return true;dlg({title:'Нужен аккаунт',text:'Гостевой режим позволяет только смотреть. Создай аккаунт, чтобы публиковать, ставить реакции и писать сообщения.',ok:'Регистрация',cancel:'Позже'}).then(function(r){if(r&&r.ok){bye(true);setTimeout(function(){var t=qs('.atab[data-m="reg"]');if(t)t.click();},80);}});return false;}
function bye(soft){try{if(S.lobby){sb.removeChannel(S.lobby);S.lobby=null;}if(S.self){sb.removeChannel(S.self);S.self=null;}Object.keys(CH).forEach(drop);}catch(e){}
clearInterval(S.chatPoll);clearInterval(S.gPoll);Snd.stopRing();Relay.stop();pauseVids();closeRoom();stopRec(true);
localStorage.removeItem('anon_net_user');
if(soft){S.user=null;S.posts=[];S.videos=[];id('app').classList.remove('on');id('auth').classList.add('on');preview();return;}location.reload();}
async function loadBlockList(){if(guest()){S.blocked=[];return;}try{var r=await sb.functions.invoke('anonet-auth',{body:{action:'user_block_list'}});if(!r.error&&r.data&&Array.isArray(r.data.blocked))S.blocked=r.data.blocked;}catch(e){}}
async function toggleUserBlock(username,blocked){if(guest()){toast('Войди, чтобы блокировать участников','warn');return;}var r=await sb.functions.invoke('anonet-auth',{body:{action:'user_block_toggle',target_username:username,blocked:!!blocked}});if(r.error||!r.data||!r.data.ok){toast('Не удалось изменить блокировку','err');return;}if(blocked){if(S.blocked.indexOf(username)<0)S.blocked.push(username);if(S.peer===username)closeRoom();toast('@'+username+' заблокирован','ok');}else{S.blocked=S.blocked.filter(function(x){return x!==username;});toast('@'+username+' разблокирован','ok');}S.uhtml='';loadUsers();loadFeed(true);closeSheet();}
async function moderateUser(username,mode,enabled){if(!S.user||S.user.role!=='admin')return;var isBan=mode==='ban'||mode==='permaban',hours=mode==='permaban'?876000:24;var label=mode==='permaban'?(enabled?'Выдать пермач':'Снять пермач'):mode==='ban'?(enabled?'Выдать бан на 24 ч':'Снять бан'):(enabled?'Выдать мут':'Снять мут');var text=isBan?(enabled?(mode==='permaban'?'Блокировка аккаунта на 100 лет.':'Блокировка аккаунта на 24 часа.'):'Доступ к аккаунту будет восстановлен.'):(enabled?'Мут на 24 часа: нельзя будет публиковать, комментировать и отправлять сообщения.':'Ограничение на сообщения и публикации будет снято.');var d=await dlg({title:label+' @'+username+'?',text:text,ok:label,danger:enabled});if(!d||!d.ok)return;var r=await sb.functions.invoke('anonet-auth',{body:{action:'admin_set_moderation',target_username:username,mode:isBan?'ban':'mute',enabled:!!enabled,duration_hours:hours,reason:'Нарушение правил'}});if(r.error||!r.data||!r.data.ok){toast('Не удалось применить модерацию','err');return;}toast(mode==='permaban'?(enabled?'Пермач выдан на 100 лет':'Пермач снят'):mode==='ban'?(enabled?'Бан выдан на 24 часа':'Бан снят'):(enabled?'Мут выдан на 24 часа':'Мут снят'),'ok');loadAdmin();}
async function loadAdmin(){if(!S.user||S.user.role!=='admin'||guest())return;
try{var call=await sb.functions.invoke('anonet-auth',{body:{action:'admin_overview'}});
if(call.error||!call.data||!call.data.counts)throw new Error('admin_overview_failed');
var d=call.data;id('adUsers').textContent=d.counts.users;id('adPosts').textContent=d.counts.posts;id('adVideos').textContent=d.counts.videos;
id('adPostList').innerHTML=(d.posts||[]).map(function(x){return '<div class="myp"><div class="bd"><div class="mt">@'+esc(x.author_username)+' · '+new Date(x.created_at).toLocaleString('ru-RU')+'</div><div class="tx">'+esc(x.content||'Публикация без текста')+'</div></div><button class="ico" data-act="admindelpost" data-id="'+esc(x.id)+'" title="Удалить публикацию">'+ic('trash')+'</button></div>';}).join('')||'<div class="empty">Публикаций пока нет</div>';
loadReports();id('adUserList').innerHTML=(d.users||[]).map(function(x){var until=x.ban_until?new Date(x.ban_until).getTime():0,banned=until>Date.now(),permabanned=banned&&until>Date.now()+50*365*24*3600000,muted=x.mute_until&&new Date(x.mute_until).getTime()>Date.now(),self=x.username.toLowerCase()===me().toLowerCase();return '<div class="myp"><div class="bd"><div class="mt">@'+esc(x.username)+' · '+new Date(x.created_at).toLocaleString('ru-RU')+'</div><div class="tx">'+esc(x.bio||'Без описания')+'</div><div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px"><button class="btn sm '+(banned&&!permabanned?'':'d')+'" data-act="adminban" data-id="'+esc(x.username)+'">'+(banned&&!permabanned?'Снять бан':'Бан 24 ч')+'</button><button class="btn sm '+(permabanned?'':'d')+'" data-act="adminpermaban" data-id="'+esc(x.username)+'">'+(permabanned?'Снять пермач':'Пермач 100 лет')+'</button><button class="btn sm" data-act="adminmute" data-id="'+esc(x.username)+'">'+(muted?'Снять мут':'Мут 24 ч')+'</button><button class="btn sm d" data-act="admindeluser" data-id="'+esc(x.username)+'" '+(self?'disabled title="Нельзя удалить собственный аккаунт"':'')+'>'+(self?'Это вы':'Удалить аккаунт')+'</button></div></div></div>';}).join('')||'<div class="empty">Участников пока нет</div>';
}catch(e){id('adPostList').innerHTML='<div class="empty">Не удалось загрузить панель. Проверь сессию и права администратора.</div>';}}
var TIT={memes:['local.memes','Мемы и их история'],saved:['Сохранённые','Твоя подборка'],feed:['Лента','Что происходит в сети'],video:['net.moments','Твои моменты'],chats:['Сообщения','Чаты и звонки'],profile:['Профиль','Настройки и статистика'],admin:['Админ-панель','Управление ANONET']};
function setTab(t){try{var bs=id('btnSearch');if(bs)bs.style.display=t==='feed'?'none':'';if(t==='feed')loadTags();}catch(e){}try{var _o=['feed','video','memes','saved','chats','profile','admin'],_d=_o.indexOf(t)-_o.indexOf(S.tab);if(_d)id('views').dataset.dir=_d<0?'back':'fwd';}catch(e){}S.tab=t;id('app').classList.toggle('chat-layout',t==='chats');pauseVids();closeRoom();hap();
qa('[data-go]').forEach(function(n){n.classList.toggle('on',n.dataset.go===t);});
qa('.view').forEach(function(v){v.classList.remove('on');});id('v-'+t).classList.add('on');
var brand=id('tbBrand'),tit=id('tbTitle');
if(t==='video'||t==='memes'){tit.innerHTML=t==='video'?'<b>net</b><span>.moments</span>':'<b>local</b><span>.memes</span>';brand.style.display='none';tit.style.display='block';}
else{brand.style.display='flex';tit.style.display='none';}
id('tbSub').textContent=TIT[t][1];id('topbar').classList.remove('hide');
id('topbar').style.display=(t==='video'&&mob())?'none':'';

id('fab').style.display=(t==='video'||t==='admin')?'none':'flex';if(t==='memes')id('fab').setAttribute('aria-label','Новый мем');
id('fab').innerHTML=ic(t==='chats'?'search':'plus','l');
if(t==='feed'&&!S.posts.length)loadFeed(true);
if(t==='video'){if(!S.videos.length)loadVideos();observeV();renderLong();}
if(t==='saved')loadSaved();if(t==='memes')loadMemes();if(t==='chats')loadUsers();if(t==='profile')loadProfile();if(t==='admin'){if(!S.user||S.user.role!=='admin'){setTab('feed');return;}loadAdmin();}id('v-'+t).scrollTop=0;}
async function enter(){S.mustChangePassword=S.mustChangePassword||localStorage.getItem('an_must_change_password')==='1';id('auth').classList.remove('on');id('app').classList.add('on');paintMe();paintSound();loadCfg();await loadBlockList();
try{S.read=JSON.parse(localStorage.getItem('anon_read')||'{}')||{};}catch(e){S.read={};}
try{S.seen=JSON.parse(localStorage.getItem('anon_seen')||'{}')||{};}catch(e){S.seen={};}
if(!guest()){await syncLikes();presence();selfChan();loadPins().then(inbox);loadNotifCount();clearInterval(S.gPoll);S.gPoll=setInterval(function(){if(document.hidden||C.state==='active')return;inbox();loadNotifCount();},20000);}
loadStories();setTab('feed');if(!S.mustChangePassword)checkJoinLink();await loadFeed(true);if(S.mustChangePassword)setTimeout(function(){editProfile(true);},260);}
function paintMe(){var u=S.user||{username:'?'};avp(id('sideAv'),u.username,u.avatar);avp(id('tbAv'),u.username,u.avatar);
id('sideName').textContent='@'+u.username;id('sideRole').textContent=u.role==='admin'?'администратор':(u.guest?'гость':(u.anon?'аноним':'участник'));id('sideAdmin').style.display=u.role==='admin'?'flex':'none';id('tabAdmin').style.display=u.role==='admin'?'':'none';}
function presence(){try{var c=sb.channel('anon-lobby',{config:{presence:{key:me()}}});
c.on('presence',{event:'sync'},function(){var st=c.presenceState(),m={};Object.keys(st).forEach(function(k){m[k]=true;});S.online=m;paintOnline();});
c.subscribe(function(s){if(s==='SUBSCRIBED')c.track({u:me()}).catch(function(){});});S.lobby=c;}catch(e){}}
function paintOnline(){qa('.urow').forEach(function(r){var d=r.querySelector('.dot');if(d)d.classList.toggle('on',!!S.online[r.dataset.id]);});
if(S.peer)id('roomDot').classList.toggle('on',!!S.online[S.peer]);}
function selfChan(){try{var c=sb.channel('anon-sig-'+me(),{config:{broadcast:{self:false}}});
c.on('broadcast',{event:'m'},function(e){var p=e.payload||{};if(p.to===me())signal(p);});c.subscribe();S.self=c;}catch(e){}}
function chan(t){if(CH[t])return CH[t];var c=sb.channel(t,{config:{broadcast:{self:false,ack:false}}});
var ready=new Promise(function(res){var d=false,to=setTimeout(function(){if(!d){d=true;res(false);}},9000);
c.subscribe(function(s){if(d)return;if(s==='SUBSCRIBED'){d=true;clearTimeout(to);res(true);}else if(s==='CHANNEL_ERROR'||s==='TIMED_OUT'||s==='CLOSED'){d=true;clearTimeout(to);res(false);}});});
CH[t]={c:c,ready:ready};return CH[t];}
function drop(t){var e=CH[t];if(!e)return;try{sb.removeChannel(e.c);}catch(x){}delete CH[t];}
async function send(p,pl){if(!p||guest())return false;try{var e=chan('anon-sig-'+p);if(!await e.ready)return false;pl.from=me();pl.to=p;await e.c.send({type:'broadcast',event:'m',payload:pl});return true;}catch(x){return false;}}
function signal(p){
if(p.k==='typ'){if(S.peer&&p.from===S.peer)showTyping();return;}
if(p.k==='ra'){if(C.mode==='relay'&&C.state==='active'&&p.from===C.peer)Relay.play(p.d,p.s);return;}
if(p.k==='rf'){if(C.mode==='relay'&&C.state==='active'&&p.from===C.peer&&C.video)id('relayImg').src=p.d;return;}
if(p.k==='relay'){if(C.peer&&C.peer===p.from&&C.state!=='idle'){C.video=!!p.video;if(C.inc&&C.state==='ring')C.relayWait=true;else toRelay(false);}return;}
if(p.k==='gring'||p.k==='gdesc'||p.k==='gice')return gSignal(p);if(p.k==='offer')return onOffer(p);if(p.k==='ans')return onAns(p);if(p.k==='ice')return onIce(p);
if(p.k==='end'){if(C.peer&&p.from===C.peer){if(C.state==='ring'){Snd.stopRing();hideIn();resetCall();toast('Звонок отменён','info');}else{cstat(C.state==='call'?'Звонок отклонён':'Собеседник завершил');setTimeout(function(){endCall(false);},600);}}return;}
if(p.k==='busy'){if(C.peer&&p.from===C.peer){cstat('Абонент занят');Snd.stopRing();setTimeout(function(){endCall(false);},1300);}return;}}
var obs=null;
function reveal(root){qa('.reveal:not(.in)',root).forEach(function(n){
if(!('IntersectionObserver' in window)){n.classList.add('in');return;}
if(!obs)obs=new IntersectionObserver(function(en){en.forEach(function(x){if(x.isIntersecting){x.target.classList.add('in');obs.unobserve(x.target);}});},{rootMargin:'0px 0px -20px 0px',threshold:.02});obs.observe(n);});}
function skel(n,h){var s='';for(var i=0;i<n;i++)s+='<div style="padding:14px;border-bottom:1px solid var(--soft)"><div style="display:flex;gap:11px;margin-bottom:11px"><div class="sk" style="width:40px;height:40px;border-radius:50%"></div><div style="flex:1"><div class="sk" style="height:11px;width:40%;margin-bottom:7px"></div><div class="sk" style="height:9px;width:24%"></div></div></div><div class="sk" style="height:'+h+'px"></div></div>';return s;}
async function syncLikes(){if(guest())return;try{
var a=await sb.from('post_likes').select('post_id').eq('username',me());S.likes={};(a.data||[]).forEach(function(x){S.likes[x.post_id]=1;});
var b=await sb.from('post_reposts').select('post_id').eq('username',me());S.reposts={};(b.data||[]).forEach(function(x){S.reposts[x.post_id]=1;});
var c=await sb.from('video_likes').select('video_id').eq('username',me());S.vlikes={};(c.data||[]).forEach(function(x){S.vlikes[x.video_id]=1;});}catch(e){}
try{var d=await sb.from('saved_items').select('kind,item_id').eq('username',me());S.saves={post:{},video:{},meme:{}};(d.data||[]).forEach(function(x){if(S.saves[x.kind])S.saves[x.kind][x.item_id]=1;});}catch(e){}
try{var ml=await sb.from('meme_likes').select('meme_id').eq('username',me());S.mlikes={};(ml.data||[]).forEach(function(x){S.mlikes[x.meme_id]=1;});var mr=await sb.from('meme_reposts').select('meme_id').eq('username',me());S.mreposts={};(mr.data||[]).forEach(function(x){S.mreposts[x.meme_id]=1;});}catch(e){}
paintSaveCount();}
async function loadFeed(reset){if(reset){S.page=0;S.done=false;S.posts=[];id('feedList').innerHTML=skel(3,70);}
try{var q=sb.from('posts').select('*');
if(S.filter==='top')q=q.order('likes',{ascending:false}).order('created_at',{ascending:false});else q=q.order('created_at',{ascending:false});
if(S.filter==='media')q=q.neq('image','');if(S.filter==='reposts')q=q.neq('repost_from','');
if(S.filter==='subs'){if(guest()){id('feedList').innerHTML='<div class="empty">'+ic('user')+'<b>Только для участников</b>Войди, чтобы видеть ленту подписок.</div>';id('feedMore').style.display='none';return;}await loadFollows();if(!S.following.length){S.posts=[];id('feedList').innerHTML='<div class="empty">'+ic('user')+'<b>Ты ни на кого не подписан</b>Открой профиль человека и нажми «Подписаться».</div>';id('feedMore').style.display='none';return;}q=q.in('author_username',S.following);}
if(S.filter==='mine'){if(guest()){id('feedList').innerHTML='<div class="empty">'+ic('user')+'<b>Только для участников</b>Войди, чтобы видеть свои посты.</div>';id('feedMore').style.display='none';return;}q=q.eq('author_username',me());}
if(S.q)q=q.ilike('content','%'+S.q+'%');
var r=await q.range(S.page*PAGE,S.page*PAGE+PAGE-1);if(r.error)throw r.error;
var rows=(r.data||[]).filter(function(x){return S.blocked.indexOf(x.author_username)<0;});S.posts=reset?rows:S.posts.concat(rows);S.done=(r.data||[]).length<PAGE;S.page++;
await counts(rows.map(function(p){return p.id;}));await loadPolls('post',rows.map(function(p){return p.id;}));await loadViews(rows.map(function(p){return p.id;}));renderFeed();watchViews(id('feedList'),'.post[data-post]','post','data-post');}
catch(e){id('feedList').innerHTML='<div class="empty">'+ic('refresh')+'<b>Лента не загрузилась</b>Проверь соединение.<div style="margin-top:14px"><button class="btn sm p" data-act="refeed">Повторить</button></div></div>';}}
async function counts(ids){ids=ids.filter(Boolean);if(!ids.length)return;try{var r=await sb.from('comments').select('post_id').in('post_id',ids);
ids.forEach(function(i){S.cc[i]=0;});(r.data||[]).forEach(function(c){S.cc[c.post_id]=(S.cc[c.post_id]||0)+1;});}catch(e){}}
function findPost(i){for(var k=0;k<S.posts.length;k++)if(S.posts[k].id===i)return S.posts[k];for(var j=0;j<S.my.length;j++)if(S.my[j].id===i)return S.my[j];for(var q=0;q<(S.svp||[]).length;q++)if(S.svp[q].id===i)return S.svp[q];return S.drawer&&S.drawer.id===i?S.drawer:null;}
function acts(p){var l=!!S.likes[p.id],r=!!S.reposts[p.id];
return '<button class="pa'+(l?' liked':'')+'" data-act="like" data-id="'+esc(p.id)+'">'+ic('heart','s'+(l?' fill':''))+'<span>'+(p.likes||0)+'</span></button>'+
'<button class="pa" data-act="open" data-id="'+esc(p.id)+'">'+ic('chat','s')+'<span>'+(S.cc[p.id]||0)+'</span></button>'+
'<button class="pa'+(r?' reposted':'')+'" data-act="repost" data-id="'+esc(p.id)+'" title="'+(r?'Убрать репост':'Сделать репост')+'">'+ic('repost','s')+'<span>'+(p.reposts||0)+'</span></button>'+
'<button class="pa'+(isSaved('post',p.id)?' saved':'')+'" data-act="psave" data-id="'+esc(p.id)+'" aria-label="Сохранить">'+ic('bookmark','s'+(isSaved('post',p.id)?' fill':''))+'<span data-sl>'+scCount('post',p.id)+'</span></button>'+
'<button class="pa right" data-act="share" data-id="'+esc(p.id)+'">'+ic('share','s')+'<span></span></button>';}
function postHTML(p){var mine=!guest()&&p.author_username===me();
return '<article class="post reveal" data-post="'+esc(p.id)+'">'+(p.repost_from?'<div class="rtag">'+ic('repost','s')+'репост от @'+esc(p.repost_from)+'</div>':'')+
'<div class="ph"><div data-act="uprofile" data-id="'+esc(p.author_username)+'">'+av(p.author_username,p.author_avatar,'a40')+'</div>'+
'<div class="who" data-act="uprofile" data-id="'+esc(p.author_username)+'"><b>@'+esc(p.author_username)+'</b><span>'+esc(ago(p.created_at))+(mine?' · вы':'')+vTag(p.id)+'</span></div>'+
'<button class="ico" data-act="pmenu" data-id="'+esc(p.id)+'" aria-label="Меню">'+ic('more')+'</button></div>'+
(p.content?'<div class="ptxt" data-act="open" data-id="'+esc(p.id)+'">'+linkify(p.content)+'</div>':'')+
(p.image?'<div class="pimg" data-act="zoom" data-id="'+esc(p.id)+'"><img src="'+esc(p.image)+'" loading="lazy" alt=""></div>':'')+
pollFor('post',p.id)+'<div class="pacts">'+acts(p)+'</div></article>';}
function renderFeed(){loadSaveCounts('post',S.posts.map(function(x){return x.id;}));var b=id('feedList');
if(!S.posts.length){b.innerHTML='<div class="empty">'+ic('home')+'<b>'+(S.q?'Ничего не найдено':'Здесь пока тихо')+'</b>'+(S.q?'Измени запрос или фильтр.':'Нажми ＋ и опубликуй первый момент.')+'</div>';id('feedMore').style.display='none';return;}
b.innerHTML=S.posts.map(postHTML).join('');reveal(b);id('feedMore').style.display=S.done?'none':'inline-flex';}
function paintPost(i){var p=findPost(i);if(!p)return;var c=qs('[data-post="'+i+'"]');if(c){var a=qs('.pacts',c);if(a)a.innerHTML=acts(p);}
if(S.drawer&&S.drawer.id===i){var d=id('dActs');if(d)d.innerHTML=acts(p);}}
async function like(i){if(!need())return;var p=findPost(i);if(!p)return;var was=!!S.likes[i];
if(was){delete S.likes[i];p.likes=Math.max(0,(p.likes||0)-1);}else{S.likes[i]=1;p.likes=(p.likes||0)+1;Snd.like();hap(12);}
paintPost(i);var b=qs('[data-post="'+i+'"] [data-act="like"]');if(b){b.classList.add('pop');setTimeout(function(){b.classList.remove('pop');},420);}
try{if(was){var d=await sb.from('post_likes').delete().eq('post_id',i).eq('username',me());if(d.error)throw d.error;}
else{var n=await sb.from('post_likes').insert([{post_id:i,username:me()}]);if(n.error&&n.error.code!=='23505')throw n.error;}
var c=await sb.from('post_likes').select('*',{count:'exact',head:true}).eq('post_id',i);if(typeof c.count==='number'){p.likes=c.count;paintPost(i);}}
catch(e){toast('Лайк не сохранился','err');}}
async function repost(i){if(!need())return;var p=findPost(i);if(!p)return;
if(S.reposts[i]){
var ok=await dlg({title:'Убрать репост?',text:'Твоя копия публикации исчезнет из ленты.',ok:'Убрать репост',danger:true});if(!ok||!ok.ok)return;
delete S.reposts[i];p.reposts=Math.max(0,(p.reposts||0)-1);paintPost(i);
try{
var d=await sb.from('post_reposts').delete().eq('post_id',i).eq('username',me());if(d.error)throw d.error;
var origin=p.repost_from||p.author_username;
var q=await sb.from('posts').select('id').eq('author_username',me()).eq('repost_from',origin).eq('content',p.content||'').eq('image',p.image||'').order('created_at',{ascending:false}).limit(1).maybeSingle();
if(q.error)throw q.error;
if(q.data&&q.data.id){
var cid=q.data.id;
var dc=await sb.from('comments').delete().eq('post_id',cid);if(dc.error)throw dc.error;
var dl=await sb.from('post_likes').delete().eq('post_id',cid);if(dl.error)throw dl.error;
var dr=await sb.from('post_reposts').delete().eq('post_id',cid);if(dr.error)throw dr.error;
var dp=await sb.from('posts').delete().eq('id',cid).eq('author_username',me());if(dp.error)throw dp.error;
}

Snd.ok();toast('Репост убран','ok');loadFeed(true);if(S.tab==='profile')loadProfile();
}catch(e){S.reposts[i]=1;p.reposts=(p.reposts||0)+1;paintPost(i);toast('Не удалось убрать репост','err');}
return;
}
if(p.author_username===me()&&!p.repost_from){toast('Свою публикацию репостить не нужно','warn');return;}
S.reposts[i]=1;p.reposts=(p.reposts||0)+1;paintPost(i);hap(12);
try{var n=await sb.from('post_reposts').insert([{post_id:i,username:me()}]);if(n.error)throw n.error;
var copy=await sb.from('posts').insert([{author_username:me(),author_avatar:S.user.avatar||'',content:p.content||'',image:p.image||'',repost_from:p.repost_from||p.author_username,likes:0,reposts:0}]);if(copy.error)throw copy.error;
var c=await sb.from('post_reposts').select('*',{count:'exact',head:true}).eq('post_id',i);if(typeof c.count==='number'){p.reposts=c.count;}
Snd.ok();toast('Репост опубликован','ok');loadFeed(true);}
catch(e){delete S.reposts[i];p.reposts=Math.max(0,(p.reposts||0)-1);paintPost(i);toast('Репост не удался','err');}}
async function delPost(i){var p=findPost(i);if(!p||p.author_username!==me())return;
var d=await dlg({title:'Удалить пост?',text:'Пост и комментарии исчезнут. Можно вернуть сразу после.',ok:'Удалить',danger:true});if(!d||!d.ok)return;
var bk=Object.assign({},p);S.posts=S.posts.filter(function(x){return x.id!==i;});renderFeed();closeSheet();
try{var dc=await sb.from('comments').delete().eq('post_id',i);if(dc.error)throw dc.error;var dl=await sb.from('post_likes').delete().eq('post_id',i);if(dl.error)throw dl.error;var dr=await sb.from('post_reposts').delete().eq('post_id',i);if(dr.error)throw dr.error;
var r=await sb.from('posts').delete().eq('id',i);if(r.error)throw r.error;hap(14);
toast('Пост удалён','ok','Вернуть',async function(){try{await sb.from('posts').insert([bk]);S.posts.unshift(bk);renderFeed();toast('Возвращено','ok');}catch(e){toast('Не удалось вернуть','err');}});
if(S.tab==='profile')loadProfile();}catch(e){S.posts.unshift(bk);renderFeed();toast('Не удалось удалить','err');}}
function postMenu(i){var p=findPost(i);if(!p)return;var mine=!guest()&&p.author_username===me();
sheet('Пост @'+p.author_username,row('open',i,'Открыть и комментировать','','chat')+row('dm',p.author_username,'Написать автору','','send')+row('copy',i,'Копировать текст','','copy')+row('share',i,'Поделиться','','share')+(mine?row('delpost',i,'Удалить пост','','trash',true):(guest()?'':row('reportpost',i,'Пожаловаться','','flag',true))));}
async function openPost(i){var p=findPost(i);S.drawer=p||null;
sheet('Пост','<div id="dPost"></div><div class="pacts" id="dActs" style="border-top:1px solid var(--soft);margin-top:6px"></div><div style="font-size:11px;letter-spacing:1px;color:var(--dim);font-weight:800;margin:16px 0 6px">КОММЕНТАРИИ</div><div id="dCmts"></div><div class="cin"><input id="cIn" class="fld" placeholder="Написать комментарий…" style="flex:1"><button class="btn p" id="cSend" style="min-width:48px;padding:0 14px">'+ic('send')+'</button></div>',
function(){id('dPost').innerHTML=p?('<div style="display:flex;gap:10px;align-items:center;margin-bottom:9px">'+av(p.author_username,p.author_avatar,'a36')+'<div><b style="font-size:14px">@'+esc(p.author_username)+'</b><div style="font-size:11px;color:var(--dim)">'+esc(ago(p.created_at))+'</div></div></div>'+(p.content?'<div class="ptxt">'+linkify(p.content)+'</div>':'')+(p.image?'<div style="margin:0 -16px"><img src="'+esc(p.image)+'" style="width:100%;display:block;max-height:300px;object-fit:cover" alt=""></div>':'')):'<div class="muted">Загрузка…</div>';
if(p)id('dActs').innerHTML=acts(p);id('cSend').onclick=addCmt;id('cIn').onkeydown=function(e){if(e.key==='Enter'){e.preventDefault();addCmt();}};loadCmts(i);});
if(!p){try{var r=await sb.from('posts').select('*').eq('id',i).maybeSingle();if(r.data){S.drawer=r.data;openPost(i);}}catch(e){}}}
async function loadCmts(i){var b=id('dCmts');if(!b)return;b.innerHTML='<div class="sk" style="height:44px;margin-bottom:8px"></div><div class="sk" style="height:44px"></div>';
try{var r=await sb.from('comments').select('*').eq('post_id',i).order('created_at',{ascending:true});S.cmts=r.data||[];S.cc[i]=S.cmts.length;paintPost(i);renderCmts();}
catch(e){b.innerHTML='<div class="muted" style="font-size:13px">Комментарии недоступны.</div>';}}
function renderCmts(){var b=id('dCmts');if(!b)return;if(!S.cmts.length){b.innerHTML='<div class="muted" style="font-size:13px;padding:4px 0">Пока никто не комментировал.</div>';return;}
b.innerHTML=S.cmts.map(function(c){var mine=!guest()&&c.author_username===me();
return '<div class="cmt">'+av(c.author_username,c.author_avatar,'a36')+'<div class="tx"><b>@'+esc(c.author_username)+'</b><i>'+esc(ago(c.created_at))+'</i><p>'+linkify(c.text)+'</p></div>'+(mine?'<button class="ico" data-act="delcmt" data-id="'+esc(c.id)+'" style="width:34px;height:34px">'+ic('close','s')+'</button>':'')+'</div>';}).join('');}
async function addCmt(){if(!need())return;var i=S.drawer&&S.drawer.id;if(!i)return;var inp=id('cIn');if(!inp)return;var t=inp.value.trim();if(!t)return;inp.value='';
var tmp={id:'t'+Date.now(),author_username:me(),author_avatar:S.user.avatar||'',text:t,created_at:new Date().toISOString()};S.cmts.push(tmp);renderCmts();
try{var r=await sb.from('comments').insert([{post_id:i,author_username:me(),author_avatar:S.user.avatar||'',text:t}]).select().single();if(r.error)throw r.error;
S.cmts=S.cmts.filter(function(c){return c.id!==tmp.id;});if(r.data)S.cmts.push(r.data);S.cc[i]=S.cmts.length;renderCmts();paintPost(i);Snd.send();hap();}
catch(e){S.cmts=S.cmts.filter(function(c){return c.id!==tmp.id;});renderCmts();inp.value=t;toast('Не отправлено','err');}}
async function delCmt(cid){var idx=-1,bk=null;for(var k=0;k<S.cmts.length;k++)if(S.cmts[k].id===cid){bk=S.cmts[k];idx=k;}if(!bk)return;S.cmts.splice(idx,1);renderCmts();
try{var r=await sb.from('comments').delete().eq('id',cid);if(r.error)throw r.error;S.cc[S.drawer.id]=S.cmts.length;paintPost(S.drawer.id);hap(12);
toast('Удалено','ok','Вернуть',async function(){try{await sb.from('comments').insert([bk]);S.cmts.splice(idx,0,bk);renderCmts();}catch(e){}});}
catch(e){S.cmts.splice(idx,0,bk);renderCmts();toast('Не удалось','err');}}
var pend='';
function composer(){if(!need())return;pend='';
sheet('Новый момент','<textarea id="cTxt" class="fld" rows="5" placeholder="Что нового, аноним?" maxlength="1200" style="margin-bottom:10px"></textarea><div id="cPrev" class="uprev"><img id="cImg" alt=""></div><div class="pollfields" id="plBox">'+pollFormHTML()+'</div><div style="display:flex;gap:8px;align-items:center;margin-bottom:12px"><button class="btn sm" id="plTog" type="button">'+ic('poll','s')+'Опрос</button><label class="btn sm" style="cursor:pointer">'+ic('image','s')+'Фото<input type="file" id="cFile" accept="image/*" style="display:none"></label><button class="btn sm" id="cClr" style="display:none">Убрать фото</button><div style="flex:1"></div><span id="cCnt" style="font-size:12px;color:var(--dim)">0 / 1200</span></div><button class="btn p w" id="cPub">Опубликовать</button>',
function(){var t=id('cTxt');setTimeout(function(){t.focus();},120);t.oninput=function(){id('cCnt').textContent=t.value.length+' / 1200';};
id('cFile').onchange=async function(e){var f=e.target.files&&e.target.files[0];if(!f)return;try{pend=await img(f,1100,.75);id('cImg').src=pend;id('cPrev').classList.add('on');id('cClr').style.display='';}catch(x){toast('Фото не обработалось','err');}e.target.value='';};
id('plTog').onclick=function(){id('plBox').classList.toggle('on');};id('cClr').onclick=function(){pend='';id('cPrev').classList.remove('on');id('cClr').style.display='none';};id('cPub').onclick=publish;});}
async function publish(){var t=id('cTxt').value.trim();if(!t&&!pend&&!(id('plQ')&&id('plQ').value.trim())){toast('Напиши что-нибудь или добавь фото','warn');return;}
var pf=readPollForm();if(pf===false)return;var b=id('cPub');b.disabled=true;b.textContent='Публикуем…';
try{var r=await sb.from('posts').insert([{author_username:me(),author_avatar:S.user.avatar||'',content:t,image:pend,likes:0,reposts:0,repost_from:''}]).select().single();if(r.error)throw r.error;
if(r.data&&pf){try{await savePoll('post',r.data.id,pf);}catch(e){toast('Пост опубликован, но опрос не создался','warn');}}if(r.data){S.posts.unshift(r.data);S.cc[r.data.id]=0;}closeSheet();Snd.send();hap(14);toast('Опубликовано','ok');
if(S.tab==='feed'){renderFeed();id('v-feed').scrollTo({top:0,behavior:'smooth'});}if(S.tab==='profile')loadProfile();}
catch(e){toast('Не удалось опубликовать','err');b.disabled=false;b.textContent='Опубликовать';}}
async function loadStories(){try{var since=new Date(Date.now()-86400000).toISOString();
var r=await sb.from('stories').select('*').gte('created_at',since).order('created_at',{ascending:true}).limit(200);if(r.error)throw r.error;
var g={};(r.data||[]).filter(function(s){return S.blocked.indexOf(s.author_username)<0;}).forEach(function(s){(g[s.author_username]=g[s.author_username]||[]).push(s);});S.stories=g;renderStories();}catch(e){id('storiesRow').innerHTML='';}}
function renderStories(){var b=id('storiesRow');var keys=Object.keys(S.stories);
var h='<div class="sto" data-act="addstory"><div class="ring" style="background:var(--line)"><div class="in" style="color:var(--cyan)">'+ic('plus','l')+'</div></div><span>Твоя</span></div>';
h+=keys.map(function(k){var a=S.stories[k],l=a[a.length-1];var un=a.some(function(s){return !S.seen[s.id];});
var inner=l.kind==='video'?'<video src="'+esc(l.url)+'" muted playsinline preload="metadata"></video>':(l.image?'<img src="'+esc(l.image)+'" alt="">':esc(k.charAt(0).toUpperCase()));
return '<div class="sto'+(un?'':' seen')+'" data-act="story" data-id="'+esc(k)+'"><div class="ring"><div class="in">'+inner+'</div></div><span>@'+esc(k)+'</span></div>';}).join('');
b.innerHTML=h;}
var SV={a:null,i:0,t:null};
function openStory(a){SV.a=a;SV.i=0;id('story').classList.add('on');hap();showStory();}
function showStory(){var arr=S.stories[SV.a]||[];clearTimeout(SV.t);
if(SV.i>=arr.length||!arr.length){closeStory();return;}
var s=arr[SV.i];S.seen[s.id]=1;try{localStorage.setItem('anon_seen',JSON.stringify(S.seen));}catch(e){}renderStories();
id('stBars').innerHTML=arr.map(function(_,i){return '<div class="sbar"><i style="width:'+(i<SV.i?100:0)+'%"></i></div>';}).join('');
avp(id('stAv'),SV.a,s.author_avatar);id('stName').textContent='@'+SV.a;id('stTime').textContent=ago(s.created_at);
id('stCap').textContent=s.caption||'';id('stDel').style.display=(!guest()&&SV.a===me())?'':'none';id('stDel').dataset.id=s.id;
var b=id('stBody'),tap=id('stTap');tap.style.display='none';
if(s.kind==='image'){b.innerHTML='<img src="'+esc(s.image)+'" alt="">';id('stSound').style.display='none';bar(SV.i,5000);SV.t=setTimeout(function(){SV.i++;showStory();},5000);}
else{b.innerHTML='<video src="'+esc(s.url)+'" muted playsinline webkit-playsinline preload="auto"></video>';
var v=b.querySelector('video');v.muted=true;
id('stSound').style.display='';id('stSound').innerHTML=ic('mute');
var tryPlay=function(){var p=v.play();if(p&&p.catch)p.catch(function(){tap.style.display='flex';});};
v.addEventListener('loadedmetadata',function(){bar(SV.i,(v.duration||5)*1000);tryPlay();});
v.addEventListener('canplay',tryPlay);
v.addEventListener('play',function(){tap.style.display='none';});
v.onended=function(){SV.i++;showStory();};
v.onerror=function(){SV.i++;showStory();};
tryPlay();
setTimeout(function(){if(v.paused){tap.style.display='flex';}},1500);
tap.onclick=function(){v.muted=false;id('stSound').innerHTML=ic('spk');tap.style.display='none';tryPlay();};
SV.t=setTimeout(function(){SV.i++;showStory();},30000);}}
function bar(i,ms){var bars=id('stBars').children;if(!bars[i])return;var f=bars[i].firstElementChild;f.style.transition='none';f.style.width='0';requestAnimationFrame(function(){f.style.transition='width '+ms+'ms linear';f.style.width='100%';});}
function closeStory(){clearTimeout(SV.t);var v=qs('#stBody video');if(v){try{v.pause();}catch(e){}}id('story').classList.remove('on');id('stBody').innerHTML='';id('stTap').style.display='none';SV.a=null;}
async function delStory(sid){var d=await dlg({title:'Удалить историю?',text:'Она исчезнет у всех.',ok:'Удалить',danger:true});if(!d||!d.ok)return;
try{await sb.from('stories').delete().eq('id',sid);var a=S.stories[SV.a]||[];S.stories[SV.a]=a.filter(function(s){return s.id!==sid;});
if(!S.stories[SV.a].length){delete S.stories[SV.a];renderStories();closeStory();}else{renderStories();showStory();}toast('История удалена','ok');}catch(e){toast('Не удалось удалить','err');}}
function recSheet(){if(!need())return;REC={stream:null,rec:null,chunks:[],t0:0,timer:null,face:'user',blob:null,dur:0,image:null};
sheet('Записать историю','<div class="recview" id="recView"><video id="recPrev" autoplay muted playsinline></video><div class="timer" id="recTimer"><i></i><span>0:00</span></div><button class="ico flip" id="recFlip" aria-label="Сменить камеру">'+ic('flip')+'</button></div><div class="recctrl"><button class="recside" id="recPick" aria-label="Из галереи">'+ic('image')+'</button><button class="recbtn" id="recBtn" aria-label="Запись"><b></b></button><button class="recside" id="recDone" style="visibility:hidden" aria-label="Готово">'+ic('check')+'</button></div><input type="file" id="recFile" accept="image/*,video/*" style="display:none"><div id="recHint" style="font-size:12px;color:var(--dim);text-align:center;margin-bottom:10px">Красная кнопка — запись до 60 сек прямо с камеры. Слева — выбрать из галереи.</div><textarea id="recCap" class="fld" rows="2" placeholder="Подпись (необязательно)" style="margin-bottom:12px"></textarea><button class="btn p w" id="recPub" disabled>Опубликовать</button>',
function(){startPreview();
id('recBtn').onclick=toggleRec;id('recFlip').onclick=flipRec;id('recDone').onclick=finishRec;
id('recPick').onclick=function(){id('recFile').click();};
id('recFile').onchange=function(e){var f=e.target.files&&e.target.files[0];if(!f)return;
if(/^image\//.test(f.type)){img(f,1000,.76).then(function(b){REC.blob=null;REC.image=b;showRecImage(b);}).catch(function(){toast('Битое изображение','err');});}
else{REC.blob=f;REC.image=null;showRecVideo(URL.createObjectURL(f));}e.target.value='';};
id('recPub').onclick=publishStory;});}
async function startPreview(){try{REC.stream=await navigator.mediaDevices.getUserMedia({video:{facingMode:REC.face,width:{ideal:720}},audio:true});
var v=id('recPrev');v.srcObject=REC.stream;v.style.transform=REC.face==='user'?'scaleX(-1)':'none';}
catch(e){toast('Нет доступа к камере. Разреши доступ или выбери файл из галереи.','warn');}}
function toggleRec(){if(REC.rec&&REC.rec.state==='recording'){stopRec();return;}
if(!REC.stream){toast('Сначала разреши камеру','warn');return;}
var mime='';['video/webm;codecs=vp9,opus','video/webm;codecs=vp8,opus','video/webm'].forEach(function(m){if(!mime&&MediaRecorder.isTypeSupported(m))mime=m;});
try{REC.rec=new MediaRecorder(REC.stream,mime?{mimeType:mime}:{});}catch(e){REC.rec=new MediaRecorder(REC.stream);}
REC.chunks=[];REC.rec.ondataavailable=function(ev){if(ev.data&&ev.data.size)REC.chunks.push(ev.data);};
REC.rec.onstop=function(){REC.blob=new Blob(REC.chunks,{type:mime||'video/webm'});REC.dur=(Date.now()-REC.t0)/1000;
showRecVideo(URL.createObjectURL(REC.blob));id('recBtn').classList.remove('rec');id('recDone').style.visibility='visible';id('recPub').disabled=false;};
REC.rec.start(1000);REC.t0=Date.now();id('recBtn').classList.add('rec');id('recTimer').classList.add('on');
clearInterval(REC.timer);REC.timer=setInterval(function(){var s=Math.floor((Date.now()-REC.t0)/1000);var sp=id('recTimer').querySelector('span');if(sp)sp.textContent=dur(s);if(s>=60)stopRec();},250);}
function stopRec(silent){try{if(REC.rec&&REC.rec.state==='recording')REC.rec.stop();}catch(e){}
clearInterval(REC.timer);if(REC.stream){REC.stream.getTracks().forEach(function(t){t.stop();});REC.stream=null;}
if(!silent){var t=id('recTimer');if(t)t.classList.remove('on');var b2=id('recBtn');if(b2)b2.classList.remove('rec');}}
function flipRec(){REC.face=REC.face==='user'?'environment':'user';if(REC.stream){REC.stream.getTracks().forEach(function(t){t.stop();});REC.stream=null;startPreview();}}
function showRecVideo(url){var v=id('recView');if(v)v.innerHTML='<video src="'+url+'" controls autoplay muted playsinline style="width:100%;height:100%;object-fit:contain"></video>';}
function showRecImage(b){var v=id('recView');if(v)v.innerHTML='<img src="'+b+'" alt="" style="width:100%;height:100%;object-fit:contain">';id('recPub').disabled=false;id('recDone').style.visibility='visible';}
function finishRec(){stopRec(true);closeSheet();setTimeout(recSheet,150);}
async function publishStory(){var cap=id('recCap').value.trim();var b=id('recPub');b.disabled=true;b.textContent='Публикуем…';
var pr=document.querySelector('#sheetBody .prog');if(!pr){pr=document.createElement('div');pr.className='prog';pr.innerHTML='<i></i>';b.parentNode.insertBefore(pr,b);}pr.classList.add('on');pr.firstElementChild.style.width='30%';
try{var kind='image',u2='',im=REC.image||'';
if(REC.blob){kind='video';u2=await toStorageBlob(REC.blob,'s','webm');if(!u2){b.disabled=false;b.textContent='Опубликовать';pr.classList.remove('on');return;}}
else if(!im){toast('Сначала запиши или выбери файл','warn');b.disabled=false;b.textContent='Опубликовать';return;}
pr.firstElementChild.style.width='80%';
var r=await sb.from('stories').insert([{author_username:me(),author_avatar:S.user.avatar||'',kind:kind,image:im,url:u2,caption:cap}]).select().single();
if(r.error)throw r.error;(S.stories[me()]=S.stories[me()]||[]).push(r.data);renderStories();closeSheet();Snd.ok();hap(16);toast('История опубликована','ok');}
catch(e){toast('Не удалось. Проверь bucket media в Supabase.','err');b.disabled=false;b.textContent='Опубликовать';pr.classList.remove('on');}}
function findV(i){for(var k=0;k<S.videos.length;k++)if(S.videos[k].id===i)return S.videos[k];for(var j=0;j<S.myv.length;j++)if(S.myv[j].id===i)return S.myv[j];for(var q=0;q<(S.svd||[]).length;q++)if(S.svd[q].id===i)return S.svd[q];return null;}
async function loadVideos(){id('vfeed').innerHTML='<div class="empty" style="color:var(--muted)">Загружаем видео…</div>';
try{var r=await sb.from('videos').select('*').order('created_at',{ascending:false}).limit(60);if(r.error)throw r.error;S.videos=(r.data||[]).filter(function(v){return S.blocked.indexOf(v.author_username)<0;});await loadVCounts(S.videos.map(function(v){return v.id;}));await loadSaveCounts('video',S.videos.map(function(v){return v.id;}));renderVideos();}
catch(e){var m='<div class="empty" style="color:var(--muted)">'+ic('film')+'<b>Видео недоступны</b>Проверь соединение или таблицы videos / bucket media в Supabase.</div>';id('vfeed').innerHTML=m;id('vgrid').innerHTML=m;id('longList').innerHTML=m;}}
function isLong(v){return v.orientation==='long'||(v.duration&&v.duration>75);}
function vHTML(v,i){var l=!!S.vlikes[v.id],mine=!guest()&&v.author_username===me();
return '<div class="vitem paused" data-vi="'+i+'" data-vid="'+esc(v.id)+'"><video src="'+esc(v.url)+'"'+(v.thumb?' poster="'+esc(v.thumb)+'"':'')+' preload="metadata" playsinline loop muted data-act="vtap"></video><div class="vshade"></div><div class="vpause">'+ic('play')+'</div><div class="vinfo"><div class="who" data-act="uprofile" data-id="'+esc(v.author_username)+'">'+av(v.author_username,v.author_avatar,'a36')+'<b>@'+esc(v.author_username)+'</b></div><h4>'+esc(v.title||'Без названия')+'</h4>'+(v.description?'<p>'+linkify(v.description)+'</p>':'')+'</div><div class="vrail"><div class="vr'+(l?' liked':'')+'" data-act="vlike" data-id="'+esc(v.id)+'">'+ic('heart',l?'fill':'')+'<span data-vl="'+esc(v.id)+'">'+num(v.likes)+'</span></div><div class="vr">'+ic('eye')+'<span data-vv="'+esc(v.id)+'">'+num(v.views)+'</span></div><div class="vr" data-act="vcmt" data-id="'+esc(v.id)+'">'+ic('chat')+'<span data-vc="'+esc(v.id)+'">'+vcCount(v.id)+'</span></div><div class="vr'+(isSaved('video',v.id)?' saved':'')+'" data-act="vsave" data-id="'+esc(v.id)+'">'+ic('bookmark',isSaved('video',v.id)?'fill':'')+'<span data-sl>'+scCount('video',v.id)+'</span></div><div class="vr" data-act="vshare" data-id="'+esc(v.id)+'">'+ic('share')+'<span>Ссылка</span></div>'+(mine?'<div class="vr" data-act="vdel" data-id="'+esc(v.id)+'">'+ic('trash')+'<span>Удалить</span></div>':'')+'</div><div class="vseek" data-seek="'+esc(v.id)+'"><b><i></i></b></div></div>';}
function vGrid(v){return '<div class="vg" data-act="vopen" data-id="'+esc(v.id)+'">'+(v.thumb?'<img class="th" src="'+esc(v.thumb)+'" loading="lazy" alt="">':'<div class="th"></div>')+'<span class="dur">'+dur(v.duration)+'</span><div class="m"><b>'+esc(v.title||'Без названия')+'</b><span>'+ic('heart','s')+num(v.likes)+' · '+num(v.views)+'</span></div></div>';}
function longCard(v){var l=!!S.vlikes[v.id],mine=!guest()&&v.author_username===me();
return '<article class="lcard reveal" data-long="'+esc(v.id)+'"><div class="lplayer"><video src="'+esc(v.url)+'"'+(v.thumb?' poster="'+esc(v.thumb)+'"':'')+' preload="metadata" playsinline controls></video><div class="lplay" data-act="lplay" data-id="'+esc(v.id)+'">'+ic('play')+'</div><span class="ldur">'+dur(v.duration)+'</span></div><div class="lmeta"><h3>'+esc(v.title||'Без названия')+'</h3><div class="lrow"><div data-act="uprofile" data-id="'+esc(v.author_username)+'">'+av(v.author_username,v.author_avatar,'a36')+'</div><div class="who" data-act="uprofile" data-id="'+esc(v.author_username)+'"><b>@'+esc(v.author_username)+'</b><span>'+esc(ago(v.created_at))+' · '+num(v.views)+' просмотров</span></div></div><div class="lacts"><button class="lact'+(l?' liked':'')+'" data-act="vlike" data-id="'+esc(v.id)+'">'+ic('heart','s'+(l?' fill':''))+'<span data-vl="'+esc(v.id)+'">'+num(v.likes)+'</span></button><button class="lact" data-act="vcmt" data-id="'+esc(v.id)+'">'+ic('chat','s')+'<span data-vc="'+esc(v.id)+'">'+vcCount(v.id)+'</span></button><button class="lact'+(isSaved('video',v.id)?' saved':'')+'" data-act="vsave" data-id="'+esc(v.id)+'">'+ic('bookmark','s'+(isSaved('video',v.id)?' fill':''))+'<span data-sl>'+scCount('video',v.id)+'</span></button><button class="lact" data-act="vshare" data-id="'+esc(v.id)+'">'+ic('share','s')+'Поделиться</button>'+(mine?'<button class="lact" data-act="vdel" data-id="'+esc(v.id)+'" style="color:var(--red);border-color:color-mix(in srgb,var(--red) 40%,transparent)">'+ic('trash','s')+'Удалить</button>':'')+'</div>'+(v.description?'<div class="ldesc">'+linkify(v.description)+'</div>':'')+'</div></article>';}
function renderVideos(){var shorts=S.videos.filter(function(v){return !isLong(v);});
var f=id('vfeed'),g=id('vgrid');
if(!shorts.length){var e='<div class="empty" style="color:var(--muted)">'+ic('film')+'<b>Пока нет коротких видео</b>Нажми ＋ вверху и загрузи ролик.</div>';f.innerHTML=e;g.innerHTML=e;}
else{f.innerHTML=shorts.map(vHTML).join('');g.innerHTML=shorts.map(vGrid).join('');}
observeV();renderLong();}
function renderLong(){var longs=S.videos.filter(isLong);var b=id('longList');if(!b)return;
if(!longs.length){b.innerHTML='<div class="empty" style="color:var(--muted)">'+ic('wide')+'<b>Длинных видео пока нет</b>Загрузи ролик дольше ~1 минуты — он появится здесь, как на YouTube.</div>';return;}
b.innerHTML=longs.map(longCard).join('');reveal(b);}
var vobs=null;
function observeV(){if(!('IntersectionObserver' in window))return;if(vobs)vobs.disconnect();
vobs=new IntersectionObserver(function(en){en.forEach(function(x){var v=x.target.querySelector('video');if(!v)return;
if(x.intersectionRatio>=.62&&S.tab==='video'&&S.vmode==='feed'){v.muted=S.vmute;var p=v.play();if(p&&p.catch)p.catch(function(){});x.target.classList.remove('paused');countView(x.target.dataset.vid);}
else{v.pause();x.target.classList.add('paused');}});},{root:id('vfeed'),threshold:[0,.62,1]});
qa('#vfeed .vitem').forEach(function(c){vobs.observe(c);var v=c.querySelector('video');
v.addEventListener('timeupdate',function(){var s=c.querySelector('.vseek i');if(s&&v.duration)s.style.width=(v.currentTime/v.duration*100)+'%';});});}
function pauseVids(){qa('#vfeed video, #longList video').forEach(function(v){try{v.pause();}catch(e){}});}
function countView(i){if(!i||S.vseen[i]||guest())return;S.vseen[i]=1;var v=findV(i);if(!v)return;sb.rpc('anonet_increment_video_views',{p_video_id:i}).then(function(r){if(r.error){delete S.vseen[i];return;}if(r.data){v.views=(v.views||0)+1;paintV(i);}});}
function paintV(i){var v=findV(i);if(!v)return;qa('[data-vl="'+i+'"]').forEach(function(s){s.textContent=num(v.likes);});qa('[data-vv="'+i+'"]').forEach(function(s){s.textContent=num(v.views);});
var l=qs('[data-vid="'+i+'"] [data-act="vlike"], [data-long="'+i+'"] [data-act="vlike"]');if(l){l.classList.toggle('liked',!!S.vlikes[i]);l.innerHTML=ic('heart',(l.classList.contains('lact')?'s ':'')+(S.vlikes[i]?'fill':''))+'<span data-vl="'+esc(i)+'">'+num(v.likes)+'</span>';}}
async function vlike(i,burstAt){if(!need())return;var v=findV(i);if(!v)return;var was=!!S.vlikes[i],remove=was&&!burstAt;
if(remove){delete S.vlikes[i];v.likes=Math.max(0,(v.likes||0)-1);}else if(!was){S.vlikes[i]=1;v.likes=(v.likes||0)+1;Snd.like();hap(14);}
paintV(i);if(remove||!was)vPop(i,!remove);try{if(remove){var d=await sb.from('video_likes').delete().eq('video_id',i).eq('username',me());if(d.error)throw d.error;}
else{var n=await sb.from('video_likes').insert([{video_id:i,username:me()}]);if(n.error&&n.error.code!=='23505')throw n.error;}
var c=await sb.from('video_likes').select('video_id',{count:'exact',head:true}).eq('video_id',i);if(c.error)throw c.error;if(typeof c.count==='number'){v.likes=c.count;paintV(i);}}
catch(e){if(remove){S.vlikes[i]=1;v.likes=(v.likes||0)+1;}else if(!was){delete S.vlikes[i];v.likes=Math.max(0,(v.likes||0)-1);}paintV(i);toast('Не удалось сохранить лайк: '+(e&&e.message?e.message:'ошибка базы'),'err');}}
function vPop(i,on){qa('[data-vid="'+i+'"] [data-act="vlike"], [data-long="'+i+'"] [data-act="vlike"]').forEach(function(b){b.classList.remove('vpop','vunpop');void b.offsetWidth;b.classList.add(on?'vpop':'vunpop');setTimeout(function(){b.classList.remove('vpop','vunpop');},650);});}
function heart(el,x,y){var b=document.createElement('div');b.className='burst';b.style.left=x+'px';b.style.top=y+'px';b.innerHTML='<svg viewBox="0 0 24 24" fill="currentColor" width="96" height="96"><path d="M12 20.2s-7.4-4.6-7.4-9.9A4.3 4.3 0 0 1 12 7.4a4.3 4.3 0 0 1 7.4 2.9c0 5.3-7.4 9.9-7.4 9.9Z"/></svg>';el.appendChild(b);setTimeout(function(){if(b.parentNode)b.parentNode.removeChild(b);},760);}
async function vdel(i){var d=await dlg({title:'Удалить видео?',text:'Ролик исчезнет у всех.',ok:'Удалить',danger:true});if(!d||!d.ok)return;
var v=findV(i);S.videos=S.videos.filter(function(x){return x.id!==i;});renderVideos();
try{if(v&&v.url){var p=decodeURIComponent((v.url.split('/media/')[1]||'').split('?')[0]);if(p)sb.storage.from('media').remove([p]).catch(function(){});}
await sb.from('video_likes').delete().eq('video_id',i);var r=await sb.from('videos').delete().eq('id',i);if(r.error)throw r.error;toast('Видео удалено','ok');if(S.tab==='profile')loadProfile();}
catch(e){toast('Не удалось удалить','err');loadVideos();}}

/* ---------- Сохранённые + комментарии к видео ---------- */
function isSaved(k,i){return !!(S.saves&&S.saves[k]&&S.saves[k][i]);}
var VCK={t:'video_comments',k:'video_id'};
function vcCount(i){return (S.vcc&&S.vcc[i])||0;}
async function loadVCounts(ids){S.vcc=S.vcc||{};if(!ids||!ids.length)return;try{var r=await sb.from('video_comments').select('video_id').in('video_id',ids);if(r.error)return;var m={};ids.forEach(function(x){m[x]=0;});(r.data||[]).forEach(function(c){m[c.video_id]=(m[c.video_id]||0)+1;});for(var k in m)S.vcc[k]=m[k];}catch(e){}}
function paintVC(i){qa('[data-vc="'+i+'"]').forEach(function(s){s.textContent=vcCount(i);});}
function scCount(k,i){return (S.svc&&S.svc[k]&&S.svc[k][i])||0;}
async function loadSaveCounts(k,ids){S.svc=S.svc||{post:{},video:{},meme:{}};ids=(ids||[]).filter(Boolean);if(!ids.length)return;
try{for(var o=0;o<ids.length;o+=200){var part=ids.slice(o,o+200),r=await sb.rpc('anonet_save_counts',{p_kind:k,p_ids:part});if(r.error)return;part.forEach(function(x){S.svc[k][x]=0;});(r.data||[]).forEach(function(x){S.svc[k][x.item_id]=Number(x.n)||0;});}paintSaves();}catch(e){}}
function saveTotal(){var n=0;['post','video','meme'].forEach(function(k){n+=Object.keys((S.saves&&S.saves[k])||{}).length;});return n;}
function paintSaveCount(){var n=saveTotal(),t=n>99?'99+':String(n);['sideSaved','tbSaved'].forEach(function(x){var b=id(x);if(!b)return;var was=b.textContent;b.textContent=t;b.style.display=n?'':'none';if(n&&was!==t){b.style.animation='none';void b.offsetWidth;b.style.animation='';}});}
function paintSaves(){qa('[data-act="psave"],[data-act="vsave"],[data-act="msave"]').forEach(function(b){var k=b.dataset.act==='psave'?'post':b.dataset.act==='msave'?'meme':'video',on=isSaved(k,b.dataset.id);b.classList.toggle('saved',on);var g=b.querySelector('svg');if(g)g.classList.toggle('fill',on);var sp=b.querySelector('[data-sl]');if(sp)sp.textContent=scCount(k,b.dataset.id);});}
async function toggleSave(k,i){if(!need())return;S.saves=S.saves||{post:{},video:{},meme:{}};var was=isSaved(k,i);
S.svc=S.svc||{post:{},video:{},meme:{}};S.svc[k][i]=Math.max(0,scCount(k,i)+(was?-1:1));if(was)delete S.saves[k][i];else S.saves[k][i]=1;paintSaves();paintSaveCount();hap(12);
qa('[data-act="'+(k==='post'?'psave':k==='meme'?'msave':'vsave')+'"][data-id="'+i+'"]').forEach(function(b){if(!was){b.classList.remove('spop');void b.offsetWidth;b.classList.add('spop');setTimeout(function(){b.classList.remove('spop');},600);}});
if(was)toast('Убрано из сохранённых','ok');else toast('Сохранено','ok','Открыть',function(){closeSheet();setTab('saved');});
if(was&&S.tab==='saved')renderSaved();
try{if(was){var d=await sb.from('saved_items').delete().eq('username',me()).eq('kind',k).eq('item_id',i);if(d.error)throw d.error;}
else{var n=await sb.from('saved_items').insert([{username:me(),kind:k,item_id:i}]);if(n.error&&n.error.code!=='23505')throw n.error;}}
catch(e){S.svc[k][i]=Math.max(0,scCount(k,i)+(was?1:-1));if(was)S.saves[k][i]=1;else delete S.saves[k][i];paintSaves();paintSaveCount();if(S.tab==='saved')renderSaved();toast('Не удалось','err');}}
S.svmode='video';
async function loadSaved(){var b=id('savedList');if(!b)return;
if(guest()){b.innerHTML='<div class="empty">'+ic('bookmark')+'<b>Войди, чтобы сохранять</b>Сохранённые видео и посты доступны в аккаунте.</div>';return;}
b.innerHTML=skel(3,70);
try{var r=await sb.from('saved_items').select('kind,item_id,created_at').eq('username',me()).order('created_at',{ascending:false}).limit(200);if(r.error)throw r.error;var rows=r.data||[];
var vi=rows.filter(function(x){return x.kind==='video';}).map(function(x){return x.item_id;}),pi=rows.filter(function(x){return x.kind==='post';}).map(function(x){return x.item_id;});
S.saves={post:{},video:{},meme:{}};vi.forEach(function(x){S.saves.video[x]=1;});pi.forEach(function(x){S.saves.post[x]=1;});
var mi=rows.filter(function(x){return x.kind==='meme';}).map(function(x){return x.item_id;});mi.forEach(function(x){S.saves.meme[x]=1;});var ms=mi.length?(await sb.from('memes').select('*').in('id',mi)).data||[]:[];var mm={};ms.forEach(function(x){mm[x.id]=x;});S.svm=mi.map(function(x){return mm[x];}).filter(Boolean);if(mi.length)await loadMCounts(mi);paintSaveCount();
var vs=vi.length?(await sb.from('videos').select('*').in('id',vi)).data||[]:[],ps=pi.length?(await sb.from('posts').select('*').in('id',pi)).data||[]:[];
var vm={},pm={};vs.forEach(function(v){vm[v.id]=v;});ps.forEach(function(x){pm[x.id]=x;});
S.svd=vi.map(function(x){return vm[x];}).filter(Boolean);S.svp=pi.map(function(x){return pm[x];}).filter(Boolean);
if(pi.length){try{var cc=await sb.from('comments').select('post_id').in('post_id',pi);S.cc=S.cc||{};pi.forEach(function(x){S.cc[x]=0;});(cc.data||[]).forEach(function(c){S.cc[c.post_id]=(S.cc[c.post_id]||0)+1;});}catch(e){}}
await loadVCounts(vi);await loadSaveCounts('video',vi);await loadSaveCounts('post',pi);await loadSaveCounts('meme',mi);renderSaved();}
catch(e){b.innerHTML='<div class="empty">'+ic('bookmark')+'<b>Не удалось загрузить</b>Проверь соединение и попробуй ещё раз.</div>';}}
function renderSaved(){var b=id('savedList');if(!b)return;id('svV').classList.toggle('on',S.svmode==='video');id('svP').classList.toggle('on',S.svmode==='post');id('svM').classList.toggle('on',S.svmode==='meme');
if(S.svmode==='video'){var vs=(S.svd||[]).filter(function(v){return isSaved('video',v.id);});
if(!vs.length){b.innerHTML='<div class="empty">'+ic('bookmark')+'<b>Пока пусто</b>Нажми закладку на видео в net.moments, и оно появится здесь.</div>';return;}
b.innerHTML='<div class="vgrid">'+vs.map(function(v){return vGrid(v).replace('data-act="vopen"','data-act="svplay"');}).join('')+'</div>';}
else if(S.svmode==='meme'){var mz=(S.svm||[]).filter(function(x){return isSaved('meme',x.id);});if(!mz.length){b.innerHTML='<div class="empty">'+ic('bookmark')+'<b>Пока пусто</b>Нажми закладку под мемом в local.memes, и он появится здесь.</div>';return;}b.innerHTML='<div class="memelist" style="padding:0">'+mz.map(memeHTML).join('')+'</div>';reveal(b);}
else{var ps=(S.svp||[]).filter(function(x){return isSaved('post',x.id);});
if(!ps.length){b.innerHTML='<div class="empty">'+ic('bookmark')+'<b>Пока пусто</b>Нажми закладку под постом в ленте, и он появится здесь.</div>';return;}
b.innerHTML=ps.map(postHTML).join('');reveal(b);}}
function openVCmts(i,player){var v=findV(i);if(!v)return;VCK={t:'video_comments',k:'video_id'};S.vcid=i;S.vcm=[];
var top=player?('<video class="vc-player" src="'+esc(v.url)+'"'+(v.thumb?' poster="'+esc(v.thumb)+'"':'')+' controls autoplay playsinline></video><div class="lacts" style="margin:0 0 6px"><button class="lact'+(S.vlikes[i]?' liked':'')+'" data-act="vlike" data-id="'+esc(i)+'">'+ic('heart','s'+(S.vlikes[i]?' fill':''))+'<span data-vl="'+esc(i)+'">'+num(v.likes)+'</span></button><button class="lact'+(isSaved('video',i)?' saved':'')+'" data-act="vsave" data-id="'+esc(i)+'">'+ic('bookmark','s'+(isSaved('video',i)?' fill':''))+'<span data-sl>'+scCount('video',i)+'</span></button></div>'):'<div style="font-size:14px;font-weight:700;margin-bottom:4px">'+esc(v.title||'Без названия')+'</div><div style="font-size:11.5px;color:var(--dim)">@'+esc(v.author_username)+'</div>';
sheet('Комментарии',top+'<div style="font-size:11px;letter-spacing:1px;color:var(--dim);font-weight:800;margin:14px 0 6px">КОММЕНТАРИИ</div><div id="vcList"></div><div class="cin"><input id="vcIn" class="fld" placeholder="Написать комментарий…" maxlength="600" style="flex:1"><button class="btn p" id="vcSend" style="min-width:48px;padding:0 14px">'+ic('send')+'</button></div>',
function(){id('vcSend').onclick=addVC;id('vcIn').onkeydown=function(e){if(e.key==='Enter'){e.preventDefault();addVC();}};loadVC(i);});}
async function loadVC(i){var b=id('vcList');if(!b)return;b.innerHTML='<div class="sk" style="height:44px;margin-bottom:8px"></div><div class="sk" style="height:44px"></div>';
try{var r=await sb.from(VCK.t).select('*').eq(VCK.k,i).order('created_at',{ascending:true});if(r.error)throw r.error;if(S.vcid!==i)return;S.vcm=r.data||[];S.vcc=S.vcc||{};S.vcc[i]=S.vcm.length;paintVC(i);renderVC();}
catch(e){b.innerHTML='<div class="muted" style="font-size:13px">Комментарии недоступны.</div>';}}
function renderVC(){var b=id('vcList');if(!b)return;if(!S.vcm.length){b.innerHTML='<div class="muted" style="font-size:13px;padding:4px 0">Пока никто не комментировал.</div>';return;}
var v=VCK.k==='meme_id'?findMeme(S.vcid):findV(S.vcid),owner=v&&!guest()&&v.author_username===me();
b.innerHTML=S.vcm.map(function(c){var mine=!guest()&&c.author_username===me();
return '<div class="cmt">'+av(c.author_username,c.author_avatar,'a36')+'<div class="tx"><b>@'+esc(c.author_username)+'</b><i>'+esc(ago(c.created_at))+'</i><p>'+linkify(c.text)+'</p></div>'+((mine||owner)&&String(c.id).charAt(0)!=='t'?'<button class="ico" data-act="delvc" data-id="'+esc(c.id)+'" style="width:34px;height:34px" aria-label="Удалить">'+ic('close','s')+'</button>':'')+'</div>';}).join('');}
async function addVC(){if(!need())return;var i=S.vcid,inp=id('vcIn');if(!i||!inp)return;var t=inp.value.trim();if(!t)return;inp.value='';
var tmp={id:'t'+Date.now(),author_username:me(),author_avatar:S.user.avatar||'',text:t,created_at:new Date().toISOString()};S.vcm.push(tmp);renderVC();
try{var row0={author_username:me(),author_avatar:S.user.avatar||'',text:t};row0[VCK.k]=i;var r=await sb.from(VCK.t).insert([row0]).select().single();if(r.error)throw r.error;
S.vcm=S.vcm.filter(function(c){return c.id!==tmp.id;});if(r.data)S.vcm.push(r.data);S.vcc[i]=S.vcm.length;renderVC();paintVC(i);Snd.send();hap();}
catch(e){S.vcm=S.vcm.filter(function(c){return c.id!==tmp.id;});renderVC();var q=id('vcIn');if(q)q.value=t;toast(e&&/BANNED|muted|MUTED/i.test(String(e.message||''))?'Тебе нельзя писать':'Не отправлено','err');}}
async function delVC(cid){var idx=-1,bk=null;for(var k=0;k<S.vcm.length;k++)if(S.vcm[k].id===cid){bk=S.vcm[k];idx=k;}if(!bk)return;S.vcm.splice(idx,1);renderVC();
try{var r=await sb.from(VCK.t).delete().eq('id',cid);if(r.error)throw r.error;S.vcc[S.vcid]=S.vcm.length;paintVC(S.vcid);hap(12);toast('Удалено','ok');}
catch(e){S.vcm.splice(idx,0,bk);renderVC();toast('Не удалось','err');}}
(function(){var a=id('btnSaved');if(a)a.onclick=function(){setTab('saved');};var v=id('svV'),p=id('svP');if(v)v.onclick=function(){S.svmode='video';renderSaved();};if(p)p.onclick=function(){S.svmode='post';renderSaved();};var mb=id('svM');if(mb)mb.onclick=function(){S.svmode='meme';renderSaved();};})();

/* ---------- local.memes ---------- */
async function loadMemes(){var b=id('memeList');if(!b)return;paintMemeFilt();if(!S.memes)b.innerHTML=skel(2,260);
try{var mq=sb.from('memes').select('*');var mf=S.mf||'all';if(mf==='top')mq=mq.gte('created_at',new Date(Date.now()-7*86400000).toISOString()).order('likes',{ascending:false}).order('reposts',{ascending:false}).order('created_at',{ascending:false});else{if(mf!=='all')mq=mq.eq('tag',mf);mq=mq.order('created_at',{ascending:false});}var r=await mq.limit(50);if(r.error)throw r.error;S.memes=(r.data||[]).filter(function(m){return S.blocked.indexOf(m.author_username)<0;});paintMemeFilt();await loadMCounts(S.memes.map(function(m){return m.id;}));await loadSaveCounts('meme',S.memes.map(function(m){return m.id;}));renderMemes();}
catch(e){b.innerHTML='<div class="empty">'+ic('image')+'<b>Мемы недоступны</b>Проверь соединение и попробуй ещё раз.</div>';}}
function memeSec(t,x){return x?'<div class="ms"><b>'+t+'</b><p>'+linkify(x)+'</p></div>':'';}
function findMeme(i){var a=(S.memes||[]).concat(S.svm||[]);for(var k=0;k<a.length;k++)if(a[k].id===i)return a[k];return null;}
function macts(m){var l=!!(S.mlikes&&S.mlikes[m.id]),r=!!(S.mreposts&&S.mreposts[m.id]),sv=isSaved('meme',m.id);
return '<button class="pa'+(l?' liked':'')+'" data-act="mlike" data-id="'+esc(m.id)+'">'+ic('heart','s'+(l?' fill':''))+'<span>'+(m.likes||0)+'</span></button>'+
'<button class="pa" data-act="mcmt" data-id="'+esc(m.id)+'">'+ic('chat','s')+'<span data-vc="'+esc(m.id)+'">'+vcCount(m.id)+'</span></button>'+
'<button class="pa'+(r?' reposted':'')+'" data-act="mrepost" data-id="'+esc(m.id)+'" title="'+(r?'Убрать репост':'Сделать репост')+'">'+ic('repost','s')+'<span>'+(m.reposts||0)+'</span></button>'+
'<button class="pa'+(sv?' saved':'')+'" data-act="msave" data-id="'+esc(m.id)+'" aria-label="Сохранить">'+ic('bookmark','s'+(sv?' fill':''))+'<span data-sl>'+scCount('meme',m.id)+'</span></button>'+
'<button class="pa right" data-act="mshare" data-id="'+esc(m.id)+'">'+ic('share','s')+'<span></span></button>';}
function paintMeme(i){var m=findMeme(i);if(!m)return;qa('[data-meme="'+i+'"] .pacts').forEach(function(a){a.innerHTML=macts(m);});}
async function loadMCounts(ids){S.vcc=S.vcc||{};if(!ids||!ids.length)return;try{var r=await sb.from('meme_comments').select('meme_id').in('meme_id',ids);if(r.error)return;ids.forEach(function(x){S.vcc[x]=0;});(r.data||[]).forEach(function(c){S.vcc[c.meme_id]=(S.vcc[c.meme_id]||0)+1;});}catch(e){}}
async function mlike(i){if(!need())return;var m=findMeme(i);if(!m)return;S.mlikes=S.mlikes||{};var was=!!S.mlikes[i];
if(was){delete S.mlikes[i];m.likes=Math.max(0,(m.likes||0)-1);}else{S.mlikes[i]=1;m.likes=(m.likes||0)+1;Snd.like();hap(12);}
paintMeme(i);qa('[data-meme="'+i+'"] [data-act="mlike"]').forEach(function(b){b.classList.add('pop');setTimeout(function(){b.classList.remove('pop');},420);});
try{if(was){var d=await sb.from('meme_likes').delete().eq('meme_id',i).eq('username',me());if(d.error)throw d.error;}else{var n=await sb.from('meme_likes').insert([{meme_id:i,username:me()}]);if(n.error&&n.error.code!=='23505')throw n.error;}
var c=await sb.from('memes').select('likes').eq('id',i).maybeSingle();if(c.data){m.likes=c.data.likes;paintMeme(i);}}
catch(e){toast('Лайк не сохранился','err');}}
async function mrepost(i){if(!need())return;var m=findMeme(i);if(!m)return;S.mreposts=S.mreposts||{};
if(S.mreposts[i]){var ok=await dlg({title:'Убрать репост?',text:'Твоя копия мема исчезнет из обычной ленты.',ok:'Убрать репост',danger:true});if(!ok||!ok.ok)return;
delete S.mreposts[i];m.reposts=Math.max(0,(m.reposts||0)-1);paintMeme(i);
try{var d=await sb.from('meme_reposts').delete().eq('meme_id',i).eq('username',me());if(d.error)throw d.error;
var q=await sb.from('posts').select('id').eq('author_username',me()).eq('repost_from',m.author_username).eq('content','😄 '+m.title).eq('image',m.image).order('created_at',{ascending:false}).limit(1).maybeSingle();
if(q.data&&q.data.id){await sb.from('comments').delete().eq('post_id',q.data.id);await sb.from('post_likes').delete().eq('post_id',q.data.id);await sb.from('post_reposts').delete().eq('post_id',q.data.id);await sb.from('posts').delete().eq('id',q.data.id).eq('author_username',me());}
Snd.ok();toast('Репост убран','ok');S.posts=[];}
catch(e){S.mreposts[i]=1;m.reposts=(m.reposts||0)+1;paintMeme(i);toast('Не удалось убрать репост','err');}return;}
if(m.author_username===me()){toast('Свой мем репостить не нужно','warn');return;}
S.mreposts[i]=1;m.reposts=(m.reposts||0)+1;paintMeme(i);hap(12);
try{var n=await sb.from('meme_reposts').insert([{meme_id:i,username:me()}]);if(n.error)throw n.error;
var cp=await sb.from('posts').insert([{author_username:me(),author_avatar:S.user.avatar||'',content:'😄 '+m.title,image:m.image,repost_from:m.author_username,likes:0,reposts:0}]);if(cp.error)throw cp.error;
Snd.ok();toast('Мем в твоей ленте','ok');S.posts=[];}
catch(e){delete S.mreposts[i];m.reposts=Math.max(0,(m.reposts||0)-1);paintMeme(i);try{await sb.from('meme_reposts').delete().eq('meme_id',i).eq('username',me());}catch(x){}toast('Не удалось сделать репост','err');}}
function memeText(m){return m.title+'\n\n'+(m.origin?'Как появился: '+m.origin+'\n\n':'')+(m.meaning?'Что означает: '+m.meaning+'\n\n':'')+(m.lore?'Лор: '+m.lore:'');}
function openMemeCmts(i){var m=findMeme(i);if(!m)return;VCK={t:'meme_comments',k:'meme_id'};S.vcid=i;S.vcm=[];
sheet('Комментарии','<div style="font-size:14px;font-weight:700;margin-bottom:4px">'+esc(m.title)+'</div><div style="font-size:11.5px;color:var(--dim)">@'+esc(m.author_username)+'</div><div style="font-size:11px;letter-spacing:1px;color:var(--dim);font-weight:800;margin:14px 0 6px">КОММЕНТАРИИ</div><div id="vcList"></div><div class="cin"><input id="vcIn" class="fld" placeholder="Написать комментарий…" maxlength="600" style="flex:1"><button class="btn p" id="vcSend" style="min-width:48px;padding:0 14px">'+ic('send')+'</button></div>',
function(){id('vcSend').onclick=addVC;id('vcIn').onkeydown=function(e){if(e.key==='Enter'){e.preventDefault();addVC();}};loadVC(i);});}
function memeHTML(m){var mine=!guest()&&m.author_username===me(),adm=!guest()&&S.user&&S.user.role==='admin';
return '<article class="meme reveal" data-meme="'+esc(m.id)+'"><img src="'+esc(m.image)+'" loading="lazy" alt="'+esc(m.title)+'"><div class="mb"><h3>'+esc(m.title)+(m.tag?' <span class="tagchip on" style="font-size:11px;padding:3px 10px;vertical-align:middle">'+esc(m.tag)+'</span>':'')+'</h3>'+memeSec('КАК ПОЯВИЛСЯ',m.origin)+memeSec('ЧТО ОЗНАЧАЕТ',m.meaning)+memeSec('ЛОР',m.lore)+'<div class="pacts">'+macts(m)+'</div><div class="mf"><div data-act="uprofile" data-id="'+esc(m.author_username)+'">'+av(m.author_username,m.author_avatar,'a36')+'</div><div class="who" data-act="uprofile" data-id="'+esc(m.author_username)+'"><b>@'+esc(m.author_username)+'</b><span>'+esc(ago(m.created_at))+'</span></div>'+((mine||adm)?'<button class="ico" data-act="memedel" data-id="'+esc(m.id)+'" aria-label="Удалить" style="color:var(--red)">'+ic('trash','s')+'</button>':'')+'</div></div></article>';}
function renderMemes(){var b=id('memeList');if(!b)return;
if(!(S.memes||[]).length){b.innerHTML='<div class="empty">'+ic('image')+'<b>Пока нет мемов</b>Нажми ＋ и добавь первый: картинку, историю, смысл и лор.</div>';return;}
b.innerHTML=S.memes.map(memeHTML).join('');reveal(b);}
var memePend='';
var memeTagPick='';
function memeComposer(){if(!need())return;memePend='';memeTagPick='';
sheet('Новый мем','<input id="mTitle" class="fld" maxlength="80" placeholder="Название мема" style="margin-bottom:10px"><div class="tagrow" style="padding:0 0 10px">'+['лор','кринж','классика'].map(function(x){return '<button class="tagchip mtagc" type="button" data-act="mtag" data-id="'+x+'">'+x+'</button>';}).join('')+'</div><div id="mPrev" class="uprev"><img id="mImg" alt=""></div><div style="display:flex;gap:8px;align-items:center;margin-bottom:12px"><label class="btn sm" style="cursor:pointer">'+ic('image','s')+'Картинка мема<input type="file" id="mFile" accept="image/*" style="display:none"></label><button class="btn sm" id="mClr" style="display:none">Убрать</button></div><textarea id="mOrigin" class="fld" rows="3" maxlength="3000" placeholder="Как появился этот мем" style="margin-bottom:10px"></textarea><textarea id="mMeaning" class="fld" rows="3" maxlength="3000" placeholder="Что он означает" style="margin-bottom:10px"></textarea><textarea id="mLore" class="fld" rows="4" maxlength="3000" placeholder="Лор: история, герои, продолжения" style="margin-bottom:12px"></textarea><button class="btn p w" id="mPub">Опубликовать</button>',
function(){setTimeout(function(){id('mTitle').focus();},120);
id('mFile').onchange=async function(e){var f=e.target.files&&e.target.files[0];if(!f)return;try{memePend=await img(f,1000,.8);id('mImg').src=memePend;id('mPrev').classList.add('on');id('mClr').style.display='';}catch(x){toast('Картинка не обработалась','err');}e.target.value='';};
id('mClr').onclick=function(){memePend='';id('mPrev').classList.remove('on');id('mClr').style.display='none';};id('mPub').onclick=publishMeme;});}
async function publishMeme(){var t=id('mTitle').value.trim();if(!t){toast('Дай мему название','warn');return;}if(!memePend){toast('Добавь картинку мема','warn');return;}
var o=id('mOrigin').value.trim(),m=id('mMeaning').value.trim(),l=id('mLore').value.trim();if(!o&&!m&&!l){toast('Расскажи хотя бы, откуда мем или что он значит','warn');return;}
var b=id('mPub');b.disabled=true;b.textContent='Публикуем…';
try{var r=await sb.from('memes').insert([{author_username:me(),author_avatar:S.user.avatar||'',title:t,image:memePend,origin:o,meaning:m,lore:l,tag:memeTagPick}]).select().single();if(r.error)throw r.error;
S.memes=S.memes||[];S.memes.unshift(r.data);closeSheet();Snd.send();hap(14);toast('Мем опубликован','ok');if(S.tab==='memes'){renderMemes();id('v-memes').scrollTo({top:0,behavior:'smooth'});}}
catch(e){toast('Не удалось опубликовать','err');b.disabled=false;b.textContent='Опубликовать';}}
async function delMeme(i){var d=await dlg({title:'Удалить мем?',text:'Он исчезнет у всех.',ok:'Удалить',danger:true});if(!d||!d.ok)return;
var bk=(S.memes||[]).filter(function(x){return x.id===i;})[0];S.memes=(S.memes||[]).filter(function(x){return x.id!==i;});renderMemes();
try{var r=await sb.from('memes').delete().eq('id',i);if(r.error)throw r.error;toast('Мем удалён','ok');}catch(e){if(bk)S.memes.unshift(bk);renderMemes();toast('Не удалось удалить','err');}}

/* ---------- уведомления ---------- */
var NOTIF_ACT={like:'поставил(а) лайк',comment:'оставил(а) комментарий',repost:'сделал(а) репост',mention:'упомянул(а) тебя',follow:'подписался(-лась) на тебя'};
var NOTIF_IC={like:'heart',comment:'chat',repost:'repost',mention:'user',follow:'user'};
var NOTIF_OBJ={post:'Пост',video:'Видео',meme:'Мем',user:''};
function paintNotifCount(n){var b=id('tbNotif'),bt=id('btnNotif');if(!bt)return;bt.style.display=guest()?'none':'';if(!b)return;var t=n>99?'99+':String(n);var was=b.textContent;b.textContent=t;b.style.display=n?'':'none';if(n&&was!==t){b.style.animation='none';void b.offsetWidth;b.style.animation='';}}
async function loadNotifCount(){if(guest()){paintNotifCount(0);return;}try{var r=await sb.from('notifications').select('id',{count:'exact',head:true}).is('read_at',null);if(r.error)return;S.nc=r.count||0;paintNotifCount(S.nc);}catch(e){}}
function notifRow(n){var snip=n.snippet?('«'+n.snippet.replace(/\s+/g,' ').slice(0,90)+'»'):'';var obj=NOTIF_OBJ[n.ref_kind]||'';
return '<button class="nrow'+(n.read_at?'':' new')+'" data-act="notifgo" data-id="'+esc(n.id)+'"><span class="nic">'+ic(NOTIF_IC[n.kind]||'bell','s')+'</span><span style="flex:1;min-width:0"><b>@'+esc(n.actor)+'</b> '+NOTIF_ACT[n.kind]+'<i>'+esc(ago(n.created_at))+'</i>'+((obj||snip)?'<small>'+(obj?obj+(snip?' · ':''):'')+esc(snip)+'</small>':'')+'</span></button>';}
async function openNotifs(){if(!need())return;
sheet('Уведомления','<div id="notifList">'+skel(3,56)+'</div>',async function(){
try{var r=await sb.from('notifications').select('*').order('created_at',{ascending:false}).limit(60);if(r.error)throw r.error;S.notifs=r.data||[];var b=id('notifList');if(!b)return;
b.innerHTML=S.notifs.length?S.notifs.map(notifRow).join('')+row('notifclear','','Очистить все','','trash',true):'<div class="empty">'+ic('bell')+'<b>Пока тихо</b>Здесь появятся лайки, комментарии, репосты и упоминания.</div>';
if(S.notifs.some(function(n){return !n.read_at;})){var u=await sb.from('notifications').update({read_at:new Date().toISOString()}).eq('recipient',me()).is('read_at',null);if(!u.error){S.nc=0;paintNotifCount(0);}}}
catch(e){var c=id('notifList');if(c)c.innerHTML='<div class="empty"><b>Не удалось загрузить</b>Попробуй ещё раз.</div>';}});}
function notifGo(nid){var n=(S.notifs||[]).filter(function(x){return x.id===nid;})[0];if(!n)return;closeSheet();
if(n.kind==='follow'||n.ref_kind==='user'){openUserProfile(n.actor);return;}
if(n.ref_kind==='post'){setTimeout(function(){openPost(n.ref_id);},120);return;}
if(n.ref_kind==='video'){setTab('video');setTimeout(function(){openVAt(n.ref_id);},700);return;}
if(n.ref_kind==='meme'){setTab('memes');setTimeout(function(){var c=qs('[data-meme="'+n.ref_id+'"]');if(c)c.scrollIntoView({behavior:'smooth',block:'center'});},900);}}
async function clearNotifs(){var d=await dlg({title:'Очистить уведомления?',text:'Все уведомления будут удалены.',ok:'Очистить',danger:true});if(!d||!d.ok)return;var r=await sb.from('notifications').delete().eq('recipient',me());if(r.error){toast('Не удалось очистить','err');return;}S.notifs=[];S.nc=0;paintNotifCount(0);closeSheet();toast('Уведомления очищены','ok');}
(function(){var b=id('btnNotif');if(b)b.onclick=openNotifs;})();

/* ---------- хештеги ---------- */
async function loadTags(){var b=id('tagRow');if(!b)return;try{var r=await sb.rpc('anonet_trending_tags');if(r.error)return;var d=r.data||[];b.style.display=d.length?'':'none';b.innerHTML=d.map(function(x){return '<button class="tagchip'+(S.q==='#'+x.tag?' on':'')+'" data-act="tag" data-id="'+esc(x.tag)+'">#'+esc(x.tag)+'<small>'+x.n+'</small></button>';}).join('');}catch(e){}}
function searchTag(tag){closeSheet();var q=(S.q==='#'+tag)?'':'#'+tag;setTab('feed');var f=id('fsearch');f.classList.add('on');id('feedSearch').value=q;S.q=q;loadFeed(true);loadTags();}

/* ---------- подписки ---------- */
S.following=[];
async function loadFollows(){if(guest()){S.following=[];return;}try{var r=await sb.from('follows').select('following').eq('follower',me());if(!r.error)S.following=(r.data||[]).map(function(x){return x.following;});}catch(e){}}
async function toggleFollow(u,btn){if(!need())return;var on=S.following.indexOf(u)>=0;if(btn)btn.disabled=true;hap();
try{var r=on?await sb.from('follows').delete().eq('follower',me()).eq('following',u):await sb.from('follows').insert({follower:me(),following:u});if(r.error)throw r.error;
if(on)S.following=S.following.filter(function(x){return x!==u;});else S.following.push(u);
if(btn){btn.disabled=false;btn.textContent=on?'Подписаться':'Вы подписаны';btn.classList.toggle('p',on);var c=id('upFollowers');if(c)c.textContent=Math.max(0,(+c.textContent||0)+(on?-1:1));}
toast(on?'Подписка отменена':'Вы подписались на @'+u,'ok');}
catch(e){if(btn)btn.disabled=false;toast('Не удалось изменить подписку','err');}}

/* ---------- опросы ---------- */
S.polls={};S.pollOf={};
function pollHTML(pl){var tot=pl.counts.reduce(function(a,b){return a+b;},0),voted=pl.my!=null;
return '<div class="poll" data-poll="'+esc(pl.id)+'"><b>'+esc(pl.question)+'</b>'+pl.options.map(function(o,k){var c=pl.counts[k]||0,pc=tot?Math.round(c/tot*100):0;
return '<button class="popt'+(pl.my===k?' mine':'')+'" data-act="pvote" data-id="'+esc(pl.id)+'" data-opt="'+k+'">'+(voted?'<i style="width:'+pc+'%"></i>':'')+'<span>'+esc(o)+(pl.my===k?' ✓':'')+'</span>'+(voted?'<em>'+pc+'%</em>':'')+'</button>';}).join('')+'<small>'+tot+' '+plural(tot,['голос','голоса','голосов'])+(voted?' · можно изменить выбор':'')+'</small></div>';}
function pollFor(k,i){var pid=S.pollOf[k+i];return pid&&S.polls[pid]?pollHTML(S.polls[pid]):'';}
async function loadPolls(kind,ids){ids=(ids||[]).filter(function(x){return x&&String(x).indexOf('t')!==0;});if(!ids.length)return;
try{var col=kind==='post'?'post_id':'message_id';var r=await sb.from('polls').select('*').in(col,ids);if(r.error||!r.data||!r.data.length)return;var pids=r.data.map(function(x){return x.id;});var my={};
if(!guest()){var v=await sb.from('poll_votes').select('poll_id,option_idx').in('poll_id',pids);(v.data||[]).forEach(function(x){my[x.poll_id]=x.option_idx;});}
r.data.forEach(function(x){x.my=my[x.id]!=null?my[x.id]:null;S.polls[x.id]=x;S.pollOf[kind+x[col]]=x.id;});}catch(e){}}
function repaintPoll(pid){var pl=S.polls[pid];if(!pl)return;qa('.poll[data-poll="'+pid+'"]').forEach(function(el){el.outerHTML=pollHTML(pl);});}
async function votePoll(pid,k){if(!need())return;var pl=S.polls[pid];if(!pl||pl.my===k)return;hap();var prev=pl.my;
if(prev!=null)pl.counts[prev]=Math.max(0,pl.counts[prev]-1);pl.counts[k]=(pl.counts[k]||0)+1;pl.my=k;repaintPoll(pid);
try{if(prev!=null){var d=await sb.from('poll_votes').delete().eq('poll_id',pid).eq('username',me());if(d.error)throw d.error;}
var r=await sb.from('poll_votes').insert({poll_id:pid,username:me(),option_idx:k});if(r.error)throw r.error;}
catch(e){pl.counts[k]=Math.max(0,pl.counts[k]-1);if(prev!=null)pl.counts[prev]++;pl.my=prev;repaintPoll(pid);toast('Голос не засчитался','err');}}
function pollFormHTML(){return '<input id="plQ" class="fld" maxlength="200" placeholder="Вопрос опроса">'+[1,2,3,4,5,6].map(function(n){return '<input class="fld plO" maxlength="80" placeholder="Вариант '+n+(n>2?' (необязательно)':'')+'">';}).join('');}
function readPollForm(){var q=(id('plQ')||{}).value;q=(q||'').trim();var o=qa('.plO').map(function(x){return x.value.trim();}).filter(Boolean);if(!q&&!o.length)return null;if(!q||o.length<2){toast('В опросе нужен вопрос и минимум 2 варианта','warn');return false;}return {question:q,options:o.slice(0,6)};}
async function savePoll(kind,rid,pf){var row={question:pf.question,options:pf.options,created_by:me()};row[kind==='post'?'post_id':'message_id']=rid;var r=await sb.from('polls').insert(row).select().single();if(r.error)throw r.error;r.data.my=null;S.polls[r.data.id]=r.data;S.pollOf[kind+rid]=r.data.id;return r.data;}
function pollChannel(){if(!S.space||S.space.kind!=='channel')return;var sp=S.space;sheet('Новый опрос','<div class="pollfields on">'+pollFormHTML()+'</div><button class="btn p w" id="plSend">Отправить опрос</button>',function(){id('plSend').onclick=async function(){var pf=readPollForm();if(!pf){if(pf===null)toast('Заполни вопрос и варианты','warn');return;}var b=id('plSend');b.disabled=true;b.textContent='Отправляем…';
try{var r=await sb.from('chat_channel_messages').insert([{channel_id:sp.id,sender:me(),text:'📊 '+pf.question,image:'',reply_to:null}]).select().single();if(r.error)throw r.error;await savePoll('msg',r.data.id,pf);closeSheet();Snd.send();if(S.space===sp){S.msgs.push(r.data);S.sig='';renderMsgs(true);}}
catch(e){toast('Опрос не отправлен','err');b.disabled=false;b.textContent='Отправить опрос';}};});}
function paintPollBtn(){var b=id('pollBtn');if(b)b.style.display=(S.space&&S.space.kind==='channel'&&spPerm('post'))?'':'none';}
(function(){var b=id('pollBtn');if(b)b.onclick=pollChannel;})();

/* ---------- закрепы ---------- */
S.pins={};
async function loadPins(){if(guest()){S.pins={};return;}try{var r=await sb.from('chat_pins').select('pin_key').eq('username',me());if(!r.error){S.pins={};(r.data||[]).forEach(function(x){S.pins[x.pin_key]=1;});}}catch(e){}}
function pinKey(kind,k){return kind+':'+k;}
async function toggleChatPin(key){if(!need())return;var on=!!S.pins[key];try{var r=on?await sb.from('chat_pins').delete().eq('username',me()).eq('pin_key',key):await sb.from('chat_pins').insert({username:me(),pin_key:key});if(r.error)throw r.error;if(on)delete S.pins[key];else S.pins[key]=1;S.uhtml='';closeSheet();renderUsers();loadSpaceLists();toast(on?'Чат откреплён':'Чат закреплён','ok');}catch(e){toast('Не удалось изменить закреп','err');}}
async function loadChPin(sp){if(!sp||sp.kind!=='channel')return;try{var r=await sb.from('chat_channel_pins').select('message_id,chat_channel_messages(text,image)').eq('channel_id',sp.id).maybeSingle();if(S.space!==sp)return;sp.pin=r.data?{id:r.data.message_id,text:(r.data.chat_channel_messages&&r.data.chat_channel_messages.text)||'Вложение'}:null;paintPinBar();}catch(e){}}
function paintPinBar(){var b=id('pinBar');if(!b)return;var sp=S.space;if(!sp||sp.kind!=='channel'||!sp.pin){b.style.display='none';return;}b.style.display='flex';
b.innerHTML='<div class="pt" data-act="pinjump" data-id="'+esc(sp.pin.id)+'"><b>📌 ЗАКРЕПЛЕНО</b><span>'+esc(String(sp.pin.text).replace(/\s+/g,' '))+'</span></div>'+(spPerm('info')?'<button class="ico" data-act="unpinmsg" aria-label="Открепить">'+ic('close','s')+'</button>':'');}
async function pinMsg(i){var sp=S.space;if(!sp||sp.kind!=='channel'||!spPerm('info'))return;var m=fmsg(i);if(!m)return;closeSheet();
try{var r=await sb.from('chat_channel_pins').upsert({channel_id:sp.id,message_id:i,pinned_by:me()},{onConflict:'channel_id'});if(r.error)throw r.error;sp.pin={id:i,text:m.text||'Вложение'};paintPinBar();toast('Сообщение закреплено','ok');}catch(e){toast('Не удалось закрепить','err');}}
async function unpinMsg(){var sp=S.space;if(!sp||!sp.pin)return;try{var r=await sb.from('chat_channel_pins').delete().eq('channel_id',sp.id);if(r.error)throw r.error;sp.pin=null;paintPinBar();toast('Закреп снят','ok');}catch(e){toast('Не удалось открепить','err');}}
function pinJump(i){var el=qs('[data-msg="'+i+'"]');if(el){el.scrollIntoView({behavior:'smooth',block:'center'});el.classList.add('flash');setTimeout(function(){el.classList.remove('flash');},1400);}else toast('Сообщение далеко вверх по истории','info');}

var MFILT=[['all','Все'],['top','🔥 Популярное за неделю'],['лор','Лор'],['кринж','Кринж'],['классика','Классика']];
function paintMemeFilt(){var b=id('memeFilt');if(!b)return;var f=S.mf||'all';b.innerHTML=MFILT.map(function(x){return '<button class="tagchip'+(f===x[0]?' on':'')+'" data-act="mfilt" data-id="'+esc(x[0])+'">'+esc(x[1])+'</button>';}).join('');}
function setMemeFilt(f){S.mf=f;S.memes=null;paintMemeFilt();loadMemes();}

/* ---------- просмотры ---------- */
S.views={};S.vseen={};S.vq={post:[],chanmsg:[]};
function vTag(i){var n=S.views[i]||0;return '<span class="vw" data-views="'+esc(i)+'"'+(n?'':' hidden')+'>👁 '+num(n)+'</span>';}
function paintViews(i){qa('[data-views="'+i+'"]').forEach(function(el){var n=S.views[i]||0;el.hidden=!n;el.textContent='👁 '+num(n);});}
async function loadViews(ids){ids=(ids||[]).filter(function(x){return x&&String(x).indexOf('t')!==0;});if(!ids.length)return;try{var r=await sb.rpc('anonet_view_counts',{p_ids:ids.slice(0,200)});if(r.error)return;(r.data||[]).forEach(function(x){S.views[x.item_id]=Number(x.n)||0;});}catch(e){}}
function viewObs(){if(S.vo||!window.IntersectionObserver)return S.vo;S.vo=new IntersectionObserver(function(es){es.forEach(function(e){if(!e.isIntersecting)return;var el=e.target,k=el.dataset.vk,i=el.dataset.vi;S.vo.unobserve(el);if(!k||!i||S.vseen[i]||guest())return;S.vseen[i]=1;S.vq[k].push(i);clearTimeout(S.vt);S.vt=setTimeout(flushViews,2000);});},{threshold:.6});return S.vo;}
function watchViews(root,sel,kind,attr){if(guest()||!root)return;var o=viewObs();if(!o)return;root.querySelectorAll(sel).forEach(function(el){var i=el.getAttribute(attr);if(!i||S.vseen[i]||String(i).indexOf('t')===0)return;el.dataset.vk=kind;el.dataset.vi=i;o.observe(el);});}
async function flushViews(){['post','chanmsg'].forEach(async function(k){var q=S.vq[k].splice(0,50);if(!q.length)return;try{var r=await sb.rpc('anonet_register_views',{p_kind:k,p_ids:q});if(r.error)throw r.error;q.forEach(function(i){S.views[i]=(S.views[i]||0)+1;paintViews(i);});}catch(e){q.forEach(function(i){delete S.vseen[i];});}});}

/* ---------- жалобы ---------- */
var REP_R={spam:'Спам или реклама',abuse:'Оскорбления или травля',nsfw:'Неприемлемый контент',other:'Другое'};
function reportPost(i){if(!need())return;var p=findPost(i);if(!p)return;sheet('Пожаловаться на пост',Object.keys(REP_R).map(function(k){return row('repsend',i,REP_R[k],'','flag').replace('data-act="repsend"','data-act="repsend" data-reason="'+k+'"');}).join('')+'<div class="muted" style="font-size:12px;padding:8px 4px">Жалоба уйдёт администраторам. Автор не узнает, кто пожаловался.</div>');}
async function sendReport(i,reason){closeSheet();try{var r=await sb.from('reports').insert({reporter:me(),post_id:i,reason:reason});if(r.error){if(r.error.code==='23505'){toast('Ты уже жаловался на этот пост','info');return;}throw r.error;}toast('Жалоба отправлена','ok');}catch(e){toast('Не удалось отправить жалобу','err');}}
async function loadReports(){var b=id('adReports');if(!b||!S.user||S.user.role!=='admin')return;try{var r=await sb.from('reports').select('id,reason,reporter,created_at,post_id,posts(id,author_username,content,image)').eq('status','open').order('created_at',{ascending:false}).limit(50);if(r.error)throw r.error;var d=r.data||[];var c=id('adRepCnt');if(c)c.textContent=d.length?'· '+d.length:'';
b.innerHTML=d.length?d.map(function(x){var p=x.posts;return '<div class="myp"><div class="bd"><div class="mt">'+esc(REP_R[x.reason]||x.reason)+' · от @'+esc(x.reporter)+' · '+esc(ago(x.created_at))+'</div><div class="tx">'+(p?'<b>@'+esc(p.author_username)+':</b> '+esc((p.content||'Пост без текста').slice(0,200))+(p.image?' 🖼':''):'Пост уже удалён')+'</div></div>'+(p?'<button class="ico" data-act="admindelpost" data-id="'+esc(p.id)+'" title="Удалить пост">'+ic('trash')+'</button>':'')+'<button class="ico" data-act="repclose" data-id="'+esc(x.id)+'" title="Закрыть жалобу">'+ic('check')+'</button></div>';}).join(''):'<div class="empty">Жалоб нет</div>';}catch(e){b.innerHTML='<div class="empty">Жалобы не загрузились</div>';}}
async function closeReport(i){try{var r=await sb.from('reports').update({status:'resolved',resolved_by:me()}).eq('id',i);if(r.error)throw r.error;toast('Жалоба закрыта','ok');loadReports();}catch(e){toast('Не удалось закрыть жалобу','err');}}

/* ---------- групповые звонки ---------- */
var G={state:'idle',gid:'',name:'',peers:{},members:{},vis:[],all:[],last:{},meta:{},an:{},spkng:{},spk:true,mic:true,cam:false,camOn:false,t:0,ch:null,w:null,ctx:null,ice:null,local:null,lv:0,tk:0,swap:0,reloaded:false};
var GMAX=15,GTILES=6;
function gUsr(u){for(var i=0;i<S.users.length;i++)if(S.users[i].username===u)return S.users[i];return null;}
async function gLoadMembers(gid){try{var r=await sb.from('chat_group_members').select('username').eq('group_id',gid);var m={};(r.data||[]).forEach(function(x){m[x.username]=1;});G.members=m;}catch(e){}}
async function gMedia(v){if(!navigator.mediaDevices||!navigator.mediaDevices.getUserMedia){toast('Браузер не поддерживает звонки','err');return null;}
try{return await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true,autoGainControl:true},video:v?{facingMode:'user',width:{ideal:640},height:{ideal:480}}:false});}
catch(e){if(v){try{var st=await navigator.mediaDevices.getUserMedia({audio:true});toast('Камера недоступна — только звук','warn');return st;}catch(e2){e=e2;}}
toast((e&&(e.name==='NotAllowedError'||e.name==='SecurityError'))?'Нет доступа к микрофону':'Не удалось включить микрофон','err');return null;}}
function gMeta(){return {t:G.t,cam:G.camOn,mic:G.mic};}
function gTrack(){try{if(G.ch)G.ch.track(gMeta());}catch(e){}}
async function startGroupCall(v){if(!need())return;var sp=S.space;if(!sp||sp.kind!=='group'){toast('Открой групповой чат','warn');return;}
if(C.peer){toast('Сначала заверши личный звонок','warn');return;}
if(G.state!=='idle'){if(G.gid===sp.id)gShow(true);else toast('Ты уже в другом звонке','warn');return;}
return enterGroupCall(sp.id,sp.name,!!v);}
async function enterGroupCall(gid,name,v){if(!need())return;if(C.peer){toast('Сначала заверши личный звонок','warn');return;}if(G.state!=='idle')return;G.state='joining';
var ms=await gMedia(v);if(!ms){G.state='idle';return;}
G.local=ms;G.gid=gid;G.name=name;G.peers={};G.vis=[];G.all=[];G.last={};G.meta={};G.an={};G.spkng={};G.spk=true;G.mic=true;G.cam=ms.getVideoTracks().length>0;G.camOn=G.cam;G.reloaded=false;G.rang=false;
await gLoadMembers(gid);
var ring=false;try{var r=await sb.from('group_calls').insert({group_id:gid,started_by:me(),video:G.cam});if(!r.error)ring=true;else if(r.error.code!=='23505')throw r.error;}
catch(e){toast('Не удалось подключиться к звонку','err');gStopLocal();G.state='idle';return;}
closeGWatch();
try{G.ice=await buildIce();}catch(e){G.ice=[{urls:['stun:stun.l.google.com:19302']}];}
try{G.ctx=new (window.AudioContext||window.webkitAudioContext)();if(G.ctx.resume)G.ctx.resume();}catch(e){G.ctx=null;}
G.t=Date.now();G.state='active';gWatchLevel(me(),G.local);gOpenUI();
var ch=sb.channel('gcall-'+gid,{config:{presence:{key:me()}}});G.ch=ch;ch.on('presence',{event:'sync'},gSync);
ch.subscribe(function(st){if(st==='SUBSCRIBED')ch.track(gMeta()).catch(function(){});});
G.rang=ring;if(ring)gRing(gid,name,G.cam);Snd.ok();hap([12,40,12]);}
function gStopLocal(){try{if(G.local)G.local.getTracks().forEach(function(t){t.stop();});}catch(e){}G.local=null;}
function gSync(){if(G.state!=='active'||!G.ch)return;var st=G.ch.presenceState(),list=[];
Object.keys(st).forEach(function(u){var m=(st[u]&&st[u][0])||{};list.push({u:u,t:m.t||0,cam:!!m.cam,mic:m.mic!==false});});
list.sort(function(a,b){return a.t-b.t||(a.u<b.u?-1:1);});
var names=list.map(function(x){return x.u;});if(names.indexOf(me())>=GMAX){toast('Звонок заполнен: максимум '+GMAX+' человек','warn');leaveGroupCall(true);return;}
var keep={},now=Date.now();
list.slice(0,GMAX).forEach(function(x){G.meta[x.u]={cam:x.cam,mic:x.mic,t:x.t};if(x.u===me())return;
if(!G.members[x.u]){if(!G.reloaded){G.reloaded=true;gLoadMembers(G.gid).then(gSync);}return;}
keep[x.u]=1;if(!G.peers[x.u])gPeer(x.u);});
var late=false;Object.keys(G.peers).forEach(function(u){if(keep[u])return;if(now-G.peers[u].born<4500){late=true;return;}gDrop(u);});
if(late)setTimeout(gSync,4800);
G.all=names.slice(0,GMAX);if(!G.rang&&names.length===1&&names[0]===me()){G.rang=true;gRing(G.gid,G.name,G.cam);}gVisUpdate();gRender();gInfo();}
function gPeer(u){var pc=new RTCPeerConnection({iceServers:G.ice,iceCandidatePoolSize:2});
var p={pc:pc,u:u,polite:me()<u,making:false,ignore:false,ice:[],stream:null,fb:null,born:Date.now(),audio:document.createElement('audio')};
p.audio.autoplay=true;p.audio.setAttribute('playsinline','');p.audio.muted=!G.spk;id('gAudios').appendChild(p.audio);G.peers[u]=p;
if(G.local)G.local.getTracks().forEach(function(t){pc.addTrack(t,G.local);});
pc.ontrack=function(e){var st;if(e.streams&&e.streams[0])st=e.streams[0];else{if(!p.fb)p.fb=new MediaStream();p.fb.addTrack(e.track);st=p.fb;}p.stream=st;p.audio.srcObject=st;var pr=p.audio.play();if(pr&&pr.catch)pr.catch(function(){gAudioRetry();});if(e.track&&e.track.kind==='video'){var tv=qs('.gt[data-u="'+u+'"] video');if(tv){tv.srcObject=null;tv.srcObject=st;var tp=tv.play();if(tp&&tp.catch)tp.catch(function(){});}}gWatchLevel(u,st);gRender();};
pc.onicecandidate=function(e){if(e.candidate)send(u,{k:'gice',gid:G.gid,c:e.candidate.toJSON?e.candidate.toJSON():e.candidate});};
pc.onnegotiationneeded=async function(){try{p.making=true;await pc.setLocalDescription();await send(u,{k:'gdesc',gid:G.gid,d:pc.localDescription});}catch(e){}finally{p.making=false;}};
pc.onconnectionstatechange=function(){if(pc.connectionState==='failed'){try{pc.restartIce();}catch(e){}}};
return p;}
function gDrop(u){var p=G.peers[u];if(!p)return;try{p.pc.ontrack=null;p.pc.onicecandidate=null;p.pc.onnegotiationneeded=null;p.pc.onconnectionstatechange=null;p.pc.close();}catch(e){}
try{p.audio.srcObject=null;p.audio.remove();}catch(e){}if(G.an[u]){try{G.an[u].src.disconnect();}catch(e){}delete G.an[u];}delete G.peers[u];delete G.spkng[u];G.vis=G.vis.filter(function(x){return x!==u;});}
async function gDrain(p){var l=p.ice.slice();p.ice=[];for(var i=0;i<l.length;i++){try{await p.pc.addIceCandidate(l[i]);}catch(e){}}}
async function gSignal(m){if(m.k==='gring'){gOnRing(m);return;}
if(G.state!=='active'||m.gid!==G.gid||!m.from||m.from===me()||!G.members[m.from])return;
var pe=G.peers[m.from]||gPeer(m.from),pc=pe.pc;
try{if(m.k==='gdesc'){var d=m.d;if(!d)return;var coll=d.type==='offer'&&(pe.making||pc.signalingState!=='stable');pe.ignore=!pe.polite&&coll;if(pe.ignore)return;
await pc.setRemoteDescription(d);await gDrain(pe);if(d.type==='offer'){await pc.setLocalDescription();await send(m.from,{k:'gdesc',gid:G.gid,d:pc.localDescription});}}
else if(m.k==='gice'){if(!m.c)return;if(!pc.remoteDescription){pe.ice.push(m.c);return;}try{await pc.addIceCandidate(m.c);}catch(e){if(!pe.ignore)throw e;}}}catch(e){}}
async function gOnRing(m){if(guest()||G.state!=='idle'||!m.gid)return;try{var r=await sb.from('group_calls').select('group_id').eq('group_id',m.gid).maybeSingle();if(!r.data)return;}catch(e){return;}
if(S.space&&S.space.kind==='group'&&S.space.id===m.gid)watchGroupCall(m.gid);var nm=String(m.name||'группе').slice(0,40);
toast('📞 @'+m.from+' начал(а) звонок в «'+nm+'»','info','Присоединиться',function(){enterGroupCall(m.gid,nm,false);},12000);hap([16,60,16]);}
function gAudioRetry(){if(G.retry)return;G.retry=true;toast('Коснись экрана, чтобы включить звук','warn');var go=function(){G.retry=false;try{if(G.ctx&&G.ctx.resume)G.ctx.resume();}catch(e){}Object.keys(G.peers).forEach(function(k){try{var x=G.peers[k].audio.play();if(x&&x.catch)x.catch(function(){});}catch(e){}});['pointerdown','touchstart','keydown'].forEach(function(ev){document.removeEventListener(ev,go,true);});};['pointerdown','touchstart','keydown'].forEach(function(ev){document.addEventListener(ev,go,true);});}
function gRing(gid,name,v){Object.keys(G.members).forEach(function(u){if(u!==me()&&S.online[u])send(u,{k:'gring',gid:gid,name:name,video:v});});}
/* уровни звука и показ говорящего */
function gWatchLevel(u,st){if(!G.ctx||G.an[u]||!st||!st.getAudioTracks().length)return;try{var src=G.ctx.createMediaStreamSource(st),an=G.ctx.createAnalyser();an.fftSize=512;src.connect(an);G.an[u]={an:an,src:src,buf:new Uint8Array(an.fftSize)};}catch(e){}}
function gLevels(){if(G.state!=='active')return;var now=Date.now();Object.keys(G.an).forEach(function(u){var o=G.an[u];if(!o)return;var sp=false;if(!(u===me()&&!G.mic)){o.an.getByteTimeDomainData(o.buf);var mx=0;for(var i=0;i<o.buf.length;i++){var d=Math.abs(o.buf[i]-128);if(d>mx)mx=d;}sp=mx>9;}
if(sp)G.last[u]=now;if(!!G.spkng[u]!==sp){G.spkng[u]=sp;var t=qs('.gt[data-u="'+u+'"]');if(t)t.classList.toggle('speak',sp);}
if(sp&&G.vis.indexOf(u)<0&&now-G.swap>1500)gPromote(u);});}
function gVisUpdate(){var all=G.all.slice();G.vis=G.vis.filter(function(u){return all.indexOf(u)>=0;});if(G.vis.indexOf(me())<0)G.vis.unshift(me());
all.forEach(function(u){if(G.vis.length<GTILES&&G.vis.indexOf(u)<0)G.vis.push(u);});}
function gPromote(u){if(G.vis.indexOf(u)>=0||G.all.indexOf(u)<0)return;var victim=null,best=Infinity;G.vis.forEach(function(x){if(x===me())return;var l=G.last[x]||0;if(l<best){best=l;victim=x;}});
if(!victim)return;G.vis[G.vis.indexOf(victim)]=u;G.swap=Date.now();gRender();}
function gRender(){var g=id('gGrid');if(!g)return;var want=G.vis.slice();qa('.gt',g).forEach(function(t){if(want.indexOf(t.dataset.u)<0)t.remove();});
want.forEach(function(u){var t=qs('.gt[data-u="'+u+'"]',g);if(!t){t=document.createElement('div');t.className='gt';t.dataset.u=u;t.innerHTML='<video autoplay playsinline muted></video><div class="gav"></div><div class="gnm"></div><i class="gmi">'+ic('mic')+'</i>';g.appendChild(t);var us=gUsr(u);avp(qs('.gav',t),u,us?us.avatar:(u===me()&&S.user?S.user.avatar:''));qs('.gnm',t).textContent=u===me()?'Вы':'@'+u;}
var m=G.meta[u]||{},isMe=u===me(),cam=isMe?G.camOn:!!m.cam,st=isMe?G.local:(G.peers[u]&&G.peers[u].stream),v=qs('video',t);
if(st&&v.srcObject!==st){v.srcObject=st;var pr=v.play();if(pr&&pr.catch)pr.catch(function(){});}
t.classList.toggle('vid',!!cam&&!!st);t.classList.toggle('me',isMe);t.classList.toggle('mute',isMe?!G.mic:m.mic===false);t.classList.toggle('speak',!!G.spkng[u]);});
g.style.setProperty('--gc',want.length<=1?1:(want.length<=4?2:3));g.dataset.n=want.length;}
function gInfo(){var n=G.all.length,e=id('gInfo');if(e)e.textContent=n+' '+plural(n,['участник','участника','участников'])+(n>GTILES?' · на экране '+GTILES:'');gPill();}
function gTime(){var s=Math.floor((Date.now()-G.t)/1000);return String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0');}
function gPill(){var b=id('gPill');if(!b)return;if(G.state!=='active'||id('gcall').classList.contains('on')){b.style.display='none';return;}b.style.display='';b.textContent='📞 В звонке · '+gTime()+' · вернуться';}
function gOpenUI(){id('gName').textContent='👥 '+G.name;id('gTimer').textContent='00:00';id('gGrid').innerHTML='';
id('gMic').classList.remove('off');id('gSpk').classList.remove('off');id('gCam').classList.toggle('off',!G.camOn);id('gcall').classList.add('on');gPill();
clearInterval(G.tk);G.tk=setInterval(function(){if(G.state!=='active')return;id('gTimer').textContent=gTime();gPill();},1000);clearInterval(G.lv);G.lv=setInterval(gLevels,220);
G.all=[me()];gVisUpdate();gRender();gInfo();gBanner(null);}
function gShow(on){id('gcall').classList.toggle('on',!!on);gPill();}
function gToggleMic(){if(!G.local)return;G.mic=!G.mic;G.local.getAudioTracks().forEach(function(t){t.enabled=G.mic;});id('gMic').classList.toggle('off',!G.mic);gTrack();gRender();hap(8);}
async function gToggleCam(){if(!G.local)return;
if(!G.cam){try{var st=await navigator.mediaDevices.getUserMedia({video:{facingMode:'user',width:{ideal:640},height:{ideal:480}},audio:false}),tr=st.getVideoTracks()[0];if(!tr)return;G.local.addTrack(tr);G.cam=true;G.camOn=true;
Object.keys(G.peers).forEach(function(u){try{G.peers[u].pc.addTrack(tr,G.local);}catch(e){}});}catch(e){toast('Камера недоступна','warn');return;}}
else{G.camOn=!G.camOn;G.local.getVideoTracks().forEach(function(t){t.enabled=G.camOn;});}
id('gCam').classList.toggle('off',!G.camOn);gTrack();var t=qs('.gt.me video');if(t){t.srcObject=null;t.srcObject=G.local;}gRender();hap(8);}
function gToggleSpk(){G.spk=!G.spk;Object.keys(G.peers).forEach(function(u){G.peers[u].audio.muted=!G.spk;});id('gSpk').classList.toggle('off',!G.spk);hap(8);}
async function leaveGroupCall(silent){if(G.state==='idle')return;var gid=G.gid,ch=G.ch,alone=true;try{alone=!ch||Object.keys(ch.presenceState()).length<=1;}catch(e){}
G.state='idle';clearInterval(G.tk);clearInterval(G.lv);Object.keys(G.peers).forEach(gDrop);gStopLocal();
try{if(ch){await ch.untrack();sb.removeChannel(ch);}}catch(e){}G.ch=null;try{if(G.ctx)G.ctx.close();}catch(e){}G.ctx=null;G.an={};G.spkng={};
id('gcall').classList.remove('on');id('gGrid').innerHTML='';gPill();
if(alone){try{await sb.from('group_calls').delete().eq('group_id',gid);}catch(e){}}
if(!silent)Snd.hang();hap(14);if(S.space&&S.space.kind==='group'&&S.space.id===gid)watchGroupCall(gid);}
/* плашка «идёт звонок» */
function gBanner(info){var b=id('gBanner');if(!b)return;if(!info||G.state==='active'){b.style.display='none';b.innerHTML='';return;}b.style.display='flex';
b.innerHTML='<span>📞 Идёт групповой звонок'+(info.n?' · '+info.n+' в звонке':'')+'</span><button class="btn p" data-act="gjoin">Присоединиться</button>';}
function closeGWatch(){if(G.w){try{sb.removeChannel(G.w.c);}catch(e){}G.w=null;}gBanner(null);}
async function watchGroupCall(gid){closeGWatch();if(guest())return;var r;try{r=await sb.from('group_calls').select('*').eq('group_id',gid).maybeSingle();}catch(e){return;}
if(!r||r.error||!r.data||!S.space||S.space.id!==gid||G.state==='active')return;var row=r.data;
var c=sb.channel('gcall-'+gid,{config:{presence:{key:'w-'+me()}}});G.w={gid:gid,c:c};
c.on('presence',{event:'sync'},function(){var n=Object.keys(c.presenceState()).length;
if(!n&&Date.now()-new Date(row.started_at).getTime()>15000){sb.from('group_calls').delete().eq('group_id',gid).then(function(){});gBanner(null);return;}gBanner({gid:gid,n:n});});c.subscribe();}
(function(){id('gMic').onclick=gToggleMic;id('gCam').onclick=gToggleCam;id('gSpk').onclick=gToggleSpk;id('gEnd').onclick=function(){leaveGroupCall(false);};id('gMin').onclick=function(){gShow(false);};id('gPill').onclick=function(){gShow(true);};})();
window.addEventListener('pagehide',function(){try{if(G.state==='active'&&G.ch)G.ch.untrack();}catch(e){}});
function setVMode(m){S.vmode=m;id('vmFeed').classList.toggle('on',m==='feed');id('vmGrid').classList.toggle('on',m==='grid');id('vmLong').classList.toggle('on',m==='long');
id('vfeed').style.display=m==='feed'?'':'none';id('vgrid').style.display=m==='grid'?'grid':'none';id('vlong').style.display=m==='long'?'':'none';
if(m==='feed')observeV();else pauseVids();if(m==='long'){pauseVids();renderLong();}hap();}
function openVAt(i){var v=findV(i);if(v&&isLong(v)){setVMode('long');setTimeout(function(){var c=qs('[data-long="'+i+'"]');if(c)c.scrollIntoView();var vv=c&&c.querySelector('video');if(vv){c.classList.add('playing');vv.play().catch(function(){});countView(i);}},260);return;}
setVMode('feed');var k=-1,shorts=S.videos.filter(function(x){return !isLong(x);});for(var j=0;j<shorts.length;j++)if(shorts[j].id===i)k=j;if(k<0)return;var c2=id('vfeed').children[k];if(c2)c2.scrollIntoView();}
function toggleVMute(){S.vmute=!S.vmute;qa('#vfeed video').forEach(function(v){v.muted=S.vmute;});id('vSound').innerHTML=ic(S.vmute?'mute':'spk');id('vSound').classList.toggle('on',!S.vmute);hap();}
function playLong(i){var c=qs('[data-long="'+i+'"]');if(!c)return;var v=c.querySelector('video');if(!v)return;c.classList.add('playing');v.muted=S.vmute;var p=v.play();if(p&&p.catch)p.catch(function(){});countView(i);}
var UP={mode:'video',file:null,thumb:'',dur:0,image:''};
function createVideoSheet(){sheet('Создать видео',row('addshort','','Короткое видео','Вертикальное, как в TikTok/Reels','film')+row('addlong','','Длинное видео','Горизонтальное, как на YouTube','wide')+row('addstory','','История','Записать с камеры или из галереи','rec'));}
function uploadSheet(mode){if(!need())return;UP={mode:mode,file:null,thumb:'',dur:0,image:''};
sheet(mode==='story'?'Новая история':(mode==='long'?'Длинное видео (как YouTube)':'Короткое видео'),
'<div class="drop" id="uDrop">'+ic(mode==='story'?'image':'film','l')+'<div style="font-size:14px;font-weight:650">'+(mode==='story'?'Фото или видео до 60 сек':(mode==='long'?'Выбери длинный ролик':'Выбери короткий ролик'))+'</div><div style="font-size:11.5px;margin-top:5px;color:var(--dim)">MP4 / WebM / MOV</div></div><input type="file" id="uFile" accept="'+(mode==='story'?'image/*,video/*':'video/*')+'" style="display:none"><div class="uprev" id="uPrev"></div><div class="prog" id="uProg"><i></i></div>'+(mode==='story'?'':'<input id="uTitle" class="fld" placeholder="Название" style="margin-bottom:9px">')+'<textarea id="uDesc" class="fld" rows="3" placeholder="'+(mode==='story'?'Подпись':'Описание (необязательно)')+'" style="margin-bottom:12px"></textarea><button class="btn p w" id="uGo">Опубликовать</button>',
function(){id('uDrop').onclick=function(){id('uFile').click();};id('uFile').onchange=function(e){pickUp(e.target.files&&e.target.files[0]);e.target.value='';};id('uGo').onclick=submitUp;});}
function pickUp(f){if(!f)return;UP.file=f;UP.thumb='';UP.image='';UP.dur=0;var d=id('uDrop');d.classList.add('on');
d.innerHTML=ic('check','l')+'<div style="font-size:13px;font-weight:650">'+esc(f.name)+'</div><div style="font-size:11.5px;margin-top:4px">'+(f.size/1048576).toFixed(1)+' МБ</div>';
var p=id('uPrev');p.classList.add('on');
if(/^image\//.test(f.type)){img(f,1000,.76).then(function(b){UP.image=b;p.innerHTML='<img src="'+b+'" alt="">';}).catch(function(){toast('Битое изображение','err');});return;}
var url=URL.createObjectURL(f);p.innerHTML='<video src="'+url+'" muted playsinline></video>';var v=p.querySelector('video');
v.onloadedmetadata=function(){UP.dur=v.duration||0;
if(UP.mode==='short'&&UP.dur>75){UP.mode='long';toast('Ролик длинный — опубликуем в «Длинных»','info');}
if(UP.mode==='story'&&UP.dur>61)toast('История до 60 секунд','warn');
try{v.currentTime=Math.min(1,UP.dur/2);}catch(e){}};
v.onseeked=function(){try{var c=document.createElement('canvas'),w=v.videoWidth||320,h=v.videoHeight||240,sc=360/w;c.width=360;c.height=Math.round(h*sc);c.getContext('2d').drawImage(v,0,0,c.width,c.height);UP.thumb=c.toDataURL('image/jpeg',.62);}catch(e){}};}
async function toStorage(file,kind){try{var ext=(file.name.split('.').pop()||'mp4').replace(/[^a-z0-9]/gi,'').slice(0,5)||'mp4';
if(!S.user||S.user.guest||!S.user.auth_user_id)throw new Error('auth_required');var path=S.user.auth_user_id+'/'+kind+'/'+Date.now()+'-'+Math.random().toString(36).slice(2,8)+'.'+ext;
var u=await sb.storage.from('media').upload(path,file,{cacheControl:'3600',upsert:false});if(u.error)throw u.error;return sb.storage.from('media').getPublicUrl(path).data.publicUrl;}
catch(e){toast('Хранилище недоступно: выполни SQL для bucket media в Supabase','err',null,null,8000);return null;}}
async function toStorageBlob(blob,kind,ext){try{if(!S.user||S.user.guest||!S.user.auth_user_id)throw new Error('auth_required');var path=S.user.auth_user_id+'/'+kind+'/'+Date.now()+'-'+Math.random().toString(36).slice(2,8)+'.'+(ext||'webm');
var u=await sb.storage.from('media').upload(path,blob,{cacheControl:'3600',upsert:false,contentType:blob.type||('video/'+(ext||'webm'))});if(u.error)throw u.error;return sb.storage.from('media').getPublicUrl(path).data.publicUrl;}
catch(e){toast('Хранилище недоступно: проверь bucket media в Supabase','err',null,null,8000);return null;}}
async function toggleVoiceRec(){if((!S.peer&&!S.space)||guest())return;if(VREC.rec&&VREC.rec.state==='recording'){stopVoiceRec(false);return;}try{VREC.cancelled=false;VREC.stream=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true,autoGainControl:true}});var types=['audio/webm;codecs=opus','audio/ogg;codecs=opus','audio/webm'],mime='';types.forEach(function(x){if(!mime&&MediaRecorder.isTypeSupported(x))mime=x;});VREC.rec=new MediaRecorder(VREC.stream,mime?{mimeType:mime}:{});VREC.chunks=[];VREC.rec.ondataavailable=function(e){if(e.data&&e.data.size)VREC.chunks.push(e.data);};VREC.rec.onstop=async function(){var blob=new Blob(VREC.chunks,{type:mime||'audio/webm'});if(VREC.stream){VREC.stream.getTracks().forEach(function(t){t.stop();});VREC.stream=null;}var b=id('voiceBtn');if(b)b.classList.remove('recording');id('msgInput').placeholder='Сообщение…';if(VREC.cancelled||!blob.size)return;var url=await toStorageBlob(blob,'m','webm');if(url)await sendMsg('audio:'+url);};VREC.rec.start(500);id('voiceBtn').classList.add('recording');id('msgInput').placeholder='Запись голосового… нажми микрофон для отправки';VREC.timer=setTimeout(function(){stopVoiceRec(false);toast('Голосовое записано (лимит 3 минуты)','info');},180000);hap(14);}catch(e){if(VREC.stream){VREC.stream.getTracks().forEach(function(t){t.stop();});VREC.stream=null;}toast('Не удалось включить микрофон. Проверь разрешение сайта.','warn');}}
function stopVoiceRec(silent){clearTimeout(VREC.timer);if(silent)VREC.cancelled=true;try{if(VREC.rec&&VREC.rec.state==='recording')VREC.rec.stop();}catch(e){}if(VREC.stream&&(!VREC.rec||VREC.rec.state!=='recording')){VREC.stream.getTracks().forEach(function(t){t.stop();});VREC.stream=null;}var b=id('voiceBtn');if(b)b.classList.remove('recording');if(id('msgInput'))id('msgInput').placeholder='Сообщение…';}
function openCircleRecorder(){if((!S.peer&&!S.space)||guest())return;sheet('Видеокружок','<div style="display:flex;justify-content:center;padding:8px"><video id="circlePrev" autoplay muted playsinline style="width:min(270px,70vw);aspect-ratio:1;border-radius:50%;object-fit:cover;background:var(--m3-surface-container-lowest);border:2px solid var(--line)"></video></div><div style="display:flex;gap:10px;justify-content:center;margin:12px 0"><button class="btn d" id="circleStart">● Начать запись</button><button class="btn" id="circleCancel">Отмена</button></div><div id="circleHint" class="muted" style="text-align:center;font-size:12px">Короткое видео до 60 секунд с фронтальной камеры</div>',function(){id('circleStart').onclick=toggleCircleRec;id('circleCancel').onclick=function(){stopCircleRec(true);closeSheet();};startCirclePreview();});}
async function startCirclePreview(){try{CREC.cancelled=false;CREC.stream=await navigator.mediaDevices.getUserMedia({video:{facingMode:'user',width:{ideal:480},height:{ideal:480}},audio:true});var v=id('circlePrev');if(v)v.srcObject=CREC.stream;}catch(e){toast('Нет доступа к камере или микрофону.','warn');}}
function toggleCircleRec(){if(CREC.rec&&CREC.rec.state==='recording'){stopCircleRec(false);return;}if(!CREC.stream){toast('Камера ещё не готова','warn');return;}var mime='';['video/webm;codecs=vp8,opus','video/webm'].forEach(function(x){if(!mime&&MediaRecorder.isTypeSupported(x))mime=x;});try{CREC.rec=new MediaRecorder(CREC.stream,mime?{mimeType:mime}:{});}catch(e){toast('Запись видео не поддерживается этим браузером','warn');return;}CREC.chunks=[];CREC.rec.ondataavailable=function(e){if(e.data&&e.data.size)CREC.chunks.push(e.data);};CREC.rec.onstop=async function(){var blob=new Blob(CREC.chunks,{type:mime||'video/webm'});if(CREC.stream){CREC.stream.getTracks().forEach(function(t){t.stop();});CREC.stream=null;}if(CREC.cancelled||!blob.size)return;var b=id('circleStart');if(b){b.disabled=true;b.textContent='Отправляем…';}var url=await toStorageBlob(blob,'m','webm');if(url){closeSheet();await sendMsg('circle:'+url);}};CREC.rec.start(500);id('circleStart').classList.add('recording');id('circleStart').textContent='■ Остановить и отправить';id('circleHint').textContent='Идёт запись… максимум 60 секунд';CREC.timer=setTimeout(function(){stopCircleRec(false);},60000);}
function stopCircleRec(silent){clearTimeout(CREC.timer);if(silent)CREC.cancelled=true;try{if(CREC.rec&&CREC.rec.state==='recording')CREC.rec.stop();}catch(e){}if(CREC.stream&&(!CREC.rec||CREC.rec.state!=='recording')){CREC.stream.getTracks().forEach(function(t){t.stop();});CREC.stream=null;}if(silent){var v=id('circlePrev');if(v)v.srcObject=null;}}
async function submitUp(){if(!UP.file&&!UP.image){toast('Сначала выбери файл','warn');return;}
var b=id('uGo');b.disabled=true;var pr=id('uProg'),fi=pr.firstElementChild;pr.classList.add('on');fi.style.width='30%';
try{var orient=UP.mode==='long'?'long':'short';
if(UP.mode==='story'){var kind='image',u2='',im=UP.image;
if(UP.file&&!/^image\//.test(UP.file.type)){kind='video';u2=await toStorage(UP.file,'s');if(!u2){b.disabled=false;pr.classList.remove('on');return;}}
fi.style.width='80%';var r2=await sb.from('stories').insert([{author_username:me(),author_avatar:S.user.avatar||'',kind:kind,image:im,url:u2,caption:id('uDesc').value.trim()}]).select().single();
if(r2.error)throw r2.error;(S.stories[me()]=S.stories[me()]||[]).push(r2.data);renderStories();closeSheet();Snd.ok();hap(16);toast('История добавлена','ok');return;}
var url=await toStorage(UP.file,'v');if(!url){b.disabled=false;pr.classList.remove('on');return;}fi.style.width='80%';
var titleEl=id('uTitle');var title=titleEl?titleEl.value.trim():'';if(!title)title=UP.mode==='long'?'Длинное видео':'Без названия';
var videoRow={author_username:me(),author_avatar:S.user.avatar||'',title:title,description:id('uDesc').value.trim(),url:url,thumb:UP.thumb,duration:Math.round(UP.dur),orientation:orient,likes:0,views:0};var r=await sb.from('videos').insert([videoRow]).select().single();
if(r.error&&/orientation|column/i.test(r.error.message||'')){delete videoRow.orientation;r=await sb.from('videos').insert([videoRow]).select().single();}
if(r.error)throw r.error;S.videos.unshift(r.data);renderVideos();closeSheet();Snd.ok();hap(16);
toast(orient==='long'?'Длинное видео опубликовано 🎬':'Короткое видео опубликовано 🎬','ok');setTab('video');setVMode(orient==='long'?'long':'feed');}
catch(e){toast('Не удалось сохранить. Проверь таблицу videos (колонка orientation) и bucket media.','err');b.disabled=false;pr.classList.remove('on');}}
async function loadUsers(){var b=id('chatList');
if(guest()){b.innerHTML='<div class="empty">'+ic('chat')+'<b>Чаты для участников</b>Создай аккаунт, чтобы переписываться и звонить.<div style="margin-top:14px"><button class="btn sm p" data-act="guestregister">Создать аккаунт</button></div></div>';return;}
if(!S.users.length)b.innerHTML=skel(4,26);
try{var r=await sb.from('users').select('username,avatar,bio').neq('username',me()).limit(1000);S.users=r.data||[];await inbox();renderUsers();loadSpaceLists();}
catch(e){b.innerHTML='<div class="empty">'+ic('refresh')+'<b>Список не загрузился</b><div style="margin-top:14px"><button class="btn sm" data-act="reusers">Повторить</button></div></div>';}}
async function inbox(){if(guest())return;try{
var a=await sb.from('messages').select('id,sender,receiver,text,created_at').eq('receiver',me()).order('created_at',{ascending:false}).limit(200);
var b=await sb.from('messages').select('id,sender,receiver,text,created_at').eq('sender',me()).order('created_at',{ascending:false}).limit(200);
var rows=(a.data||[]).concat(b.data||[]),last={},un={},newest=0,fresh=[];
rows.forEach(function(m){var o=m.sender===me()?m.receiver:m.sender;if(!o)return;var ts=new Date(m.created_at).getTime()||0;
if(!last[o]||ts>last[o].ts)last[o]={ts:ts,text:m.text||(m.image?'🖼 Фото':''),mine:m.sender===me()};
if(m.receiver===me()){if(ts>(S.read[o]||0)&&o!==S.peer)un[o]=(un[o]||0)+1;if(ts>S.top){if(!S.first)fresh.push(m);if(ts>newest)newest=ts;}}});
S.last=last;S.unread=un;if(newest>S.top)S.top=newest;
if(S.first)S.first=false;else if(fresh.length){Snd.recv();hap(12);toast('Новое от @'+fresh[0].sender,'info','Открыть',function(){openRoom(fresh[0].sender);});}
paintUnread();if(S.tab==='chats'){renderUsers();loadSpaceLists();}}catch(e){}}
function paintUnread(){var t=0;Object.keys(S.unread).forEach(function(k){t+=S.unread[k];});['tabBadge','sideBadge'].forEach(function(k){var b=id(k);if(!b)return;if(t>0){b.style.display='inline-flex';b.textContent=t>99?'99+':''+t;}else b.style.display='none';});}
function renderUsers(){var b=id('chatList');if(!b)return;var q=(id('chatSearch').value||'').toLowerCase().trim().replace(/^@/,'');
var l=S.users.filter(function(u){if(S.blocked.indexOf(u.username)>=0)return false;if(q)return q.length>=2&&u.username.toLowerCase().indexOf(q)>=0;return !!S.last[u.username];});
l.sort(function(x,y){var px=S.pins[pinKey('dm',x.username)]?1:0,py=S.pins[pinKey('dm',y.username)]?1:0;if(px!==py)return py-px;var a=S.last[x.username]?S.last[x.username].ts:0,c=S.last[y.username]?S.last[y.username].ts:0;if(c!==a)return c-a;var oa=S.online[x.username]?1:0,ob=S.online[y.username]?1:0;if(ob!==oa)return ob-oa;return x.username.localeCompare(y.username);});
var h;if(!q&&!l.length)h='<div class="empty">'+ic('chat')+'<b>Пока нет чатов</b>Найди пользователя по нику, чтобы начать переписку.</div>';
else if(q.length===1)h='<div class="empty">'+ic('search')+'<b>Продолжи ввод ника</b>Введи ещё хотя бы один символ.</div>';
else if(!l.length)h='<div class="empty">'+ic('user')+'<b>Никого не найдено</b>Проверь написание ника и попробуй ещё раз.</div>';
else h=l.map(function(u){var la=S.last[u.username],pv=la?(la.mine?'Вы: ':'')+la.text:(u.bio||'Найденный пользователь');if(pv.length>44)pv=pv.slice(0,44)+'…';var n=S.unread[u.username]||0;
return '<div class="urow'+(S.peer===u.username?' active':'')+'" data-act="dm" data-id="'+esc(u.username)+'"><div class="avw" data-act="uprofile" data-id="'+esc(u.username)+'">'+av(u.username,u.avatar,'a48')+'<span class="dot'+(S.online[u.username]?' on':'')+'"></span></div><div class="mid"><b>@'+esc(u.username)+(S.pins[pinKey('dm',u.username)]?'<span class="pinmark">📌</span>':'')+'</b><p>'+esc(pv)+'</p></div><div class="end"><i>'+(la?esc(ago(new Date(la.ts).toISOString())):'')+'</i>'+(n?'<span class="badge">'+(n>99?'99+':n)+'</span>':'')+'</div></div>';}).join('');
if(h===S.uhtml)return;S.uhtml=h;b.innerHTML=h;}
async function newChatMenu(){sheet('Создать',row('newgroup','','Групповой чат','Общая переписка с несколькими людьми','users')+row('newchannel','','Канал','Публикации от имени канала','megaphone'));}
var GROUP_PICKED=[];var HANDLE_RE=/^[a-z0-9_]{4,32}$/;var SEARCH_SEQ=0;var JOIN_BUSY=false;
function normHandle(v){return String(v||'').trim().replace(/^@+/,'').toLowerCase();}
function handleErr(e){var c=e&&e.code||'';if(c==='23505')return 'Этот тег уже занят';if(c==='23514')return 'Тег: латиница, цифры и _, от 4 до 32 символов';return '';}
function plural(n,f){var a=Math.abs(n)%100,b=a%10;return a>10&&a<20?f[2]:b>1&&b<5?f[1]:b===1?f[0]:f[2];}
function appLink(h){return location.origin+location.pathname+'#'+h;}
function bindAvatarPick(root){var inp=root.querySelector('#spaceAvatarFile');if(!inp)return;inp.addEventListener('change',function(){var f=this.files&&this.files[0];if(!f)return;if(!/^image\//.test(f.type)){toast('Выбери изображение','warn');return;}var rd=new FileReader();rd.onload=function(){root.querySelector('#spaceAvatarPreview').innerHTML='<img src="'+rd.result+'" alt="">';};rd.readAsDataURL(f);});}
function bindHandleField(root){var inp=root.querySelector('#spaceHandleInput');if(!inp)return;inp.addEventListener('input',function(){var v=normHandle(inp.value).replace(/[^a-z0-9_]/g,'');if(v!==inp.value)inp.value=v;});}
function createGroup(){if(!need())return;sheet('Новая группа','<div class="space-create"><label class="space-avatar-pick" for="spaceAvatarFile"><span id="spaceAvatarPreview">👥</span><small>Добавить аватар</small></label><input id="spaceAvatarFile" type="file" accept="image/*" hidden><input id="spaceNameInput" class="fld" placeholder="Название группы" maxlength="60"><textarea id="spaceDescInput" class="fld" placeholder="Описание (необязательно)" rows="2" maxlength="300"></textarea><div class="space-note">В группу можно вступить только по пригласительной ссылке. Она появится сразу после создания.</div><button class="btn p" style="width:100%;margin-top:12px" data-act="savegroup">Создать группу</button></div>',function(root){bindAvatarPick(root);});}
async function saveGroup(){var name=(id('spaceNameInput').value||'').trim(),description=(id('spaceDescInput').value||'').trim(),file=id('spaceAvatarFile').files[0];if(name.length<2){toast('Название должно быть не короче 2 символов','warn');return;}var avatar='';try{if(file){avatar=await toStorage(file,'space-avatar');if(!avatar)return;}var g=await sb.from('chat_groups').insert([{name:name,owner:me(),description:description,avatar_url:avatar||null}]).select().single();if(g.error)throw g.error;var m=await sb.from('chat_group_members').insert([{group_id:g.data.id,username:me()}]);if(m.error){await sb.from('chat_groups').delete().eq('id',g.data.id);throw m.error;}closeSheet();toast('Группа создана','ok');loadSpaceLists();openSpace('group',g.data.id,name,avatar,me());setTimeout(function(){spaceInvite(false);},350);}catch(e){toast('Не удалось создать группу','err');}}
function createChannel(){if(!need())return;sheet('Новый канал','<div class="space-create"><label class="space-avatar-pick" for="spaceAvatarFile"><span id="spaceAvatarPreview">📢</span><small>Добавить аватар</small></label><input id="spaceAvatarFile" type="file" accept="image/*" hidden><input id="spaceNameInput" class="fld" placeholder="Название канала" maxlength="60"><div class="handle-field"><span>@</span><input id="spaceHandleInput" class="fld" placeholder="тег_канала" maxlength="32" autocapitalize="off" autocomplete="off" spellcheck="false"></div><div class="space-note">Латиница, цифры и _, от 4 до 32 символов. По тегу канал находят в поиске и открывают по ссылке.</div><textarea id="spaceDescInput" class="fld" placeholder="Описание канала (необязательно)" rows="3" maxlength="300"></textarea><button class="btn p" style="width:100%;margin-top:12px" data-act="savechannel">Создать канал</button></div>',function(root){bindAvatarPick(root);bindHandleField(root);});}
async function saveChannel(){var name=(id('spaceNameInput').value||'').trim(),handle=normHandle(id('spaceHandleInput').value),description=(id('spaceDescInput').value||'').trim(),file=id('spaceAvatarFile').files[0];if(name.length<2){toast('Название должно быть не короче 2 символов','warn');return;}if(!HANDLE_RE.test(handle)){toast('Тег: латиница, цифры и _, от 4 до 32 символов','warn');return;}var avatar='';try{if(file){avatar=await toStorage(file,'space-avatar');if(!avatar)return;}var c=await sb.from('chat_channels').insert([{name:name,owner:me(),handle:handle,description:description,avatar_url:avatar||null}]).select().single();if(c.error)throw c.error;var m=await sb.from('chat_channel_members').insert([{channel_id:c.data.id,username:me()}]);if(m.error)throw m.error;closeSheet();toast('Канал @'+handle+' создан','ok');loadSpaceLists();openSpace('channel',c.data.id,name,avatar,me());}catch(e){toast(handleErr(e)||'Не удалось создать канал','err');}}
async function loadSpaceLists(){
 if(guest())return;try{
  var g=await sb.from('chat_group_members').select('group_id,chat_groups(id,name,owner,created_at,avatar_url)').eq('username',me());
  var c=await sb.from('chat_channel_members').select('channel_id,chat_channels(id,name,owner,created_at,avatar_url,handle)').eq('username',me());
  var groups=(g.data||[]).map(function(x){return x.chat_groups;}).filter(Boolean),channels=(c.data||[]).map(function(x){return x.chat_channels;}).filter(Boolean);
  var b=id('chatSpaces');if(!b)return;
  function item(x,kind){var on=S.space&&S.space.id===x.id;return '<div class="urow space-row'+(on?' active':'')+'"><button class="space-open" data-act="spaceinfo" data-id="'+esc(x.id)+'" data-kind="'+kind+'" data-owner-name="'+esc(x.owner||'')+'"><span class="space-avatar">'+(x.avatar_url?'<img src="'+esc(x.avatar_url)+'" alt="">':(kind==='group'?'👥':'📢'))+'</span><span class="mid"><b>'+esc(x.name)+(S.pins[pinKey(kind,x.id)]?'<span class="pinmark">📌</span>':'')+'</b><p>'+(kind==='group'?'Групповой чат':(x.handle?'@'+esc(x.handle):'Канал'))+'</p></span></button></div>';}
  function psort(a){return a.slice().sort(function(x,y){return (S.pins[pinKey(a===groups?'group':'channel',y.id)]?1:0)-(S.pins[pinKey(a===groups?'group':'channel',x.id)]?1:0);});}groups=psort(groups);channels=psort(channels);var html='';if(groups.length)html+='<div class="space-label">ГРУППЫ</div>'+groups.map(function(x){return item(x,'group');}).join('');
  if(channels.length)html+='<div class="space-label">КАНАЛЫ</div>'+channels.map(function(x){return item(x,'channel');}).join('');
  b.innerHTML=html;
 }catch(e){}
}
async function spaceOwnerOf(kind,i){if(S.space&&S.space.id===i&&S.space.owner)return S.space.owner;var r=await sb.from(kind==='group'?'chat_groups':'chat_channels').select('owner').eq('id',i).maybeSingle();return r.data&&r.data.owner||'';}
async function deleteChannel(i){var owner=(await spaceOwnerOf('channel',i))===me();var d=await dlg({title:owner?'Удалить канал?':'Отписаться от канала?',text:owner?'Канал, подписчики и все сообщения в нём будут удалены без возможности восстановления.':'Канал исчезнет из твоего списка.',ok:owner?'Удалить канал':'Отписаться',danger:true});if(!d||!d.ok)return;try{var r;if(owner)r=await sb.from('chat_channels').delete().eq('id',i).eq('owner',me());else r=await sb.from('chat_channel_members').delete().eq('channel_id',i).eq('username',me());if(r.error)throw r.error;if(S.space&&S.space.id===i)closeRoom();toast(owner?'Канал удалён':'Ты отписался от канала','ok');loadSpaceLists();}catch(e){toast('Не удалось удалить канал. Проверь права доступа.','err');}}
async function deleteGroup(i){var owner=(await spaceOwnerOf('group',i))===me();var d=await dlg({title:owner?'Удалить группу?':'Выйти из группы?',text:owner?'Группа, её участники, пригласительные ссылки и вся история сообщений будут удалены без возможности восстановления.':'Группа исчезнет из твоего списка. Вернуться можно только по новой ссылке.',ok:owner?'Удалить':'Выйти',danger:true});if(!d||!d.ok)return;try{var r;if(owner){r=await sb.from('chat_groups').delete().eq('id',i).eq('owner',me());}else{r=await sb.from('chat_group_members').delete().eq('group_id',i).eq('username',me());}if(r.error)throw r.error;if(S.space&&S.space.id===i)closeRoom();toast(owner?'Группа удалена':'Ты вышел из группы','ok');loadSpaceLists();}catch(e){toast('Не удалось удалить группу. Попробуй ещё раз.','err');}}
async function spaceInfo(i){var t=document.querySelector('[data-act="spaceinfo"][data-id="'+CSS.escape(i)+'"]');if(!t)return;var im=t.querySelector('.space-avatar img');openSpace(t.dataset.kind,i,t.querySelector('.mid b').textContent,im?im.getAttribute('src'):'',t.dataset.ownerName||'');}
function paintSpaceActive(){qa('#chatSpaces .space-row').forEach(function(r){var b=r.querySelector('.space-open');r.classList.toggle('active',!!(S.space&&b&&b.dataset.id===String(S.space.id)));});}
function markRead(p){S.read[p]=Date.now();delete S.unread[p];try{localStorage.setItem('anon_read',JSON.stringify(S.read));}catch(e){}paintUnread();}
function resetComposer(nextKey){if(draftKey===nextKey)return;var t=id('msgInput');t.value='';t.style.height='auto';clearReply();var dh=id('draftHint');if(dh)dh.textContent='';draftKey='';}
function openRoom(u){if(!u||u===me())return;if(!need())return;resetComposer('direct:'+u);S.space=null;paintSpaceActive();id('roomCall').style.display='';id('roomVideo').style.display='';id('msgInput').placeholder='Сообщение…';id('room').classList.remove('room-readonly');S.peer=u;S.msgs=[];S.sig='';S.roomOpen=true;id('app').classList.add('chat-room-open');renderUsers();hap();
id('room').classList.add('on');loadDraft();id('roomName').textContent='@'+u;var f=null;for(var k=0;k<S.users.length;k++)if(S.users[k].username===u)f=S.users[k];
avp(id('roomAv'),u,f?f.avatar:'');id('roomDot').classList.toggle('on',!!S.online[u]);id('roomStatus').textContent=S.online[u]?'в сети':'не в сети';id('typing').innerHTML='';
id('msgs').innerHTML='<div class="sk" style="height:44px;width:62%"></div><div class="sk" style="height:44px;width:48%;align-self:flex-end"></div>';
markRead(u);loadMsgs(true);clearInterval(S.chatPoll);S.chatPoll=setInterval(function(){if(document.hidden||C.state==='active')return;loadMsgs(false);},4000);}
async function spaceMenu(){if(!S.space)return;var sp=S.space,isG=sp.kind==='group',table=isG?'chat_groups':'chat_channels',mt=isG?'chat_group_members':'chat_channel_members',key=isG?'group_id':'channel_id';
var q=await sb.from(table).select('*').eq('id',sp.id).maybeSingle();if(S.space!==sp)return;if(q.error||!q.data){toast('Не удалось открыть профиль','err');return;}var d=q.data;sp.owner=d.owner;sp.name=d.name;sp.handle=d.handle||'';
var cnt=await sb.from(mt).select('username',{count:'exact',head:true}).eq(key,sp.id);if(S.space!==sp)return;var n=cnt.count||0,owner=d.owner===me();if(!isG)await loadSpacePerms(sp);if(S.space!==sp)return;var canInfo=owner||(!isG&&spPerm('info')),canMem=!isG&&(owner||spPerm('members'));
var head='<div class="sp-head"><div class="sp-av">'+(d.avatar_url?'<img src="'+esc(d.avatar_url)+'" alt="">':(isG?'👥':'📢'))+'</div><b>'+esc(d.name)+'</b>'+(!isG&&d.handle?'<span class="sp-handle">@'+esc(d.handle)+'</span>':'')+'<small>'+(isG?'Группа':'Канал')+' · '+n+' '+plural(n,isG?['участник','участника','участников']:['подписчик','подписчика','подписчиков'])+'</small>'+(d.description?'<p>'+esc(d.description)+'</p>':'')+'</div>';
var rows='';
if(isG&&owner)rows+=row('spaceinvite','','Пригласительная ссылка','Вступить в группу можно только по ней','share');
if(!isG&&d.handle)rows+=row('spacechanlink','','Ссылка на канал','@'+d.handle,'share');
if(canInfo)rows+=row('spaceedit','',(isG||!owner)?'Изменить название и описание':(d.handle?'Изменить название, описание и тег':'Задать тег, название и описание'),'','edit')+row('spaceavatar','','Изменить аватар','','image');
rows+=row('chatpin','',S.pins[pinKey(isG?'group':'channel',sp.id)]?'Открепить чат':'Закрепить чат','','pin');rows+=row('spacemembers','',isG?'Участники':'Подписчики',''+n,'user');
if(canMem)rows+=row('spaceadd','','Добавить подписчиков','','user');
if(owner&&!isG)rows+=row('spaceadmins','','Администраторы','Назначение и права','user');
if(!owner)rows+=row('spaceleave','',isG?'Выйти из группы':'Отписаться от канала','','out',true);
if(owner)rows+=row('spacedelete','',isG?'Удалить группу':'Удалить канал','Без возможности восстановления','trash',true);
sheet(isG?'Профиль группы':'Профиль канала',head+rows);}
async function editSpace(){if(!S.space)return;var sp=S.space,isG=sp.kind==='group',table=isG?'chat_groups':'chat_channels';var q=await sb.from(table).select('*').eq('id',sp.id).maybeSingle();if(q.error||!q.data){toast('Не удалось загрузить настройки','err');return;}sheet(isG?'Группа':'Канал','<div class="space-create"><input id="spaceEditName" class="fld" maxlength="60" value="'+esc(q.data.name||'')+'" placeholder="Название">'+((isG||q.data.owner!==me())?'':'<div class="handle-field"><span>@</span><input id="spaceHandleInput" class="fld" maxlength="32" value="'+esc(q.data.handle||'')+'" placeholder="тег_канала" autocapitalize="off" autocomplete="off" spellcheck="false"></div><div class="space-note">Латиница, цифры и _, от 4 до 32 символов. Старая ссылка с прежним тегом перестанет работать.</div>')+'<textarea id="spaceEditDesc" class="fld" rows="3" maxlength="300" placeholder="Описание">'+esc(q.data.description||'')+'</textarea><button class="btn p" data-act="spacesaveedit">Сохранить</button></div>',function(root){bindHandleField(root);});}
async function saveSpaceEdit(){if(!S.space)return;var isG=S.space.kind==='group',name=(id('spaceEditName').value||'').trim(),description=(id('spaceEditDesc').value||'').trim();if(name.length<2){toast('Название слишком короткое','warn');return;}var upd={name:name,description:description};if(!isG&&S.space.owner===me()){var hd=normHandle(id('spaceHandleInput').value);if(hd&&!HANDLE_RE.test(hd)){toast('Тег: латиница, цифры и _, от 4 до 32 символов','warn');return;}upd.handle=hd||null;}var uq=sb.from(isG?'chat_groups':'chat_channels').update(upd).eq('id',S.space.id);if(isG||S.space.owner===me())uq=uq.eq('owner',me());var r=await uq.select('id');if(r.error){toast(handleErr(r.error)||'Не удалось сохранить','err');return;}if(!r.data||!r.data.length){toast('Недостаточно прав для изменения','err');return;}S.space.name=name;if(!isG)S.space.handle=upd.handle||'';id('roomName').textContent=(isG?'👥 ':'📢 ')+name;closeSheet();loadSpaceLists();toast('Сохранено','ok');}
async function spaceInvite(reset){if(!S.space||S.space.kind!=='group')return;var r=await sb.rpc('chat_group_invite_link',{p_group:S.space.id,p_reset:!!reset});if(r.error||!r.data){toast(r.error&&r.error.code==='42501'?'Ссылку может создать только создатель группы':'Не удалось получить ссылку','err');return;}S.inviteLink=appLink('join='+r.data);sheet('Пригласительная ссылка','<div class="invite-box"><p>Отправь ссылку тем, кого хочешь позвать. Без неё в группу не попасть.</p><input class="fld" id="inviteLinkField" readonly value="'+esc(S.inviteLink)+'"><div class="invite-acts"><button class="btn p" data-act="spaceinvcopy">Копировать</button>'+(navigator.share?'<button class="btn" data-act="spaceinvshare">Поделиться</button>':'')+'</div>'+row('spaceinvreset','','Сбросить ссылку','Старая ссылка перестанет работать','refresh',true)+'</div>');if(reset)toast('Новая ссылка готова','ok');}
function clearHash(){try{history.replaceState(null,'',location.pathname+location.search);}catch(e){location.hash='';}}
async function checkJoinLink(){var h=location.hash||'',mj=h.match(/(?:^#|&)join=([0-9a-f]{40})(?:&|$)/i),mc=h.match(/(?:^#|&)c=@?([a-z0-9_]{4,32})(?:&|$)/i);if((!mj&&!mc)||JOIN_BUSY)return;if(guest()||!S.user){toast('Войди в аккаунт, чтобы открыть приглашение','info');return;}if(S.mustChangePassword)return;JOIN_BUSY=true;try{clearHash();if(mj)await joinByToken(mj[1].toLowerCase());else await openChannelByHandle(mc[1].toLowerCase());}catch(e){toast('Не удалось открыть ссылку','err');}finally{JOIN_BUSY=false;}}
async function joinByToken(t){var p=await sb.rpc('chat_group_invite_preview',{p_token:t});var g=p.data&&p.data[0];if(p.error||!g){toast('Приглашение недействительно или ссылку сбросили','err');return;}if(!g.is_member){var d=await dlg({title:'Вступить в группу?',text:'«'+g.name+'» · '+g.members+' '+plural(g.members,['участник','участника','участников']),ok:'Вступить'});if(!d||!d.ok)return;var j=await sb.rpc('chat_group_join',{p_token:t});if(j.error){toast('Не удалось вступить в группу','err');return;}toast('Ты в группе «'+g.name+'»','ok');}setTab('chats');loadSpaceLists();openSpace('group',g.group_id,g.name,g.avatar_url||'','');}
async function openChannelByHandle(hd){hd=normHandle(hd);if(!HANDLE_RE.test(hd))return;var r=await sb.from('chat_channels').select('id,name,handle,avatar_url,owner,description').eq('handle',hd).maybeSingle();if(r.error||!r.data){toast('Канал @'+hd+' не найден','warn');return;}var c=r.data;var m=await sb.from('chat_channel_members').select('username').eq('channel_id',c.id).eq('username',me()).maybeSingle();if(m.data){closeSheet();setTab('chats');openSpace('channel',c.id,c.name,c.avatar_url||'',c.owner);return;}var cnt=await sb.from('chat_channel_members').select('username',{count:'exact',head:true}).eq('channel_id',c.id);var n=cnt.count||0;S.pendingChannel=c;sheet('Канал','<div class="sp-head"><div class="sp-av">'+(c.avatar_url?'<img src="'+esc(c.avatar_url)+'" alt="">':'📢')+'</div><b>'+esc(c.name)+'</b><span class="sp-handle">@'+esc(c.handle)+'</span><small>'+n+' '+plural(n,['подписчик','подписчика','подписчиков'])+'</small>'+(c.description?'<p>'+esc(c.description)+'</p>':'')+'</div><button class="btn p" style="width:100%" data-act="chanjoin" data-id="'+esc(c.id)+'">Подписаться</button>');}
async function joinChannel(i){var c=S.pendingChannel;if(!c||c.id!==i||!need())return;var r=await sb.from('chat_channel_members').insert([{channel_id:c.id,username:me()}]);if(r.error&&r.error.code!=='23505'){toast('Не удалось подписаться','err');return;}closeSheet();toast('Ты подписан на @'+c.handle,'ok');var q=id('chatSearch');if(q){q.value='';renderUsers();searchChannels();}setTab('chats');loadSpaceLists();openSpace('channel',c.id,c.name,c.avatar_url||'',c.owner);}
async function searchChannels(){var b=id('chatFind');if(!b)return;var q=normHandle(id('chatSearch').value).replace(/[^a-z0-9_]/g,'');var my=++SEARCH_SEQ;if(guest()||q.length<2){b.innerHTML='';return;}var r=await sb.from('chat_channels').select('id,name,handle,avatar_url').not('handle','is',null).ilike('handle',q.replace(/[\\%_]/g,'\\$&')+'%').limit(6);if(my!==SEARCH_SEQ)return;var l=(r.data||[]);b.innerHTML=l.length?'<div class="space-label">КАНАЛЫ ПО ТЕГУ</div>'+l.map(function(c){return '<div class="urow space-row"><button class="space-open" data-act="chanopen" data-id="'+esc(c.handle)+'"><span class="space-avatar">'+(c.avatar_url?'<img src="'+esc(c.avatar_url)+'" alt="">':'📢')+'</span><span class="mid"><b>'+esc(c.name)+'</b><p>@'+esc(c.handle)+'</p></span></button></div>';}).join(''):'';}
async function changeSpaceAvatar(){if(!S.space)return;var sp=S.space,table=sp.kind==='group'?'chat_groups':'chat_channels';var file=document.createElement('input');file.type='file';file.accept='image/*';file.onchange=async function(){var f=file.files&&file.files[0];if(!f)return;if(!/^image\//.test(f.type)){toast('Выбери изображение','warn');return;}var url=await toStorage(f,'space-avatar');if(!url)return;var aq=sb.from(table).update({avatar_url:url}).eq('id',sp.id);if(sp.kind==='group'||sp.owner===me())aq=aq.eq('owner',me());var r=await aq.select('id');if(r.error||!r.data||!r.data.length){toast('Недостаточно прав, чтобы менять аватар','err');return;}avp(id('roomAv'),sp.name,url);loadSpaceLists();toast('Аватар обновлён','ok');};file.click();}

/* ---------- администраторы канала ---------- */
var ADM_PERMS=[['can_post','Публиковать сообщения','Писать в канал'],['can_delete_messages','Удалять чужие сообщения','Любые сообщения в канале'],['can_edit_info','Менять название, описание и аватар','Тег канала остаётся за создателем'],['can_add_members','Добавлять подписчиков','']];
function spPerm(k){var sp=S.space;if(!sp||sp.kind!=='channel')return false;if(sp.owner&&sp.owner===me())return true;return !!(sp.perms&&sp.perms[k]);}
async function loadSpacePerms(sp){if(!sp||sp.kind!=='channel'||guest())return;
try{if(!sp.owner){var o=await sb.from('chat_channels').select('owner').eq('id',sp.id).maybeSingle();if(S.space!==sp)return;sp.owner=(o.data&&o.data.owner)||'';}
if(sp.owner!==me()){var r=await sb.from('chat_channel_admins').select('*').eq('channel_id',sp.id).eq('username',me()).maybeSingle();if(S.space!==sp)return;sp.perms=r.data?{post:!!r.data.can_post,delete:!!r.data.can_delete_messages,info:!!r.data.can_edit_info,members:!!r.data.can_add_members}:null;}
id('room').classList.toggle('room-readonly',!spPerm('post'));}catch(e){}}
async function spaceAdmins(){var sp=S.space;if(!sp||sp.kind!=='channel'||sp.owner!==me())return;
var r=await sb.from('chat_channel_admins').select('*').eq('channel_id',sp.id).order('created_at',{ascending:true});if(r.error){toast('Не удалось загрузить администраторов','err');return;}
S.admins=r.data||[];
var h=S.admins.map(function(a){var n=ADM_PERMS.filter(function(p){return a[p[0]];}).length;return row('admedit',a.username,'@'+a.username,n+' из '+ADM_PERMS.length+' прав','user');}).join('');
sheet('Администраторы',(h||'<div class="muted" style="font-size:13px;padding:6px 4px 12px">Администраторов пока нет. Назначь их из подписчиков, и они смогут вести канал вместе с тобой.</div>')+row('admadd','','Назначить администратора','Из подписчиков канала','plus'));}
async function admAdd(){var sp=S.space;if(!sp||sp.owner!==me())return;
var m=await sb.from('chat_channel_members').select('username').eq('channel_id',sp.id);if(m.error){toast('Не удалось загрузить подписчиков','err');return;}
var have={};(S.admins||[]).forEach(function(a){have[a.username]=1;});
var list=(m.data||[]).map(function(x){return x.username;}).filter(function(u){return u!==sp.owner&&!have[u];});
sheet('Кого назначить?',list.length?list.map(function(u){return row('admpick',u,'@'+u,'','user');}).join(''):'<div class="muted" style="font-size:13px;padding:6px 4px">Некого назначать: подпишите людей на канал или все подписчики уже администраторы.</div>');}
async function admPick(u){var sp=S.space;if(!sp||sp.owner!==me())return;
var r=await sb.from('chat_channel_admins').insert([{channel_id:sp.id,username:u,granted_by:me(),can_post:true,can_delete_messages:false,can_edit_info:false,can_add_members:false}]);
if(r.error&&r.error.code!=='23505'){toast('Не удалось назначить','err');return;}
toast('@'+u+' теперь администратор','ok');admEdit(u,true);}
async function admEdit(u,fresh){var sp=S.space;if(!sp||sp.owner!==me())return;
var r=await sb.from('chat_channel_admins').select('*').eq('channel_id',sp.id).eq('username',u).maybeSingle();if(r.error||!r.data){toast('Администратор не найден','err');spaceAdmins();return;}
S.admEdit=r.data;
sheet('Права @'+u,ADM_PERMS.map(function(p){return row('admperm',p[0],p[1],p[2],'check',false,'<span class="sw'+(r.data[p[0]]?' on':'')+'"></span>');}).join('')+row('admremove',u,'Снять с должности','Он останется подписчиком','trash',true));}
async function admPerm(key,t){var a=S.admEdit,sp=S.space;if(!a||!sp||sp.owner!==me())return;if(!ADM_PERMS.some(function(p){return p[0]===key;}))return;
var nv=!a[key],sw=t&&t.querySelector?t.querySelector('.sw'):null;a[key]=nv;if(sw)sw.classList.toggle('on',nv);hap(10);
var patch={};patch[key]=nv;var r=await sb.from('chat_channel_admins').update(patch).eq('channel_id',sp.id).eq('username',a.username);
if(r.error){a[key]=!nv;if(sw)sw.classList.toggle('on',!nv);toast('Не удалось сохранить','err');}}
async function admRemove(u){var sp=S.space;if(!sp||sp.owner!==me())return;var d=await dlg({title:'Снять @'+u+'?',text:'Он потеряет права администратора, но останется подписчиком.',ok:'Снять',danger:true});if(!d||!d.ok)return;
var r=await sb.from('chat_channel_admins').delete().eq('channel_id',sp.id).eq('username',u);if(r.error){toast('Не удалось снять','err');return;}toast('Права сняты','ok');spaceAdmins();}
async function showSpaceMembers(){if(!S.space)return;var sp=S.space,kind=sp.kind,table=kind==='group'?'chat_group_members':'chat_channel_members',key=kind==='group'?'group_id':'channel_id';var r=await sb.from(table).select('username').eq(key,sp.id);if(r.error){toast('Не удалось загрузить участников','err');return;}var admSet={};if(kind==='channel'){try{var ar=await sb.from('chat_channel_admins').select('username').eq('channel_id',sp.id);(ar.data||[]).forEach(function(a){admSet[a.username]=1;});}catch(e){}}var html=(r.data||[]).map(function(x){var role=x.username===sp.owner?'Создатель':(admSet[x.username]?'Админ':'');var badge=role?'<em class="role-badge'+(role==='Создатель'?' own':'')+'">'+role.toLowerCase()+'</em>':'';return '<div class="member-pick">'+av(x.username,'','a36')+'<span><b>@'+esc(x.username)+'</b>'+badge+'<small>'+(x.username===me()?'Ты':(role||(kind==='channel'?'Подписчик':'Участник')))+'</small></span></div>';}).join('');sheet('Участники · '+(r.data||[]).length,html||'<div class="empty">Участников пока нет</div>');}
function addSpaceMembers(){if(!S.space)return;var sp=S.space,kind=sp.kind,key=kind==='group'?'group_id':'channel_id',table=kind==='group'?'chat_group_members':'chat_channel_members',picked=[];var users=S.users||[];sheet('Добавить участников','<div class="space-create"><input id="memberSearch" class="fld" placeholder="Поиск по нику"><div class="space-picked" id="spacePicked">Выбери пользователей</div><div class="member-pick-list" id="memberPickList"></div><button class="btn p" data-act="spaceaddsave">Добавить</button></div>',function(root){function paint(){var q=root.querySelector('#memberSearch').value.trim().replace(/^@/,'').toLowerCase();root.querySelector('#memberPickList').innerHTML=users.filter(function(u){return u.username!==me()&&(!q||u.username.toLowerCase().includes(q));}).map(function(u){var on=picked.indexOf(u.username)>=0;return '<button class="member-pick'+(on?' on':'')+'" data-act="spacepick" data-id="'+esc(u.username)+'">'+av(u.username,u.avatar,'a36')+'<span><b>@'+esc(u.username)+'</b></span><span class="pick-check">'+(on?'✓':'+')+'</span></button>';}).join('');root.querySelector('#spacePicked').textContent='Выбрано: '+picked.length;}root.querySelector('#memberSearch').addEventListener('input',paint);root._paint=paint;root._picked=picked;root._space={sp:sp,table:table,key:key};paint();});}
async function saveSpaceMembers(){var root=id('sheetBody'),picked=root._picked||[],ctx=root._space;if(!ctx||!picked.length){toast('Выбери участников','warn');return;}var exists=await sb.from(ctx.table).select('username').eq(ctx.key,ctx.sp.id);if(exists.error){toast('Не удалось проверить участников','err');return;}var have=(exists.data||[]).map(function(x){return x.username;}),add=picked.filter(function(x){return have.indexOf(x)<0;});if(!add.length){toast('Эти пользователи уже состоят в чате','info');return;}var payload=add.map(function(username){var o={username:username};o[ctx.key]=ctx.sp.id;return o;});var r=await sb.from(ctx.table).insert(payload);if(r.error){toast('Не удалось добавить участников','err');return;}closeSheet();loadSpaceLists();toast('Участники добавлены','ok');}
async function leaveSpace(){if(!S.space)return;var sp=S.space,kind=sp.kind,table=kind==='group'?'chat_group_members':'chat_channel_members',key=kind==='group'?'group_id':'channel_id';var d=await dlg({title:'Выйти?',text:'Чат исчезнет из твоего списка. Создатель может удалить его полностью.',ok:'Выйти',danger:true});if(!d||!d.ok)return;var r=await sb.from(table).delete().eq(key,sp.id).eq('username',me());if(r.error){toast('Не удалось выйти','err');return;}closeSheet();closeRoom();loadSpaceLists();}
function openSpace(kind,idv,name,avatar,owner){if(!need())return;resetComposer(kind+':'+idv);S.peer=null;S.space={kind:kind,id:idv,name:name,owner:owner||''};renderUsers();S.msgs=[];S.sig='';S.roomOpen=true;id('app').classList.add('chat-room-open');id('room').classList.add('on');loadDraft();id('roomName').textContent=(kind==='group'?'👥 ':'📢 ')+name;id('roomStatus').textContent=kind==='group'?'Групповой чат':'Канал';var ra=id('roomAv');if(avatar){avp(ra,name,avatar);}else{ra.style.background='';ra.textContent=kind==='group'?'👥':'📢';}id('roomDot').classList.remove('on');id('roomCall').style.display=kind==='group'?'':'none';id('roomVideo').style.display=kind==='group'?'':'none';id('roomMenu').style.display='';id('typing').innerHTML='';id('msgs').innerHTML='<div class="sk" style="height:44px;width:62%"></div>';id('msgInput').placeholder=kind==='channel'?'Сообщение в канал…':'Сообщение группе…';id('room').classList.toggle('room-readonly',kind==='channel'&&!!owner&&owner!==me());paintSpaceActive();loadSpacePerms(S.space);if(kind==='group')watchGroupCall(idv);loadMsgs(true);clearInterval(S.chatPoll);S.chatPoll=setInterval(function(){if(document.hidden)return;loadMsgs(false);},4000);}
function closeRoom(){if(!S.roomOpen)return;closeGWatch();var old=S.peer;S.roomOpen=false;S.peer=null;S.space=null;paintSpaceActive();id('app').classList.remove('chat-room-open');clearInterval(S.chatPoll);id('room').classList.remove('on');id('room').classList.remove('room-readonly');id('roomCall').style.display='';id('roomVideo').style.display='';id('roomMenu').style.display='';id('msgInput').placeholder='Сообщение…';id('jump').classList.remove('on');id('typing').innerHTML='';
if(old&&C.peer!==old)drop('anon-sig-'+old);if(S.tab==='chats')renderUsers();}
async function loadMsgs(force){var p=S.peer,space=S.space;if(!p&&!space)return;
function stale(){return S.peer!==p||S.space!==space;}
try{var rows;if(space){var table=space.kind==='group'?'chat_group_messages':'chat_channel_messages',key=space.kind==='group'?'group_id':'channel_id';var r=await sb.from(table).select('*').eq(key,space.id).order('created_at',{ascending:false}).limit(150);if(stale())return;if(r.error)throw r.error;rows=(r.data||[]);}else if(S.clearPending&&S.clearPending[p]){rows=[];}else{var a=await sb.from('messages').select('*').eq('sender',me()).eq('receiver',p).order('created_at',{ascending:false}).limit(150);var b=await sb.from('messages').select('*').eq('sender',p).eq('receiver',me()).order('created_at',{ascending:false}).limit(150);if(stale())return;if(a.error||b.error)throw(a.error||b.error);rows=(a.data||[]).concat(b.data||[]);}
rows.sort(function(x,y){return new Date(x.created_at)-new Date(y.created_at);});
var ids=rows.map(function(x){return x.id;});if(space&&space.kind==='channel'&&!space._pinLoaded){space._pinLoaded=1;loadChPin(space);}if(space&&space.kind==='channel'&&ids.length){await loadPolls('msg',ids);await loadViews(ids);if(stale())return;}if(ids.length){var scope=space?(space.kind==='group'?'group':'channel'):'direct';var rr=await sb.from('chat_message_reactions').select('message_id,emoji,user_name').eq('scope',scope).in('message_id',ids);if(stale())return;if(!rr.error){rows.forEach(function(m){var rs=(rr.data||[]).filter(function(x){return x.message_id===m.id;});var map={};rs.forEach(function(x){map[x.emoji]=map[x.emoji]||{emoji:x.emoji,count:0,mine:false};map[x.emoji].count++;if(x.user_name===me())map[x.emoji].mine=true;});m.reactions=Object.keys(map).map(function(k){return map[k];});});}}
var sg=rows.map(function(m){return m.id+':'+(m.text||'').length+':'+(m.image||'').length+':'+(m.reply_to||'')+':'+(m.edited_at||'')+':'+(m.read_at||'')+':'+(m.delivered_at||'')+':'+(m.reactions||[]).map(function(x){return x.emoji+x.count+(x.mine?'*':'');}).join(',');}).join('|'),grew=rows.length>S.msgs.length;S.msgs=rows;if(force||sg!==S.sig){S.sig=sg;renderMsgs(grew);}
if(p){var unseen=rows.some(function(m){return m.sender===p&&(!m.delivered_at||!m.read_at);});if(unseen){var now=new Date().toISOString();await sb.from('messages').update({delivered_at:now}).eq('sender',p).eq('receiver',me()).is('delivered_at',null);await sb.from('messages').update({read_at:now}).eq('sender',p).eq('receiver',me()).is('read_at',null);}if(!stale())markRead(p);}}
catch(e){if(force&&!stale())id('msgs').innerHTML='<div class="empty"><b>История не загрузилась</b>Проверь соединение.</div>';}}
function renderMsgs(scroll){paintPollBtn();paintPinBar();var b=id('msgs'),bottom=b.scrollHeight-b.scrollTop-b.clientHeight<100;
if(!S.msgs.length){b.innerHTML='<div class="empty">'+ic('chat')+'<b>Пустой диалог</b>Напиши первым.<div style="margin-top:8px;font-size:12px;color:var(--dim)">Долгое нажатие на сообщение — действия</div></div>';id('jump').classList.remove('on');return;}
var h='',ld='',rk=S.peer||(S.space&&S.space.id)||'',fresh=S.msgRoom===rk&&S.msgSeen;if(!fresh){S.msgRoom=rk;S.msgSeen={};}var seen=S.msgSeen;S.msgs.forEach(function(m){var d=day(m.created_at);if(d!==ld){ld=d;h+='<div class="day">'+esc(d)+'</div>';}var mine=m.sender===me();
var media='';var replied=m.reply_to?fmsg(m.reply_to):null;var replyHtml=replied?'<div class="msg-reply" data-reply-jump="1" data-id="'+esc(replied.id)+'" role="button" tabindex="0" title="Перейти к сообщению"><b>'+esc(replied.sender===me()?'Вы':'@'+replied.sender)+'</b><span>'+esc(replied.text||(replied.image?'Вложение':'Сообщение'))+'</span></div>':'';if(m.image){if(m.image.indexOf('audio:')===0){media='<audio class="voice-audio" preload="metadata" src="'+esc(m.image.slice(6))+'"></audio><div class="voice-player"><button class="voice-play" type="button" data-vplay aria-label="Воспроизвести">▶</button><div class="voice-main"><div class="voice-wave" data-vseek role="slider" aria-label="Позиция воспроизведения" tabindex="0">'+[8,13,19,11,23,15,9,18,25,12,20,9,16,22,12,18,8,14,24,11,17,9,20,13,7,18,12,23,10,16,8,19,13,22,9,15].map(x=>'<i style="--h:'+x+'px"></i>').join('')+'</div><div class="voice-meta"><span data-vcurrent>0:00</span><span data-vduration>—:—</span></div></div></div>';}else if(m.image.indexOf('circle:')===0){media='<video class="circle-msg" src="'+esc(m.image.slice(7))+'" controls playsinline preload="metadata"></video>';}else if(/\.(mp4|webm|mov|ogg)$/i.test(m.image)){media='<video src="'+esc(m.image)+'" controls playsinline preload="metadata"></video>';}else{media='<img src="'+esc(m.image)+'" loading="lazy" alt="" data-act="zoommsg" data-id="'+esc(m.id)+'">';}}
var rx=(m.reactions||[]),rxHtml=rx.length?'<div class="msg-reactions">'+rx.map(function(r){return '<button class="msg-react'+(r.mine?' mine':'')+'" data-act="react" data-id="'+esc(m.id)+'" data-emoji="'+esc(r.emoji)+'">'+esc(r.emoji)+' '+r.count+'</button>';}).join('')+'</div>':'';var fwd=(m.forwarded_from||m.forward_hide_author)?'<div class="msg-forward">↪ Переслано'+((m.forward_hide_author||!m.forwarded_from)?'':' от @'+esc(m.forwarded_from))+'</div>':'';var status=mine?(m.read_at?'<span class="msg-st read" title="Прочитано">✓✓</span>':m.delivered_at?'<span class="msg-st" title="Доставлено">✓✓</span>':'<span class="msg-st" title="Отправлено">✓</span>'):'';var author=(S.space&&!mine)?'<div class="msg-author">@'+esc(m.sender)+'</div>':'';var isNew=fresh&&!seen[m.id]&&(!mine||String(m.id).indexOf('t')===0);seen[m.id]=1;h+='<div class="msg '+(mine?'o':'i')+(String(m.id).indexOf('t')===0?' pend':'')+(isNew?' fresh':'')+'" data-msg="'+esc(m.id)+'">'+author+fwd+replyHtml+media+(m.text?'<div class="msg-format">'+formatMsgText(m.text)+'</div>':'')+pollFor('msg',m.id)+rxHtml+'<div class="t">'+(S.space&&S.space.kind==='channel'?vTag(m.id)+' ':'')+esc(hm(m.created_at))+(m.edited_at?'<span class="msg-edited">изменено</span>':'')+(mine?' '+status:'')+'</div><button class="msg-react-trigger" data-act="reactmenu" data-id="'+esc(m.id)+'" aria-label="Добавить реакцию">☺</button></div>';});
b.innerHTML=h;if(S.space&&S.space.kind==='channel')watchViews(b,'.msg[data-msg]','chanmsg','data-msg');initVoicePlayers(b);if(bottom||scroll){b.scrollTop=b.scrollHeight;id('jump').classList.remove('on');}else id('jump').classList.add('on');}
function initVoicePlayers(root){var box=root||id('msgs');if(!box||box.dataset.voiceBound)return;box.dataset.voiceBound='1';
function fmt(t){if(!isFinite(t)||t<0)return '0:00';var m=Math.floor(t/60),z=Math.floor(t%60);return m+':'+(z<10?'0':'')+z;}
function player(a){return a&&a.closest('.msg')&&a.closest('.msg').querySelector('.voice-player');}
function paint(a){var p=player(a);if(!p)return;var wave=p.querySelector('[data-vseek]'),cur=p.querySelector('[data-vcurrent]'),dur=p.querySelector('[data-vduration]'),btn=p.querySelector('[data-vplay]'),pct=a.duration&&isFinite(a.duration)?Math.max(0,Math.min(100,a.currentTime/a.duration*100)):0;
if(cur)cur.textContent=fmt(a.currentTime);if(dur)dur.textContent=fmt(a.duration);if(wave){wave.setAttribute('aria-valuemin','0');wave.setAttribute('aria-valuemax',a.duration&&isFinite(a.duration)?String(Math.floor(a.duration)): '0');wave.setAttribute('aria-valuenow',String(Math.floor(a.currentTime||0)));Array.prototype.forEach.call(wave.children,function(n,i){n.style.setProperty('--progress',Math.max(0,Math.min(100,pct-(i/wave.children.length*100)))*wave.children.length+'%');n.classList.toggle('done',((i+1)/wave.children.length*100)<=pct);});}
if(btn){var playing=!a.paused&&!a.ended;btn.textContent=playing?'Ⅱ':'▶';btn.setAttribute('aria-label',playing?'Пауза':'Воспроизвести');}}
box.querySelectorAll('.voice-audio').forEach(function(a){if(a.readyState>=1)paint(a);});
box.addEventListener('click',function(e){var q=e.target.closest('[data-reply-jump]');if(q){e.preventDefault();jumpToMsg(q.getAttribute('data-id'));return;}var b=e.target.closest('[data-vplay]');if(b){var p=b.closest('.voice-player'),a=p&&p.parentElement.querySelector('.voice-audio');if(!a)return;
if(a.paused){box.querySelectorAll('.voice-audio').forEach(function(other){if(other!==a){other.pause();paint(other);}});var pr=a.play();if(pr&&pr.then)pr.then(function(){paint(a);}).catch(function(){var q=p.querySelector('[data-vduration]');if(q)q.textContent='Ошибка';paint(a);});}else{a.pause();paint(a);}return;}
var w=e.target.closest('[data-vseek]');if(w){var pl=w.closest('.voice-player'),au=pl&&pl.parentElement.querySelector('.voice-audio');if(!au||!isFinite(au.duration)||!au.duration)return;var r=w.getBoundingClientRect();au.currentTime=Math.max(0,Math.min(1,(e.clientX-r.left)/r.width))*au.duration;paint(au);}});
box.addEventListener('keydown',function(e){var q=e.target.closest('[data-reply-jump]');if(q&&(e.key==='Enter'||e.key===' ')){e.preventDefault();jumpToMsg(q.getAttribute('data-id'));return;}var w=e.target.closest('[data-vseek]');if(!w)return;var pl=w.closest('.voice-player'),a=pl&&pl.parentElement.querySelector('.voice-audio');if(!a||!isFinite(a.duration))return;if(e.key==='ArrowRight'||e.key==='ArrowLeft'){e.preventDefault();a.currentTime=Math.max(0,Math.min(a.duration,a.currentTime+(e.key==='ArrowRight'?5:-5)));paint(a);}});
['loadedmetadata','durationchange','timeupdate','play','playing','pause','ended','seeked'].forEach(function(ev){box.addEventListener(ev,function(e){var a=e.target;if(!a.matches||!a.matches('.voice-audio'))return;if(ev==='ended')a.currentTime=0;paint(a);},true);});
}
function jumpToMsg(i){var box=id('msgs'),target=null;if(!box||!i)return;var nodes=box.querySelectorAll('[data-msg]');for(var n=0;n<nodes.length;n++){if(nodes[n].getAttribute('data-msg')===String(i)){target=nodes[n];break;}}if(!target)return;box.querySelectorAll('.msg.reply-highlight').forEach(function(x){x.classList.remove('reply-highlight');});target.classList.remove('reply-highlight');target.scrollIntoView({behavior:'smooth',block:'center'});requestAnimationFrame(function(){target.classList.add('reply-highlight');});setTimeout(function(){if(target&&target.classList)target.classList.remove('reply-highlight');},2200);}
function fmsg(i){for(var k=0;k<S.msgs.length;k++)if(S.msgs[k].id===i)return S.msgs[k];return null;}
function setReply(i){var m=fmsg(i);if(!m)return;replyTarget=m;id('replyPreview').style.display='flex';id('replyWho').textContent=m.sender===me()?'Ответ на ваше сообщение':'Ответ @'+m.sender;id('replyWhat').textContent=m.text||(m.image?'Вложение':'Сообщение');id('msgInput').focus();}
function clearReply(){replyTarget=null;var p=id('replyPreview');if(p)p.style.display='none';}
function formatMsgText(v){var z=esc(String(v||''));z=z.replace(/(^|\n)&gt; ?([^\n]*)/g,'$1<blockquote>$2</blockquote>').replace(/\*\*([^*]+)\*\*/g,'<b>$1</b>').replace(/\*([^*\n]+)\*/g,'<i>$1</i>').replace(/__([^_]+)__/g,'<u>$1</u>').replace(/~~([^~]+)~~/g,'<s>$1</s>').replace(/`([^`]+)`/g,'<code>$1</code>').replace(/\|\|([^|]+)\|\|/g,'<span class="spoiler" data-spoiler>$1</span>').replace(/(https?:\/\/[^\s<]+|www\.[^\s<]+)/gi,function(p){var u=p.replace(/[),.!?;:]+$/,'');var tail=p.slice(u.length);return '<a class="textlink" href="'+(u.toLowerCase().indexOf('www.')===0?'https://':'')+u+'" target="_blank" rel="noopener noreferrer">'+u+'</a>'+tail;}).replace(/\n/g,'<br>');return z;}
function applyFormat(kind){var t=id('msgInput'),a=t.selectionStart,b=t.selectionEnd,v=t.value,sel=v.slice(a,b),wrap={bold:['**','**'],italic:['*','*'],underline:['__','__'],strike:['~~','~~'],code:['`','`'],spoiler:['||','||']},w=wrap[kind];if(kind==='quote'){var before=v.slice(0,a),line=before.lastIndexOf('\n')+1;t.value=v.slice(0,line)+'> '+v.slice(line);t.focus();t.setSelectionRange(a+4,b+4);return;}if(!w)return;t.value=v.slice(0,a)+w[0]+sel+w[1]+v.slice(b);t.focus();t.setSelectionRange(a+w[0].length,b+w[0].length);}
function currentDraftKey(){return S.space?(S.space.kind+':'+S.space.id):('direct:'+S.peer);}
async function loadDraft(){if(!me()||(!S.peer&&!S.space))return;var k=currentDraftKey();draftKey=k;try{var r=await sb.from('chat_drafts').select('content').eq('username',me()).eq('conversation_key',k).maybeSingle();if(draftKey!==k||!r.data)return;var t=id('msgInput');if(!t.value){t.value=r.data.content||'';t.dispatchEvent(new Event('input'));}id('draftHint').textContent=r.data.content?'Черновик синхронизирован':' ';}catch(e){}}
function saveDraft(){if(!me()||(!S.peer&&!S.space))return;var k=currentDraftKey(),v=id('msgInput').value;draftKey=k;clearTimeout(draftSaveTimer);draftSaveTimer=setTimeout(async function(){try{await sb.from('chat_drafts').upsert({username:me(),conversation_key:k,content:v,updated_at:new Date().toISOString()},{onConflict:'username,conversation_key'});if(draftKey===k)id('draftHint').textContent=v?'Черновик сохранён':' ';}catch(e){}},550);}
async function reactMsg(i,emoji){var m=fmsg(i);if(!m)return;var scope=S.space?(S.space.kind==='group'?'group':'channel'):'direct';try{var old=await sb.from('chat_message_reactions').select('id').eq('scope',scope).eq('message_id',i).eq('user_name',me()).eq('emoji',emoji).maybeSingle();if(old.data){await sb.from('chat_message_reactions').delete().eq('id',old.data.id);}else{var r=await sb.from('chat_message_reactions').insert([{scope:scope,message_id:i,user_name:me(),emoji:emoji}]);if(r.error)throw r.error;}loadMsgs(false);}catch(e){toast('Не удалось поставить реакцию','err');}}
function reactionMenu(i){var emojis=['👍','❤️','😂','🔥','👏','😮','😢','🎉','🤔','👎'];sheet('Реакция', '<div class="react-picker">'+emojis.map(function(e){return '<button class="react-choice" data-act="react" data-id="'+esc(i)+'" data-emoji="'+e+'">'+e+'</button>';}).join('')+'</div>');}
async function forwardMsg(i){var m=fmsg(i);if(!m)return;var users=(S.users||[]).filter(function(u){return u.username!==me();});sheet('Переслать сообщение','<label class="member-pick"><input type="checkbox" id="hideForward"> Скрыть имя автора</label><div class="member-pick-list">'+users.map(function(u){return '<button class="member-pick" data-act="forwardto" data-id="'+esc(u.username)+'">'+av(u.username,u.avatar,'a36')+'<b>@'+esc(u.username)+'</b></button>';}).join('')+'</div>');window.__forwardMsg=m;}
async function doForward(to){var m=window.__forwardMsg;if(!m)return;var hide=id('hideForward')&&id('hideForward').checked;try{var r=await sb.from('messages').insert([{sender:me(),receiver:to,text:m.text||'',image:m.image||'',forwarded_from:(hide||m.forward_hide_author)?'':(m.forwarded_from||m.sender),forward_hide_author:!!(hide||m.forward_hide_author)}]);if(r.error)throw r.error;closeSheet();toast('Сообщение переслано','ok');if(S.peer===to)loadMsgs(true);}catch(e){toast('Не удалось переслать сообщение','err');}}
async function sendMsg(image){if((!S.peer&&!S.space)||guest())return;if(!need())return;var inp=id('msgInput'),t=inp.value.trim();if(!t&&!image)return;var replyId=replyTarget&&replyTarget.id||null;inp.value='';inp.style.height='auto';
var space=S.space,tmp={id:'t'+Date.now(),sender:me(),receiver:S.peer,text:t,image:image||'',reply_to:replyId,created_at:new Date().toISOString()};S.msgs.push(tmp);renderMsgs(true);Snd.send();hap();
try{var r;if(space){var table=space.kind==='group'?'chat_group_messages':'chat_channel_messages',key=space.kind==='group'?'group_id':'channel_id',payload={};payload[key]=space.id;payload.sender=me();payload.text=t;payload.image=image||'';payload.reply_to=replyId;r=await sb.from(table).insert([payload]).select().single();}else{r=await sb.from('messages').insert([{sender:me(),receiver:S.peer,text:t,image:image||'',reply_to:replyId}]).select().single();}
if(r.error)throw r.error;S.msgs=S.msgs.filter(function(m){return m.id!==tmp.id;});if(r.data)S.msgs.push(r.data);if(replyId)clearReply();if(draftKey)sb.from('chat_drafts').upsert({username:me(),conversation_key:draftKey,content:'',updated_at:new Date().toISOString()},{onConflict:'username,conversation_key'});S.sig='';renderMsgs(true);if(!space){markRead(S.peer);inbox();}}
catch(e){S.msgs=S.msgs.filter(function(m){return m.id!==tmp.id;});renderMsgs(true);inp.value=t;toast('Сообщение не отправлено','err');}}
function msgMenu(i){var m=fmsg(i);if(!m)return;var mine=m.sender===me(),staffDel=!mine&&!!S.space&&S.space.kind==='channel'&&spPerm('delete');selectedQuote=String(window.getSelection?window.getSelection():'').trim();
sheet('Сообщение',row('mreply',i,'Ответить','','reply')+(selectedQuote?row('quoteSelection',i,'Ответить цитатой выделенного текста','','quote'):'')+row('reactmenu',i,'Поставить реакцию','','smile')+row('mcopy',i,'Копировать текст','','copy')+row('forward',i,'Переслать','','forward')+(S.space&&S.space.kind==='channel'&&spPerm('info')?row('pinmsg',i,'Закрепить в канале','','pin'):'')+(m.image&&m.image.indexOf('audio:')!==0&&m.image.indexOf('circle:')!==0?row('mzoom',i,'Открыть медиа','','image'):'')+(mine?row('medit',i,'Изменить','','edit'):'')+(mine?row('mdel',i,'Удалить у обоих','','trash',true):'')+(staffDel?row('mdel',i,'Удалить из канала','Как администратор','trash',true):''));}
async function editMsg(i){var m=fmsg(i);if(!m||m.sender!==me())return;closeSheet();
var d=await dlg({title:'Изменить сообщение',text:'Новый текст заменит старый у обоих.',input:true,value:m.text||'',ok:'Сохранить'});if(!d||!d.ok)return;
var nx=(d.value||'').trim();if(!nx){toast('Пустое сообщение нельзя','warn');return;}var old=m.text;m.text=nx;S.sig='';renderMsgs(false);
try{var tbl=S.space?(S.space.kind==='group'?'chat_group_messages':'chat_channel_messages'):'messages';var r=await sb.from(tbl).update({text:nx,edited_at:new Date().toISOString()}).eq('id',i);if(!r.error)m.edited_at=new Date().toISOString();if(r.error)throw r.error;toast('Изменено','ok');}catch(e){m.text=old;S.sig='';renderMsgs(false);toast('Не удалось изменить','err');}}
async function delMsg(i){var m=fmsg(i);if(!m||(m.sender!==me()&&!(S.space&&S.space.kind==='channel'&&spPerm('delete'))))return;closeSheet();var idx=S.msgs.indexOf(m),bk=Object.assign({},m);S.msgs.splice(idx,1);S.sig='';renderMsgs(false);
try{var tbl=S.space?(S.space.kind==='group'?'chat_group_messages':'chat_channel_messages'):'messages';var r=await sb.from(tbl).delete().eq('id',i);if(r.error)throw r.error;hap(14);
toast('Удалено','ok',bk.sender===me()?'Вернуть':undefined,bk.sender!==me()?undefined:async function(){try{var row=Object.assign({},bk);delete row.reactions;var ur=await sb.from(tbl).insert([row]);if(ur.error)throw ur.error;S.msgs.splice(idx,0,bk);S.sig='';renderMsgs(false);}catch(e){toast('Не удалось вернуть сообщение','err');}});}
catch(e){S.msgs.splice(idx,0,bk);S.sig='';renderMsgs(false);toast('Не удалось удалить','err');}}
function chatMenu(){if(!S.peer)return;sheet('Чат с @'+S.peer,row('calla',S.peer,'Аудиозвонок','','phone')+row('callv',S.peer,'Видеозвонок','','video')+row('prof',S.peer,'Профиль собеседника','','user')+row('chatpin','',S.pins[pinKey('dm',S.peer)]?'Открепить чат':'Закрепить чат','','pin')+row('clear','','Очистить переписку','Удалит все сообщения у обоих','trash',true));}
async function clearChat(){if(!S.peer)return;var p=S.peer;closeSheet();
var d=await dlg({title:'Очистить переписку?',text:'Все сообщения с @'+p+' будут удалены у обоих. Можно вернуть сразу после.',ok:'Очистить',danger:true});if(!d||!d.ok)return;
var bk=S.msgs.slice(),last=S.last[p],undone=false;S.clearPending=S.clearPending||{};S.clearPending[p]=true;S.msgs=[];S.sig='';renderMsgs(true);delete S.last[p];renderUsers();hap(16);
var timer=setTimeout(async function(){if(undone)return;try{var a=await sb.from('messages').delete().eq('sender',me()).eq('receiver',p);if(a.error)throw a.error;var b=await sb.from('messages').delete().eq('sender',p).eq('receiver',me());if(b.error)throw b.error;}catch(e){toast('Не удалось очистить переписку','err');}finally{delete S.clearPending[p];S.sig='';if(S.peer===p)loadMsgs(true);inbox();}},7400);
toast('Переписка очищена','ok','Вернуть',function(){if(undone)return;undone=true;clearTimeout(timer);delete S.clearPending[p];if(last)S.last[p]=last;if(S.peer===p){S.msgs=bk.slice();S.sig='';renderMsgs(true);}renderUsers();toast('Возвращено','ok');});}
function showTyping(){id('typing').innerHTML='печатает<i></i><i></i><i></i>';id('roomStatus').textContent='печатает…';clearTimeout(S.typT);S.typT=setTimeout(function(){id('typing').innerHTML='';if(S.peer)id('roomStatus').textContent=S.online[S.peer]?'в сети':'не в сети';},2600);}
function notifyTyp(){if(!S.peer||guest())return;var n=Date.now();if(n-S.typAt<1700)return;S.typAt=n;send(S.peer,{k:'typ'});}
async function openUserProfile(username){if(!username)return;if(username===me()){setTab('profile');return;}try{var r=await sb.from('users').select('username,avatar,bio,created_at,music_url,music_title').eq('username',username).maybeSingle();if(r.error||!r.data){toast('Профиль недоступен','warn');return;}var u=r.data,blocked=S.blocked.indexOf(username)>=0;var pc=await sb.from('posts').select('id',{count:'exact',head:true}).eq('author_username',username);var fc=await sb.from('follows').select('id',{count:'exact',head:true}).eq('following',username);await loadFollows();var isF=S.following.indexOf(username)>=0;var vc=await sb.from('videos').select('id',{count:'exact',head:true}).eq('author_username',username);var music=u.music_url?'<div style="padding:12px;border:1px solid var(--line);border-radius:15px;margin:12px 0"><b style="display:block;margin-bottom:8px">♫ '+esc(u.music_title||'Музыка профиля')+'</b><audio controls preload="none" src="'+esc(u.music_url)+'" style="width:100%;height:38px"></audio></div>':'<div class="muted" style="font-size:12px;margin:12px 0">Музыка не добавлена</div>';sheet('Профиль @'+esc(u.username),'<div style="display:flex;gap:13px;align-items:center">'+av(u.username,u.avatar,'a84')+'<div style="min-width:0"><b style="font-size:18px">@'+esc(u.username)+'</b><div class="muted" style="font-size:13px;margin-top:5px">'+esc(u.bio||'Пользователь пока ничего о себе не рассказал.')+'</div><div class="muted" style="font-size:11px;margin-top:5px">В ANONET с '+esc(new Date(u.created_at).toLocaleDateString('ru-RU'))+'</div></div></div><div class="skypill-slot" data-sky="'+esc(u.username)+'"></div><div class="pstats" style="margin:12px 0"><div class="pstat"><b>'+(pc.count||0)+'</b><span>постов</span></div><div class="pstat"><b>'+(vc.count||0)+'</b><span>видео</span></div><div class="pstat"><b id="upFollowers">'+(fc.count||0)+'</b><span>подписчиков</span></div></div>'+music+(guest()?'':'<button class="btn'+(isF?'':' p')+' w" id="upFollow" style="margin-bottom:8px">'+(isF?'Вы подписаны':'Подписаться')+'</button>')+'<button class="btn '+(guest()?'p':'')+' w" id="upChat" '+(blocked?'disabled':'')+'>Написать сообщение</button><button class="btn d w" id="upBlock" style="margin-top:8px">'+(blocked?'Разблокировать':'Заблокировать участника')+'</button>',function(){id('upChat').onclick=function(){closeSheet();openRoom(username);};var fb=id('upFollow');if(fb)fb.onclick=function(){toggleFollow(username,fb);};id('upBlock').onclick=function(){toggleUserBlock(username,!blocked);};});}catch(e){toast('Не удалось загрузить профиль','err');}}
async function loadProfile(){var u=S.user||{username:'guest'};id('pName').textContent='@'+u.username;id('pBio').textContent=guest()?'Гостевой режим — только просмотр.':(u.bio||'Твоя сеть. Твои правила.');
avp(id('pAv'),u.username,u.avatar);id('pWarn').innerHTML=(!guest()&&u.anon)?'<div class="warn">⚠ Анонимный аккаунт живёт только в этом браузере. Задай пароль в «Редактировать», чтобы входить с других устройств.</div>':'';
id('pEdit').style.display=guest()?'none':'';var l=id('pList');
if(guest()){['stPosts','stVideos','stLikes','stFollowers'].forEach(function(k){id(k).textContent='0';});l.innerHTML='<div class="empty">'+ic('user')+'<b>Это гостевой профиль</b>Создай аккаунт, чтобы публиковать и звонить.<div style="margin-top:14px"><button class="btn sm p" data-act="guestregister">Создать аккаунт</button></div></div>';return;}
l.innerHTML=skel(3,40);
try{var p=await sb.from('posts').select('*').eq('author_username',me()).order('created_at',{ascending:false}).limit(60);S.my=p.data||[];var lk=0;S.my.forEach(function(x){lk+=(x.likes||0);});
var v=await sb.from('videos').select('*').eq('author_username',me()).order('created_at',{ascending:false}).limit(60);S.myv=v.data||[];
id('stPosts').textContent=S.my.length;id('stVideos').textContent=S.myv.length;id('stLikes').textContent=lk;try{var fq=await sb.from('follows').select('id',{count:'exact',head:true}).eq('following',me());if(!fq.error)id('stFollowers').textContent=fq.count||0;}catch(fe){}try{var mu=await sb.from('users').select('music_url,music_title').eq('id',S.user.id).maybeSingle();if(!mu.error&&mu.data){S.user.music_url=mu.data.music_url||'';S.user.music_title=mu.data.music_title||'';}}catch(me){ }renderProfile();renderProfileMusic();}
catch(e){l.innerHTML='<div class="empty"><b>Не удалось загрузить</b>Проверь соединение.</div>';}}
function renderProfile(){var l=id('pList');qa('.ptabs button').forEach(function(b){b.classList.toggle('on',b.dataset.pt===S.pt);});
if(S.pt==='posts'){if(!S.my.length){l.innerHTML='<div class="empty">'+ic('home')+'<b>Пока нет постов</b>Нажми ＋ на вкладке «Лента».</div>';return;}
l.innerHTML=S.my.map(function(x){return '<div class="myp reveal"><div class="bd"><div class="mt">'+ic('clock','s')+esc(ago(x.created_at))+(x.repost_from?' · репост':'')+'<span style="margin-left:auto;display:flex;gap:5px;align-items:center">'+ic('heart','s')+(x.likes||0)+'</span></div>'+(x.content?'<div class="tx" data-act="open" data-id="'+esc(x.id)+'">'+linkify(x.content)+'</div>':'<div class="muted" style="font-size:12.5px">Изображение</div>')+'</div>'+(x.image?'<img class="th" src="'+esc(x.image)+'" loading="lazy" alt="" data-act="zoom" data-id="'+esc(x.id)+'">':'')+'<button class="ico" data-act="delpost" data-id="'+esc(x.id)+'" style="color:var(--red);width:36px">'+ic('trash','s')+'</button></div>';}).join('');}
else{if(!S.myv.length){l.innerHTML='<div class="empty">'+ic('film')+'<b>Пока нет видео</b>Нажми ＋ на вкладке net.moments.</div>';return;}
l.innerHTML='<div style="display:grid;grid-template-columns:repeat(2,1fr);gap:8px;padding:10px 12px">'+S.myv.map(function(v){return '<div class="vg" data-act="vopen" data-id="'+esc(v.id)+'">'+(v.thumb?'<img class="th" src="'+esc(v.thumb)+'" loading="lazy" alt="">':'<div class="th"></div>')+'<span class="dur">'+dur(v.duration)+(isLong(v)?' · long':'')+'</span><div class="m"><b>'+esc(v.title||'Без названия')+'</b><span>'+ic('heart','s')+num(v.likes)+' · '+num(v.views)+'</span></div></div>';}).join('')+'</div>';}
reveal(l);}
function renderProfileMusic(){var b=id('pMusic');if(!b||guest())return;var u=S.user.music_url||'';if(!u){b.innerHTML='<button class="btn sm w" id="musicAdd" style="justify-content:flex-start"><span style="font-size:18px">♫</span>Добавить музыку в профиль</button>';}else{b.innerHTML='<div style="padding:12px;border:1px solid var(--line);border-radius:15px;background:var(--m3-surface-container)"><div style="display:flex;align-items:center;gap:8px;margin-bottom:8px"><span style="font-size:18px;color:var(--cyan)">♫</span><b style="flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">'+esc(S.user.music_title||'Моя музыка')+'</b><button class="ico" id="musicEdit" aria-label="Заменить">'+ic('edit','s')+'</button><button class="ico" id="musicDel" aria-label="Удалить">'+ic('trash','s')+'</button></div><audio controls preload="none" src="'+esc(u)+'" style="width:100%;height:38px"></audio></div>';}var a=id('musicAdd'),e=id('musicEdit'),d=id('musicDel');if(a)a.onclick=editMusic;if(e)e.onclick=editMusic;if(d)d.onclick=deleteMusic;}
function editMusic(){if(!need())return;sheet('Музыка профиля','<input id="musicFile" type="file" accept="audio/*" class="fld" style="margin-bottom:10px"><input id="musicTitle" class="fld" maxlength="80" placeholder="Название трека" style="margin-bottom:12px"><button id="musicSave" class="btn p w">Загрузить музыку</button><div class="muted" style="font-size:11px;margin-top:8px">Поддерживаются аудиофайлы, например MP3, OGG и WebM</div>',function(){id('musicSave').onclick=async function(){var f=id('musicFile').files[0];if(!f){toast('Выбери аудиофайл','warn');return;}if(f.type.indexOf('audio/')!==0){toast('Это не аудиофайл','warn');return;}if(f.size>15*1024*1024){toast('Максимальный размер — 15 МБ','warn');return;}var b=this;b.disabled=true;b.textContent='Загружаем…';var url=await toStorage(f,'music');if(!url){b.disabled=false;b.textContent='Загрузить музыку';return;}var title=id('musicTitle').value.trim()||f.name.split('.').slice(0,-1).join('.')||f.name;try{var r=await sb.from('users').update({music_url:url,music_title:title}).eq('id',S.user.id);if(r.error)throw r.error;S.user.music_url=url;S.user.music_title=title;save();closeSheet();renderProfileMusic();toast('Музыка добавлена в профиль','ok');}catch(e){toast('Не удалось сохранить. Нужна миграция music_url/music_title в users.','err');b.disabled=false;b.textContent='Загрузить музыку';}};});}
async function deleteMusic(){var d=await dlg({title:'Убрать музыку?',text:'Плеер исчезнет из профиля.',ok:'Убрать',danger:true});if(!d||!d.ok)return;try{var r=await sb.from('users').update({music_url:null,music_title:null}).eq('id',S.user.id);if(r.error)throw r.error;S.user.music_url='';S.user.music_title='';save();renderProfileMusic();toast('Музыка убрана','ok');}catch(e){toast('Не удалось убрать музыку','err');}}
function editProfile(force){if(!force&&!need())return;sheet('Редактировать профиль','<div style="display:flex;gap:9px;margin-bottom:13px;flex-wrap:wrap"><label class="btn sm" style="cursor:pointer">'+ic('image','s')+'Аватар<input type="file" id="eAv" accept="image/*" style="display:none"></label><button class="btn sm" id="eAvDel">Убрать</button></div><input id="eName" class="fld" placeholder="Никнейм" value="'+esc(me())+'" style="margin-bottom:9px"><input id="eBio" class="fld" placeholder="О себе" maxlength="160" value="'+esc(S.user.bio||'')+'" style="margin-bottom:9px"><input id="ePass" class="fld" type="password" placeholder="Новый пароль (не менее 8 символов)" autocomplete="new-password" style="margin-bottom:13px"><button class="btn p w" id="eSave">Сохранить</button>',
function(){id('eAv').onchange=async function(e){var f=e.target.files&&e.target.files[0];if(!f)return;try{var a=await img(f,280,.82);var r=await sb.from('users').update({avatar:a}).eq('id',S.user.id);if(r.error)throw r.error;S.user.avatar=a;save();paintMe();avp(id('pAv'),me(),a);toast('Аватар обновлён','ok');}catch(x){toast('Не удалось','err');}e.target.value='';};
id('eAvDel').onclick=async function(){try{await sb.from('users').update({avatar:''}).eq('id',S.user.id);S.user.avatar='';save();paintMe();avp(id('pAv'),me(),'');toast('Аватар убран','ok');}catch(e){toast('Не удалось','err');}};id('eSave').onclick=saveProfile;});}
async function cascade(o,n){var t=[sb.from('posts').update({author_username:n}).eq('author_username',o),sb.from('posts').update({repost_from:n}).eq('repost_from',o),sb.from('comments').update({author_username:n}).eq('author_username',o),sb.from('messages').update({sender:n}).eq('sender',o),sb.from('messages').update({receiver:n}).eq('receiver',o),sb.from('post_likes').update({username:n}).eq('username',o),sb.from('post_reposts').update({username:n}).eq('username',o),sb.from('videos').update({author_username:n}).eq('author_username',o),sb.from('video_likes').update({username:n}).eq('username',o),sb.from('stories').update({author_username:n}).eq('author_username',o)];for(var i=0;i<t.length;i++){try{await t[i];}catch(e){}}}
async function saveProfile(){var nn=id('eName').value.trim().replace(/^@/,''),nb=id('eBio').value.trim(),np=id('ePass').value,old=me();
if(nn&&nn!==old){toast('Смена ника временно отключена: сначала нужна атомарная миграция связанных записей. Это защищает от потери связей в публикациях, сообщениях и видео.','warn',null,null,7000);return;}
if(np&&np.length<8){toast('Новый пароль должен быть не короче 8 символов','warn');return;}
if(S.mustChangePassword&&!np){toast('Для продолжения обязательно задай новый пароль','warn');return;}
var b=id('eSave');b.disabled=true;b.textContent='Сохраняем…';
try{if(np){var passUpdate=await sb.auth.updateUser({password:np});if(passUpdate.error)throw passUpdate.error;S.mustChangePassword=false;localStorage.removeItem('an_must_change_password');}
var r=await sb.from('users').update({bio:nb}).eq('id',S.user.id);if(r.error)throw r.error;S.user.bio=nb;save();closeSheet();Snd.ok();hap(14);toast(np?'Пароль и профиль сохранены':'Профиль сохранён','ok');loadProfile();}
catch(e){toast('Не удалось сохранить изменения','err');b.disabled=false;b.textContent='Сохранить';}}
function settings(){sheet('Настройки','<div style="padding:8px 12px 4px"><div style="display:block;font-size:12px;color:var(--muted);margin-bottom:8px">Тема</div><div class="seg" id="modeSeg" role="group" aria-label="Тема оформления"><button type="button" data-mode="auto">Система</button><button type="button" data-mode="light">Светлая</button><button type="button" data-mode="dark">Тёмная</button></div></div><div style="padding:8px 12px 12px"><label for="themeChoice" style="display:block;font-size:12px;color:var(--muted);margin-bottom:7px">Цветовая схема</label><select id="themeChoice" class="fld"><option value="classic">Классическая</option><option value="ocean">Океан</option><option value="rose">Розовая</option><option value="emerald">Изумрудная</option><option value="mono">Монохромная</option></select></div><button class="row" data-act="swsound">'+ic(S.sound?'spk':'mute')+'<span style="flex:1">Звуки интерфейса<small>Отправка, лайки, звонки</small></span><span class="sw'+(S.sound?' on':'')+'"></span></button><button class="row" data-act="swhap">'+ic('switch')+'<span style="flex:1">Вибрация<small>Отклик на действия</small></span><span class="sw'+(S.hap?' on':'')+'"></span></button><div style="height:1px;background:var(--soft);margin:8px 0"></div><div style="font-size:11px;letter-spacing:1px;color:var(--dim);font-weight:800;margin:6px 0 8px">ЗВОНКИ</div><select id="nMode" class="fld" style="margin-bottom:9px"><option value="auto">Авто: P2P → через сервер</option><option value="relay">Сразу через сервер Supabase</option><option value="p2p">Только напрямую (P2P)</option></select><select id="nQual" class="fld" style="margin-bottom:9px"><option value="eco">Видео: экономное</option><option value="normal">Видео: обычное</option><option value="high">Видео: чёткое</option></select><div style="display:flex;gap:8px;margin-bottom:9px"><button class="btn sm" id="nPerm" style="flex:1">Проверить камеру</button><button class="btn sm" id="nTest" style="flex:1">Проверить сеть</button></div><button class="btn sm w" id="nAdvToggle" style="margin-bottom:9px">Свой TURN-сервер</button><div id="nAdv" style="display:none"><input id="nApi" class="fld" placeholder="Metered API URL" style="margin-bottom:8px"><input id="nUrl" class="fld" placeholder="turn:host:3478" style="margin-bottom:8px"><div class="g2" style="margin-bottom:8px"><input id="nUser" class="fld" placeholder="Логин"><input id="nPass" class="fld" placeholder="Пароль"></div></div><button class="btn p w" id="nSave" style="margin-bottom:6px">Сохранить настройки</button><div class="res" id="nRes"></div><div style="height:1px;background:var(--soft);margin:12px 0"></div>'+row('about','','О проекте','anon.net · один файл · Supabase','shield')+row('logout','','Выйти из аккаунта','','out',true),
function(){id('themeChoice').value=localStorage.getItem('an_theme')||'classic';var cm=localStorage.getItem('an_mode')||'auto';qa('#modeSeg button').forEach(function(b){b.classList.toggle('on',b.dataset.mode===cm);b.onclick=function(){window.__setMode(b.dataset.mode);qa('#modeSeg button').forEach(function(x){x.classList.toggle('on',x===b);});hap();};});id('themeChoice').onchange=function(){applyTheme(this.value);try{localStorage.setItem('an_theme',this.value);}catch(e){};};id('nMode').value=S.call.mode;id('nQual').value=S.call.q;id('nApi').value=S.net.api||'';id('nUrl').value=S.net.url||'';id('nUser').value=S.net.user||'';id('nPass').value=S.net.pass||'';
id('nAdvToggle').onclick=function(){var a=id('nAdv');a.style.display=a.style.display==='none'?'block':'none';};
id('nSave').onclick=function(){S.call.mode=id('nMode').value;S.call.q=id('nQual').value;id('cqSel').value=S.call.q;S.net={api:id('nApi').value.trim(),url:id('nUrl').value.trim(),user:id('nUser').value.trim(),pass:id('nPass').value.trim()};try{localStorage.setItem('an_call',JSON.stringify(S.call));localStorage.setItem('an_net',JSON.stringify(S.net));}catch(e){}S.ice=null;toast('Настройки сохранены','ok');};
id('nPerm').onclick=testPerm;id('nTest').onclick=testNet;});}
function applyTheme(t){var allowed=['classic','ocean','rose','emerald','mono'];document.documentElement.dataset.theme=allowed.indexOf(t)>=0&&t!=='classic'?t:'';if(window.__refreshThemeColor)window.__refreshThemeColor();}
function loadCfg(){applyTheme(localStorage.getItem('an_theme')||'classic');try{var a=JSON.parse(localStorage.getItem('an_net')||'null');if(a)S.net=Object.assign(S.net,a);var b=JSON.parse(localStorage.getItem('an_call')||'null');if(b)S.call=Object.assign(S.call,b);}catch(e){}id('cqSel').value=S.call.q;}
function report(ls){var b=id('nRes');if(!b)return;b.classList.add('on');b.innerHTML=ls.map(function(x){return '<span class="'+(x.c||'')+'">'+esc(x.t)+'</span>';}).join('\n');}
async function testPerm(){try{var s=await navigator.mediaDevices.getUserMedia({audio:true,video:true});var a=s.getAudioTracks().length,v=s.getVideoTracks().length;s.getTracks().forEach(function(t){t.stop();});report([{t:'✔ Микрофон: '+a,c:'ok'},{t:'✔ Камера: '+v,c:'ok'}]);}
catch(e){try{var s2=await navigator.mediaDevices.getUserMedia({audio:true});s2.getTracks().forEach(function(t){t.stop();});report([{t:'✔ Микрофон работает',c:'ok'},{t:'✕ Камера недоступна',c:'wr'}]);}catch(e2){report([{t:'✕ Доступ запрещён. Разреши в настройках сайта.',c:'bad'}]);}}}
async function relayCreds(){if(!window.crypto||!crypto.subtle)return null;try{var u=(Math.floor(Date.now()/1000)+86400)+':anonmoments',e=new TextEncoder();var k=await crypto.subtle.importKey('raw',e.encode('openrelayprojectsecret'),{name:'HMAC',hash:'SHA-1'},false,['sign']);var s=await crypto.subtle.sign('HMAC',k,e.encode(u)),b=new Uint8Array(s),str='',i;for(i=0;i<b.length;i++)str+=String.fromCharCode(b[i]);return {u:u,c:btoa(str)};}catch(x){return null;}}
async function buildIce(){if(S.ice&&Date.now()-S.iceAt<600000)return S.ice;var st=[{urls:['stun:stun.l.google.com:19302','stun:stun1.l.google.com:19302']}],l=st.slice();
if(S.net.api){try{var r=await fetch(S.net.api,{cache:'no-store'});if(r.ok){var a=await r.json();if(Array.isArray(a)&&a.length){S.ice=a.concat(st);S.iceAt=Date.now();return S.ice;}}}catch(e){}}
if(S.net.url){l.push({urls:S.net.url,username:S.net.user,credential:S.net.pass});S.ice=l;S.iceAt=Date.now();return l;}
var c=await relayCreds();if(c){l.push({urls:'turn:staticauth.openrelay.metered.ca:80?transport=udp',username:c.u,credential:c.c});l.push({urls:'turns:staticauth.openrelay.metered.ca:443?transport=tcp',username:c.u,credential:c.c});}
S.ice=l;S.iceAt=Date.now();return l;}
async function testNet(){report([{t:'Собираем ICE (7 сек)…'}]);var h=false,s=false,r=false,pc=null;
try{var ice=await buildIce();pc=new RTCPeerConnection({iceServers:ice});pc.onicecandidate=function(e){if(!e.candidate||!e.candidate.candidate)return;var c=e.candidate.candidate;if(c.indexOf(' typ host')>=0)h=true;if(c.indexOf(' typ srflx')>=0)s=true;if(c.indexOf(' typ relay')>=0)r=true;};
pc.createDataChannel('p');var o=await pc.createOffer();await pc.setLocalDescription(o);await new Promise(function(x){setTimeout(x,7000);});
report([{t:(h?'✔':'✕')+' Локальные кандидаты',c:h?'ok':'bad'},{t:(s?'✔':'✕')+' STUN',c:s?'ok':'wr'},{t:(r?'✔':'✕')+' TURN',c:r?'ok':'wr'},{t:r?'P2P пройдёт почти везде.':'TURN нет — звонок пойдёт через сервер Supabase.',c:r?'ok':'wr'}]);}
catch(e){report([{t:'Ошибка: '+(e.message||e),c:'bad'}]);}if(pc){try{pc.close();}catch(e){}}}
function b64(a){var b=new Uint8Array(a.buffer),s='',K=8192,i;for(i=0;i<b.length;i+=K)s+=String.fromCharCode.apply(null,b.subarray(i,i+K));return btoa(s);}
var Relay={on:false,ctx:null,src:null,proc:null,g:null,out:null,acc:[],ratio:3,seq:0,last:-1,next:0,vt:null,cv:null,cx:null,q:QUAL.normal,
start:function(stream,video){this.stop();Snd.init();Snd.res();var c=Snd.ctx;if(!c)return false;this.ctx=c;this.on=true;this.acc=[];this.seq=0;this.last=-1;this.next=0;this.ratio=c.sampleRate/16000;this.q=QUAL[S.call.q]||QUAL.normal;
try{this.out=c.createGain();this.out.gain.value=C.spk?1:0;this.out.connect(c.destination);this.src=c.createMediaStreamSource(stream);this.proc=c.createScriptProcessor(4096,1,1);this.g=c.createGain();this.g.gain.value=0;this.src.connect(this.proc);this.proc.connect(this.g);this.g.connect(c.destination);}catch(e){return false;}
var s=this,need=Math.round(this.ratio*4000);this.proc.onaudioprocess=function(e){if(!s.on||!C.peer)return;var f=e.inputBuffer.getChannelData(0),i;for(i=0;i<f.length;i++)s.acc.push(f[i]);
while(s.acc.length>=need){var o=new Int16Array(4000),k,j;for(k=0;k<4000;k++){var a=Math.floor(k*s.ratio),b=Math.floor((k+1)*s.ratio),sum=0,n=0;for(j=a;j<b&&j<need;j++){sum+=s.acc[j];n++;}var v=n?sum/n:0;if(v>1)v=1;if(v<-1)v=-1;o[k]=v<0?v*32768:v*32767;}s.acc.splice(0,need);send(C.peer,{k:'ra',s:s.seq++,d:b64(o)});}};
if(video){this.cv=document.createElement('canvas');this.cv.width=this.q.w;this.cv.height=this.q.h;this.cx=this.cv.getContext('2d');this.loop();}return true;},
loop:function(){var s=this;if(this.vt)clearInterval(this.vt);this.vt=setInterval(function(){var lv=id('localVideo');if(!s.on||!C.peer||!lv.videoWidth)return;try{s.cx.drawImage(lv,0,0,s.cv.width,s.cv.height);send(C.peer,{k:'rf',d:s.cv.toDataURL('image/jpeg',s.q.q)});}catch(e){}},Math.round(1000/this.q.fps));},
setQ:function(k){this.q=QUAL[k]||QUAL.normal;if(this.cv){this.cv.width=this.q.w;this.cv.height=this.q.h;if(this.on&&C.video)this.loop();}},
vol:function(v){if(this.out)this.out.gain.value=v?1:0;},
play:function(d,sq){if(!this.ctx||!this.on)return;if(typeof sq==='number'){if(sq<=this.last)return;this.last=sq;}
try{var bin=atob(d),n=bin.length>>1;if(n<1)return;var buf=this.ctx.createBuffer(1,n,16000),ch=buf.getChannelData(0),i;for(i=0;i<n;i++){var v=bin.charCodeAt(i*2)|(bin.charCodeAt(i*2+1)<<8);if(v>32767)v-=65536;ch[i]=v/32768;}
var s=this.ctx.createBufferSource();s.buffer=buf;s.connect(this.out);var t=this.ctx.currentTime;if(this.next<t+.05)this.next=t+.15;if(this.next>t+1.5)this.next=t+.15;s.start(this.next);this.next+=buf.duration;}catch(e){}},
stop:function(){this.on=false;if(this.vt){clearInterval(this.vt);this.vt=null;}try{if(this.proc){this.proc.onaudioprocess=null;this.proc.disconnect();}}catch(e){}try{if(this.g)this.g.disconnect();}catch(e){}try{if(this.src)this.src.disconnect();}catch(e){}try{if(this.out)this.out.disconnect();}catch(e){}this.proc=null;this.g=null;this.src=null;this.out=null;this.acc=[];this.next=0;this.last=-1;}};
function cstat(t){id('callStatus').textContent=t;}
function permHelp(){dlg({title:'Как разрешить доступ',text:'1. Нажми значок замка слева от адреса сайта.\n2. Включи «Микрофон» и «Камера».\n3. Вернись и нажми звонок снова.\n\nAndroid: если система просит закрыть наложенные окна — отключи приложения с плавающими окнами.',ok:'Понятно',hideCancel:true});}
async function preflight(v){if(!navigator.mediaDevices||!navigator.mediaDevices.getUserMedia){toast('Браузер не поддерживает звонки','err');return false;}
try{C.local=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true,autoGainControl:true},video:v?{facingMode:C.face,width:{ideal:1280},height:{ideal:720}}:false});C.mic=true;C.cam=true;return true;}
catch(e){if(v){try{C.local=await navigator.mediaDevices.getUserMedia({audio:true});C.video=false;toast('Камера недоступна — звонок без видео','warn');return true;}catch(e2){e=e2;}}
var n=(e&&e.name)||'';if(n==='NotAllowedError'||n==='SecurityError')toast('Нет доступа к микрофону','err','Как разрешить',permHelp);else if(n==='NotReadableError')toast('Устройства заняты','err');else toast('Не удалось включить устройства','err');return false;}}
function localPreview(){if(C.video&&C.local){var lv=id('localVideo');lv.srcObject=C.local;var p=lv.play();if(p&&p.catch)p.catch(function(){});}}
function showIn(p,v){var u=null;for(var i=0;i<S.users.length;i++)if(S.users[i].username===p)u=S.users[i];avp(id('inAv'),p,u?u.avatar:'');id('inName').textContent='@'+p;id('inType').textContent=v?'Входящий видеозвонок':'Входящий аудиозвонок';id('incoming').classList.add('on');hap([16,60,16]);}
function hideIn(){id('incoming').classList.remove('on');}
function resetCall(){try{if(C.pc){C.pc.ontrack=null;C.pc.onicecandidate=null;C.pc.onconnectionstatechange=null;C.pc.close();}}catch(e){}try{if(C.local)C.local.getTracks().forEach(function(t){t.stop();});}catch(e){}C.pc=null;C.local=null;C.fb=null;C.peer=null;C.offer=null;C.inIce=[];C.outIce=[];C.can=false;C.state='idle';C.t0=0;C.inc=false;C.relayWait=false;C.mode='p2p';C.caller=false;C.rs=0;C.mic=true;C.cam=true;clearTimeout(C.dc);}
function callUI(p,v){id('call').classList.add('on');id('callName').textContent='@'+p;id('callMode').textContent=C.mode==='relay'?'🛰 Через сервер':'⚡ P2P';
var u=null;for(var i=0;i<S.users.length;i++)if(S.users[i].username===p)u=S.users[i];avp(id('callAv'),p,u?u.avatar:'');id('callAv').classList.add('ring');
id('callGrid').classList.toggle('on',!!v);id('callGrid').classList.toggle('snd',!v);id('remoteVideo').style.display=C.mode==='relay'?'none':'block';id('relayImg').style.display=(C.mode==='relay'&&v)?'block':'none';
id('cCam').style.display=v?'':'none';id('cSwitch').style.display=v?'':'none';id('cqRow').classList.toggle('on',C.mode==='relay'&&v);id('callTimer').textContent='';
['cMic','cCam','cSpk'].forEach(function(k){id(k).classList.remove('off');});id('cMic').innerHTML=ic('mic','l');id('cCam').innerHTML=ic('video','l');id('cSpk').innerHTML=ic('spk','l');cstat('Соединяем…');}
function attachRemote(st){var v=id('remoteVideo'),a=id('remoteAudio');try{v.srcObject=st;}catch(e){}try{a.srcObject=st;}catch(e){}
a.muted=true;v.muted=!C.spk;var p2=a.play();if(p2&&p2.catch)p2.catch(function(){});var p1=v.play();if(p1&&p1.catch)p1.catch(function(){C.blocked=true;callAudioRetry();});}
var SILENT_WAV='data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAIA+AAACABAAZGF0YQAAAAA=';
function callAudioUnlock(){try{var a=id('remoteAudio');if(!a||a.srcObject)return;a.muted=false;a.src=SILENT_WAV;var p=a.play();if(p&&p.catch)p.catch(function(){});}catch(e){}}
function callAudioRetry(){if(C.retryOn)return;C.retryOn=true;toast('Коснись экрана, чтобы включить звук','warn');
var go=function(){var a=id('remoteAudio'),v=id('remoteVideo');if(C.peer&&C.mode==='p2p'){v.muted=!C.spk;var x=v.play();if(x&&x.catch)x.catch(function(){});}C.retryOn=false;C.blocked=false;['pointerdown','touchstart','keydown'].forEach(function(ev){document.removeEventListener(ev,go,true);});};
['pointerdown','touchstart','keydown'].forEach(function(ev){document.addEventListener(ev,go,true);});}
function makePC(ice){var pc=new RTCPeerConnection({iceServers:ice,iceCandidatePoolSize:4});C.pc=pc;C.inIce=C.inIce||[];C.outIce=[];C.can=false;C.fb=null;C.rs=0;
pc.ontrack=function(e){var st=e.streams&&e.streams[0]?e.streams[0]:null;if(!st){if(!C.fb)C.fb=new MediaStream();C.fb.addTrack(e.track);st=C.fb;}if(C.mode==='p2p')attachRemote(st);};
pc.onicecandidate=function(e){if(!e.candidate)return;var c=e.candidate.toJSON?e.candidate.toJSON():e.candidate;if(C.can&&C.peer)send(C.peer,{k:'ice',c:c});else C.outIce.push(c);};
pc.onconnectionstatechange=function(){if(!C.pc||C.mode!=='p2p')return;var s=pc.connectionState;
if(s==='connected'){C.rs=0;clearTimeout(C.dc);C.state='active';Snd.stopRing();Snd.ok();clearTimeout(C.p2p);clearTimeout(C.ring);id('callAv').classList.remove('ring');cstat('На связи · прямое соединение');id('callMode').textContent='⚡ P2P';if(!C.t0){C.t0=Date.now();tick();}}
else if(s==='disconnected'){cstat('Восстанавливаем…');clearTimeout(C.dc);C.dc=setTimeout(function(){if(C.pc===pc&&pc.connectionState!=='connected')callRestart(pc);},3500);}else if(s==='failed')callRestart(pc);};return pc;}
function callGiveUp(){if(S.call.mode==='p2p'){cstat('Прямое соединение не удалось');setTimeout(function(){endCall(true);},2600);}else toRelay(true);}
function callRestart(pc){if(C.pc!==pc||C.mode!=='p2p'||!C.peer)return;if(C.rs){if(pc.connectionState==='failed')callGiveUp();return;}C.rs=1;var gen=C.rsg=(C.rsg||0)+1;cstat('Восстанавливаем…');if(C.caller){(async function(){try{var o=await pc.createOffer({iceRestart:true});await pc.setLocalDescription(o);await send(C.peer,{k:'offer',restart:true,sdp:pc.localDescription,video:C.video});}catch(e){}})();}setTimeout(function(){if(C.pc===pc&&C.rsg===gen&&pc.connectionState!=='connected')callGiveUp();},10000);}
function callFail(t){cstat(t||'Не удалось дозвониться');Snd.stopRing();clearTimeout(C.ring);setTimeout(function(){if(C.state==='call')endCall(true);},2200);}
async function relayRing(){C.mode='p2p';C.pc=null;var ok=await send(C.peer,{k:'offer',relay:true,video:C.video});if(!ok){callFail('Нет связи с сервером — попробуй ещё раз');return;}cstat('Вызов… ждём ответа');Snd.ring('out');clearTimeout(C.ring);C.ring=setTimeout(function(){if(C.state==='call'){toast('Абонент не ответил','warn');endCall(true);}},45000);}
async function flush(){C.can=true;var l=C.outIce.slice();C.outIce=[];for(var i=0;i<l.length;i++)if(C.peer)await send(C.peer,{k:'ice',c:l[i]});}
async function drain(){var l=C.inIce.slice();C.inIce=[];for(var i=0;i<l.length;i++){try{await C.pc.addIceCandidate(new RTCIceCandidate(l[i]));}catch(e){}}}
function tick(){clearInterval(C.tick);C.tick=setInterval(function(){if(!C.t0)return;var s=Math.floor((Date.now()-C.t0)/1000);id('callTimer').textContent=String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0');},500);}
async function toRelay(notify){if(C.mode==='relay'||!C.peer)return;C.mode='relay';clearTimeout(C.p2p);clearTimeout(C.ring);if(notify)await send(C.peer,{k:'relay',video:C.video});
try{if(C.pc){C.pc.ontrack=null;C.pc.onicecandidate=null;C.pc.onconnectionstatechange=null;C.pc.close();}}catch(e){}C.pc=null;
if(!C.local){if(!await preflight(C.video)){cstat('Нет доступа к микрофону');setTimeout(function(){endCall(true);},1200);return;}}
if(!Relay.start(C.local,C.video)){cstat('Аудиодвижок недоступен');return;}
id('remoteVideo').style.display='none';id('relayImg').style.display=C.video?'block':'none';id('callGrid').classList.toggle('on',C.video);id('cqRow').classList.toggle('on',C.video);id('callMode').textContent='🛰 Через сервер';id('cRelay').style.display='none';localPreview();
C.state='active';if(!C.t0){C.t0=Date.now();tick();}Snd.stopRing();Snd.ok();id('callAv').classList.remove('ring');cstat('На связи · через сервер Supabase');}
async function startCall(v){if(!need())return;if(G.state!=='idle'){toast('Сначала выйди из группового звонка','warn');return;}if(!S.peer){toast('Открой чат, чтобы позвонить','warn');return;}if(C.peer){toast('Звонок уже идёт','warn');return;}
callAudioUnlock();C.peer=S.peer;C.video=!!v;C.inc=false;C.caller=true;C.state='call';C.t0=0;C.relayWait=false;C.mode=S.call.mode==='relay'?'relay':'p2p';C.spk=true;toast('Запрашиваем устройства…','info');
if(!await preflight(C.video)){C.peer=null;C.state='idle';return;}id('cRelay').style.display=S.call.mode==='p2p'?'none':'';callUI(C.peer,C.video);localPreview();
if(C.mode==='relay'){await relayRing();return;}
try{var ice=await buildIce();makePC(ice);C.local.getTracks().forEach(function(t){C.pc.addTrack(t,C.local);});var o=await C.pc.createOffer({offerToReceiveAudio:true,offerToReceiveVideo:C.video});await C.pc.setLocalDescription(o);
var ok=await send(C.peer,{k:'offer',sdp:C.pc.localDescription,video:C.video});await flush();if(!ok){callFail('Нет связи с сервером — попробуй ещё раз');return;}cstat('Вызов… ждём ответа');Snd.ring('out');
clearTimeout(C.ring);C.ring=setTimeout(function(){if(C.state==='call'){toast('Абонент не ответил','warn');endCall(true);}},45000);}
catch(e){if(C.state!=='call')return;try{if(C.pc)C.pc.close();}catch(x){}if(S.call.mode!=='p2p')await relayRing();else callFail();}}
function onOffer(p){if(guest())return;if(G.state!=='idle'){send(p.from,{k:'busy'});return;}if(C.peer&&C.peer!==p.from){send(p.from,{k:'busy'});return;}
if(C.peer===p.from&&C.pc&&p.restart&&C.mode==='p2p'){(async function(){try{await C.pc.setRemoteDescription(new RTCSessionDescription(p.sdp));await drain();var a=await C.pc.createAnswer();await C.pc.setLocalDescription(a);await send(C.peer,{k:'ans',sdp:C.pc.localDescription});}catch(e){}})();return;}
if(C.peer===p.from&&C.state==='ring'&&!p.restart){C.offer=p.sdp||'relay';C.video=!!p.video;C.inIce=[];C.mode=p.relay||S.call.mode==='relay'?'relay':'p2p';return;}
var glare=false;if(C.peer===p.from&&C.state==='call'&&C.caller&&!p.restart){if(me()<p.from)return;glare=true;Snd.stopRing();clearTimeout(C.ring);clearTimeout(C.p2p);try{if(C.pc){C.pc.ontrack=null;C.pc.onicecandidate=null;C.pc.onconnectionstatechange=null;C.pc.close();}}catch(e){}try{if(C.local)C.local.getTracks().forEach(function(t){t.stop();});}catch(e){}C.pc=null;C.local=null;C.peer=null;C.state='idle';}
if(C.peer){send(p.from,{k:'busy'});return;}
C.peer=p.from;C.video=!!p.video;C.inc=true;C.caller=false;C.offer=p.sdp||'relay';C.inIce=[];C.outIce=[];C.can=false;C.state='ring';C.t0=0;C.relayWait=false;C.mode=p.relay||S.call.mode==='relay'?'relay':'p2p';C.spk=true;
if(glare){acceptCall();return;}showIn(p.from,C.video);Snd.ring('in');clearTimeout(C.ring);C.ring=setTimeout(function(){if(C.state==='ring'){hideIn();resetCall();Snd.stopRing();toast('Пропущенный от @'+p.from,'warn');}},45000);}
async function acceptCall(){if(!C.peer||!C.offer)return;callAudioUnlock();hideIn();Snd.stopRing();clearTimeout(C.ring);C.inc=false;C.state='connect';var pr0=C.peer;
if(!await preflight(C.video)){if(C.peer===pr0){send(C.peer,{k:'end'});resetCall();}return;}if(C.peer!==pr0||C.state!=='connect'){try{if(C.local&&!C.peer)C.local.getTracks().forEach(function(t){t.stop();});}catch(e){}if(!C.peer)C.local=null;return;}id('cRelay').style.display=S.call.mode==='p2p'?'none':'';callUI(C.peer,C.video);localPreview();
if(C.mode==='relay'||C.relayWait||C.offer==='relay'){C.relayWait=false;C.mode='p2p';await toRelay(true);return;}
try{var ice=await buildIce();makePC(ice);await C.pc.setRemoteDescription(new RTCSessionDescription(C.offer));await drain();C.local.getTracks().forEach(function(t){C.pc.addTrack(t,C.local);});
var a=await C.pc.createAnswer();await C.pc.setLocalDescription(a);await send(C.peer,{k:'ans',sdp:C.pc.localDescription});await flush();cstat('Соединяем медиапотоки…');
if(S.call.mode!=='p2p'){clearTimeout(C.p2p);C.p2p=setTimeout(function(){if(C.state!=='active'&&C.peer)toRelay(true);},9000);}}catch(e){if(S.call.mode!=='p2p')toRelay(true);else endCall(true);}}
function declineCall(){hideIn();Snd.stopRing();clearTimeout(C.ring);if(C.peer)send(C.peer,{k:'end'});resetCall();hap(14);}
async function onAns(p){if(!C.pc||!C.peer||p.from!==C.peer||C.mode!=='p2p')return;try{await C.pc.setRemoteDescription(new RTCSessionDescription(p.sdp));await drain();if(C.state==='call'){C.state='connect';Snd.stopRing();clearTimeout(C.ring);cstat('Соединяем медиапотоки…');if(S.call.mode!=='p2p'){clearTimeout(C.p2p);C.p2p=setTimeout(function(){if(C.state!=='active'&&C.peer)toRelay(true);},9000);}}}catch(e){}}
async function onIce(p){if(!p.c||C.mode!=='p2p')return;if(C.pc&&C.pc.remoteDescription&&C.pc.remoteDescription.type){try{await C.pc.addIceCandidate(new RTCIceCandidate(p.c));}catch(e){}}else C.inIce.push(p.c);}
function endCall(notify){Snd.stopRing();Snd.hang();clearTimeout(C.ring);clearTimeout(C.p2p);clearInterval(C.tick);if(notify&&C.peer)send(C.peer,{k:'end'});hideIn();Relay.stop();
var v=id('remoteVideo'),a=id('remoteAudio'),lv=id('localVideo');try{v.srcObject=null;a.srcObject=null;lv.srcObject=null;}catch(e){}v.muted=false;a.muted=false;id('relayImg').removeAttribute('src');id('relayImg').style.display='none';v.style.display='block';
var peer=C.peer;resetCall();id('call').classList.remove('on');id('callTimer').textContent='';id('cqRow').classList.remove('on');if(peer&&peer!==S.peer)drop('anon-sig-'+peer);hap(14);}
async function switchCam(){if(!C.local||!C.video)return;C.face=C.face==='user'?'environment':'user';
try{var st=await navigator.mediaDevices.getUserMedia({video:{facingMode:C.face},audio:false}),tr=st.getVideoTracks()[0];if(!tr)return;if(C.pc){var s=C.pc.getSenders().filter(function(x){return x.track&&x.track.kind==='video';})[0];if(s)await s.replaceTrack(tr);}
var old=C.local.getVideoTracks()[0];if(old){C.local.removeTrack(old);old.stop();}C.local.addTrack(tr);id('localVideo').srcObject=C.local;toast('Камера: '+(C.face==='user'?'фронтальная':'основная'),'info');}
catch(e){C.face=C.face==='user'?'environment':'user';toast('Не удалось переключить','warn');}}
function zoom(src,isVid){if(!src)return;if(isVid){id('lbImg').style.display='none';var v=id('lbVid');v.style.display='block';v.src=src;var p=v.play();if(p&&p.catch)p.catch(function(){});id('lightbox').classList.add('on');}
else{id('lbVid').style.display='none';try{id('lbVid').pause();}catch(e){}id('lbImg').style.display='block';id('lbImg').src=src;id('lightbox').classList.add('on');}}
function unzoom(){id('lightbox').classList.remove('on');id('lbImg').removeAttribute('src');var v=id('lbVid');try{v.pause();}catch(e){}v.removeAttribute('src');v.style.display='none';id('lbImg').style.display='none';}
function ptr(view,fn){var el=document.createElement('div');el.className='ptr';el.innerHTML=ic('refresh');view.insertBefore(el,view.firstChild);var sy=0,on=false,busy=false;
view.addEventListener('touchstart',function(e){if(view.scrollTop<=0&&!busy){sy=e.touches[0].clientY;on=true;}},{passive:true});
view.addEventListener('touchmove',function(e){if(!on)return;var dy=e.touches[0].clientY-sy;if(dy<0){on=false;el.style.height='0px';el.classList.remove('ready');return;}var h=Math.min(74,dy*.5);el.style.height=h+'px';el.classList.toggle('ready',h>50);},{passive:true});
view.addEventListener('touchend',function(){if(!on)return;on=false;var h=parseFloat(el.style.height)||0;if(h>50){busy=true;el.style.height='44px';el.classList.add('spin');hap();Promise.resolve().then(fn).catch(function(){}).then(function(){setTimeout(function(){el.style.height='0px';el.classList.remove('spin','ready');busy=false;},420);});}else{el.style.height='0px';el.classList.remove('ready');}},{passive:true});}
function viewport(){if(!window.visualViewport)return;var vv=window.visualViewport;var f=function(){var kb=Math.max(0,window.innerHeight-vv.height);var root=document.documentElement;if(kb>120){root.style.setProperty('--vh',vv.height+'px');id('app').classList.add('kb');if(S.roomOpen){var m=id('msgs');m.scrollTop=m.scrollHeight;}}else{root.style.removeProperty('--vh');id('app').classList.remove('kb');}};vv.addEventListener('resize',f);vv.addEventListener('scroll',f);f();}
function sheetDrag(){var p=id('sheetPanel'),h=id('sheetHandle'),sy=0,dy=0,on=false;
function down(e){if(!sheetOn)return;on=true;sy=(e.touches?e.touches[0].clientY:e.clientY);dy=0;p.classList.add('drag');}
function move(e){if(!on)return;var y=(e.touches?e.touches[0].clientY:e.clientY);dy=Math.max(0,y-sy);p.style.transform='translateY('+dy+'px)';}
function up(){if(!on)return;on=false;p.classList.remove('drag');if(dy>96){p.style.transform='';closeSheet();}else p.style.transform='';}
h.addEventListener('touchstart',down,{passive:true});h.addEventListener('touchmove',move,{passive:true});h.addEventListener('touchend',up);
h.addEventListener('pointerdown',function(e){if(e.pointerType==='mouse'){down(e);var mm=function(ev){move(ev);},uu=function(){up();removeEventListener('pointermove',mm);removeEventListener('pointerup',uu);};addEventListener('pointermove',mm);addEventListener('pointerup',uu);}});}
function swipeBack(){var el=id('room'),sx=0,sy=0,on=false;el.addEventListener('touchstart',function(e){var t=e.touches[0];if(t.clientX<44){sx=t.clientX;sy=t.clientY;on=true;}},{passive:true});
el.addEventListener('touchend',function(e){if(!on)return;on=false;var t=e.changedTouches[0];if(t.clientX-sx>72&&Math.abs(t.clientY-sy)<60)closeRoom();},{passive:true});
var st=id('story'),ty=0,ton=false;st.addEventListener('touchstart',function(e){ty=e.touches[0].clientY;ton=true;},{passive:true});st.addEventListener('touchend',function(e){if(!ton)return;ton=false;if(e.changedTouches[0].clientY-ty>110)closeStory();},{passive:true});}
function longPress(){var el=id('msgs'),t=null,sx=0,sy=0,el2=null;
el.addEventListener('touchstart',function(e){var m=e.target.closest('[data-msg]');if(!m)return;el2=m;sx=e.touches[0].clientX;sy=e.touches[0].clientY;t=setTimeout(function(){hap(18);msgMenu(el2.dataset.msg);t=null;},480);},{passive:true});
el.addEventListener('touchmove',function(e){if(!t)return;if(Math.abs(e.touches[0].clientX-sx)>12||Math.abs(e.touches[0].clientY-sy)>12){clearTimeout(t);t=null;}},{passive:true});
el.addEventListener('touchend',function(){if(t){clearTimeout(t);t=null;}},{passive:true});
el.addEventListener('contextmenu',function(e){var m=e.target.closest('[data-msg]');if(m){e.preventDefault();msgMenu(m.dataset.msg);}});
el.addEventListener('dblclick',function(e){var m=e.target.closest('[data-msg]');if(m)msgMenu(m.dataset.msg);});}
function autoHide(){['v-feed','v-chats','v-profile'].forEach(function(v){var el=id(v);var l=0;el.addEventListener('scroll',function(){if(!mob()||S.roomOpen)return;var t=el.scrollTop;if(t>l&&t>70)id('topbar').classList.add('hide');else id('topbar').classList.remove('hide');l=t;},{passive:true});});}
function seekBind(){var box=id('vfeed'),act=null;function set(e,bar){var r=bar.getBoundingClientRect();var x=(e.touches?e.touches[0].clientX:e.clientX)-r.left;var k=Math.max(0,Math.min(1,x/r.width));var item=bar.closest('.vitem');var v=item&&item.querySelector('video');if(v&&v.duration){v.currentTime=k*v.duration;var i=bar.querySelector('i');if(i)i.style.width=(k*100)+'%';}}
box.addEventListener('touchstart',function(e){var b=e.target.closest('[data-seek]');if(!b)return;act=b;set(e,b);},{passive:true});box.addEventListener('touchmove',function(e){if(!act)return;set(e,act);},{passive:true});box.addEventListener('touchend',function(){act=null;},{passive:true});
box.addEventListener('pointerdown',function(e){if(e.pointerType!=='mouse')return;var b=e.target.closest('[data-seek]');if(!b)return;act=b;set(e,b);var mm=function(ev){if(act)set(ev,act);},uu=function(){act=null;removeEventListener('pointermove',mm);removeEventListener('pointerup',uu);};addEventListener('pointermove',mm);addEventListener('pointerup',uu);});}
var tapT=null,lastTap=0;
function videoTap(item,e){var v=item.querySelector('video');if(!v)return;var now=Date.now();
if(now-lastTap<300){clearTimeout(tapT);tapT=null;lastTap=0;var r=item.getBoundingClientRect();var x=(e.clientX||r.width/2)-r.left,y=(e.clientY||r.height/2)-r.top;heart(item,x,y);vlike(item.dataset.vid,true);return;}
lastTap=now;tapT=setTimeout(function(){tapT=null;if(v.paused){v.muted=S.vmute;var p=v.play();if(p&&p.catch)p.catch(function(){});item.classList.remove('paused');countView(item.dataset.vid);}else{v.pause();item.classList.add('paused');}hap();},270);}
function bind(){
qa('.atab').forEach(function(t){t.onclick=function(){qa('.atab').forEach(function(x){x.classList.remove('on');});t.classList.add('on');amode=t.dataset.m;id('authUser').dispatchEvent(new Event('input'));id('authGo').textContent=amode==='login'?'Войти':'Создать аккаунт';id('authEmail').style.display=amode==='reg'?'block':'none';id('authEmail').required=amode==='reg';id('authPass').autocomplete=amode==='reg'?'new-password':'current-password';aerr('');};});
id('authAnon').onclick=anon;id('authGo').onclick=login;id('authReset').onclick=resetAdminPassword;id('authGuest').onclick=asGuest;id('authPass').onkeydown=function(e){if(e.key==='Enter')login();};id('authUser').addEventListener('input',function(){var admin=this.value.trim().replace(/^@/,'').toLowerCase()==='newwinterxultra';if(amode==='reg'&&admin){id('authEmail').placeholder='Настоящий email администратора';id('authEmail').required=true;id('authPass').placeholder='Текущий пароль старого аккаунта';}else{id('authEmail').placeholder='Email (обязательно)';id('authEmail').required=amode==='reg';id('authPass').placeholder=amode==='reg'?'Пароль (минимум 8 символов)':'Пароль';}});id('adRefresh').onclick=loadAdmin;
qa('[data-go]').forEach(function(n){n.addEventListener('click',function(){setTab(n.dataset.go);});});
id('sideProfile').addEventListener('keydown',function(e){if(e.key==='Enter'||e.key===' '){e.preventDefault();setTab('profile');}});
id('btnSound').onclick=function(){S.sound=!S.sound;localStorage.setItem('an_sound',S.sound?'1':'0');if(!S.sound)Snd.stopRing();else{Snd.res();Snd.ok();}paintSound();toast(S.sound?'Звук включён':'Звук выключен','info');};
id('btnRefresh').onclick=function(){hap();if(S.tab==='feed'){syncLikes();loadFeed(true);loadStories();}else if(S.tab==='chats')loadUsers();else if(S.tab==='profile')loadProfile();else loadVideos();};
(id('btnSearch')||{}).onclick=function(){if(S.tab==='feed'){id('feedSearch').focus();}else if(S.tab==='chats')id('chatSearch').focus();};
id('fab').onclick=function(){hap();
if(S.tab==='feed')composer();
else if(S.tab==='memes')memeComposer();
else if(S.tab==='video')createVideoSheet();
else if(S.tab==='chats')id('chatSearch').focus();
else editProfile();};
id('vAdd').onclick=function(){hap();createVideoSheet();};
qa('.chip[data-f]').forEach(function(c){c.onclick=function(){S.filter=c.dataset.f;qa('.chip[data-f]').forEach(function(x){x.classList.toggle('on',x===c);});hap();loadFeed(true);};});
id('feedSearch').addEventListener('input',deb(function(e){S.q=e.target.value.trim();loadFeed(true);},400));
id('feedMore').onclick=function(){loadFeed(false);};
id('chatSearch').addEventListener('input',deb(renderUsers,150));id('chatSearch').addEventListener('input',deb(searchChannels,250));window.addEventListener('hashchange',function(){if(S.user)checkJoinLink();});
id('chatSettings').onclick=function(){settings();};id('chatReturn').onclick=function(){setTab('feed');};id('chatNew').onclick=id('chatEmptyNew').onclick=function(){newChatMenu();};
id('vmFeed').onclick=function(){setVMode('feed');};id('vmGrid').onclick=function(){setVMode('grid');};id('vmLong').onclick=function(){setVMode('long');};
id('vSound').onclick=toggleVMute;id('vRefresh').onclick=function(){hap();loadVideos();};
id('roomBack').onclick=closeRoom;id('roomAv').onclick=function(){var u=S.peer;if(u){closeRoom();openUserProfile(u);}else if(S.space)spaceMenu();};id('roomName').onclick=function(){if(S.space)spaceMenu();};id('stAv').onclick=function(){var u=SV.a;if(u){closeStory();openUserProfile(u);}};id('roomMenu').onclick=function(){if(S.space)spaceMenu();else chatMenu();};id('roomCall').onclick=function(){if(S.space&&S.space.kind==='group')startGroupCall(false);else startCall(false);};id('roomVideo').onclick=function(){if(S.space&&S.space.kind==='group')startGroupCall(true);else startCall(true);};
id('msgSend').onclick=function(){sendMsg('');};id('replyCancel').onclick=clearReply;id('voiceBtn').onclick=toggleVoiceRec;id('circleBtn').onclick=openCircleRecorder;
id('msgInput').addEventListener('input',function(){var t=id('msgInput');t.style.height='auto';t.style.height=Math.min(110,t.scrollHeight)+'px';notifyTyp();saveDraft();});
id('msgInput').addEventListener('keydown',function(e){if(e.key==='Enter'&&!e.shiftKey&&!mob()){e.preventDefault();sendMsg('');}});
id('attach').onclick=function(){id('msgPhoto').click();};
id('msgPhoto').onchange=async function(e){var f=e.target.files&&e.target.files[0];if(!f)return;
try{if(/^image\//.test(f.type)){var b=await img(f,760,.7);await sendMsg(b);}else{var url=await toStorage(f,'m');if(url)await sendMsg(url);}}catch(x){toast('Не отправилось','err');}e.target.value='';};
id('jump').onclick=function(){var m=id('msgs');m.scrollTo({top:m.scrollHeight,behavior:'smooth'});id('jump').classList.remove('on');};
id('msgs').addEventListener('scroll',function(){var m=id('msgs');if(m.scrollHeight-m.scrollTop-m.clientHeight<100)id('jump').classList.remove('on');},{passive:true});
id('pEdit').onclick=editProfile;id('pSet').onclick=settings;
qa('.ptabs button').forEach(function(b){b.onclick=function(){S.pt=b.dataset.pt;hap();renderProfile();};});
id('sheet').addEventListener('click',function(e){if(e.target.closest('[data-close]'))closeSheet();});
id('dlgOk').onclick=function(){var i=id('dlgInput');dclose({ok:true,value:i.classList.contains('on')?i.value:''});};
id('dlgCancel').onclick=function(){dclose({ok:false});};
id('dlg').addEventListener('click',function(e){if(e.target===id('dlg'))dclose({ok:false});});
id('stClose').onclick=closeStory;id('stDel').onclick=function(){delStory(this.dataset.id);};
id('stSound').onclick=function(){var v=qs('#stBody video');if(!v)return;v.muted=!v.muted;
if(!v.muted){var p=v.play();if(p&&p.catch)p.catch(function(){});}
id('stTap').style.display='none';this.innerHTML=ic(v.muted?'mute':'spk');hap();};
qa('[data-sv]').forEach(function(z){z.addEventListener('click',function(){if(z.dataset.sv==='prev')SV.i=Math.max(0,SV.i-1);else SV.i++;showStory();});});
id('inYes').onclick=acceptCall;id('inNo').onclick=declineCall;
id('cEnd').onclick=function(){endCall(true);};id('cRelay').onclick=function(){toRelay(true);};
id('cMic').onclick=function(){if(!C.local)return;C.mic=!C.mic;C.local.getAudioTracks().forEach(function(t){t.enabled=C.mic;});var b=id('cMic');b.classList.toggle('off',!C.mic);b.innerHTML=ic(C.mic?'mic':'micoff','l');hap();};
id('cCam').onclick=function(){if(!C.local)return;C.cam=!C.cam;C.local.getVideoTracks().forEach(function(t){t.enabled=C.cam;});var b=id('cCam');b.classList.toggle('off',!C.cam);b.innerHTML=ic(C.cam?'video':'camoff','l');hap();};
id('cSwitch').onclick=switchCam;
id('cSpk').onclick=function(){C.spk=!C.spk;var v=id('remoteVideo'),a=id('remoteAudio');if(C.mode==='relay')Relay.vol(C.spk);else{v.muted=!C.spk;a.muted=true;}
if(C.spk&&C.mode==='p2p'){var p=v.play();if(p&&p.catch)p.catch(function(){});var q=a.play();if(q&&q.catch)q.catch(function(){});}var b=id('cSpk');b.classList.toggle('off',!C.spk);b.innerHTML=ic(C.spk?'spk':'mute','l');hap();};
id('cqSel').onchange=function(){S.call.q=this.value;Relay.setQ(S.call.q);try{localStorage.setItem('an_call',JSON.stringify(S.call));}catch(e){}};
id('lbClose').onclick=function(e){e.stopPropagation();unzoom();};id('lightbox').onclick=function(e){if(e.target===id('lightbox'))unzoom();};
document.addEventListener('keydown',function(e){if(e.key!=='Escape')return;if(id('lightbox').classList.contains('on')){unzoom();return;}if(id('dlg').classList.contains('on')){dclose({ok:false});return;}if(id('story').classList.contains('on')){closeStory();return;}if(sheetOn){closeSheet();return;}if(S.roomOpen){closeRoom();return;}});
document.addEventListener('click',function(e){if(e.target.closest('a.textlink'))return;var g=e.target.closest('[data-go]');if(g)return;var t=e.target.closest('[data-act]');if(!t)return;var a=t.dataset.act,i=t.dataset.id;
if(a==='adminban'){moderateUser(i,'ban',!(t.textContent.indexOf('Снять бан')>=0));return;}if(a==='adminpermaban'){moderateUser(i,'permaban',!(t.textContent.indexOf('Снять пермач')>=0));return;}if(a==='adminmute'){moderateUser(i,'mute',!(t.textContent.indexOf('Снять мут')>=0));return;}if(a==='admindeluser'){if(!S.user||S.user.role!=='admin'||guest()||i.toLowerCase()===me().toLowerCase())return;dlg({title:'Удалить аккаунт @'+i+'?',text:'Аккаунт будет удалён без возможности восстановления. Также удалятся его публикации, комментарии, лайки, репосты, видео, истории, сообщения и связанные медиафайлы.',ok:'Удалить навсегда',danger:true}).then(async function(r){if(!r||!r.ok)return;var b=t;b.disabled=true;try{var d=await sb.functions.invoke('anonet-auth',{body:{action:'admin_delete_user',target_username:i}});if(d.error||!d.data||!d.data.ok){b.disabled=false;var code=d.data&&d.data.error;var msg=code==='cannot_delete_admin'?'Нельзя удалить аккаунт администратора':code==='cannot_delete_self'?'Нельзя удалить собственный аккаунт':code==='user_not_found'?'Аккаунт уже не найден':code==='account_data_lookup_failed'?'Не удалось получить связанные данные аккаунта':code==='account_data_delete_failed'?'Не удалось удалить связанные данные':code==='account_media_delete_failed'?'Не удалось удалить медиафайлы':code==='account_profile_delete_failed'?'Не удалось удалить профиль':code==='auth_account_delete_failed'?'Профиль удалён, но учётная запись авторизации не удалена — нужна проверка Supabase':(d.data&&d.data.details)||'Не удалось удалить аккаунт. Проверь журнал Supabase.';toast(msg,'err');return;}toast(d.data.media_cleanup_warning?'Аккаунт удалён, но некоторые медиафайлы не удалось очистить':'Аккаунт @'+i+' и связанные данные удалены',d.data.media_cleanup_warning?'warn':'ok');loadAdmin();loadFeed(true);loadVideos();loadUsers();}catch(e){b.disabled=false;toast('Ошибка соединения при удалении аккаунта','err');}});return;}if(a==='admindelpost'){if(!S.user||S.user.role!=='admin')return;dlg({title:'Удалить публикацию?',text:'Публикация будет удалена из общей ленты.',ok:'Удалить',danger:true}).then(async function(r){if(!r||!r.ok)return;var d=await sb.functions.invoke('anonet-auth',{body:{action:'admin_delete_post',post_id:i}});if(d.error||!d.data||!d.data.ok)toast('Не удалось удалить публикацию: нет прав или ошибка сервера','err');else{toast('Публикация удалена','ok');loadAdmin();loadFeed(true);}});return;}
if(a==='logout'){if(S.mustChangePassword){toast('Сначала задай новый пароль','warn');editProfile(true);return;}closeSheet();dlg({title:'Выйти из Friends.Sky?',text:guest()?'Гостевая сессия закроется.':(S.user&&S.user.anon?'Анонимный аккаунт живёт только в этом браузере. Без пароля вход обратно невозможен.':'Данные аккаунта останутся в сети.'),ok:'Выйти',danger:true}).then(async function(r){if(!r||!r.ok)return;try{var so=await sb.auth.signOut({scope:'local'});if(so.error)throw so.error;bye(true);toast('Ты вышел из аккаунта','ok');}catch(e){toast('Не удалось завершить сеанс. Попробуй ещё раз.','err');}});return;}
if(a==='guestregister'){bye(true);setTimeout(function(){var t=qs('.atab[data-m="reg"]');if(t)t.click();},80);return;}if(a==='guestlogin'){bye(true);anon();return;}
if(a==='refeed'){loadFeed(true);return;}if(a==='reusers'){loadUsers();return;}if(a==='newgroup'){closeSheet();createGroup();return;}if(a==='newchannel'){closeSheet();createChannel();return;}if(a==='spaceinfo'){spaceInfo(i);return;}if(a==='deletegroup'){deleteGroup(i);return;}if(a==='deletechannel'){deleteChannel(i);return;}if(a==='pickmember'){var ix=GROUP_PICKED.indexOf(i);if(ix>=0)GROUP_PICKED.splice(ix,1);else GROUP_PICKED.push(i);var f=qs('#memberSearch');if(f)f.dispatchEvent(new Event('input'));return;}if(a==='savegroup'){saveGroup();return;}if(a==='savechannel'){saveChannel();return;}if(a==='spaceinvite'){spaceInvite(false);return;}if(a==='spaceinvcopy'){cp(S.inviteLink||'').then(function(ok){toast(ok?'Ссылка скопирована':'Копирование недоступно',ok?'ok':'warn');});return;}if(a==='spaceinvshare'){if(navigator.share)navigator.share({title:'Приглашение в Friends.Sky',url:S.inviteLink}).catch(function(){});return;}if(a==='spaceinvreset'){dlg({title:'Сбросить ссылку?',text:'Старая ссылка перестанет работать. Участники останутся в группе.',ok:'Сбросить',danger:true}).then(function(d){if(d&&d.ok)spaceInvite(true);});return;}if(a==='spacechanlink'){var cl=appLink('c='+(S.space&&S.space.handle||''));cp(cl).then(function(ok){toast(ok?'Ссылка на канал скопирована':'Копирование недоступно',ok?'ok':'warn');});return;}if(a==='chanopen'){openChannelByHandle(i);return;}if(a==='chanjoin'){joinChannel(i);return;}if(a==='spaceedit'){editSpace();return;}if(a==='spacesaveedit'){saveSpaceEdit();return;}if(a==='spaceavatar'){closeSheet();changeSpaceAvatar();return;}if(a==='spacemembers'){showSpaceMembers();return;}if(a==='spaceadd'){addSpaceMembers();return;}if(a==='spacepick'){var pr=id('sheetBody'),pp=pr._picked||[],px=pp.indexOf(i);if(px>=0)pp.splice(px,1);else pp.push(i);if(pr._paint)pr._paint();return;}if(a==='spaceaddsave'){saveSpaceMembers();return;}if(a==='spaceadmins'){spaceAdmins();return;}if(a==='admadd'){admAdd();return;}if(a==='admpick'){admPick(i);return;}if(a==='admedit'){admEdit(i);return;}if(a==='admperm'){admPerm(i,t);return;}if(a==='admremove'){admRemove(i);return;}if(a==='spaceleave'){leaveSpace();return;}if(a==='spacedelete'){var sp=S.space;if(sp){closeSheet();if(sp.kind==='group')deleteGroup(sp.id);else deleteChannel(sp.id);}return;}
if(a==='like'){like(i);return;}if(a==='repost'){repost(i);return;}
if(a==='open'){closeSheet();setTimeout(function(){openPost(i);},sheetOn?120:0);return;}
if(a==='pmenu'){postMenu(i);return;}if(a==='delpost'){delPost(i);return;}if(a==='delcmt'){delCmt(i);return;}
if(a==='copy'){var p=findPost(i);closeSheet();if(p)cp(p.content||'').then(function(ok){toast(ok?'Текст скопирован':'Копирование недоступно',ok?'ok':'warn');});return;}
if(a==='share'){var pp=findPost(i)||findV(i);closeSheet();if(!pp)return;var tx='@'+pp.author_username+' в anon.net:\n\n'+(pp.content||pp.title||'🎬 Видео')+'\n\n'+location.origin+location.pathname;if(navigator.share)navigator.share({title:'anon.net',text:tx}).catch(function(){});else cp(tx).then(function(ok){toast(ok?'Скопировано — делись':'Копирование недоступно',ok?'ok':'warn');});return;}
if(a==='zoom'){var z=findPost(i);if(z)zoom(z.image,false);return;}
if(a==='zoommsg'){var mm=fmsg(i);closeSheet();if(mm)zoom(mm.image,/\.(mp4|webm|mov|ogg)$/i.test(mm.image));return;}
if(a==='dm'){closeSheet();openRoom(i);return;}if(a==='uprofile'){closeSheet();openUserProfile(i);return;}if(a==='prof'){closeSheet();openUserProfile(i);return;}
if(a==='calla'){closeSheet();if(S.peer!==i)openRoom(i);setTimeout(function(){startCall(false);},250);return;}
if(a==='callv'){closeSheet();if(S.peer!==i)openRoom(i);setTimeout(function(){startCall(true);},250);return;}
if(a==='clear'){clearChat();return;}
if(a==='mreply'){setReply(i);closeSheet();return;}if(a==='quoteSelection'){setReply(i);id('msgInput').value='> '+selectedQuote+'\n'+id('msgInput').value;id('msgInput').dispatchEvent(new Event('input'));closeSheet();return;}if(a==='reactmenu'){reactionMenu(i);return;}if(a==='react'){var em=t.dataset.emoji;closeSheet();reactMsg(i,em);return;}if(a==='forward'){forwardMsg(i);return;}if(a==='forwardto'){doForward(i);return;}if(a==='fmt'){applyFormat(i);return;}if(a==='mcopy'){var mc=fmsg(i);closeSheet();if(mc)cp(mc.text||'').then(function(ok){toast(ok?'Скопировано':'Копирование недоступно',ok?'ok':'warn');});return;}
if(a==='mzoom'){var mz=fmsg(i);closeSheet();if(mz)zoom(mz.image,/\.(mp4|webm|mov|ogg)$/i.test(mz.image));return;}
if(a==='medit'){editMsg(i);return;}if(a==='mdel'){delMsg(i);return;}
if(a==='addshort'){closeSheet();setTimeout(function(){uploadSheet('short');},130);return;}
if(a==='addlong'){closeSheet();setTimeout(function(){uploadSheet('long');},130);return;}
if(a==='addstory'){closeSheet();setTimeout(recSheet,130);return;}
if(a==='story'){openStory(i);return;}
if(a==='vtap'){var item=t.closest('.vitem');if(item)videoTap(item,e);return;}
if(a==='lplay'){playLong(i);return;}
if(a==='vlike'){vlike(i);return;}
if(a==='vshare'){var vd=findV(i);if(vd)cp(vd.url).then(function(ok){toast(ok?'Ссылка на видео скопирована':'Копирование недоступно',ok?'ok':'warn');});return;}
if(a==='vdel'){vdel(i);return;}if(a==='memedel'){delMeme(i);return;}if(a==='notifgo'){notifGo(i);return;}if(a==='tag'){searchTag(i);return;}if(a==='gjoin'){if(S.space&&S.space.kind==='group')enterGroupCall(S.space.id,S.space.name,false);return;}if(a==='reportpost'){closeSheet();setTimeout(function(){reportPost(i);},160);return;}if(a==='repsend'){sendReport(i,t.dataset.reason);return;}if(a==='repclose'){closeReport(i);return;}if(a==='mfilt'){setMemeFilt(i);return;}if(a==='mtag'){memeTagPick=memeTagPick===i?'':i;qa('.mtagc').forEach(function(x){x.classList.toggle('on',x.dataset.id===memeTagPick);});return;}if(a==='pinjump'){pinJump(i);return;}if(a==='unpinmsg'){unpinMsg();return;}if(a==='pinmsg'){pinMsg(i);return;}if(a==='chatpin'){toggleChatPin(S.space?pinKey(S.space.kind,S.space.id):pinKey('dm',S.peer));return;}if(a==='pvote'){votePoll(i,+t.dataset.opt);return;}if(a==='notifclear'){clearNotifs();return;}if(a==='mlike'){mlike(i);return;}if(a==='mrepost'){mrepost(i);return;}if(a==='msave'){toggleSave('meme',i);return;}if(a==='mcmt'){openMemeCmts(i);return;}if(a==='mshare'){var mm=findMeme(i);if(mm){if(navigator.share){navigator.share({title:mm.title,text:memeText(mm)}).catch(function(){});}else cp(memeText(mm)).then(function(ok){toast(ok?'Описание мема скопировано':'Копирование недоступно',ok?'ok':'warn');});}return;}if(a==='vcmt'){openVCmts(i);return;}if(a==='vsave'){toggleSave('video',i);return;}if(a==='psave'){toggleSave('post',i);return;}if(a==='delvc'){delVC(i);return;}if(a==='svplay'){openVCmts(i,true);return;}
if(a==='vopen'){openVAt(i);return;}
if(a==='swsound'){S.sound=!S.sound;localStorage.setItem('an_sound',S.sound?'1':'0');var sw=t.querySelector('.sw');if(sw)sw.classList.toggle('on',S.sound);paintSound();if(S.sound)Snd.ok();hap();return;}
if(a==='swhap'){S.hap=!S.hap;localStorage.setItem('an_hap',S.hap?'1':'0');var sw2=t.querySelector('.sw');if(sw2)sw2.classList.toggle('on',S.hap);hap(16);return;}
if(a==='about'){closeSheet();dlg({title:'anon.net',text:'Твоя сеть. Твои правила. Твоя анонимность.\n\nОдин HTML-файл, Supabase, GitHub Pages.\nЛента · net.moments (короткие и длинные видео, истории) · Чаты · Звонки',ok:'Круто',hideCancel:true});return;}
});
var unlock=function(){Snd.init();Snd.res();removeEventListener('pointerdown',unlock);removeEventListener('keydown',unlock);};addEventListener('pointerdown',unlock);addEventListener('keydown',unlock);
addEventListener('online',function(){toast('Соединение восстановлено','ok');if(S.tab==='feed')loadFeed(true);});
addEventListener('offline',function(){toast('Нет интернета','warn');});
addEventListener('resize',deb(function(){id('topbar').style.display=(S.tab==='video'&&mob())?'none':'';},200));
document.addEventListener('visibilitychange',function(){if(document.hidden){pauseVids();}else if(!guest()&&C.state!=='active'){inbox();if(S.peer)loadMsgs(false);}});
addEventListener('pagehide',function(){try{if(C.peer)send(C.peer,{k:'end'});}catch(e){}});
addEventListener('beforeunload',function(){try{if(C.peer)send(C.peer,{k:'end'});}catch(e){}stopRec(true);stopVoiceRec(true);stopCircleRec(true);});
ptr(id('v-feed'),function(){return Promise.all([loadFeed(true),loadStories(),syncLikes()]);});
ptr(id('v-chats'),function(){return loadUsers();});
sheetDrag();swipeBack();longPress();autoHide();seekBind();viewport();
}
async function boot(){try{bind();paintSound();var saved=null;try{saved=JSON.parse(localStorage.getItem('anon_net_user')||'null');}catch(e){}
if(saved&&saved.guest){S.user={id:null,username:'guest',bio:'Гость',avatar:'',guest:true,anon:false};await enter();window.__OK=true;id('boot').classList.remove('on');return;}
var inviteFlow=/(?:[?&#])type=(?:invite|recovery)(?:&|$)/i.test(location.hash+' '+location.search);
var authState=await sb.auth.getSession(),session=authState&&authState.data&&authState.data.session;
if(session&&session.user){if(!session.user.email||session.user.email.endsWith('@accounts.anonet.invalid')||!session.user.email_confirmed_at){await sb.auth.signOut();session=null;}else{var r=await sb.from('users').select('id,username,bio,avatar,created_at,music_url,music_title,ban_until,mute_until').eq('auth_user_id',session.user.id).maybeSingle();
if(r.data){S.user=Object.assign({},r.data,{auth_user_id:session.user.id,anon:false,guest:false});var rr=await sb.from('account_roles').select('role').eq('auth_user_id',session.user.id).maybeSingle();if(rr.data)S.user.role=rr.data.role;if(inviteFlow){S.mustChangePassword=true;localStorage.setItem('an_must_change_password','1');}save();await enter();window.__OK=true;id('boot').classList.remove('on');return;}
await sb.auth.signOut();}}
localStorage.removeItem('anon_net_user');S.user=null;id('auth').classList.add('on');preview();window.__OK=true;id('boot').classList.remove('on');
}catch(err){window.__ERR=String((err&&err.message)||err);try{id('auth').classList.add('on');id('boot').classList.remove('on');}catch(e){}window.__OK=true;}}
boot();
})();
