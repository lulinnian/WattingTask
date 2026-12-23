'use strict';
const $=s=>document.querySelector(s), pet=$('#pet'),panel=$('#panel'),notice=$('#notice'),tools=$('#tools'),pop=$('#pop'),toast=$('#toast');
const root=document.documentElement;
const paths={
 sun:'M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5',
 moon:'M20.8 14A9 9 0 0 1 10 3.2 9 9 0 1 0 20.8 14Z',
 close:'M6 6l12 12M18 6L6 18',add:'M12 5v14M5 12h14',down:'M6 9l6 6 6-6',back:'M15 5l-7 7 7 7',check:'M5 12l5 5L20 7',
 clock:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 7v5l3 2',
 bell:'M5 10a7 7 0 1 1 14 0c0 5 2 5 2 7H3c0-2 2-2 2-7M10 20q2 2 4 0',
 calendar:'M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2M8 3v4m8-4v4M3 10h18M8 15h3',
 gear:'M9.5 3l.7-1h3.6l.7 2 2 .9 2-.8 2.6 2.7-.8 2 .9 2 1.8.5v3l-2 .8-.9 2 .7 2-2.6 2.3-2-.8-2 .8-.6 1.6h-3.4l-.7-2-2-.7-2 .6L3 18.4l.8-2-.9-2-1.9-.8v-3.2l2-.7.8-2-.7-2L6 3.3l2 .8zM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0',
 more:'M5 12h.1M12 12h.1M19 12h.1',list:'M9 6h12M9 12h12M9 18h12M3 6l1 1 2-2M3 12l1 1 2-2M3 18l1 1 2-2',
 desktop:'M4 4h16q2 0 2 2v10q0 1-2 1H4q-2 0-2-1V6q0-2 2-2M12 17v4m-5 0h10',
 face:'M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0M8 10v.5M16 10v.5M8 15q4 4 8 0',
 reset:'M3 11a9 9 0 1 1 2 7M3 4v7h7',hide:'M3 12q9-14 18 0-9 14-18 0M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0M3 3l18 18',
 lock:'M5 10h14v11H5zM8 10V7a4 4 0 1 1 8 0v3M12 14v3',show:'M3 6h18M3 12h18M3 18h18'
};
const icon=k=>'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+paths[k]+'"'+(k==='more'?' style="stroke-width:3"':'')+'/></svg>';
const cat=(n,size)=>'<i class="cat" style="--art:url(assets/cat-'+['sleep','daily','alert','happy','stars','heart'][n]+'.svg);--s:'+(size?size+'px':'100%')+'"></i>';
const ball='<i class="ball">'+icon('check')+'</i>';
const button=(a,label,k='',cls='icon')=>'<button type="button" class="'+cls+'" data-a="'+a+'" title="'+label+'" aria-label="'+label+'">'+(k?icon(k):'')+(cls==='icon'?'':'<span>'+label+'</span>')+'</button>';
const esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
const M=60000,now=()=>Date.now(),two=n=>String(n).padStart(2,'0'),hm=d=>two(d.getHours())+':'+two(d.getMinutes());
function inputDate(t){const d=new Date(t);return d.getFullYear()+'-'+two(d.getMonth()+1)+'-'+two(d.getDate())+'T'+hm(d)}
function date(t){const d=new Date(t),day=inputDate(t).slice(0,10),diff=[-1,0,1].find(n=>inputDate(now()+n*1440*M).startsWith(day));return (diff==null?(d.getMonth()+1)+'月'+d.getDate()+'日':['昨天','今天','明天'][diff+1])+' '+hm(d)}
const delays=[10,30,60,180,1440,2880],duration=n=>n%1440===0?n/1440+' 天后':n%60===0?n/60+' 小时后':n+' 分钟后';
const opts=n=>delays.map(d=>'<option value="'+d+'" '+(d===n?'selected':'')+'>'+duration(d)+'</option>').join('');
let tasks,pref,mode,historyView,active,custom,delay,draft,face,side,ratio,folded,alertId,faceTimer,hideTimer,toastTimer,drag,seq=0;
const openTasks=()=>tasks.filter(t=>!t.done).sort((a,b)=>a.at-b.at);
const find=id=>tasks.find(t=>t.id===+id);
function item(title,mins,done=false){return {id:++seq,title,at:now()+mins*M,done,finished:done?now()-60*M:0,ring:mins>0?now()+mins*M:0}}
function reset(){
 clearTimeout(faceTimer);clearTimeout(hideTimer);notice.hidden=pop.hidden=toast.hidden=true;
 pref={size:88,opacity:100,delay:1440,kitty:true};delay=1440;custom=0;draft='';face=null;ratio=.48;side=1;folded=false;historyView=false;alertId=null;
 tasks=[item('给妈妈回个电话',-35),item('整理项目会议记录',75),item('下班顺路买牛奶',220),item('给阳台的花浇水',1440),item('寄出周末的明信片',-100,true),item('预约洗牙',-240,true)];
 show('list')
}
function message(s){clearTimeout(toastTimer);toast.textContent=s;toast.hidden=false;toastTimer=setTimeout(()=>toast.hidden=true,1900)}
function place(){
 const w=innerWidth,h=innerHeight,space=folded?8:h<=580?66:86,size=Math.min(pref.size,w-20,h-space-16),maxY=h-space-size-8;
 const clamp=(x,min,max)=>Math.max(min,Math.min(x,max));
 const x=side?w-size-18:18,y=clamp((h-space)*ratio-size/2,10,maxY);
 Object.assign(pet.style,{width:size+'px',height:size+'px',left:x+'px',top:y+'px',opacity:pref.opacity/100});
 panel.style.setProperty('--h',Math.min(568,h-space-18)+'px');
 for(const win of [panel,notice]){
  if(win.hidden)continue;
  const ww=win.offsetWidth,hh=win.offsetHeight;
  let left=side?x-ww-14:x+size+14;
  if(w<ww+size+45)left=(w-ww)/2;
  win.style.left=clamp(left,10,w-ww-10)+'px';
  win.style.top=clamp(y+size/2-hh/2,8,h-space-hh-9)+'px';
 }
}
function drawPet(){
 const list=openTasks(),late=list.filter(t=>t.at<=now()).length;
 const f=face??(alertId?2:list.length?1:0),count=late||list.length;
 pet.innerHTML=(pref.kitty?cat(f):ball)+(count?'<b class="'+(late?'late':'')+'">'+(count>99?'99+':count)+'</b>':'')
}
function mood(n,temp=false){
 clearTimeout(faceTimer);face=n;drawPet();pet.classList.remove('jump');void pet.offsetWidth;
 if(n===2||n===3||n===4)pet.classList.add('jump');
 if(temp)faceTimer=setTimeout(()=>{face=null;drawPet()},1800)
}
function toolbar(){
 tools.className=folded?'fold':'';
 tools.innerHTML=folded?button('fold','显示演示工具栏','show'):
 [['desk','桌面','desktop'],['list','待办','list'],['ring','提醒','bell'],['faces','表情','face'],['settings','设置','gear']].map(([a,l,k])=>button(a,l,k,(alertId?'ring':mode)===a?'on':'nav')).join('')+'<span class="rule"></span>'+themeButton()+button('reset','重置演示数据','reset')+button('fold','隐藏演示工具栏','hide')
}
function themeButton(){
 const dark=root.dataset.theme==='dark';
 return button('theme',dark?'切换浅色主题':'切换深色主题',dark?'sun':'moon')
}
function head(name,back=false){return '<div class="head">'+(back?button('list','返回','back'):cat(1,45))+'<h1>'+name+'</h1>'+themeButton()+(!back?button('settings','设置','gear'):'')+button('desk','关闭','close')+'</div>'}
function closeAlert(){clearTimeout(hideTimer);alertId=null;notice.hidden=true;drawPet();toolbar()}
function show(next,id){
 if($('#title'))draft=$('#title').value;
 pop.hidden=true;closeAlert();mode=next;active=id;panel.hidden=next==='desk';
 if(mode==='list'){
 panel.innerHTML=head('我的待办')+'<form id="new"><input maxlength="200" id="title" aria-label="待办内容" placeholder="有什么事想留到以后做？" autocomplete="off" value="'+esc(draft)+'"><div class="bar"><button type="button" class="chip" data-a="time">'+icon('clock')+(custom?date(custom):duration(delay))+icon('down')+'</button><button class="primary">'+icon('add')+'添加</button></div></form><div class="tabs"></div><div id="rows" class="scroll"></div><div class="row foot"><span>'+icon('lock')+'仅演示 · 数据不上传</span><span id="today"></span></div>';rows();
 $('#new').onsubmit=e=>{e.preventDefault();const v=$('#title').value.trim();if(!v){$('#title').focus();return}if(custom&&custom<=now())return message('请重新选择未来时间');const t=item(v,delay);if(custom)t.at=t.ring=custom;tasks.push(t);custom=0;delay=pref.delay;historyView=false;$('#title').value='';face=null;show('list');message('已添加 · '+date(t.at)+' 提醒')};
 }else if(mode==='settings'){
 panel.innerHTML=head('桌面设置',true)+'<div class="scroll"><div class="setting">桌面形象</div><div class="pick">'+button('kitty','黑色小猫','','')+button('orb','悬浮球','','')+'</div><div class="box">'+[['size','宠物大小',60,136,' px'],['opacity','不透明度',30,100,'%']].map(([k,l,a,b,u])=>'<label class="setting" for="'+k+'">'+l+'<small id="'+k+'Val">'+pref[k]+u+'</small></label><input type="range" id="'+k+'" min="'+a+'" max="'+b+'" value="'+pref[k]+'">').join('')+'</div><label for="default" class="setting">默认提醒时间<small>仅影响新待办</small></label><select class="field" id="default">'+opts(pref.delay)+'</select><div class="foot row">更改会立即预览，刷新后恢复默认。</div></div>';
 $('[data-a=kitty]').insertAdjacentHTML('afterbegin',cat(1,61));$('[data-a=orb]').insertAdjacentHTML('afterbegin','<div style="width:75px;display:grid;place-items:center">'+ball+'</div>');
 $('.pick [data-a='+(pref.kitty?'kitty':'orb')+']').classList.add('on');
 for(const k of ['size','opacity'])$('#'+k).oninput=e=>{pref[k]=+e.target.value;$('#'+k+'Val').textContent=pref[k]+(k==='size'?' px':'%');place()};
 $('#default').onchange=e=>{pref.delay=delay=+e.target.value;custom=0};
 }else if(mode==='edit'||mode==='custom'){
 const t=find(id);
 panel.innerHTML=head(t?'编辑待办':'指定提醒时间',true)+'<form class="scroll" id="editor">'+(t?'<label class="setting" for="editTitle">待办内容</label><input class="field" required maxlength="200" id="editTitle" value="'+esc(t.title)+'">':'')+'<label class="setting" for="when">提醒时间</label><input required class="field" type="datetime-local" id="when" value="'+inputDate(t?t.at:custom||now()+delay*M)+'"><div class="bar" style="margin:15px 0 26px">'+[10,60,1440].map(n=>button('after:'+n,duration(n),'','chip')).join('')+'</div><button class="primary" style="width:100%">保存</button>'+(t?'<div class="bar" style="margin-top:18px">'+button('toggle:'+id,t.done?'恢复待办':'标记完成','','second')+button('delete:'+id,'删除待办','','danger')+'</div>':'')+'</form>';
 $('#editor').onsubmit=e=>{e.preventDefault();const at=+new Date($('#when').value);if(!at||at<=now()&&(!t||inputDate(t.at)!==$('#when').value))return message('请选择未来时间');if(t){const v=$('#editTitle').value.trim();if(!v)return message('请输入内容');t.title=v;if(inputDate(t.at)!==$('#when').value){t.at=t.ring=at;t.retry=false;t.done=false;historyView=false}}else custom=at;show('list')}
 }
 if(panel.hidden)panel.innerHTML='';else{panel.classList.remove('appear');void panel.offsetWidth;panel.classList.add('appear')}
 drawPet();toolbar();place();
}
function rows(){
 if(mode!=='list')return;
 const list=openTasks(),past=tasks.filter(t=>t.done).sort((a,b)=>b.finished-a.finished),time=now();
 $('.tabs').innerHTML=['待处理','已完成'].map((s,i)=>'<button data-a="tab:'+i+'" class="'+(+historyView===i?'on':'')+'">'+s+'<small>'+(i?past:list).length+'</small></button>').join('');
 const sections=historyView?[[past,'完成记录','check']]:[[list.filter(t=>t.at<=time),'已到期','bell'],[list.filter(t=>t.at>time),'接下来','calendar']];
 $('#rows').innerHTML=sections.filter(([g])=>g.length).map(([g,title,k])=>{
 const cls=k==='bell'?'lateText':historyView?'finished':'';
 return '<div class="section '+cls+'">'+icon(k)+title+' · '+g.length+'</div>'+g.map(t=>'<div class="card '+cls+'"><button class="toggle" data-a="toggle:'+t.id+'" aria-label="'+(t.done?'恢复':'完成')+'"><i>'+(t.done?icon('check'):'')+'</i></button><button class="edit" data-a="edit:'+t.id+'"><span>'+esc(t.title)+'</span><em class="stamp">'+icon('clock')+(t.done?'完成于 ':'')+date(t.done?t.finished:t.at)+'</em></button>'+button('more:'+t.id,'更多操作','more','more')+'</div>').join('')
 }).join('')||'<div class="center">'+cat(historyView?1:0,104)+'<b>'+(historyView?'还没有完成记录':'没事了，睡会儿。')+'</b><small>'+(historyView?'勾选待办后会出现在这里':'有新想法，随时记下来')+'</small></div>';
 $('#today').textContent='共 '+tasks.length+' 件事'
}
function popup(anchor,html){
 pop.innerHTML=html;pop.hidden=false;const r=anchor.getBoundingClientRect();
 pop.style.left=Math.max(8,Math.min(innerWidth-pop.offsetWidth-8,r.x+r.width/2-pop.offsetWidth/2))+'px';
 pop.style.top=Math.max(8,r.bottom+pop.offsetHeight+16>innerHeight?r.top-pop.offsetHeight-7:r.bottom+7)+'px'
}
function ring(id){
 let t=find(id)||openTasks()[0];if(!t){t=item('给自己泡一杯热茶',0);tasks.push(t)}
 show('desk');alertId=t.id;notice.hidden=false;mood(2,true);
 notice.innerHTML='<div class="head">'+cat(2,43)+'<h1>喵，该做这件事了</h1>'+button('dismiss','收起提醒','close')+'</div><strong>'+esc(t.title)+'</strong><div class="bar">'+button('toggle:'+t.id,'完成','check','primary')+'<button class="second" data-a="later:'+t.id+'">稍后提醒 '+icon('down')+'</button></div>';
 toolbar();place();hideTimer=setTimeout(()=>{pop.hidden=true;closeAlert()},10000)
}
function act(a,el){
 const [cmd,val]=a.split(':'),id=+val,t=find(id);
 pop.hidden=true;
 switch(cmd){
 case 'theme':
  root.dataset.theme=root.dataset.theme==='dark'?'light':'dark';
  document.querySelectorAll('[data-a=theme]').forEach(btn=>{btn.innerHTML=icon(root.dataset.theme==='dark'?'sun':'moon');btn.title=root.dataset.theme==='dark'?'切换浅色主题':'切换深色主题';btn.setAttribute('aria-label',btn.title)});
  break;
 case 'desk':case 'settings':case 'list':case 'custom':show(cmd);break;
 case 'edit':show(cmd,id);break;
 case 'tab':historyView=!!id;rows();$('#rows').scrollTop=0;break;
 case 'time':popup(el,delays.map(n=>button('delay:'+n,duration(n),'',!custom&&n===delay?'on':'')).join('')+button('custom','指定日期和时间','calendar',''));break;
 case 'delay':delay=id;custom=0;show('list');break;
 case 'after':$('#when').value=inputDate(now()+id*M);break;
 case 'toggle':t.done=!t.done;t.finished=now();t.retry=false;if(t.done)t.ring=0;else t.ring=t.at=now()+pref.delay*M;
 show(alertId?'desk':'list');mood(t.done?(openTasks().length?3:4):1,true);message(t.done?(openTasks().length?'嗯，搞定一件。':'全部完成啦！'):'已恢复 · '+date(t.at));break;
 case 'more':popup(el,button('edit:'+id,'编辑待办','','')+(t.done?'':button('later:'+id,'稍后提醒','clock',''))+button('delete:'+id,'删除待办','','danger'));break;
 case 'delete':popup(el,button('confirm:'+id,'确认删除','','danger')+button('cancel','取消','',''));break;
 case 'confirm':tasks=tasks.filter(x=>x!==t);show('list');message('已删除待办');break;
 case 'later':popup(el,[10,60,180,1440].map(n=>button('snooze:'+n+':'+id,duration(n),'clock','')).join(''));break;
 case 'snooze':{const x=find(a.split(':')[2]);x.at=x.ring=now()+id*M;x.retry=false;show(alertId?'desk':'list');mood(null);message('已推迟至 '+date(x.at));break}
 case 'kitty':case 'orb':pref.kitty=cmd==='kitty';show('settings');break;
 case 'ring':ring();break;
 case 'dismiss':closeAlert();break;
 case 'faces':popup(el,'<div class="faces">'+['休息','日常','提醒','完成','全完成'].map((s,i)=>'<button data-a="face:'+i+'">'+cat(i,60)+s+'</button>').join('')+'</div>');break;
 case 'face':pref.kitty=true;show('desk');mood(id,true);clearTimeout(faceTimer);faceTimer=setTimeout(()=>mood(null),5000);break;
 case 'fold':folded=!folded;toolbar();place();break;
 case 'reset':reset();message('已恢复演示数据');break
 }
}
document.addEventListener('click',e=>{
 const el=e.target.closest('[data-a]');if(el){act(el.dataset.a,el);return}
 if(!pop.hidden){pop.hidden=true;return}
 if(e.target.id==='desk')show('desk')
});
pet.onpointerdown=e=>{if(e.button!==0)return;pet.setPointerCapture(e.pointerId);drag={x:e.clientX,y:e.clientY,l:pet.offsetLeft,t:pet.offsetTop};pet.classList.add('drag')};
pet.onpointermove=e=>{if(!drag)return;const dx=e.clientX-drag.x,dy=e.clientY-drag.y;
 if(!drag.moved&&Math.hypot(dx,dy)<5)return;drag.moved=true;
 pet.style.left=Math.min(innerWidth-pet.offsetWidth,Math.max(0,drag.l+dx))+'px';
 pet.style.top=Math.min(innerHeight-pet.offsetHeight,Math.max(0,drag.t+dy))+'px'};
