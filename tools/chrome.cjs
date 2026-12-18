// Run after optics.cjs. Voxel items, shaped crafting and synthesis for the 2.2 modules.
const fs=require('fs'),exec=require('child_process').execFileSync;
const root=__dirname+'/../src/main/resources/',a=root+'assets/sandevistan/',d=root+'data/sandevistan/';
const json=(f,v)=>fs.writeFileSync(f+'.json',JSON.stringify(v,null,2)+'\n');
const read=f=>JSON.parse(fs.readFileSync(f+'.json'));
let elements=[];
function box(x,y,z,w,h,b,i){
 let u=(i%4)*4,v=(i>>2)*4;
 elements.push({from:[x,y,z],to:[x+w,y+h,z+b],faces:Object.fromEntries(['north','south','west','east','up','down'].map(f=>[f,{uv:[u,v,u+4,v+4],texture:'#skin'}]))});
}
function item(id){
 const base=read(a+'models/item/eyes');
 base.elements=elements;elements=[];
 json(a+'models/item/'+id,base);
}
box(4,2,6,8,12,4,0);box(2,4,6,12,8,4,2);
for(let z of [1,-1]){
 box(3,5,8+z*2.35-.4,10,6,.8,1);
 box(5,6,8+z*3-.4,6,4,.8,8);
 box(7,7,8+z*3.5-.4,2,2,.8,0);
}
for(let y of [2,12])box(5,y,6,6,2,4,4);
item('servo');
box(2,1,6,12,14,4,0);box(3,2,5.75,10,12,4.5,2);
box(4,6,5.5,8,7,5,1);
for(let x=0;x<3;x++)box(4+x*3,3,5.5,2,2,5,x==0?9:8);
for(let y=0;y<3;y++)box(5,7+y*2,5.2,6-y,1,5.6,6);
for(let i=0;i<5;i++)box(1,3+i*2,7,1,1,2,8);
box(12,9,5.2,3,4,5.6,4);item('deck');
for(let x of [2,9]){
 box(x,1,6,5,6,4,1);box(x+1,2,5.5,3,4,5,2);box(x+2,2,5.25,1,3,5.5,9);
 box(x+1,6,7,3,6,2,3); box(x+3,7,6.8,1,5,2.4,11);
 box(x+2,12,7,2,2,2,4);box(x+3,14,7,1,2,2,11);
 box(x,6,5.7,5,1,4.6,8);
}
item('blades');
box(2,3,6,9,9,4,1);box(1,5,6,11,5,4,2);box(4,2,6,5,11,4,2);
for(let i=0;i<3;i++)box(3+i,4+i,5.5-i*.25,7-2*i,7-2*i,5+i*.5,[9,8,0][i]);
box(6,7,4.7,1,1,6.6,11);
box(10,9,7,4,1,2,9);box(13,9,7,1,5,2,8);box(7,13,7,6,1,2,9);box(7,14,7,2,1,2,8);item('wire');
for(let k=0;k<2;k++){
 const accent=[6,8,10][k];
 for(let x of [1,9]){
  box(x,10,6,5,5,4,1);box(x+1,11,5.5,3,3,5,accent);box(x,9,5.8,5,1,4.4,4);
  box(x+1,3,6.5,3,6,3,2);box(x,1,5,6,2,6,0);box(x+1,3,5,5,1,6,3);
  if(k===0)for(let y=4;y<9;y+=2)box(x,y,5.8,5,1,4.4,accent);
  if(k===1){box(x+2,4,5.75,2,5,4.5,accent);for(let y=4;y<9;y+=2)box(x-1,y,6,2,1,4,4);}
  if(k===2){box(x,4,5.75,5,5,4.5,10);box(x+1,5,5.4,3,3,5.2,4);box(x,.5,4.75,6,1,6.5,10);}
 }
 item(['springs','runners'][k]);
}
const ids={I:'iron_ingot',R:'redstone',C:'copper_ingot',D:'diamond',N:'netherite_scrap',G:'gold_ingot',Q:'quartz',P:'piston',S:'slime_ball',F:'feather',L:'leather',A:'amethyst_shard',T:'string',H:'honey_block',B:'sandevistan:circuit',X:'sandevistan:processor',M:'sandevistan:servo',K:'sandevistan:coolant'};
function recipe(id,pattern,trigger,count=1){
 const key={};for(const i of pattern.join(''))if(i!==' ')key[i]={item:ids[i].includes(':')?ids[i]:'minecraft:'+ids[i]};
 json(d+'recipe/'+id,{type:'minecraft:crafting_shaped',category:'equipment',key,pattern,result:{id:'sandevistan:'+id,count}});
 const adv=read(d+'advancement/recipes/circuit');
 adv.criteria.material.conditions.items[0].items=trigger;
 adv.criteria.known.conditions.recipe=adv.rewards.recipes[0]='sandevistan:'+id;
 json(d+'advancement/recipes/'+id,adv);
}
recipe('servo',[' C ','IPI',' R '],'minecraft:piston',2);
recipe('deck',['GBG','KXK','IRI'],'sandevistan:processor');
for(const [id,p] of Object.entries({blades:['D D','INI','MBM'],wire:['TNT','AGA','MBM'],springs:['M M','SBS','IHI'],runners:['M M','FBF','G G']}))recipe(id,p,'sandevistan:servo');
const sounds=read(a+'sounds');
let seed=817;
for(let [id,duration,start,end,noise] of [['extend',.43,150,1080,.19],['retract',.37,780,105,.23],['slash',.3,630,65,.32],['wire',.52,1800,390,.15],['dash',.39,150,35,.43],['spring',.41,94,510,.2],['land',.23,143,37,.38]]){
 const pcm=new Float32Array(Math.ceil(48000*duration));let f=0,low=0;
 for(let i=0;i<pcm.length;i++){
  const t=i/48000,p=t/duration;
  f+=Math.PI*2/48000*(start+(end-start)*p);
  const r=((seed=Math.imul(seed,1664525)+1013904223>>>0)/2147483648-1);
  low=.86*low+.14*r;
  const click=.21*Math.exp(-t*65)*r+.19*Math.exp(-Math.abs(p-.71)*48)*Math.sin(f*3.9);
  pcm[i]=Math.min(1,t*280,(duration-t)*70)*(click+Math.sin(Math.PI*Math.sqrt(p))**2*(noise*low*2+.13*Math.sin(f)+.05*Math.sin(2.07*f)));
 }
 exec('ffmpeg',['-y','-v','error','-f','f32le','-ar',48000,'-ac',1,'-i','pipe:0','-c:a','libvorbis','-q:a',5,a+'sounds/'+id+'.ogg'],{input:Buffer.from(pcm.buffer)});
 sounds[id]={subtitle:'subtitles.sandevistan.'+id,sounds:['sandevistan:'+id]};
}
json(a+'sounds',sounds);
