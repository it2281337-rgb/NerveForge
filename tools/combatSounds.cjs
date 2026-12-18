const fs=require('fs'),{execFileSync}=require('child_process');
let seed=1951;
for(let id of ['quake','knuckle','berserk']){
 let n=44100, b=Buffer.alloc(n*2), low=0;
 for(let i=0;i<n;i++){
 let t=i/n,noise=(seed=seed*16807%2147483647)/1073741824-1;
 low=low*.89+noise*.11;
 let sin=f=>Math.sin(2*Math.PI*f*t), tail=f=>Math.exp(-t*f);
 let s=id==='quake'?(sin(39+68*tail(18))*.64+low*1.6)*tail(5)+noise*.3*tail(25)
 :id==='knuckle'?(sin(104+131*tail(22))*.63+noise*.34)*tail(18)+(sin(759)+noise)*.2*Math.exp(-Math.abs(t-.075)*92)
 :(.28*sin(67+41*t)+.18*sin(89-21*t)+low*.8+.09*sin(315+210*t))*(.74+.26*sin(11))*Math.sin(Math.PI*t);
 b.writeInt16LE(Math.round(29600*Math.tanh(s)*Math.min(1,t*900)),i*2);
 }
 execFileSync('ffmpeg',['-hide_banner','-loglevel','error','-y','-f','s16le','-ar','44100','-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','5','../src/main/resources/assets/sandevistan/sounds/'+id+'.ogg'],{input:b});
}
