// Nerveforge 3.0 • deterministic mono synthesis. Run once with Node.js + ffmpeg.
const fs=require('node:fs'),path=require('node:path'),exec=require('node:child_process').execFileSync;
const base=path.join(__dirname,'../src/main/resources/assets/sandevistan');
const rate=48000, tau=2*Math.PI;
let seed=0x46524e;
const noise=()=>((seed=(Math.imul(seed,1664525)+1013904223)>>>0)/2147483648)-1;
const sine=t=>Math.sin(tau*t), sat=t=>Math.tanh(t*1.35);
const bank={};
let pcm;
function add(start,duration,gain,source,attack=.004,release=.02){
 const n=Math.floor(duration*rate), pos=Math.round(start*rate);
 for(let i=0;i<n&&pos+i<pcm.length;i++){
   const t=i/rate,u=i/n;
   const amp=Math.min(1,t/attack,(duration-t)/release);
   pcm[pos+i]+=gain*amp*amp*(3-2*amp)*source(t,u);
 }
}
function chirp(start,duration,a,b,gain,decay=1.6){
 add(start,duration,gain,(t,u)=>{
  const phase=t*(a+(b-a)*u*.5);
  return Math.exp(-u*decay)*(.82*sine(phase)+.12*sine(phase*2)+.06*sine(phase*3));
 });
}
function air(start,len,amp,rate=.26){
 let smoothed=0,base=0;
 add(start,len,amp,(t,u)=>{
  smoothed+=rate*(noise()-smoothed);
  base+=.021*(smoothed-base);
  return (smoothed-base)*Math.sin(Math.PI*u)**.8;
 });
}
function lock(at,gain=1){
 chirp(at,.073,720,128,gain*.5,4);
 chirp(at,.09,2531,2290,gain*.32,7);
 air(at,.037,gain*.86,.64);
}
function motif(start,notes,space=.068,gain=.54){
 notes.forEach((f,i)=>{
  chirp(start+i*space,.14,f,f,gain,3);
  chirp(start+.027+i*space,.116,f*1.5,f*1.5,gain*.16,3);
 });
}
function piston(start,reverse=false){
 const low=reverse?465:118,high=reverse?105:514;
 lock(start,.65);
 air(start,.27,.68,.38);
 chirp(start,.27,low,high,.38,.35);
 for(let j=0;j<6;j++)chirp(start+.033*j,.03,1010,900,.21);
 lock(start+.24,1.08);
}
function rumble(start,len,gain){
 add(start,len,gain,(t,u)=>sine(45*t+4.4*(1-Math.exp(-t*28)))*Math.exp(-u*4.4),.002,.066);
 air(start,len*.68,gain*.96,.14);
}
function levels(buf){
 let peak=0,sum=0;
 for(let v of buf){peak=Math.max(peak,Math.abs(v));sum+=v*v;}
 return [peak,Math.sqrt(sum/buf.length)];
}
function cue(id,seconds,db,draw){
 pcm=new Float32Array(Math.round(seconds*rate));
 draw();
 for(let i=0;i<pcm.length;i++)pcm[i]=sat(pcm[i]);
 const [peak,rms]=levels(pcm);
 const gain=Math.min(.72/peak,10**(db/20)/rms);
 for(let i=0;i<pcm.length;i++)pcm[i]*=gain;
 let file=path.join(base,'sounds',id+'.ogg');
 const fmt=['-f','f32le','-ar',rate,'-ac',1];
 exec('ffmpeg',['-y','-v','error',...fmt,'-i','pipe:0','-c:a','libvorbis','-q:a',6,file],{input:Buffer.from(pcm.buffer)});
 const data=exec('ffmpeg',['-v','error','-i',file,...fmt,'pipe:1']);
 const decoded=new Float32Array(data.buffer,data.byteOffset,data.byteLength/4);
 const [p,r]=levels(decoded);
 if(p>.97||r<.008||Math.abs(decoded.length-pcm.length)>(id==="hum"?0:1024)||Math.abs(decoded.at(-1)-decoded[0])>.025)throw Error('Invalid audio '+id);
 console.log(id,decoded.length,p.toFixed(3),(20*Math.log10(r)).toFixed(1)+' dBFS');
 bank[id]={subtitle:'subtitles.sandevistan.'+id,sounds:['sandevistan:'+id]};
}
cue('start',.66,-19,()=>{lock(0);chirp(.015,.42,97,729,.37);air(.02,.38,.55);motif(.14,[311,466,932]);rumble(.27,.38,.67)});
cue('stop',.54,-20,()=>{chirp(0,.35,659,92,.53);air(0,.38,.67,.2);lock(.33,.6);chirp(.29,.23,133,67,.37)});
cue('hum',2,-30,()=>{
 // Integer-cycle harmonics and 2 Hz sidebands meet at a common zero crossing.
 for(let i=0;i<pcm.length;i++){
  const t=i/rate;
  pcm[i]=(.63+.21*sine(t*2))*sine(81*t)+.18*sine(161*t)+.09*sine(244*t)+.04*sine(567*t);
 }
});
cue('warn',.41,-21,()=>{motif(0,[831,831,1245],.115);chirp(.04,.31,156,111,.17)});
cue('overload',.91,-18,()=>{rumble(0,.85,1);chirp(.025,.69,978,48,.43);for(let i=0;i<9;i++){let t=.04+i*.076;air(t,.058,.88,.65);chirp(t,.046,335-i*18,77,.53)}});
cue('ready',.34,-24,()=>motif(0,[466,698,932],.087));
cue('install',1.33,-22,()=>{piston(0);chirp(.18,.71,224,341,.14,.3);air(.21,.76,.31,.16);for(let j=0;j<3;j++)lock(.38+j*.205,.54);piston(.93,true);motif(1.04,[622,932])});
cue('eyes_on',.31,-23,()=>{air(0,.23,.47,.54);chirp(.005,.15,466,1245,.55);motif(.08,[932,1245])});
cue('eyes_off',.26,-24,()=>{chirp(0,.19,1245,466,.54);lock(.145,.47)});
cue('scan',.16,-28,()=>{chirp(0,.085,932,932,.55);chirp(.045,.109,1397,1397,.46,3)});
cue('extend',.37,-20,()=>piston(.005));
cue('retract',.37,-21,()=>piston(.005,true));
cue('slash',.36,-21,()=>{air(0,.19,1.4,.48);chirp(.015,.16,473,91,.32);chirp(.078,.27,1864,1397,.23,4);lock(.127,.36)});
cue('wire',.48,-21,()=>{air(0,.25,.71,.65);chirp(0,.131,333,1262,.43);chirp(.121,.34,1233,401,.34,3);chirp(.13,.31,1830,902,.24,4)});
cue('dash',.39,-20,()=>{air(0,.32,1.25,.25);chirp(.01,.29,320,61,.38);rumble(.086,.29,.69)});
cue('spring',.39,-20,()=>{lock(0);chirp(0,.24,214,792,.37);air(.025,.29,1.05);rumble(.05,.33,.6)});
cue('land',.29,-21,()=>{lock(0);lock(.055,.54);rumble(.004,.28,.84)});
cue('shockwave',.81,-18,()=>{rumble(0,.8,1);chirp(.03,.41,377,73,.53);air(.038,.63,1.14,.28);for(let i=0;i<5;i++)lock(.061+i*.069,.51/(1+i*.36))});
cue('link_open',.215,-26,()=>{chirp(0,.16,273,476,.38);motif(0,[622,932],.056)});
cue('link_close',.183,-27,()=>{chirp(0,.14,466,155,.53);lock(.066,.36)});
cue('select',.068,-30,()=>{chirp(0,.06,1109,988,.42,3);air(0,.033,.41)});
cue('unlock',.51,-22,()=>{lock(.004);motif(.02,[466,622,932,1245]);chirp(.156,.34,233,233,.28,2)});
cue('denied',.21,-25,()=>{chirp(0,.09,311,261,.56);chirp(.091,.11,277,196,.56)});
fs.writeFileSync(path.join(base,'sounds.json'),JSON.stringify(bank,null,2)+'\n');
