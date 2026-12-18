// Run with Node.js 24+ and ffmpeg on PATH. All geometry, pixel art and audio are synthesized here.
const fs=require('node:fs'),path=require('node:path'),z=require('node:zlib'),exec=require('node:child_process').execFileSync;
const root=path.join(__dirname,'../src/main/resources/'),a=root+'assets/sandevistan/',d=root+'data/sandevistan/';
const modelsOnly=process.argv.includes('--couch-models');
function write(file,data){
  if(modelsOnly&&!file.startsWith(a+'models/block/medical_couch_')&&file!==a+'models/item/medical_couch.json')return;
  fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,data);
}
function json(file,obj){write(file+'.json',JSON.stringify(obj,null,2)+'\n');}
const couch='medical_couch', ns=id=>'sandevistan:'+id, mc=id=>'minecraft:'+id;
function recipe(id,rows,keys,trigger,count=1){
  const key=Object.fromEntries(Object.entries(keys).map(([k,v])=>[k,{item:v.includes(':')?v:mc(v)}]));
  json(d+'recipe/'+id,{type:mc('crafting_shaped'),category:id==='implant'?'equipment':'misc',key,pattern:rows,result:{id:ns(id),count}});
  json(d+'advancement/recipes/'+id,{parent:mc('recipes/root'),
    criteria:{material:{trigger:mc('inventory_changed'),conditions:{items:[{items:key[trigger].item}]}},
              known:{trigger:mc('recipe_unlocked'),conditions:{recipe:ns(id)}}},
    requirements:[['material','known']],rewards:{recipes:[ns(id)]}});
}
recipe('circuit',[' R ','CQC',' R '],{R:'redstone',C:'copper_ingot',Q:'quartz'},'Q',2);
recipe('coolant',[' C ','IAI',' C '],{C:'copper_ingot',I:'packed_ice',A:'amethyst_shard'},'A',2);
recipe('processor',[' G ','BEB',' D '],{G:'gold_ingot',B:ns('circuit'),E:'echo_shard',D:'diamond'},'E');
recipe(couch,['WWW','IBI','SPS'],{W:'white_wool',I:'iron_ingot',B:ns('circuit'),S:'smooth_stone_slab',P:'piston'},'B');
recipe('implant',['IPI','CNC','EIE'],{I:'iron_ingot',P:ns('processor'),C:ns('coolant'),N:'netherite_ingot',E:'ender_pearl'},'P');
json(root+'data/minecraft/tags/block/mineable/pickaxe',{replace:false,values:[ns(couch)]});
json(d+'loot_table/blocks/'+couch,{type:mc('block'),pools:[{rolls:1,entries:[{type:mc('item'),name:ns(couch)}],
  conditions:[{condition:mc('block_state_property'),block:ns(couch),properties:{part:'head'}},{condition:mc('survives_explosion')}]}]});
