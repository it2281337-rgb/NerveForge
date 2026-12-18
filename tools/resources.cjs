// Run in tools with Node 24+ and ffmpeg on PATH.
const fs=require("fs"), z=require("zlib"), exec=require("child_process").execFileSync;
const root=__dirname+"/../src/main/resources/", a=root+"assets/sandevistan/";
for(const p of [a+"models/item",a+"textures/item",a+"sounds",root+"data/sandevistan/recipe"])fs.mkdirSync(p,{recursive:true});
function json(path,data){fs.writeFileSync(path+".json",JSON.stringify(data,null,2)+"\n")}
const palette=["0a1422","142336","233347","3c5165","5b7788","9ec1c0","176269","15b3ae","45ffda","d8fff1","651835","d02e46","ff544e","ffd586","a16539","f59c4f"];
const tiles=[
["2323","1212","1212","0101"],["4554","3332","3222","1110"],["6556","7887","7887","6666"],["abba","bccb","bccb","aaaa"],
["3443","2112","2112","1221"],["3243","3132","3122","1211"],["4884","3993","3883","2662"],["0ee0","1ff1","1ee1","0ee0"],
["5554","4383","3362","2111"],["4354","2532","2322","1101"],["3783","7998","8997","3873"],["45f3","33e2","32e2","1121"],
["5665","2432","1432","0110"],["36b3","21c2","11b2","00a1"],["6776","7887","7887","6776"],["4545","3333","2222","1212"]];
function n(i){let b=Buffer.alloc(4);b.writeUInt32BE(i);return b}
function chunk(id,data){let b=Buffer.concat([Buffer.from(id),data]);return Buffer.concat([n(data.length),b,n(z.crc32(b))])}
const buf=Buffer.alloc(16*49);
for(let y=0;y<16;y++)for(let x=0;x<16;x++)
 buf.write(palette[parseInt(tiles[(x>>2)+4*(y>>2)][y%4][x%4],16)],y*49+1+3*x,3,"hex");
fs.writeFileSync(a+"textures/item/implant.png",Buffer.concat([Buffer.from("89504e470d0a1a0a","hex"),
 chunk("IHDR",Buffer.concat([n(16),n(16),Buffer.from([8,2,0,0,0])])),chunk("IDAT",z.deflateSync(buf)),chunk("IEND",Buffer.alloc(0))]));
