'use strict';
const $=q=>document.querySelector(q), root=document.documentElement, panel=$('#panel'), device=$('#device'), layer=$('#layer'), tools=$('#tools'), notice=$('#notice');
const lines={
 add:'M5 12h14M12 5v14',close:'M6 6l12 12M18 6L6 18',check:'M4 12l5 5L20 6',more:'M5 12h.01M12 12h.01M19 12h.01',back:'M14 5l-7 7 7 7',down:'M6 9l6 6 6-6',next:'M9 5l7 7-7 7',
 bell:'M5 10a7 7 0 1 1 14 0c0 5 2 5 2 7H3c0-2 2-2 2-7M10 20q2 2 4 0',clock:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 7v5l4 2',
 gear:'M10 2h4l.7 2.4 2 .9 2.4-1 2.6 3.4-1.5 2 .3 2.1 2 1.6-1.6 4-2.5-.2-1.5 1.6-.2 2.3-4.1 1.2-1.5-1.9-2.3-.4-1.8 1.2-3.3-2.7.8-2.4-.8-2-2.3-.9V9.6l2.2-.9 1-1.8-.7-2.1 3.4-2 1.9 1.3ZM15.6 12a3.6 3.6 0 1 1-7.2 0 3.6 3.6 0 1 1 7.2 0',
 sun:'M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5',moon:'M21 14A9.5 9.5 0 0 1 10 3 9 9 0 1 0 21 14Z',
 win:'M3 4h18v13H3zM12 17v4m-5 0h10',phone:'M7 2h10q2 0 2 2v16q0 2-2 2H7q-2 0-2-2V4q0-2 2-2M10 18h4',quick:'M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2ZM7 10h10M7 14h6',
 reset:'M3 11a9 9 0 1 1 2 7M3 4v7h7',hide:'M3 3l18 18M9 6q7-3 13 6l-3 4M5 8l-3 4q6 9 14 6M10 10a3 3 0 0 0 4 4',show:'M4 6h16M4 12h16M4 18h16',
 edit:'M14 5l5 5M4 15L16 3q1-1 2 0l3 3q1 1 0 2L9 20l-6 1Z',trash:'M3 6h18M9 6V3h6v3M6 6l1 15h10l1-15M10 10v7m4-7v7',
 volume:'M3 9h4l5-4v14l-5-4H3ZM16 8q4 4 0 8M19 5q7 7 0 14',mute:'M3 9h4l5-4v14l-5-4H3ZM16 9l6 6m0-6-6 6',
 file:'M5 3h10l4 4v14H5ZM14 3v5h5M8 12h8m-8 4h6',lock:'M5 10h14v11H5ZM8 10V7a4 4 0 1 1 8 0v3M12 14v3'
};
const artData=[
 ['行李箱','#f9e4c7','#c17a3d','<path d="M19 16V9q0-2 2-2h6q2 0 2 2v7" fill="none"/><path d="M13 39v3m22-3v3" stroke-width="3"/><rect x="5" y="14" width="38" height="25" rx="6" fill="#efaf5e"/><path d="M13 14v25m22-25v25M9 20v8" stroke="#754728"/><rect x="26" y="20" width="11" height="8" rx="2" fill="#fff4ce" transform="rotate(12 31 24)"/><path d="M18 18h7" stroke="#ffdfaa"/>'],
 ['购物车','#dfeddf','#71987e','<path d="M17 23L12 9q3-5 6-2l7 14" fill="#ffce80"/><path d="M23 18q0-9 8-11l-1 6q6-6 10-3l-4 10" fill="#9ac789"/><path d="M4 11h6l5 22h23M12 17h31l-5 12H15" fill="#90c6ae"/><path d="M21 20l1 6m7-6-1 6m8-6-2 6" stroke="#fff7d9"/><circle cx="19" cy="39" r="3" fill="#fff4db"/><circle cx="35" cy="39" r="3" fill="#fff4db"/>'],
 ['电脑','#dfe9f6','#728ebc','<rect x="7" y="9" width="34" height="26" rx="4" fill="#a3bfea"/><rect x="11" y="13" width="26" height="18" rx="2" fill="#f9f6ec"/><path d="M7 34h34l4 5q0 2-3 2H6q-3 0-3-2Z" fill="#b8ccec"/><path d="M18 19l-3 3 3 3m12-6 3 3-3 3m-4-7-4 8" stroke="#5370a4" fill="none"/>'],
 ['家','#f8ded1','#ca816b','<path d="M9 22v18h30V22L24 9Z" fill="#ffe6ad"/><path d="M4 21L22 6q2-2 4 0l18 15-3 4-17-14L7 25Z" fill="#eb8e75"/><path d="M18 40V27h10v13" fill="#eea07c"/><path d="M24 33h.1" stroke-width="3"/>'],
 ['书本','#ece3f5','#a384c4','<rect x="9" y="6" width="31" height="36" rx="4" fill="#c7afe3"/><path d="M15 7v34M8 14h4m-4 8h4m-4 8h4"/><path d="M29 6v14l4-4 4 4V6Z" fill="#ffe2a9"/><path d="M20 26h14m-14 5h9" stroke="#fffcf4"/>'],
 ['咖啡','#f4e4cf','#b18d57','<path d="M34 18q11-3 10 5t-12 7" fill="#fff5e1"/><path d="M6 16h30q1 20-14 20H20Q5 36 6 16Z" fill="#ffe7b5"/><ellipse cx="21" cy="16" rx="15" ry="4" fill="#ad7054"/><path d="M6 40h33M16 9q-4-3 0-6m9 6q-4-3 0-6" fill="none"/>'],
 ['相机','#dae9e4','#548d87','<path d="M6 15h8l3-6h14l3 6h8q3 0 3 3v18q0 3-3 3H6q-3 0-3-3V18q0-3 3-3Z" fill="#9bcac3"/><circle cx="24" cy="26" r="10" fill="#fffaeb"/><circle cx="24" cy="26" r="6" fill="#77a1b5"/><path d="M37 20h2" stroke-width="3"/>'],
 ['爱心','#f7dee3','#c66d86','<path d="M24 41C20 37 4 26 4 16 4 4 18 3 24 13 30 3 44 4 44 16 44 26 28 37 24 41Z" fill="#fa9eac"/><path d="M10 17q0-6 6-6" stroke="white" stroke-width="3" fill="none"/>'],
 ['星星','#f9edc8','#bf902c','<path d="M24 4l7 13 14 2-10 11 2 14-13-7-13 7 2-14L3 19l14-2Z" fill="#ffce68"/><path d="M19 23v3m10-3v3m-7 4q2 2 4 0" fill="none"/>'],
 ['运动','#e1ebf6','#7896bb','<circle cx="24" cy="24" r="19" fill="#f1f7ff"/><path d="M5 24h38M24 5v38M11 10q17 14 0 28m26-28q-17 14 0 28" fill="none" stroke="#6286ac"/>'],
 ['日历','#f6e2ce','#c77655','<rect x="6" y="10" width="36" height="31" rx="5" fill="#fff6e4"/><path d="M6 19h36v-5q0-4-5-4H11q-5 0-5 4Z" fill="#f89b7c"/><path d="M15 6v8m18-8v8M16 29l5 5 11-10" fill="none" stroke-width="3"/>'],
 ['小黑猫','#e7e4dd','#887c8b','']
];
const icon=k=>'<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+lines[k]+'"/></svg>';
const cat=(pose='daily')=>'<img class="cat" alt="" src="assets/cat-'+pose+'.svg">';
const art=i=>'<span class="art" style="--tile:'+artData[i][1]+'">'+(i===11?cat():'<svg viewBox="0 0 48 48" aria-hidden="true">'+artData[i][3]+'</svg>')+'</span>';
const esc=v=>String(v).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
function btn(a,label,k='',cls='ico',id=''){
 return '<button type="button" class="'+cls+'" data-act="'+a+'" data-id="'+id+'" aria-label="'+esc(label)+'" title="'+esc(label)+'">'+(k?icon(k):'')+(cls==='ico'||a==='add'?'':esc(label))+'</button>';
}
const M=60000, now=()=>Date.now(), uid=()=>crypto.randomUUID?.()||Array.from(crypto.getRandomValues(new Uint32Array(4)),n=>n.toString(16)).join('-'), two=n=>String(n).padStart(2,'0');
const hm=d=>two(d.getHours())+':'+two(d.getMinutes()), day=d=>d.getFullYear()+'-'+two(d.getMonth()+1)+'-'+two(d.getDate());
function when(t,seconds=false){
 if(!t)return '未设置提醒';
 const d=new Date(t),today=new Date(),tomorrow=new Date();tomorrow.setDate(tomorrow.getDate()+1);
 const prefix=day(d)===day(today)?'今天':day(d)===day(tomorrow)?'明天':day(d);
 return prefix+' '+hm(d)+(seconds?':'+two(d.getSeconds()):'');
}
const item=(name,done=false)=>({id:uid(),name,done});
const create=(name,art,names=[],n=0,due=null)=>({id:uid(),name,art,items:names.map((x,i)=>item(x,i<n)),due,fired:false,modified:now()});
function demo(){
 const tomorrow=new Date();tomorrow.setDate(tomorrow.getDate()+1);tomorrow.setHours(8,30,0,0);
 const later=new Date(tomorrow);later.setDate(later.getDate()+1);later.setHours(17,0,0,0);
 return {lists:[create('过节回家',0,['身份证','换洗衣服','耳机','家门钥匙','充电宝','给爸妈的礼物','手机充电器','牙刷'],6,+tomorrow),
 create('超市采购',1,['牛奶','鸡蛋','西红柿','面包','洗衣液'],2,+later),
 create('软件发布检查',2,['运行单元测试','更新版本号','生成安装包','检查更新说明'],2)],tasks:[item('给朋友回复消息'),item('下班前整理会议记录'),item('预约周末的羽毛球场',true)],sound:true,dark:false};
}
const key='wattingtask.checklist.prototype.v1';
let data;
try{data=JSON.parse(localStorage.getItem(key))}catch{}
if(!data||!Array.isArray(data.lists))data=demo();
let persist=true;
function save(){try{localStorage.setItem(key,JSON.stringify(data))}catch{persist=false}}
const params=new URLSearchParams(location.search);
let view=['win','phone','quick'].includes(params.get('view'))?params.get('view'):(innerWidth<661?'phone':'win');
let tab='lists',current=null,fold=false,hidden=false,mini=false,modal=null,selectedArt=0,delayChoice=null,toastTimer,alarmTimer,closeTimer,petTimer,ringing=[],soundCtx;
const drafts=new Map(), active=()=>data.lists.find(x=>x.id===current), byId=id=>data.lists.find(x=>x.id===id), pending=l=>l.items.filter(x=>!x.done),complete=l=>l.items.length>0&&l.items.every(x=>x.done);
const ordered=()=>[...data.lists].sort((a,b)=>Number(complete(a))-Number(complete(b))||(a.due||Infinity)-(b.due||Infinity)||b.modified-a.modified);
const labelTime=l=>complete(l)?'全部已确认':l.fired?'已到期 · '+when(l.due):when(l.due);
const track=l=>'<div class="track" style="--tint:'+artData[l.art][2]+'"><i style="width:'+(l.items.length?100*(l.items.length-pending(l).length)/l.items.length:0)+'%"></i></div>';
function clock(){
 const d=new Date();
 document.querySelectorAll('time').forEach(el=>el.textContent=hm(d));
 $('#desktopTime div').textContent=(d.getMonth()+1)+'月'+d.getDate()+'日　星期'+'日一二三四五六'[d.getDay()];
}
function toolbar(){
 tools.className=mini?'mini':'';
 const tool=(a,k,w,s,on=false)=>'<button data-act="'+a+'" class="'+(on?'on':'')+'" aria-label="'+w+'" aria-pressed="'+on+'">'+icon(k)+'<span class="wide">'+w+'</span><span class="compact">'+s+'</span></button>';
 tools.innerHTML=mini?btn('min','展开演示栏','show'):tool('win','win','Windows','电脑',view==='win')+tool('phone','phone','Android','手机',view==='phone')+tool('quick','quick','快捷小窗','小窗',view==='quick')+'<i class="sep"></i>'+tool('simulate','bell','模拟提醒','提醒')+'<i class="sep"></i>'+btn('theme',data.dark?'切换浅色':'切换深色',data.dark?'sun':'moon')+btn('restore','恢复演示数据','reset')+btn('min','隐藏演示栏','hide');
}
function toast(msg){
 clearTimeout(toastTimer);$('#toast').textContent=msg;$('#toast').hidden=false;toastTimer=setTimeout(()=>$('#toast').hidden=true,2300);
}
function animatePet(k){
 clearInterval(petTimer);
 const el=$('#pet span');el.className=k;el.style.backgroundPosition='';
 if(!k||matchMedia('(prefers-reduced-motion:reduce)').matches)return;
 const start=performance.now(),n=k==='bell'?60:30,ms=k==='bell'?2000:1500;
 function frame(){
  const i=Math.floor((performance.now()-start)*n/ms);
  if(i>=n){animatePet('');return}
  el.style.backgroundPosition=(100*(i%12)/11)+'% '+(100*Math.floor(i/12)/(Math.ceil(n/12)-1))+'%';
 }
 frame();petTimer=setInterval(frame,34);
}
function updatePet(){
 const badge=$('#pet b'),n=data.lists.filter(x=>x.fired&&pending(x).length).length;
 badge.textContent=n||data.tasks.filter(x=>!x.done).length;badge.hidden=badge.textContent==='0';
}
function collection(l){
 let count=l.items.length,done=count-pending(l).length;
 return '<article class="collection" data-list="'+l.id+'"><button class="open" data-act="open" data-id="'+l.id+'" aria-label="打开'+esc(l.name)+'">'+art(l.art)+'<div class="grow"><h2 class="cut">'+esc(l.name)+'</h2><div class="meta">'+icon(complete(l)?'check':l.due?'bell':'clock')+'<span class="cut '+(l.fired?'late':'')+'">'+esc(labelTime(l))+'</span><b>'+done+' / '+count+'</b></div>'+track(l)+'</div></button>'+(view==='quick'?'':btn('more','管理'+l.name,'more','ico',l.id))+'</article>';
}
function tabs(){
 const names=view==='quick'?[['todo','待办'],['lists','清单']]:[['todo','待处理'],['history','已完成'],['lists','清单']];
 return '<div class="tabs">'+names.map(([k,v])=>'<button data-act="tab" data-id="'+k+'" class="'+(tab===k?'on':'')+'" aria-pressed="'+(tab===k)+'">'+v+'<span>'+(k==='lists'?data.lists.length:data.tasks.filter(t=>t.done===(k==='history')).length)+'</span></button>').join('')+'</div>';
}
function composer(id){
 return '<div class="composer"><textarea rows="1" data-draft="'+id+'" placeholder="'+(id==='tasks'?'有什么事想留到以后做？':'添加清单项，可粘贴多行')+'" aria-label="输入内容">'+esc(drafts.get(id)||'')+'</textarea>'+btn('add',id==='tasks'?'添加待办':'添加清单项','add','action primary')+'</div>';
}
function entry(x,task=false){
 const name=esc(x.name);
 return '<div data-row="'+x.id+'" class="entry '+(x.done?'done':'')+'"><button class="tick" data-act="'+(task?'task':'check')+'" data-id="'+x.id+'" aria-pressed="'+x.done+'"><i>'+ (x.done?icon('check'):'') +'</i><span>'+name+'</span></button>'+(view==='quick'||task?'':btn('editItem','编辑'+x.name,'more','ico',x.id))+'</div>';
}
function empty(title,desc){return '<div class="empty">'+cat('sleep')+'<strong>'+title+'</strong><small>'+desc+'</small></div>'}
function home(){
 const quick=view==='quick',mobile=view!=='win';
 const top='<div class="head flex">'+cat()+'<h1>'+(tab==='lists'?'我的清单':'我的待办')+'</h1>'+(mobile?btn('theme','切换主题',data.dark?'sun':'moon')+btn('settings','演示设置','gear'):'')+(mobile?'':btn('hide','收起面板','close'))+'</div>';
 let body;
 if(tab==='lists'){
  body='<div class="scroll">'+(ordered().map(collection).join('')||empty('还没有清单',quick?'请在完整界面新建清单':'给第一份清单起个名字吧'))+'</div>'+(quick?'':btn('new','新建清单','add','action primary addlist'));
 }else{
  const tasks=data.tasks.filter(x=>x.done===(tab==='history'));
  body='<div class="scroll">'+(tasks.length?tasks.slice(0,quick?3:undefined).map(x=>entry(x,true)).join(''):empty(tab==='history'?'还没有已完成的事项':'暂时没有待办',''))+'</div>'+composer('tasks');
 }
 return top+tabs()+body+'<div class="foot">'+icon('lock')+'<span class="grow">'+(persist?'仅保存在本机':'仅本次预览')+'</span>'+(quick?btn('full','查看全部','next','action'):mobile?'':btn('theme','切换主题',data.dark?'sun':'moon')+btn('settings','演示设置','gear'))+'</div>';
}
function detail(l){
 const un=pending(l),done=l.items.filter(x=>x.done),n=l.items.length,quick=view==='quick';
 return '<div class="head flex detail">'+btn('back','返回清单','back')+art(l.art)+'<h1 class="cut" title="'+esc(l.name)+'">'+esc(l.name)+'</h1>'+(quick?btn('full','完整编辑','edit'):btn('more','管理清单','more','ico',l.id))+'</div>'+
 '<div class="progress"><div class="flex"><span class="grow">已确认 <strong>'+done.length+'</strong> / '+n+'</span><b>'+(n?Math.round(done.length*100/n):0)+'%</b></div>'+track(l)+'</div>'+
 (!n||complete(l)?'':'<button class="when" data-act="remind" data-id="'+l.id+'">'+icon('bell')+'<span class="grow cut '+(l.fired?'late':'')+'">'+labelTime(l)+'</span><span>'+(l.due?'修改':'设置提醒')+'</span></button>')+
 '<div class="scroll">'+(!n?empty('还没有清单项',quick?'打开完整界面添加':'输入一项，或粘贴多行内容'):un.length?'<div class="group">未确认 · '+un.length+'</div>'+un.map(x=>entry(x)).join(''):'<div class="success flex">'+cat('stars')+'<div class="grow"><h3>全部确认，'+(l.art===0?'安心出发！':'做得好！')+'</h3><small>本次清单不会再提醒</small></div>'+btn('reuse','重新使用','','link',l.id)+'</div>')+
 (done.length?'<button class="group" aria-expanded="'+!fold+'" data-act="fold">已确认 · '+done.length+icon(fold?'next':'down')+'</button>'+(fold?'':done.map(x=>entry(x)).join('')):'')+'</div>'+
 (quick?'<div class="foot"><span class="grow">还剩 '+un.length+' 项</span>'+btn('full','完整编辑','next','action')+'</div>':composer(l.id));
}
function render(keep=false){
 const scroll=keep?$('.scroll')?.scrollTop||0:0;
 document.body.className=view;root.classList.toggle('dark',data.dark);
 device.hidden=hidden;panel.innerHTML=active()?detail(active()):home();
 $('#statusbar span').innerHTML='<svg viewBox="0 0 42 15"><path d="M2 11v-1m4 1V8m4 3V6m4 5V3" stroke-width="2.6"/><rect x="22" y="3" width="16" height="9" rx="2"/><path d="M41 6v3M25 7.5h9" stroke-width="3"/></svg>';
 $('.scroll').scrollTop=scroll;const box=$('.composer textarea');if(box&&box.value)resize(box);
 updatePet();toolbar();clock();
}
function closeSheet(){
 layer.hidden=true;layer.innerHTML='';modal=null;panel.inert=false;
}
function sheet(title,body,action=''){
 hidden=false;device.hidden=false;layer.hidden=false;panel.inert=true;
 layer.innerHTML='<form class="sheet" role="dialog" aria-label="'+esc(title)+'"><div class="flex"><h2 class="cut grow">'+esc(title)+'</h2>'+btn('cancel','关闭','close')+'</div>'+body+'<p class="danger" id="err" role="alert" hidden></p>'+(action?'<div class="flex save">'+btn('cancel','取消','','action')+'<button type="submit" class="action primary '+(action.includes('删除')?'danger':'')+'">'+action+'</button></div>':'')+'</form>';
 const f=layer.querySelector('input[type=text]');if(f){f.focus();f.select()}
}
function error(s){const e=$('#err');e.textContent=s;e.hidden=false;e.scrollIntoView({block:'nearest'})}
function option(k,v,i,id='',danger=false){return btn(k,v,i,'option'+(danger?' danger':''),id)}
function timeFields(due){
 delayChoice=due&&due>now()?'custom':'none';
 const d=new Date(delayChoice==='custom'?due:now()+60*M);
 return '<div class="choices">'+[['none','不提醒'],[5,'5 分钟后'],[10,'10 分钟后'],[30,'30 分钟后'],[60,'1 小时后'],['custom','指定时间']].map(([k,label])=>btn('chooseTime',label,'','action '+(k===delayChoice?'selected':''),k)).join('')+'</div><div class="flex" id="dateFields" '+(delayChoice==='custom'?'':'hidden')+'><input class="input grow" type="date" id="date" aria-label="日期" value="'+day(d)+'"><input type="time" class="input grow" aria-label="时间" id="time" value="'+hm(d)+'"></div><p id="estimate"></p>';
}
function targetTime(){
 if(delayChoice==='none')return null;
 if(delayChoice==='custom')return new Date($('#date').value+'T'+$('#time').value+':00').getTime();
 return now()+Number(delayChoice)*M;
}
function estimate(){
 if(!$('#estimate'))return;
 const t=targetTime();
 $('#estimate').textContent=t===null?'不安排提醒，仍可随时核对。':t>now()?'预计提醒时间　'+when(t,true):'请选择未来的日期和时间。';
}
function showSheet(k,id){
 $('#toast').hidden=true;
 const l=byId(id)||active(),x=active()?.items.find(x=>x.id===id);
 modal={k,id,lid:l?.id};
 switch(k){
 case 'more':
  sheet(l.name,option('edit','修改名称和图标','edit',l.id)+(pending(l).length?option('remind',l.due?'修改或取消提醒':'设置提醒','bell',l.id):'')+option('reuse','重新使用','reset',l.id)+option('delete','删除清单','trash',l.id,true));break;
 case 'new':case 'edit':{
  const editing=k==='edit';selectedArt=editing?l.art:0;
  sheet(editing?'编辑清单':'新建清单','<label>清单名称<input type="text" class="input" id="name" autocomplete="off" maxlength="60" placeholder="例如，周末露营" value="'+(editing?esc(l.name):'')+'"></label><label>选择图标</label><div class="icons">'+artData.map(([title],i)=>'<button type="button" data-act="chooseArt" data-id="'+i+'" title="'+title+'" aria-label="'+title+'" class="'+(selectedArt===i?'selected':'')+'">'+art(i)+'</button>').join('')+'</div>'+(editing?'':'<label>清单项（选填）<textarea class="input" id="batch" rows="3" placeholder="一行一项，也可以稍后添加"></textarea></label>'),editing?'保存':'创建清单');break;
 }
 case 'editItem':
  sheet('编辑清单项','<label>名称<input class="input" type="text" id="name" maxlength="500" value="'+esc(x.name)+'"></label>'+option('removeItem','删除此项','trash',x.id,true),'保存');break;
 case 'removeItem':sheet('删除清单项','<p>确定删除「'+esc(x.name)+'」吗？</p>','确认删除');break;
 case 'delete':sheet('删除清单','<p>将删除「'+esc(l.name)+'」和其中的 '+l.items.length+' 项内容，同时取消提醒。此操作无法撤销。</p>','确认删除');break;
 case 'reuse':case 'remind':{
  const reset=k==='reuse';
  sheet(reset?'重新使用清单':'清单提醒','<p>「'+esc(l.name)+'」'+(reset?'将清除本次勾选和旧提醒，保留全部 '+l.items.length+' 项及原有顺序。':'到点只提醒尚未确认的项目，全部确认后自动取消。')+'</p>'+(l.items.length?timeFields(reset?null:l.due):''),reset?'确认重置':'保存');estimate();break;
 }
 case 'settings':sheet('演示设置',option('sound','清单提示音　'+(data.sound?'开启':'关闭'),data.sound?'volume':'mute')+option('theme',data.dark?'切换浅色主题':'切换深色主题',data.dark?'sun':'moon')+option('restore','恢复演示数据','reset')+'<p>这是离线交互原型。三种视图共用本页演示数据，不连接正式客户端。</p><p>提醒只在本页打开时演示。浏览器休眠或限制音频时，提示可能延后或静音。</p>');break;
 case 'restore':sheet('恢复演示数据','<p>清除你在原型中添加的内容，恢复初始清单和待办。正式客户端数据不受影响。</p>','确认恢复');break;
 case 'simulate':{
  const available=ordered().filter(t=>pending(t).length);
  sheet('模拟清单到期','<p>选择一份清单，立即触发一次提醒。稍后提醒也可以用这个入口提前体验。</p>'+available.map(t=>option('fire',t.name+' · 还剩 '+pending(t).length+' 项','bell',t.id)).join(''));break;
 }
 }
}
function touch(l){
 l.modified=now();
 if(!pending(l).length){l.due=null;l.fired=false}
}
function setTime(l,t){l.due=t;l.fired=false}
function commit(l,msg,keep=false){
 if(l)touch(l);
 closeSheet();render(keep);save();syncNotices();schedule();
 if(msg)toast(msg);
}
function splitLines(v){return v.split(/\r\n?|\n/).map(s=>s.trim()).filter(Boolean)}
function submit(e){
 e.preventDefault();if(!modal)return;
 const {k,id,lid}=modal,l=byId(lid),name=$('#name')?.value.trim();
 if(name==='')return error('请先填写名称。');
 switch(k){
 case 'new':{
  const names=splitLines($('#batch').value);
  if(names.some(v=>v.length>500))return error('每个清单项最多 500 个字。');
  const fresh=create(name,selectedArt,names);data.lists.unshift(fresh);current=fresh.id;tab='lists';fold=false;
  commit(fresh,'清单已创建');break;
 }
 case 'edit':l.name=name;l.art=selectedArt;commit(l,'已保存',true);break;
 case 'editItem':l.items.find(x=>x.id===id).name=name;commit(l,'已保存',true);break;
 case 'removeItem':l.items=l.items.filter(x=>x.id!==id);commit(l,'已删除清单项',true);break;
 case 'delete':data.lists=data.lists.filter(y=>y.id!==id);drafts.delete(id);current=null;commit(null,'清单已删除');break;
 case 'reuse':case 'remind':{
  const t=l.items.length?targetTime():null;
  if(t!==null&&!(t>now()))return error('请选择未来的日期和时间。');
  if(k==='reuse'){l.items.forEach(x=>x.done=false);current=l.id;fold=false;drafts.delete(l.id)}
  setTime(l,t);commit(l,t?'将于 '+when(t,true)+' 提醒':k==='reuse'?'已重置，可以重新核对':'已取消提醒');break;
 }
 case 'restore':
  data=demo();drafts.clear();ringing=[];dismissAll();tab='lists';current=null;fold=false;commit(null,'演示数据已恢复');break;
 }
}
function addItems(){
 const input=$('.composer textarea'),l=active(),names=splitLines(input.value);
 if(!names.length){input.focus();return}
 if(names.some(s=>s.length>500))return toast('每项最多 500 个字');
 const added=names.map(s=>item(s));
 drafts.delete(input.dataset.draft);
 if(l)l.items.push(...added);else{data.tasks.unshift(...added);tab='todo'}
 commit(l,names.length>1?'已添加 '+names.length+' 项':'');
 const row=$('[data-row="'+added[0].id+'"]');
 row?.scrollIntoView({block:'nearest'});row?.classList.add('enter');
 $('.composer textarea')?.focus({preventScroll:true});
}
function resize(input){input.style.height='auto';input.style.height=Math.min(input.scrollHeight,83)+'px'}
function playSound(){
 if(!data.sound||!soundCtx)return;
 try{
 const c=soundCtx;
 for(const [i,f] of [784,1046.5].entries()){
  const osc=c.createOscillator(),gain=c.createGain(),at=c.currentTime+i*.13;
  osc.frequency.value=f;gain.gain.setValueAtTime(.001,at);gain.gain.exponentialRampToValueAtTime(.105,at+.015);gain.gain.exponentialRampToValueAtTime(.001,at+.62);
  osc.connect(gain);gain.connect(c.destination);osc.start(at);osc.stop(at+.65);
 }
 }catch{}
}
function schedule(){
 clearTimeout(alarmTimer);
 const times=data.lists.filter(x=>x.due&&!x.fired&&pending(x).length).map(x=>x.due);
 if(times.length)alarmTimer=setTimeout(checkDue,Math.min(2147483640,Math.max(0,Math.min(...times)-now())));
}
function checkDue(){
 const due=ordered().filter(l=>l.due&&!l.fired&&l.due<=now()&&pending(l).length);
 if(due.length){
  due.forEach(l=>{l.fired=true;if(!ringing.includes(l.id))ringing.push(l.id)});
  save();render(true);syncNotices(true);
 }
 schedule();
}
function syncNotices(fresh=false){
 const old=notice.dataset.id;
 ringing=ringing.filter(id=>byId(id)?.fired&&pending(byId(id)).length);
 if(!ringing.length){dismissAll();return}
 const l=byId(ringing[0]),a=pending(l),count=a.length;
 notice.hidden=false;notice.dataset.id=l.id;
 const preview=a.slice(0,3).map(x=>x.name.length>18?x.name.slice(0,18)+'…':x.name).join('、');
 notice.innerHTML='<div class="flex">'+cat('alert')+'<b class="grow cut">'+esc(l.name)+' · 清单提醒</b>'+btn('dismiss','关闭提醒','close')+'</div><h2>还有 '+count+' 项未确认</h2><p>'+esc(preview)+(count>3?'，另有 '+(count-3)+' 项':'')+'</p>'+(ringing.length>1?'<small>还有 '+(ringing.length-1)+' 份清单待核对</small>':'')+'<div class="flex">'+btn('review','立即核对','','action primary',l.id)+btn('snooze','5 分钟后','','action',5)+btn('snooze','10 分钟后','','action',10)+'</div>';
 if(fresh||old!==l.id){
  clearTimeout(closeTimer);animatePet('bell');playSound();
  if(view==='win')closeTimer=setTimeout(()=>dismissOne(),15000);
 }
}
function dismissAll(){clearTimeout(closeTimer);notice.hidden=true;notice.dataset.id='';if($('#pet span').className==='bell')animatePet('')}
function dismissOne(){ringing.shift();syncNotices()}
function simulate(id){
 const l=byId(id);if(!l||!pending(l).length)return toast('没有未确认的项目');
 closeSheet();setTime(l,now());checkDue();
}
function navigate(id=null){
 closeSheet();tab='lists';current=id;fold=false;hidden=false;render();
}
function toggleItem(id){
 const l=active(),x=l?.items.find(x=>x.id===id);if(!x)return;
 const el=$('[data-row="'+id+'"]');if(!el||el.classList.contains('moving'))return;
 const done=!x.done,scroll=$('.scroll').scrollTop;
 const bar=$('.progress .track i');
 const from=bar.style.width;
 x.done=done;touch(l);save();schedule();syncNotices();
 el.classList.toggle('done',done);el.classList.add('moving');el.querySelector('i').innerHTML=done?icon('check'):'';
 const filled=complete(l);if(filled)animatePet('stars');
 const to=100*(l.items.length-pending(l).length)/l.items.length+'%';
 if(!matchMedia('(prefers-reduced-motion:reduce)').matches)bar.animate([{width:from},{width:to}],{duration:185,fill:'forwards'});
 setTimeout(()=>{
  if(!el.isConnected||current!==l.id)return;
  const input=$('.composer textarea'),focus=input&&input===document.activeElement;
  render();$('.scroll').scrollTop=complete(l)?0:scroll;
  if(focus)$('.composer textarea')?.focus({preventScroll:true});
  const target=$('[data-row="'+id+'"]');target?.classList.add('enter');
  if(!done)target?.scrollIntoView({block:'nearest'});
 },matchMedia('(prefers-reduced-motion:reduce)').matches?0:185);
}
function changeView(k){
 closeSheet();view=k;hidden=false;
 if(k==='quick'&&tab==='history')tab='todo';
 render();if(ringing.length){clearTimeout(closeTimer);notice.dataset.id='';syncNotices()}
}
function toggleTheme(){data.dark=!data.dark;save();root.classList.toggle('dark',data.dark);render(true);if(modal?.k==='settings')showSheet('settings')}
function act(a,id,el){
 switch(a){
 case 'win':case 'phone':case 'quick':changeView(a);break;
 case 'full':changeView('phone');break;
 case 'min':mini=!mini;toolbar();break;
 case 'theme':toggleTheme();break;
 case 'sound':data.sound=!data.sound;save();showSheet('settings');if(data.sound)playSound();break;
 case 'pet':case 'hide':hidden=!hidden;device.hidden=hidden;break;
 case 'tab':tab=id;current=null;render();break;
 case 'open':navigate(id);break;
 case 'back':navigate();break;
 case 'fold':fold=!fold;render(true);break;
 case 'task':{const t=data.tasks.find(x=>x.id===id);t.done=!t.done;commit(null,t.done?'已完成':'已恢复');break}
 case 'add':addItems();break;
 case 'check':toggleItem(id);break;
 case 'cancel':closeSheet();break;
 case 'chooseArt':selectedArt=+id;layer.querySelectorAll('.icons button').forEach(b=>b.classList.toggle('selected',b===el));break;
 case 'chooseTime':
  delayChoice=id;layer.querySelectorAll('.choices button').forEach(b=>b.classList.toggle('selected',b===el));$('#dateFields').hidden=id!=='custom';$('#err').hidden=true;estimate();break;
 case 'simulate':
  if(ringing.length){syncNotices();break}
  if(active())simulate(current);
  else if(!data.lists.some(l=>pending(l).length))toast('没有未确认的项目');
  else showSheet('simulate');break;
 case 'fire':simulate(id);break;
 case 'dismiss':dismissOne();break;
 case 'review':dismissOne();navigate(id);break;
 case 'snooze':{
  const l=byId(ringing[0]);if(!l)break;
  setTime(l,now()+Number(id)*M);dismissOne();save();schedule();render(true);toast('已推迟到 '+when(l.due,true));break;
 }
 default:showSheet(a,id);
 }
}
let longPress,ignoreUntil=0;
document.addEventListener('pointerdown',e=>{
 try{soundCtx??=new AudioContext();if(soundCtx.state==='suspended')soundCtx.resume()}catch{}
 const open=e.target.closest('[data-act=open]');
 if(!open||view==='quick'||e.button!==0)return;
 longPress=setTimeout(()=>{ignoreUntil=now()+650;showSheet('more',open.dataset.id)},600);
});
for(const k of ['pointerup','pointercancel','pointermove','scroll'])document.addEventListener(k,()=>clearTimeout(longPress),true);
document.addEventListener('contextmenu',e=>{
 const b=e.target.closest('[data-act=open]');if(b&&view!=='quick'){e.preventDefault();clearTimeout(longPress);showSheet('more',b.dataset.id)}
});
document.addEventListener('click',e=>{
 if(now()<ignoreUntil)return;
 if(e.target===layer){closeSheet();return}
 const el=e.target.closest('[data-act]');if(el)act(el.dataset.act,el.dataset.id,el);
});
document.addEventListener('input',e=>{
 if(e.target.dataset.draft){drafts.set(e.target.dataset.draft,e.target.value);resize(e.target)}
 if(e.target.id==='date'||e.target.id==='time')estimate();
});
layer.addEventListener('submit',submit);
document.addEventListener('keydown',e=>{
 if(e.isComposing||e.keyCode===229)return;
 if(e.key==='Escape'){
  if(!notice.hidden)dismissOne();else if(modal)closeSheet();else if(current)navigate();else if(view==='win'){hidden=!hidden;device.hidden=hidden}
 }
 if(e.key==='Enter'&&!e.shiftKey&&e.target.dataset.draft){e.preventDefault();addItems()}
});
document.addEventListener('visibilitychange',()=>{if(!document.hidden)checkDue()});
window.addEventListener('focus',checkDue);
setInterval(()=>{clock();if($('#estimate')&&delayChoice!=='none'&&delayChoice!=='custom')estimate()},1000);
save();render();checkDue();