let suppress=false;
pet.onpointerup=e=>{if(!drag)return;suppress=!!drag.moved;if(suppress){side=+(pet.offsetLeft+pet.offsetWidth/2>innerWidth/2);ratio=(pet.offsetTop+pet.offsetHeight/2)/(innerHeight-(folded?8:86))}drag=null;pet.classList.remove('drag');pop.hidden=true;place()};
pet.onpointercancel=()=>{drag=null;pet.classList.remove('drag');place()};
pet.onclick=e=>{if(!suppress||!e.detail)show(panel.hidden?'list':'desk');suppress=false};
window.onresize=()=>{pop.hidden=true;place()};
document.onkeydown=e=>{if(e.key==='Escape'){if(!pop.hidden)pop.hidden=true;else show(['settings','edit','custom'].includes(mode)?'list':'desk')}
 if(e.altKey&&e.shiftKey&&e.code==='Space'){e.preventDefault();show('list');$('#title').focus()}};
function tick(){
 const d=new Date();$('#clock').textContent=hm(d);$('#date').textContent=(d.getMonth()+1)+'月'+d.getDate()+'日　星期'+'日一二三四五六'[d.getDay()];
 if(!alertId&&mode!=='edit'&&mode!=='custom'&&!$('#title')?.value&&mode!=='settings'&&pop.hidden){
 const t=openTasks().find(t=>t.ring&&t.ring<=now());if(t){const next=now()+60*M;t.ring=!t.retry&&inputDate(t.at).slice(0,10)===inputDate(next).slice(0,10)?next:0;t.retry=true;ring(t.id)}
 }
}
reset();tick();setInterval(tick,1000);