function num(n){const b=Buffer.alloc(4);b.writeUInt32BE(n);return b;}
function chunk(id,data){const b=Buffer.concat([Buffer.from(id),data]);return Buffer.concat([num(data.length),b,num(z.crc32(b))]);}
function png(file,w,h,img){
  const b=Buffer.alloc((4*w+1)*h);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++){
    let p=img[y*w+x];if(p)b.write(p+'ff',y*(4*w+1)+4*x+1,4,'hex');
  }
  write(file,Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([num(w),num(h),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',z.deflateSync(b)),chunk('IEND',Buffer.alloc(0))]));
}
const P=['09141e','182939','2c4256','4b6675','75909c','adcad0','d8ecea','f6fffa',
         '0b434b','077878','13b8a5','44f5d6','c8fff4','8d263e','ff4d61','ffb3a5',
         '724337','c8733e','f2af61','ffed9f','172d5a','2e66cc','58bfff','bfefff'];
const palette="0123456789abcdefghijklmn";
function sprite(id,rows,animate=false){
  if(rows.length!==16||rows.some(r=>r.length!==16))throw Error('sprite '+id+': '+rows.map(r=>r.length));
  let frames=animate?8:1, data=[];
  for(let frame=0;frame<frames;frame++) for(let y=0;y<16;y++)for(let x=0;x<16;x++){
    let index=palette.indexOf(rows[y][x]);
    if(animate&&index>=9&&index<=12)index=[9,10,11,12,12,11,10,9][(frame+index-9)%8];
    data.push(P[index]);
  }
  png(a+'textures/item/'+id+'.png',16,16*frames,data);
  if(animate) write(a+'textures/item/'+id+'.png.mcmeta',JSON.stringify({animation:{frametime:3,interpolate:true}}));
  json(a+'models/item/'+id,{parent:'minecraft:item/generated',textures:{layer0:ns('item/'+id)}});
}
sprite('circuit',[
'                ',
' 00000000000000 ',
' 0bc999999999b0 ',
' 0a89i89bb898a0 ',
' 098i8i9a898890 ',
' 09i800000088i0 ',
' 098i0523108i90 ',
' 0i88024e10i890 ',
' 098i0111108i90 ',
' 09i800000088i0 ',
' 098i8i8i8i8990 ',
' 0b8998998998b0 ',
' 00000000000000 ',
'   hihihihihi   ',
'   g0g0g0g0g0   ',
'                ']);
sprite('coolant',[
'      0000      ',
'     056330     ',
'    02322210    ',
'   0156663210   ',
'   0200000020   ',
'   02lmmllk10   ',
'   02mlklmk10   ',
'   02mlkllk10   ',
'   02mlllkj10   ',
'   02lkljlk10   ',
'   02klkkkj10   ',
'   0200000020   ',
'   0156663210   ',
'    02322210    ',
'     000000     ',
'                ']);
sprite('processor',[
'                ',
'    i i i i     ',
'  00h0h0h0h000  ',
'  065555555540  ',
' ih50000000030  ',
'  0508a89b802hi ',
' ih50a0cc09020  ',
'  05089bb0802hi ',
' ih5090bb9a020  ',
'  050a0cc0802hi ',
' ih408a89b8020  ',
'  04000000002hi ',
'  033222222210  ',
'  0000g0g0g0g0  ',
'      h h h h   ',
'                '],true);
const atlas=Array(64*64);
for(let tile=0;tile<16;tile++){
  function fill(x,y,w,h,c){for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)
      atlas[(Math.floor(tile/4)*16+j)*64+tile%4*16+i]=P[c];}
  const colors=[[1,2,0],[2,3,1],[4,5,3],[6,7,5],[8,9,1],[9,10,8],[11,12,10],[14,15,13],
       [6,7,5],[1,2,0],[2,3,1],[8,9,1],[1,3,0],[6,7,5],[17,18,16],[2,4,0]][tile];
  fill(0,0,16,16,colors[0]);
  fill(0,0,16,1,colors[1]);fill(0,0,1,16,colors[1]);
  fill(1,15,15,1,colors[2]);fill(15,1,1,15,colors[2]);
  if(tile===8){fill(6,3,4,10,14);fill(3,6,10,4,14);}
  if(tile===9){
     fill(1,1,14,14,0);
     fill(2,2,5,1,11);fill(12,2,2,1,14);
     fill(2,8,4,1,10);fill(5,6,1,3,11);fill(6,8,1,2,10);fill(7,4,1,8,12);fill(8,7,1,3,11);fill(9,8,5,1,10);
     fill(2,13,6,1,3);fill(10,13,4,1,9);
  }
  if(tile===10)for(let j=2;j<15;j+=3){fill(2,j,12,1,0);fill(2,j+1,12,1,3);}
  if(tile===11){for(let j=2;j<15;j+=4)fill(2,j,12,1,9);fill(1,1,1,14,10);fill(14,1,1,14,10);}
  if(tile===12){fill(1,1,14,14,0);fill(2,3,12,2,9);fill(2,8,5,4,11);fill(9,8,5,4,14);}
  if(tile===13){for(let i=2;i<=13;i+=11)for(let j=2;j<=13;j+=11)fill(i,j,1,1,3);fill(5,10,6,1,4);}
  if(tile===15){for(let i=2;i<15;i+=3)fill(i,3,2,10,i<10?11:8);}
}
png(a+'textures/block/medical_couch.png',64,64,atlas);
const textures={skin:ns('block/medical_couch'),particle:'#skin'};
const face=t=>{let u=t%4*4,v=Math.floor(t/4)*4;return {uv:[u,v,u+4,v+4],texture:'#skin'}};
const halves={head:[],foot:[]};
for(const [part,list] of Object.entries(halves)){
 const head=part==='head';
 function box(x,y,z,X,Y,Z,s,t=s,end=s,side=s){
   const f={north:face(end),south:face(end),up:face(t),down:face(s),west:face(side),east:face(side)};
   list.push({from:[x,y,z],to:[X,Y,Z],faces:f});
 }
 box(1,0,1,15,1,15,0,1);
 box(2,1,2,14,2.25,14,2,3);
 box(3,2.25,3,13,5.25,13,1,0,10,10);
 box(2,5.25,2,14,6,14,2,1);
 box(.5,6,0,15.5,8,16,1,2);
 box(1,8,0,15,9,16,5,4);
 box(1.75,9,0,14.25,10,16,2,2);
 box(3,10,head?3:0,13,11,head?16:14.5,4,11);
 const k=head?0:1;
 for(const right of [false,true]){
   function rail(x,y,z,X,Y,Z,s,t=s,end=s,side=s){box(right?16-X:x,y,z,right?16-x:X,Y,Z,s,t,end,side);}
   rail(2.5,2.7,4,3,5,6,14);
   rail(2.5,2.7,10,3,5,12,14);
   rail(0,6.5,k,.75,9.5,15+k,3,3,3,13);
   rail(.75,9,k,2,10,15+k,3,3);
   rail(0,6,2+k,1,6.5,13+k,6);
   rail(1,1,3,1.5,1.5,13,6);
   rail(0,9.5,5+k,1.75,10,10+k,6);
   if(head){
     rail(0,8,0,3,14,4,1,3,2,8);
     rail(.25,14,.5,2.75,14.5,3.5,6);
     rail(.5,9.5,5,2.5,11,10,1,12,0,15);
   } else {
     rail(0,7,13,3,10.5,16,2,3,3,2);
     rail(.5,10.5,14,2.5,11,15,6);
   }
 }
 if(head){
   box(3,9,0,13,13,3,1,2,3,1);
   box(5,10,.5,11,15.75,3.5,0,2,9);
   box(4,11,4,12,12,8,5,3);
   box(3,9,0,5,9.5,1,7);box(11,9,0,13,9.5,1,7);
 }else{
   box(3,9,14.5,13,10,16,2,3,2);
   box(5,6,15.5,11,9.5,16,1,2,15);
   box(5,11,3,11,11.125,9,4,8);
 }
}
// Cut out hidden faces before baking. Later layers (indicators, ribs and consoles)
// take priority on coplanar areas. Preserve the original atlas projection across cuts.
const planes={north:[2,-1,-1,-2],south:[2,1,1,-2],west:[0,-1,3,-2],
              east:[0,1,-3,-2],up:[1,1,1,3],down:[1,-1,1,-3]};
function subtract(rect,cover){
 const [x,y,X,Y]=rect;
 const l=Math.max(x,cover[0]),r=Math.min(X,cover[2]);
 const b=Math.max(y,cover[1]),t=Math.min(Y,cover[3]);
 if(l>=r||b>=t)return [rect];
 return [[x,y,l,Y],[r,y,X,Y],[l,y,r,b],[l,t,r,Y]].filter(([a,b,c,d])=>a<c&&b<d);
}
function surface(list,head){
 // Leave a 1/8-pixel clearance against adjacent blocks, except at the internal join.
 for(const {from,to} of list){
   if(from[0]===0)from[0]=.125;
   if(to[0]===16)to[0]=15.875;
   if(head&&from[2]===0)from[2]=.125;
   if(!head&&to[2]===16)to[2]=15.875;
 }
 const faces=[];
 for(const [i,box] of list.entries())for(const [dir,[axis,sign,U,V]] of Object.entries(planes)){
   const z=sign>0?box.to[axis]:box.from[axis];
   if(axis===2&&z===(head?16:0))continue;
   const u=Math.abs(U)-1,v=Math.abs(V)-1;
   const rect=e=>[e.from[u],e.from[v],e.to[u],e.to[v]];
   let pieces=[rect(box)];
   for(const [j,other] of list.entries()){
     if(i===j||other.from[axis]>z||other.to[axis]<z)continue;
     if(j<i&&(sign>0?other.to[axis]:other.from[axis])===z)continue;
     pieces=pieces.flatMap(piece=>subtract(piece,rect(other)));
     if(!pieces.length)break;
   }
   // Recombine adjacent pieces of the same original face so cuts do not
   // unnecessarily increase vertex count or introduce seams in the UV map.
   let joined=true;
   while(joined){
     joined=false;
     pair:for(let i=0;i<pieces.length;i++)for(let j=i+1;j<pieces.length;j++){
       const a=pieces[i],b=pieces[j];
       for(const d of [0,1]){
         if(a[1-d]!==b[1-d]||a[3-d]!==b[3-d])continue;
         if(a[d+2]!==b[d]&&a[d]!==b[d+2])continue;
         a[d]=Math.min(a[d],b[d]);a[d+2]=Math.max(a[d+2],b[d+2]);
         pieces.splice(j,1);joined=true;break pair;
       }
     }
   }
   const [s,t]=box.faces[dir].uv;
   function project(base,axis,direction,p){
     const f=(p-box.from[axis])/(box.to[axis]-box.from[axis]);
     return +(base+4*(direction<0?1-f:f)).toFixed(6);
   }
   for(const [l,b,r,h] of pieces){
     const from=[...box.from],to=[...box.to];
     from[u]=l;from[v]=b;to[u]=r;to[v]=h;
     // Only one rendered face. The tiny inward depth keeps element bounds legal.
     if(sign>0)from[axis]=z-.03125;else to[axis]=z+.03125;
     const uv=[project(s,u,U,U>0?l:r),project(t,v,V,V>0?b:h),
               project(s,u,U,U>0?r:l),project(t,v,V,V>0?h:b)];
     faces.push({from,to,faces:{[dir]:{uv,texture:'#skin'}}});
   }
 }
 return faces;
}
for(const part of Object.keys(halves)){
 halves[part]=surface(halves[part],part==='head');
 json(a+'models/block/medical_couch_'+part,{textures,elements:halves[part]});
}
const variants={};
for(const part of ['foot','head'])for(const [i,dir] of ['north','east','south','west'].entries()){
 variants['facing='+dir+',part='+part]={model:ns('block/medical_couch_'+part),y:i*90};
}
json(a+'blockstates/medical_couch',{variants});
const elements=[];
for(const [part,list] of Object.entries(halves))for(const e of list){
  const map=([x,y,z])=>[x,y,z+(part==='head'?-8:8)];
  const from=map(e.from),to=map(e.to);
  if(!from.every((n,i)=>n>=-16&&n<to[i]&&to[i]<=32))throw Error('geometry');
  elements.push({...e,from,to});
}
const view=(rotation,scale,translation=[0,0,0])=>({rotation,translation,scale:[scale,scale,scale]});
json(a+'models/item/medical_couch',{textures,elements,display:{
 gui:view([25,135,0],.46),ground:view([0,0,0],.25,[0,3,0]),fixed:view([0,90,0],.5),
 thirdperson_righthand:view([70,45,0],.29,[0,2,0]),firstperson_righthand:view([0,135,0],.35)
}});
if(modelsOnly){console.log('Couch surface quads',elements.length);return;}
const sampleRate=48000,signal=new Float32Array(sampleRate*1.35);
let seed=37851;
for(let n=0;n<signal.length;n++){
 const t=n/sampleRate;
 const tone=phase=>Math.sin(2*Math.PI*phase);
 const env=(t,d)=>t<=0||t>=d?0:Math.min(1,t/.004,(d-t)/.03)*Math.exp(-2*t/d);
 const noise=((seed=(Math.imul(seed,1664525)+1013904223)>>>0)/2147483648-1);
 let s=0;
 for(const u of [t,t-.13,t-.55,t-.63]){
   s+=env(u,.075)*(.28*tone(u*(320-800*u))+.12*noise);
 }
 s+=env(t-.15,.42)*(.17*tone((t-.15)*(145+980*(t-.15)))+.034*noise);
 for(const [delay,f] of [[.68,660],[.78,880],[.89,1320]])s+=env(t-delay,.44)*(.14*tone((t-delay)*f)+.05*tone((t-delay)*f*2));
 signal[n]=s;
}
fs.mkdirSync(a+'sounds',{recursive:true});
exec('ffmpeg',['-y','-v','error','-f','f32le','-ar',sampleRate,'-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','5',a+'sounds/install.ogg'],{input:Buffer.from(signal.buffer)});
const sounds=JSON.parse(fs.readFileSync(a+'sounds.json'));
sounds.install={subtitle:'subtitles.sandevistan.install',sounds:[ns('install')]};
json(a+'sounds',sounds);
console.log('Generated',elements.length,'couch cuboids, three components, five recipes and installation audio.');
