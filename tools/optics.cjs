// Original voxel geometry, material atlas and synthesized scanner cues. Run after resources.cjs.
const fs=require("fs"),z=require("zlib"),exec=require("child_process").execFileSync;
const root=__dirname+"/../src/main/resources/", a=root+"assets/sandevistan/", d=root+"data/sandevistan/";
const json=(f,v)=>fs.writeFileSync(f+".json",JSON.stringify(v,null,2)+"\n");
const read=f=>JSON.parse(fs.readFileSync(f+".json"));
function chunk(id,data){
 const b=Buffer.alloc(data.length+12); b.writeUInt32BE(data.length); b.write(id,4);data.copy(b,8);
 b.writeUInt32BE(z.crc32(b.subarray(4,b.length-4)),b.length-4);return b;
}
const hdr=Buffer.from("00000010000000100806000000","hex");
const palette=['0a1020','192740','34465c','596f86','b4dce4','076778','08cbcc','9bfff1','ffd575','cd6347','463961','e9ffff'];
const pixels=Buffer.alloc(16*65);
for(let y=0;y<16;y++)for(let x=0;x<16;x++){
 const i=(y>>2)*4+(x>>2), shade=((x*7+y*13)%9)-5;
 let c=parseInt(palette[i%12],16);
 let j=y*65+1+x*4;
 for(let k=0;k<3;k++)pixels[j+k]=Math.max(0,Math.min(255,((c>>>(16-8*k))&255)+shade));
 pixels[j+3]=255;
}
fs.writeFileSync(a+'textures/item/optics.png',Buffer.concat([Buffer.from("89504e470d0a1a0a","hex"),chunk("IHDR",hdr),chunk("IDAT",z.deflateSync(pixels)),chunk("IEND",Buffer.alloc(0))]));
function box(x,y,z,w,h,b,i){
 let u=(i%4)*4,v=(i>>2)*4;
 return {from:[x,y,z],to:[x+w,y+h,z+b],faces:Object.fromEntries(['north','south','west','east','up','down'].map(f=>[f,{uv:[u,v,u+4,v+4],texture:'#skin'}]))};
}
for(const eye of [false,true]){
 let elements=[],add=(...args)=>elements.push(box(...args));
 function lens(x,y,r){
   for(let i=0;i<5;i++){
     let radius=r*(1-i*.19),w=radius*1.08,depth=7+i*.36;
     for(let q=0;q<2;q++){
       let dx=q?w:radius*2,dy=q?radius*2:w;
       add(x-dx/2,y-dy/2,depth,dx,dy,1,[3,0,5,6,0][i]);
     }
   }
   add(x-.24*r,y+.10*r,9.5,r*.23,r*.22,.25,11);
   add(x-.40*r,y-.26*r,9.18,r*.16,r*.16,.25,7);
 }
 if(!eye){lens(8,8,7);for(let i=0;i<3;i++)add(10+i,2+i,7,1,1,1,8);}
 else {
   add(.5,6,5,15,4,2,1);add(2,10,5,12,1,2,2);
   add(7,7,7,2,2,1,3);
   for(let x of [4.25,11.75]){
     add(x-1.6,5,5,3.2,1,2,2);lens(x,8.5,3.55);
     for(let j=0;j<3;j++)add(x-1.2+j,4.2,5,.55,1,1,8);
   }
   add(.25,7,7,1,2,1,9);add(14.75,7,7,1,2,1,9);
 }
 json(a+"models/item/"+(eye?"eyes":"lens"),{textures:{skin:"sandevistan:item/optics",particle:"#skin"},elements,display:{gui:{rotation:[18,-20,0],translation:[0,0,0],scale:[.94,.94,.94]},firstperson_righthand:{rotation:[0,-22,0],translation:[1,3,1],scale:[.55,.55,.55]},thirdperson_righthand:{rotation:[70,0,0],translation:[0,1,0],scale:[.45,.45,.45]},ground:{scale:[.42,.42,.42]}}});
}
function craft(id,pattern,keys,trigger){
 let key={};for(const [k,item] of Object.entries(keys))key[k]={item:item.includes(':')?item:'minecraft:'+item};
 json(d+'recipe/'+id,{type:'minecraft:crafting_shaped',category:'misc',pattern,key,result:{id:'sandevistan:'+id,count:1}});
 let adv=read(d+'advancement/recipes/circuit');
 adv.criteria.material.conditions.items[0].items=trigger;
 adv.criteria.known.conditions.recipe=adv.rewards.recipes[0]='sandevistan:'+id;
 json(d+'advancement/recipes/'+id,adv);
}
craft('lens',[' C ','GAG',' C '],{C:'copper_ingot',G:'tinted_glass',A:'amethyst_shard'},'minecraft:tinted_glass');
craft('eyes',['IRI','LPL',' B '],{I:'iron_ingot',R:'redstone',L:'sandevistan:lens',P:'sandevistan:processor',B:'sandevistan:circuit'},'sandevistan:lens');
const sounds=read(a+'sounds');
for(let [id,notes] of Object.entries({eyes_on:[440,880,1320],eyes_off:[900,600,300],scan:[1200,1680]})){
 let data=new Float32Array(48000*(id==='scan'?.22:.42));
 for(let j=0;j<data.length;j++)for(let k in notes){
   let t=j/48000-k*.051;if(t<0)continue;
   let phase=2*Math.PI*notes[k]*(t+.001*(1-Math.exp(-45*t)));
   data[j]+=(.22*Math.sin(phase)+.055*Math.sin(phase*2.005))*Math.min(1,t*500)*Math.exp(-t*24);
 }
 exec('ffmpeg',['-y','-v','error','-f','f32le','-ar',48000,'-ac',1,'-i','pipe:0','-c:a','libvorbis','-q:a',5,a+'sounds/'+id+'.ogg'],{input:Buffer.from(data.buffer)});
 sounds[id]={subtitle:'subtitles.sandevistan.'+id,sounds:['sandevistan:'+id]};
}
json(a+'sounds',sounds);
