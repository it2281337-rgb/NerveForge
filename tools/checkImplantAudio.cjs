const fs=require('node:fs'),path=require('node:path'),run=require('node:child_process').execFileSync;
const dir=path.join(__dirname,'../src/main/resources/assets/sandevistan');
const bank=require(dir+'/sounds.json'),keys=['en_us','ru_ru'].map(l=>require(dir+'/lang/'+l+'.json'));
let total=0,maxPeak=0,worst=0,variants=0,blend=[];
for(const [id,event] of Object.entries(bank)){
 if(keys.some(k=>!k[event.subtitle]))throw Error(event.subtitle);
 const levels=[];
 for(const raw of event.sounds){
  const key=(raw.name||raw).split(':')[1];
  const file=dir+'/sounds/'+key+'.ogg';
  const ogg=fs.readFileSync(file);
  const marker=ogg.indexOf(Buffer.from('vorbis'));
  if(marker<0||ogg[marker+10]!==1)throw Error('not mono '+key);
  const bytes=run('ffmpeg',['-v','error','-i',file,'-ac','1','-ar','48000','-f','f32le','-']);
  const buf=new Float32Array(bytes.buffer,bytes.byteOffset,bytes.length/4);
  let peak=0,power=0,max=0;
  for(let i=0;i<buf.length;i++){
    peak=Math.max(peak,Math.abs(buf[i]));power+=buf[i]*buf[i];
    if(i%2400===2399){max=Math.max(max,Math.sqrt(power/2400));power=0;}
  }
  const jump=Math.abs(buf[0]-buf.at(-1));
  if(!Number.isFinite(peak) || peak>.96 || peak<.003 || jump>.02 || buf.length<2400)throw Error(key+' peak '+peak+' boundary '+jump);
  maxPeak=Math.max(maxPeak,peak);worst=Math.max(worst,jump);
  levels.push(20*Math.log10(max));total++;
  if(process.argv[2] && ['start','hum','stop','berserk','rage_end','extend','slash','slash_1','retract','wire_on','wire','wire_1','wire_2','wire_off','eyes_on','scan','eyes_off','deck_open','hack','hack_done','camo','heart'].includes(key)){
    blend.push(bytes.subarray(0,key==='hum'?192000:bytes.length),Buffer.alloc(19200));
  }
 }
 if(levels.length>1){
  variants++;
  if(Math.max(...levels)-Math.min(...levels)>4)throw Error('variant imbalance '+id+' '+levels);
 }
}
console.log({events:Object.keys(bank).length,total,variants,maxPeak,worst});
if(blend.length)run('ffmpeg',['-y','-v','error','-f','f32le','-ar','48000','-ac','1','-i','-','-ar','16000',process.argv[2]],{input:Buffer.concat(blend)});
