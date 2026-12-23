// Optional asset build only. Run with Playwright on NODE_PATH and Edge installed.
const {chromium}=require('playwright');
const fs=require('fs'),path=require('path');
const output=path.resolve(__dirname,'../sources/desktop/src/main/resources/pet');
const poses=[
 ['idle',0,4,48],['type',1,1,24],['tea',2,4,72],['sleep',3,3,24],
 ['wake',4,.5,15],['bell',5,2,60],['fish',6,6,144],['nod',0,1.5,30],
 ['stars',0,1.5,30],['drag',0,1,16],['hover',0,1,16],['annoyed',0,1.5,24],
 ['stretch',0,3,48],['night',1,2,48],['look',0,2,24]
];
(async()=>{
 const browser=await chromium.launch({channel:'msedge',headless:true,args:['--disable-background-networking','--disable-extensions','--no-first-run']});
 try{
  fs.mkdirSync(output,{recursive:true});
  const page=await browser.newPage();
  await page.goto(require('url').pathToFileURL(path.resolve(__dirname,'../docs/prototype/cat-studio.html')).href);
  for(const pose of poses){
   const data=await page.evaluate(async ([name,n,secs,count])=>{
    const host=document.createElement('div'),draw=puppet(host),svg=host.firstElementChild;
    const part=k=>svg.querySelector('[data-k='+k+']');
    const canvas=document.createElement('canvas'),ctx=canvas.getContext('2d'),size=176;
    canvas.width=size*12;canvas.height=size*Math.ceil(count/12);
    svg.setAttribute('width',size);svg.setAttribute('height',size);
    if(name==='stars')svg.insertAdjacentHTML('beforeend','<g id="spark" fill="#ffbf40" stroke="white" stroke-width="2"><path d="M9 17l3 8 7 3-7 3-3 8-3-8-7-3 7-3Z"/><path d="M99 23l4 11 9 4-9 4-4 11-4-11-9-4 9-4Z"/></g>');
    if(name==='drag')part('body').insertAdjacentHTML('afterend','<path d="M33 89v13M68 89v13" stroke="white" stroke-width="18"/><path d="M33 89v13M68 89v13" stroke="#201f25" stroke-width="12"/>');
    for(let i=0;i<count;i++){
     const f=i/count,t=f*secs,v=Math.sin(Math.PI*f),s=wave(f),set=(key,value)=>part(key).setAttribute('transform',value);
     draw(n,n===1?t+.2:t,n===1?2*t:0);
     if(['nod','stars','stretch','night'].includes(name)){
      part('closed').style.display='';part('eyes').style.display='none';
      part('closed').setAttribute('d','M32 49q6 -8 13 0M59 49q6 -8 13 0');
      part('mouth').setAttribute('d','M47 59q5 7 10 0');
      if(name==='stars')svg.querySelector('#spark').setAttribute('transform','translate(0 '+(s*5)+')');
      if(name==='nod'||name==='stars')set('head','translate(0 '+(7*s*s)+') rotate('+s*5+' 52 60)');
      else{
       part('mouth').setAttribute('d','M49 60a3 '+(1+5*v)+' 0 1 0 6 0a3 '+(1+5*v)+' 0 1 0 -6 0');
       set('head','translate(0 '+(-7*v)+') rotate('+v*8+' 52 60)');
       if(name==='stretch')for(const sign of [-1,1])set(sign<0?'left':'right','translate('+(52+sign*(16+26*v))+' '+(90-30*v)+') rotate('+sign*v*55+')');
      }
     }
     if(name==='drag')for(const sign of [-1,1])set(sign<0?'left':'right','translate('+(52+sign*23+s*4)+' 86) rotate('+s*14+')');
     if(name==='hover'||name==='look'){
      set('head','translate(0 -4) rotate('+(name==='hover'?4:9*s)+' 52 60)');
      set('pupils','translate('+4*s+' -1)');set('lids','translate(0 -4)');
     }
     if(name==='annoyed'){set('lids','translate(0 4)');set('pupils','translate(5 2)');set('head','rotate(-9 52 60)')}
     const image=new Image();
     image.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(new XMLSerializer().serializeToString(svg));
     await image.decode();ctx.drawImage(image,(i%12)*size,Math.floor(i/12)*size);
    }
    return canvas.toDataURL().split(',')[1];
   },pose);
   fs.writeFileSync(path.join(output,pose[0]+'.png'),Buffer.from(data,'base64'));
  }
 }finally{await browser.close()}
})();
