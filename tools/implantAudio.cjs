// Node 20+, ffmpeg. Arguments: original start, monowire pack and quickhack MP3s.
const fs=require('node:fs'),path=require('node:path'),run=require('node:child_process').execFileSync;
const base=path.join(__dirname,'../src/main/resources/assets/sandevistan');
const bank=JSON.parse(fs.readFileSync(base+'/sounds.json'));
const R=48000, tau=Math.PI*2, sin=x=>Math.sin(tau*x), N=s=>Math.round(s*R);
function read(file){
 const b=run('ffmpeg',['-v','error','-i',file,'-ac','1','-ar','48000','-f','f32le','-'],{maxBuffer:8e6});
 return new Float32Array(b.buffer,b.byteOffset,b.length/4);
}
const [start,wire,hack]=process.argv.slice(2).map(read);
let seed=332, out, detune;
const noise=()=>((seed=Math.imul(seed,1664525)+1013904223>>>0)/2147483648)-1;
const ramp=u=>u<=0?0:u>=1?1:u*u*(3-2*u);
function layer(at,d,g,fn,a=.003,r=.029){
 const n=N(d),p=N(at);
 for(let i=0;i<n&&i+p<out.length;i++){
  const t=i/R;
  out[i+p]+=g*ramp(t/a)*ramp((n-i)/(R*r))*fn(t,i/n,i);
 }
}
// Damped resonators, modulated servos, air and plate transients.
function sweep(at,d,f,h,g,decay=3,grit=.12){
 let phase=0;
 layer(at,d,g,(t,u)=>{
  phase+=detune*(h+(f-h)*(1-u)**3)*(1+.009*sin(25*t))/R;
  return Math.exp(-u*decay)*Math.tanh(1.35*sin(phase+grit*sin(phase*2.013))+.21*sin(phase*1.005));
 });
}
function air(at,d,lo,hi,g,attack=.015,rate=0){
 let a=0,b=0,k=1-Math.exp(-tau*lo/R),l=1-Math.exp(-tau*hi/R);
 layer(at,d,g,(t,u)=>{
  let x=noise();a+=k*(x-a);b+=l*(x-b);
  return (b-a)*(rate?.62+.38*sin(t*rate+u*u*5):1)*Math.exp(-2*u);
 },attack,d*.38);
}
function metal(at,f,g,d=.15){
 air(at,.044,1400,9400,g*.77,.0009);
 for(const ratio of [1,1.51,2.77,4.14]){
  const freq=f*ratio*detune*(1+noise()*.023);
  layer(at,d,g*.34/Math.sqrt(ratio),(t,u)=>sin(t*freq)*Math.exp(-u*7),.0008);
 }
 sweep(at,d,135,79,g*.23,6);
}
function sub(at,g,d=.32){sweep(at,d,111,48,g*.72,5,.075);air(at,d,70,480,g*3,.002);}
function motor(at,d,a,b,g){
 sweep(at,d,a,b,g*.24,1.7,.44);
 sweep(at,d,a*2.02,b*2.02,g*.09,2.4);
 air(at,d,430,4800,g*1.72,.009,77);
}
function clip(src,a,b,at=0,g=1,speed=1,fade=.045){
 layer(at,(b-a)/speed,g,(_,u,i)=>{
  const x=a*R+i*speed,j=Math.floor(x);
  return (src[j]||0)*(1-x+j)+(src[j+1]||0)*(x-j);
 },.002,fade);
}
function render(id,d,db,count,make,loop=false){
 if(process.env.NF_LEGS_ONLY==='1' && id!=='double_jump' && id!=='air_dash')return;
 const sounds=[];
 for(let v=0;v<count;v++){
  detune=count===1?1:[.954,1.02,1.078, .91,1.13][v];
  out=new Float32Array(N(d));make(v);
  // Remove subsonic DC, add short diffuse reflections. Keep loop periodic.
  if(!loop){
   let last=0;
   for(let i=0;i<out.length;i++){
    last+=.004*(out[i]-last);out[i]-=last;
    for(const j of [823,1507,2473])if(i>=j)out[i]+=out[i-j]*(j===1507?-.073:.079);
    out[i]*=ramp(i/96)*ramp((out.length-i)/Math.min(1900,out.length*.19));
   }
  }
  let max=0,energy=0;
  for(let i=0;i<out.length;i+=2400){
   let sum=0;
   for(let j=i;j<Math.min(i+2400,out.length);j++){max=Math.max(max,Math.abs(out[j]));sum+=out[j]**2;}
   energy=Math.max(energy,Math.sqrt(sum/2400));
  }
  if(!(energy>0))throw Error(id);
  const gain=Math.min(10**(db/20)/energy,1.16/max);
  for(let i=0;i<out.length;i++)out[i]=.79*Math.tanh(gain*out[i]);
  const name=v?id+'_'+v:id;
  run('ffmpeg',['-y','-v','error','-f','f32le','-ar','48000','-ac','1','-i','-','-c:a','libvorbis','-q:a','5',base+'/sounds/'+name+'.ogg'],{input:Buffer.from(out.buffer)});
  sounds.push('sandevistan:'+name);
 }
 bank[id]={subtitle:bank[id]?.subtitle||'subtitles.sandevistan.'+id,sounds};
}
render('start',2.22,-12,1,()=>{clip(start,0,2.19,0,1,1,.4);sub(.81,.12);});
render('stop',.8,-15,1,()=>{clip(start,3.39,4.17,0,1.8);motor(0,.35,162,52,.09);air(.11,.6,110,2200,.31);});
render('hum',4,-24,1,()=>{
 for(let i=0;i<out.length;i++){
  const t=i/R;
  out[i]=.32*sin(58*t+.21*sin(.75*t))+.2*sin(59.5*t)+.18*sin(116*t+.4*sin(7*t))+
   .12*sin(175*t+.54*sin(12*t))+.045*sin(462*t+1.4*sin(29*t))+.034*sin(874*t+1.9*sin(2*t));
 }
},true);
render('warn',.47,-18,1,()=>{for(const t of [0,.17]){sweep(t,.16,691,610,.23);clip(hack,.215,.341,t,.32,.93);air(t,.15,1100,6500,.23,.002,54);}});
render('overload',1.22,-12,1,()=>{sub(0,1,.75);clip(start,1.37,2.4,0,1,.84);motor(0,.87,440,40,.44);air(0,1.16,180,4300,.82,.004,19);for(let i=0;i<6;i++)metal(.07*i+i*i*.008,750-i*117,.5-i*.055);});
render('wire_on',.68,-15,1,()=>{clip(wire,2.86,3.52);motor(.02,.23,145,550,.12);});
render('wire_off',.55,-17,1,()=>{clip(wire,6,6.53);motor(0,.25,480,88,.13);});
render('wire',.48,-14,5,v=>{
 const [a,b]=[[0,.44],[.52,.98],[6.68,7.14],[7.18,7.63],[11.82,12.29]][v];
 clip(wire,a,b,0,1,1,.075);sweep(.018,.28,1470,275,.04,3);
});
render('hack',.51,-18,1,()=>clip(hack,0,.56,0,1,1.16,.045));
for(const [id,f] of [['extend',1],['retract',-1],['grip_on',2],['grip_off',-2]]){
 render(id,.35,-15,2,v=>{
  const heavy=Math.abs(f)>1,t=.21+v*.025;
  clip(wire,heavy?12.68:1.04,heavy?12.94:1.32,0,.66,detune);
  clip(wire,f>0?5.39:3.26,f>0?5.64:3.52,.055,.53,detune);
  metal(0,heavy?195:441,.8);motor(.02,t,f>0?105:520,f>0?550:95,heavy?.22:.13);
  air(.053,t,720,heavy?2800:8400,.6,.04);
  metal(t,heavy?120:711,.56,.13);if(heavy)sub(t,.74,.12);
 });
}
render('slash',.33,-15,4,v=>{
 clip(start,.064,.416,0,.6,1.12*detune);air(0,.307,225,3700+v*750,.9,.071);sweep(0,.24,220+v*35,70,.105,2);
 metal(.042,.8*(950+v*160),.42,.26);
});
render('cut',.22,-16,3,v=>{clip(wire,5.08,5.31,0,.94,detune);metal(.001,700+v*130,1);air(.01,.19,80,4800,.82,.002,49);sub(0,.68,.18);});
render('knuckle',.36,-13,3,v=>{clip(wire,9.24,9.58,0,.9,.84*detune);sub(.01,1);metal(0,175,.83);air(0,.31,190,2550,1.4,.001);metal(.075+v*.011,292,.56);});
render('dash',.39,-16,2,()=>{air(0,.36,165,5790,1,.055);motor(0,.23,122,660,.19);sub(.04,.5);});
for(const [id,f] of [['quake',80],['shockwave',132],['land',181]]){
 render(id,id==='land'?.32:.78,-14,2,v=>{
  clip(wire,id==="land"?5.31:9.52,id==="land"?5.57:10,0,.81,.82*detune);sub(.005,1,.48);air(0,.62,85,1950,1.46,.003,13);
  for(let i=0;i<6;i++)metal(i*.026*(1+.15*v),f*(1+Math.abs(noise())*3),.7/(1+i*.43));
 });
}
render('berserk',1.13,-12,1,()=>{clip(start,.85,1.68,0,.74,.78);clip(wire,12.67,13.21,0,.52,.71);sub(0,1.25,.84);for(let i=0;i<4;i++){motor(i*.066,.65,48+i*14,139+i*4,.31);metal(i*.098,138+i*55,.8);}air(.18,.91,100,2680,1,.03,32);sub(.39,1);});
render('rage_end',.86,-15,1,()=>{clip(start,2.91,3.54,0,1,.89);motor(0,.55,168,41,.52);metal(.086,165,.85);air(.06,.77,460,4820,.86,.008,18);sub(.43,.58);});
// Two short actuator clicks and an ascending air charge, versus a horizontal turbine rush.
render('double_jump',.43,-15,3,v=>{
 metal(0,387+v*27,.48,.115);metal(.059,657,.39,.115);
 clip(wire,1.31+v*.025,1.49+v*.025,0,.49,1.15);
 sub(.048,.66,.29);air(.028,.39,300,6100,.94,.037,28);
 motor(.056,.25,145,740,.28);sweep(.114,.23,630,846,.058,3);
});
render('air_dash',.49,-15,3,v=>{
 clip(start,.08+v*.05,.43+v*.05,0,.56,1.06);
 metal(.006,195,.84,.095);sub(.021,.91,.36);
 motor(.006,.21,115,428,.41);air(.01,.46,95,2500,.98,.054,12);
 air(.076,.38,1650,7400,.47,.02);sweep(.095,.34,367,61,.19,2,.29);
});
render('spring',.39,-15,2,()=>{motor(0,.15,95,580,.21);sub(.035,.68);air(.044,.34,220,5400,.78,.009);metal(.021,371,.6);});
render('boost',.32,-22,2,()=>{air(.01,.28,290,3180,.5,.067);motor(.02,.2,124,340,.1);});
render('bio',.58,-16,1,()=>{air(.03,.46,820,5730,.56,.008);metal(0,512,.61);sweep(.125,.42,323,347,.039,2);clip(wire,3.8,4.14,.11,.62);});
render('heart',1.16,-12,1,()=>{for(const t of [0,.5]){sub(t,1,.28);sub(t+.14,.77,.24);}air(.05,1,140,1650,1.3,.24);clip(start,.13,.8,.24,.63,.74);sweep(.33,.75,125,183,.045,2);});
render('ice',.52,-15,1,()=>{for(let i=0;i<5;i++)metal(i*.035,1460-i*211,.63);air(.024,.43,480,8100,.57,.003,64);sub(.08,.47);});
render('ker',.42,-16,2,()=>{clip(start,.08,.512,0,.98,1.13*detune);sweep(0,.29,930,159,.058,1.9,.37);air(.01,.37,310,6720,.79,.016,23);sweep(.05,.21,116,730,.16);});
for(const [id,on] of [['camo',true],['camo_off',false]]){
 render(id,.66,-19,1,()=>{clip(start,on?2.16:3.43,on?2.79:4.08,0,1.35);air(.004,.6,120,6800,.74,.1,49);
 for(let i=0;i<9;i++)sweep(i*.032,.29,on?160+i*110:1730-i*117,on?1260:135,.019,2.4,.28);
 });
}
render('lure',.84,-13,1,()=>{for(const t of [0,.23,.46]){metal(t,680,.7);motor(t,.19,590,440,.24);}});
for(const [id,a,b,d,db,count] of [
 ['eyes_on',190,1390,.33,-19,1],['eyes_off',1070,126,.25,-20,1],['night',172,590,.28,-22,1],
 ['scan',1900,784,.147,-24,3],['mark',720,1200,.23,-20,2],['zoom',800,510,.081,-26,3],
 ['ready',240,540,.36,-20,1],['rearmed',277,414,.235,-24,2],['charge',140,476,.18,-23,1],
 ['hack_done',1160,392,.2,-21,2],['hack_fail',362,129,.22,-20,2],
 ['deck_open',195,816,.256,-19,1],['deck_close',620,142,.17,-21,1]]){
 render(id,d,db,count,v=>{
  // A contact transient, filtered actuator grit and a short fixed pitch signature.
  const optic=['eyes_on','eyes_off','night','zoom','scan','mark'].includes(id);
  const end=id.endsWith('off')||id.endsWith('close')||id.endsWith('fail');
  const src=optic?wire:start;
  const from=({eyes_on:1.38,eyes_off:6.07,night:3.64,zoom:1.145,scan:1.81,mark:3.26,
    deck_open:2.81,deck_close:3.83,ready:3.5,rearmed:2.98,charge:.26,hack_done:2.3,hack_fail:3.66})[id]+v*.026;
  clip(src,from,from+d*(optic?1.27:1.08),0,.45,(optic?1.27:1.08)*detune,.026);
  if(d>.15)clip(start,2.34,2.34+d*.73,.03,.45,.96,.04);
  metal(0,870+v*113,.24,.061);
  const tone=optic?.044:.056;
  sweep(.008,d*.77,b*.96,b,tone,2.4,.15);
  if(id==='hack_done'||id==='mark')clip(hack,.255,.44,.03,.32,1.27);
  if(id==='night'||id==='eyes_on')air(.01,d*.87,500,4500,.32,.067,39);
  if(d>.15)sweep(d*.31,d*.64,b*1.52,b*1.49,.017,3);
  air(.001,d*.97,730,7800,.12,.005,46);
 });
}
fs.writeFileSync(base+'/sounds.json',JSON.stringify(bank,null,2)+'\n');
console.log(Object.keys(bank).length+' events');
