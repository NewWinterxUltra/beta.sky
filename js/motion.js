/* motion layer 2 (isolated): при закрытии окна на долю секунды показываем его копию,
   которая плавно уезжает/тает — основной код сайта не меняется. */
(function(){
 try{
  var RM=window.matchMedia?matchMedia('(prefers-reduced-motion: reduce)'):{matches:false};
  var DUR={sheet:280,dlg:220,story:260,lightbox:240,room:300};
  function ghost(el,ms){
   if(RM.matches||!el.isConnected)return;
   try{
    var g=el.cloneNode(true);
    g.classList.add('fx-ghost','fx-out');g.setAttribute('aria-hidden','true');try{g.inert=true;}catch(x){}
    g.querySelectorAll('video,audio').forEach(function(v){v.removeAttribute('autoplay');v.removeAttribute('src');try{v.srcObject=null;}catch(x){}});
    g.querySelectorAll('input,textarea,button,select').forEach(function(n){n.setAttribute('tabindex','-1');});
    el.after(g);
    setTimeout(function(){if(g.parentNode)g.remove();},ms+80);
   }catch(x){}
  }
  Object.keys(DUR).forEach(function(k){
   var el=document.getElementById(k);if(!el)return;var cl=el.classList,R=DOMTokenList.prototype.remove,T=DOMTokenList.prototype.toggle;
   cl.remove=function(){if(Array.prototype.indexOf.call(arguments,'on')>=0&&cl.contains('on'))ghost(el,DUR[k]);return R.apply(cl,arguments);};
   cl.toggle=function(t,f){if(t==='on'&&cl.contains('on')&&f!==true)ghost(el,DUR[k]);return T.apply(cl,arguments);};
  });
  /* вкладка «Чаты»: строки появляются по очереди при открытии вкладки */
  var vc=document.getElementById('v-chats'),list=document.getElementById('chatList'),was=false,tm=0;
  function chk(){if(!vc||!list)return;var on=vc.classList.contains('on');
   if(on&&!was&&!RM.matches){list.classList.add('fx-enter');clearTimeout(tm);tm=setTimeout(function(){list.classList.remove('fx-enter');},1100);}was=on;}
  if(vc){new MutationObserver(chk).observe(vc,{attributes:true,attributeFilter:['class']});chk();}
 }catch(err){}
})();
