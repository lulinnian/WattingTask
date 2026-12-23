const fs=require('fs'),path=require('path'),{createCanvas,loadImage,GlobalFonts}=require('@napi-rs/canvas'),{spawn}=require('child_process'),{once}=require('events')
process.chdir(path.resolve(__dirname,'../..'))
const tmp='.local/promo',W=1080,H=1920,F=30,D=24,pi=Math.PI
fs.mkdirSync(tmp,{recursive:true})
GlobalFonts.registerFromPath('C:/Windows/Fonts/msyhbd.ttc','BoldCN')
GlobalFonts.registerFromPath('C:/Windows/Fonts/msyh.ttc','BookCN')
const C=createCanvas(W,H),g=C.getContext('2d'),ink='#31262a',red='#b34327',cream='#fff7e6',gold='#ffc454',cl=x=>Math.min(1,Math.max(0,x)),ease=x=>1-(1-cl(x))**3
const poses={look:[2,24],type:[1,24],bell:[2,60],stars:[1.5,30],fish:[6,144],annoyed:[1.5,24],nod:[1.5,30],sleep:[3,24],wake:[.5,15]}
const sprites={},bg=[],frames=[0,3,7,11,14,15.5,21,24]
function box(x,y,w,h,r,col,stroke=null,l=3){g.beginPath();g.roundRect(x,y,w,h,r);g.fillStyle=col;g.fill();if(stroke){g.strokeStyle=stroke;g.lineWidth=l;g.stroke()}}
function txt(s,x,y,size,col=ink,font='BoldCN',align='center'){g.font=size+'px '+font;g.textAlign=align;g.textBaseline='middle';g.fillStyle=col;g.fillText(s,x,y)}
function oval(x,y,a,b,c){g.fillStyle=c;g.beginPath();g.ellipse(x,y,a,b,0,0,2*pi);g.fill()}
function line(pts,col,l=6){g.beginPath();pts.forEach(([x,y],i)=>i?g.lineTo(x,y):g.moveTo(x,y));g.strokeStyle=col;g.lineWidth=l;g.lineCap='round';g.lineJoin='round';g.stroke()}
function star(x,y,r,c,a=0){g.save();g.translate(x,y);g.rotate(a);g.fillStyle=c;g.beginPath();for(let i=0;i<8;i++){let k=i%2?r*.26:r;g.lineTo(k*Math.cos(i*pi/4),k*Math.sin(i*pi/4))}g.closePath();g.fill();g.restore()}
function cat(k,t,x,y,w){let [d,n]=poses[k],i=Math.floor(Math.max(0,t)%d/d*n),im=sprites[k],s=im.width/12;g.drawImage(im,i%12*s,Math.floor(i/12)*s,s,s,x-w/2,y-w/2,w,w)}
function badge(s,x,y,w,col=ink,fg=cream){box(x-w/2,y-38,w,76,38,col);txt(s,x,y-1,36,fg)}
function scene(t){
let j=frames.findIndex(v=>v>t)-1,u=t-frames[j],night=j===3||j===4,fg=night?cream:ink,accent=night?gold:red
g.drawImage(bg[night?1:j===5?2:0],0,0)
g.save();g.translate(0,(1-ease(u/.32))*33)
let h=[['我招了只猫','专门催我下班'],['下班前有件事','得先记下来'],['我敲键盘','它也敲'],['到点了！','周报发了吗？'],['发了！','打个勾，下班'],['我才刚打完勾','它就去摸鱼了'],['记事簿','']][j]
if(j!==6){
badge(['记事簿  ×  小黑猫','17:30','17:42','18:00','18:01','18:02'][j],540,254,j===0?358:186,night?gold:ink,night?ink:cream)
txt(h[0],540,435,104,fg)
if(u>.36||j===0){let a=j===0?1:ease((u-.36)/.22);g.globalAlpha=a;txt(h[1],540,587+30*(1-a),118,accent);g.globalAlpha=1}
}
g.restore()
let y=1060
for(let i=0;i<5;i++){let x=[124,893,163,926,810][i];star(x,[780,738,1190,1120,1335][i]+14*Math.sin(t*3+i),[25,37,16,23,18][i]*(1+.17*Math.sin(t*4+i)),night?'#ffcd78':j===5?'#fff8dd':'#d07746',.23*Math.sin(i+t))}
if(j===0){
oval(540,1330,320,43,'#bc69242b');cat(u<1.5?'annoyed':'look',u<1.5?u:u-1.5,535,1010,698)
g.save();g.translate(536,1450);g.rotate(-.047);badge('「 到点我就摇铃。 」',0,0,480,'#fffdf4',ink);g.restore()
}else if(j===1){
cat('look',u,538,868,436)
let x=100,yy=1060;box(x,yy+13,880,308,52,'#733b231e');box(x,yy,880,308,52,'#fffcf9','#ad795a')
let n=Math.max(0,Math.floor((u-.55)*5)),s='下班前发周报'.slice(0,n)
txt(s,153,yy+83,58,'#50382c','BookCN','left')
if(u<3.05&&Math.floor(u*4)%2===0)box(155+g.measureText(s).width,yy+52,4,66,2,'#915636')
box(143,yy+167,260,100,30,'#f3e2ce');txt(u<2.2?'1 天后':'30 分钟',251,yy+217,39,'#854b2d')
line([[348,yy+211],[358,yy+222],[368,yy+211]],'#854b2d',5);box(662,yy+167,274,100,30,u>3.03?'#73402b':'#915636');txt('＋ 添加',799,yy+217,47,'white')
tap(u-2.18,332,1285);tap(u-3,813,1284)
if(u>3.04){g.globalAlpha=ease((u-3.04)/.25);badge('已添加 · 今天 18:00',540,1470,476);g.globalAlpha=1}
}else if(j===2){
oval(540,1330,318,45,'#bc69242b');cat('type',u*1.28,540,1020,720)
for(let k=0;k<3;k++){let a=(u*2.2+k/3)%1;g.globalAlpha=Math.sin(pi*a);txt('哒',220+k*300,920-130*a-(k%2)*90,56,red);g.globalAlpha=1}
badge('Windows  ·  开启键盘互动',540,1470,565)
}else if(j===3){
cat('bell',u,540,880,530);reminder(u,false)
}else if(j===4){
cat('stars',u,540,948,630);box(140,1280,800,162,46,'#393946');oval(225,1360,38,38,gold);line([[206,1361],[222,1376],[246,1345]],ink,8);txt('下班前发周报',300,1359,51,cream,'BookCN','left');line([[294,1362],[622,1362]],cream,4);txt('已完成',805,1360,40,gold)
}else if(j===5){
for(let i=0;i<7;i++){let x=(i*197+u*23)%1300-100;line([[x,1240+i*57],[x+65,1240+i*57]],'#fff6d399',7)}
cat('fish',u,518,1055,827)
if(u>2.3){g.save();g.translate(530,1520);g.rotate(-.04);badge('「 这叫劳逸结合。 」',0,0,514,'#fff9ec',ink);g.restore()}
}else{
cat('nod',u,540,620,560);txt('记事簿',540,1024,164,ink);txt('待办我来记，你准点下班。',540,1212,56,red)
badge('Windows  /  Android',540,1395,512);txt('小黑猫桌宠仅限 Windows 端',540,1511,34,'#735747','BookCN')
}
if(j>0&&u<.2){let p=ease(u/.2);g.fillStyle=j===5?'#ffcc70':j===3?'#302d3d':'#f1ac69';g.fillRect(0,0,W,H*(1-p))}
}
function tap(t,x,y){if(t<0||t>.45)return;g.globalAlpha=1-t/.45;oval(x,y,28+130*t,28+130*t,'#ffc57988');g.beginPath();g.arc(x,y,28+130*t,0,pi*2);g.strokeStyle='#ffcb79';g.lineWidth=7;g.stroke();g.globalAlpha=1}
function reminder(u){
let y=1105+(1-ease(u/.4))*85;box(102,y,876,409,53,'#272832','#77727b');g.setLineDash([12,13]);box(122,y+20,836,369,43,'#272832','#776c6b');g.setLineDash([])
cat('bell',u,190,y+80,94);txt('待办提醒',254,y+81,39,gold,'BoldCN','left');txt('收起',838,y+81,35,gold)
txt('下班前发周报',168,y+188,62,cream,'BoldCN','left')
box(157,y+267,164,90,26,gold);txt('完成',239,y+312,43,ink);txt('10 分钟',460,y+312,39,gold);txt('1 小时',665,y+312,39,gold);txt('明天',847,y+312,39,gold);tap(u-2.63,234,y+320)
}
function paper(a,b,i){
let c=createCanvas(W,H),p=c.getContext('2d'),grad=p.createLinearGradient(0,0,300,H);grad.addColorStop(0,a);grad.addColorStop(1,b);p.fillStyle=grad;p.fillRect(0,0,W,H)
p.fillStyle=['#ffffff50','#ffffff09','#ffffff45'][i];p.beginPath();p.arc(540,1080,474,0,pi*2);p.fill()
if(i===2){p.fillStyle='#91c9c2';p.beginPath();p.ellipse(540,1710,1200,520,0,0,pi*2);p.fill()}
let bits=p.getImageData(0,0,W,H),data=bits.data,seed=87;for(let n=0;n<data.length;n+=4){seed=(Math.imul(seed,1664525)+1013904223)>>>0;let v=(seed/4294967296-.5)*10;for(let k=0;k<3;k++)data[n+k]+=v}p.putImageData(bits,0,0)
p.strokeStyle=i===1?'#fff4dc40':'#fff9ecdd';p.lineWidth=5;p.setLineDash([15,18]);p.beginPath();p.roundRect(40,45,1000,1830,72);p.stroke();return c
}
async function main(){
for(const k in poses)sprites[k]=await loadImage('sources/desktop/src/main/resources/pet/'+k+'.png')
bg.push(paper('#fff1d8','#f8c481',0),paper('#272739','#464461',1),paper('#fff2cf','#f8ca87',2))
let sheet=createCanvas(1080,960),ctx=sheet.getContext('2d')
for(let [i,t] of [1,5.6,8.2,12,14.7,17.4,19.7,22.4].entries()){scene(t);ctx.drawImage(C,i%4*270,Math.floor(i/4)*480,270,480);if(!i)fs.writeFileSync('out/记事簿-宣传封面.png',C.toBuffer('image/png'))}
fs.writeFileSync(tmp+'/proof.jpg',sheet.toBuffer('image/jpeg',95))
if(process.argv.includes('--proof'))return
const ff=process.argv[2],p=spawn(ff,['-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgba','-s','1080x1920','-r','30','-i','-','-i',tmp+'/music.wav','-c:v','libx264','-threads','4','-preset','veryfast','-crf','17','-pix_fmt','yuv420p','-c:a','aac','-b:a','192k','-movflags','+faststart','out/记事簿-小黑猫催我下班.mp4'],{stdio:['pipe','inherit','inherit']})
for(let i=0;i<D*F;i++){scene(i/F);if(!p.stdin.write(Buffer.from(C.data())))await once(p.stdin,'drain');if(i%120===0)console.log(i/F)}
p.stdin.end();process.exitCode=(await once(p,'exit'))[0]
}
main()