const elements=[];
function face(i){let x=i%4*4,y=(i>>2)*4;return {uv:[x,y,x+4,y+4],texture:"#skin"}}
function box(x,y,z,w,h,d,f,s=0,top=1){
 elements.push({from:[x,y,z],to:[x+w,y+h,z+d],faces:{north:face(s),south:face(f),west:face(s),east:face(s),up:face(top),down:face(0)}});
}
box(6.75,1.5,6.5,2.5,13,1.5,0,5);
box(7.5,1,7,1,13.75,1.25,2,6);
for(let i=0;i<4;i++){
 let y=2+2.25*i,w=3+i*.5;
 box(8-w/2,y,7.25,w,1.75,1.5,4,5);
 box(7.375,y+.125,8.75,1.25,1.5,.5,6,6,2);
 for(let side of [-1,1])box(7.625+side*(w/2-.375),y+.25,8.75,.75,1.25,.25,side<0?11:9,1);
}
box(5.5,11,6.75,5,3.5,2,1,5);
box(6.5,14.5,7,3,.5,1.5,2,6);
box(6.5,11.25,8.75,3,3,.25,4,5);
box(7,11.75,9,2,2,.5,10,6,2);
for(let x of [4,10.5]){
 box(x,10.25,7,1.5,3.5,1.75,5,1);
 box(x+.25,11,8.75,1,2,.25,3,3,3);
 box(x+.375,8.25,7.25,.75,2,.75,7,7);
}
const view=(rotation,translation,s)=>({rotation,translation,scale:[s,s,s]});
json(a+"models/item/implant",{textures:{skin:"sandevistan:item/implant",particle:"#skin"},elements,display:{
 gui:view([15,-24,-20],[0,0,0],1.02),fixed:view([0,0,0],[0,0,0],1),ground:view([0,0,0],[0,3,0],.55),
 firstperson_righthand:view([0,-30,-12],[1.5,3,1],.72),firstperson_lefthand:view([0,-30,-12],[1.5,3,1],.72),
 thirdperson_righthand:view([0,80,0],[0,2,1],.62),thirdperson_lefthand:view([0,80,0],[0,2,1],.62)
}});
const sr=48000, sin=x=>Math.sin(2*Math.PI*x), exp=Math.exp;
let rnd=4521;
const noise=()=>((rnd=(1664525*rnd+1013904223)>>>0)/2147483648-1);
function ping(t,f,decay=10){
 if(t<0)return 0;
 return Math.min(t*300,1)*exp(-t*decay)*(sin(t*f)+.25*sin(t*f*2.005)+.08*sin(t*f*4.01));
}
const bank={
 start:[.92,t=>.5*ping(t,87,6)+.25*ping(t-.045,660)+.26*ping(t-.125,990)
   +.4*sin(82*t+610*t*t+.06*sin(110*t))*exp(-5*t)+.18*noise()*exp(-22*t)+.42*ping(t-.19,55,5)],
 stop:[.75,t=>.4*sin(65*t+45*(1-exp(-11*t)))*exp(-6*t)+.23*ping(t,550)+.24*ping(t-.11,330)
   +.2*noise()*exp(-14*t)+.32*ping(t-.21,82,9)],
 hum:[2,t=>(.145*sin(72*t+.1*sin(t))+.09*sin(108*t)+.055*sin(144*t+.07*sin(3*t))+
   .025*sin(432*t+.08*sin(36*t)))*(.81+.1*sin(.5*t)+.09*sin(4*t))],
 warn:[.56,t=>.33*(ping(t,924,16)+ping(t-.15,924,16))+.24*(ping(t,616,17)+ping(t-.15,616,17))],
 overload:[1.55,t=>.45*sin(44*t+18*(1-exp(-10*t))+.23*sin(63*t))*exp(-2.8*t)+
   (.36*noise()+.24*sin(t*410+.23*sin(68*t)))*(sin(t*12+sin(7*t))>0?1:.08)*exp(-4.5*t)
   +.36*ping(t-.28,110,7)+.4*ping(t-.52,64,5)+.1*ping(t-.24,2120,3)],
 ready:[.91,t=>.22*ping(t,660,9)+.25*ping(t-.09,880,8)+.22*ping(t-.18,1320,7)+.1*ping(t-.19,440,6)]
};
let sounds={};
for(let [id,[seconds,sample]] of Object.entries(bank)){
 let data=new Float32Array(Math.round(seconds*sr));
 for(let i=0;i<data.length;i++){
   let t=i/sr;
   data[i]=Math.tanh(sample(t))*(id=="hum"?1:Math.min(1,t*400,(seconds-t)*20));
 }
 let out=a+"sounds/"+id+".ogg";
 exec("ffmpeg",["-y","-v","error","-f","f32le","-ar",sr,"-ac","1","-i","pipe:0","-c:a","libvorbis","-q:a","5",out],{input:Buffer.from(data.buffer)});
 let decoded=exec("ffmpeg",["-v","error","-i",out,"-f","f32le","pipe:1"]);
 let arr=new Float32Array(decoded.buffer,decoded.byteOffset,decoded.length/4);
 console.log(id,arr.length/sr,"s","peak",arr.reduce((x,v)=>Math.max(x,Math.abs(v)),0),"wrap step",Math.abs(arr[0]-arr.at(-1)));
 sounds[id]={subtitle:"subtitles.sandevistan."+id,sounds:["sandevistan:"+id]};
}
json(a+"sounds",sounds);
require("./clinic.cjs");

