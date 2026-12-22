(async()=>{
const output=[];
for(const name of ['signal_jacket','riot_jacket','smoke_shades']){
 newProject(Formats.java_block);
 Project.name=name;
 Project.texture_width=128;Project.texture_height=128;
 const canvas=document.createElement('canvas');canvas.width=canvas.height=128;
 const ctx=canvas.getContext('2d');
 const signal=name==='signal_jacket',shades=name==='smoke_shades';
 const colors=signal?['#f9c624','#ffda32','#222434','#faf6e9','#bfc4cb','#d03b29','#5bb9ff','#342731']:
 ['#1b202e','#313745','#0d101b','#b8c2c9','#625460','#fa3855','#45e6fa','#632a43'];
 function rect(x,y,w,h,c){ctx.fillStyle=c;ctx.fillRect(x,y,w,h)}
 for(let i=0;i<16;i++){
   let x=i%4*32,y=(i>>2)*32;
   rect(x,y,32,32,colors[i%8]);
   for(let j=0;j<32;j+=2){
    if(j%6===0)rect(x+3,y+j,25,1,'#00000009');
    for(let k=0;k<32;k+=2)if((j*7+k*11+i)%13<2)rect(x+k,y+j,2,2,'#ffffff09');
   }
   rect(x,y,32,2,'#ffffff28');rect(x+1,y+1,1,29,'#ffffff26');
   rect(x,y+30,32,2,'#0000003c');rect(x+30,y,2,32,'#00000028');
   if(i===1||i===0||i===4){
     for(let j=3;j<30;j+=4)rect(x+3,y+j,1,2,'#ffffff40');
     rect(x+27,y+1,1,29,'#05081342');
   }
 }
 // Hand-authored pixel charts, no resampling or antialiased curves.
 const oni=[
 '.................r............',
 '..........r.....rr.....r......',
 '......r..rr....rhr....rr...r..',
 '.....rr..r....rhrr...rrr..rr..',
 '.....rh..rr.r.rrr...rr...rr...',
 '.r...rhr..rrrrrrr..rhr.r.rr.r.',
 '.rr..rrhr.rrrrrhr.rrrr.rrrr.r.',
 '..rr..rrrhrhrhrhrrrhrhrrhr.rr.',
 'r..rr..rrrhrhrhrrrhrhrhrr.rrr.',
 '.r.rrr.ddrrhrrhrrrhrrhrdr.rr..',
 '..r.rrr.drrrdrhrrhrdrddr.rrr..',
 '...r...r.ddrrdrrdrdrr..k.rrr..',
 '.r..swws..drrdrdrdrkkkkr.rr...',
 '.r.swssww..drrddrkkkkkkr.rr...',
 '.r.skkskss..drddkkkkkkdrrr..s.',
 '.r.skkwwskw..drrddkkddrrr.s.sw',
 '..d.sswws.s.rdrhrrrrrrrd.sw.kw',
 '..d...ss.ks.rdrrrddddrr.s.sw.w',
 '...swwwwss..s.ddrrd..dr..ws.s.',
 '...rssss...sw..drd.rrr...sww..',
 '....r....sswws.drdrr..ws......',
 '.....r..sw.wwww.ddd..swws.....',
 '........sws.s.s.....ws.swws...',
 '.......swws.kkkkkkw..s..ssww..',
 '......sww..sw.kkkw..dd........',
 '....sss....swskss.rrr.........',
 '..........d..rrrhrdd..........',
 '...........rrrddrrr...........',
 '.............ddrrd............',
 '...............dd.............'];
 const bolt=[
 '.......g.......','......gg.......','......gg.......','......gg.......',
 '......gg..g....','......gggg.....','....gggg.......','..ggg.gg.......',
 '.ggggggg.......','....gggg.......','..ggg.gg.......','ggg...gg.......',
 '.gggg.gg.......','....ggggg......','......ggggg....','......gg..ggg..',
 '.....ggggggggg.','...gggggggggg..','.....ggg..ggg..','......gg....ggg',
 '......gg.......','......gg.......','......gg.......','......gg.......',
 '.......g.......'];
 const palette={r:'#e6232d',d:'#8e112a',h:'#ff6341',k:'#130f1e',s:'#9695ad',w:'#f1e8da',g:'#59c965'};
 const chart=signal?bolt:oni;
 ctx.clearRect(0,64,128,64);
 if(shades){
   // The item atlas and the worn lens layer share the same translucent glass.
   ['#d3d5da','#827b85','#534652','#fff1d2','#231e2b','#920d24bc','#db191b98','#ef562572','#ffa77aaf','#951531ad'].forEach((col,i)=>rect(i*12,68,12,12,col));
 }else{
   // Each strip uses the same stepped specular pattern across the torso and sleeves.
   const silver=(x,y)=>['#8c96a0','#a4afb8','#c1cbd2','#dde3e8','#fffff4',
     '#fbfcfc','#e4edf1','#bfc7d1','#b0bcc6','#9ea4b0','#cad2d8','#e3edf3',
     '#f6f9ff','#e1e4e6','#bec6d1','#9a9fa9'][(x+(y>>1))%16];
   for(let y=0;y<4;y++)for(let x=0;x<16;x++)rect(40+x,82+y,1,1,silver(x,y));
   rect(60,82,12,8,'#122738');
   for(let y=0;y<3;y++){
     rect(60,83+y*2,12,1,signal?'#2782db':'#55b6fd');
     rect(62,83+y*2,7,1,signal?'#66caff':'#bceaff');
   }
   // Woven upper-arm patch, indigo field with a pale insignia and inset radio bars.
   rect(80,68,24,10,'#14223a');
   rect(81,69,22,8,'#2c426e');
   rect(81,69,22,1,'#476693');
   for(let j=0;j<3;j++){
    rect(91,70+j*2,11,1,'#e34c45');
    rect(92+j*2,70+j*2,2,1,'#ffd7bc');
   }
   ['...#...','..###..','#######','.##.##.','.#...#.'].forEach((row,y)=>
     [...row].forEach((p,x)=>{if(p==='#')rect(82+x,70+y,1,1,'#c7e6ff')}));
   rect(80,82,8,8,'#922623');rect(81,83,6,6,'#fa4037');
   rect(83,83,2,6,'#fffceb');rect(81,85,6,2,'#fffceb');
   // Stagger the seam highlights by whole texels in the jacket weave.
   for(let y=0;y<34;y++)for(let x=0;x<30;x++){
     const px=(x*3+y*7)%17, line=x===0||x===29;
     rect(4+x,68+y,1,1,signal?
       (y>=14&&y<18?silver(x,y-14):line?'#dfa31d':px<2?'#ffdc45':'#fac925'):
       (line?'#151521':px<3?'#2a2a3a':'#222230'));
   }
   if(!signal){
    const font=['111 010 10001 10001 1110 010 111','100 101 11011 10001 1001 101 010','111 111 10101 10001 1110 111 010','001 101 10001 10001 1010 101 010','111 101 10001 01110 1001 101 111'];
    rect(42,68,34,7,'#12111a');
    font.forEach((row,y)=>[...row].forEach((ch,x)=>{if(ch==='1')rect(43+x,69+y,1,1,y===4?'#a6abb8':'#efede4')}));
   }
   chart.forEach((row,y)=>[...row].forEach((p,x)=>{
     if(p==='.')return;
     const c=p==='g'&&x===6?'#80e672':palette[p];
     rect(4+x+(signal?8:0),68+y+(signal?4:2),1,1,c);
   }));
 }
 const png=canvas.toDataURL(),tex=new Texture({name:name+'.png',id:'0',namespace:'sandevistan',folder:'item'}).fromDataURL(png).add();
 let group;
 function part(label,origin){group=new Group({name:label,origin}).init()}
 function box(label,m,x,y,z,w,h,d){
   const cube=new Cube({name:group.name+'_'+label,from:[x,y,z],to:[x+w,y+h,z+d],origin:group.origin.slice(),autouv:0}).addTo(group).init();
   for(const f of Object.values(cube.faces)){
    const a=m%4*32,b=(m>>2)*32;
    f.texture=tex.uuid;f.uv=Array.isArray(m)?m:[a,b,a+32,b+32];
   }
 }
 if(shades){
  part('head',[8,4,8]);
  const swatch=i=>[1+i*12,69,11+i*12,79];
  box('bridge',swatch(0),7.58,7.31,2.86,.84,.17,.31);
  for(const s of [-1,1]){
    box('saddle',swatch(1),7.89+s*.45,7.09,2.88,.22,.28,.29);
    box('pad',swatch(2),7.89+s*.5,6.84,3.54,.22,.57,.37);
  }
  box('topwire',swatch(0),6.32,8.30,2.94,3.36,.16,.28);
  for(const s of [-1,1]){
    // One step is 1/3 skin pixel. Rows are measured from the nose outwards.
    const step=.34;
    function strip(label,m,x,y,w,h,z,d){
     const u=.29+x*step;
     box(label,swatch(m),s<0?8-u-w*step:8+u,8.58-(y+h)*step,z,w*step,h*step,d);
    }
    const rows=[
      [2,10],[1,11],[0,12],[0,12],[0,12],[1,12],[1,12],[2,11],[3,11],[4,10],[5,9]
    ];
    for(let i=0;i<rows.length;i++){
      const [a,b]=rows[i];
      if(i===0||i===10){strip('rim',i===0?0:1,a,i,b-a,1,2.91,.54);continue}
      const l=Math.max(a+1,rows[i-1][0],rows[i+1][0]);
      const r=Math.min(b-1,rows[i-1][1],rows[i+1][1]);
      strip('inner',i<3?0:1,a,i,l-a,1,2.91,.54);
      strip('outer',i<3?3:i<7?0:1,r,i,b-r,1,2.91,.54);
      const mat=i<3?5:i<7?6:7;
      if(i===2||i===3){
        const h=r-(i===2?3:2);
        strip('lens',mat,l,i,h-l,1,3.05,.26);
        strip('lens',8,h,i,2,1,3.05,.26);
        if(h+2<r)strip('lens',mat,h+2,i,r-h-2,1,3.05,.26);
      }else strip('lens',mat,l,i,r-l,1,3.05,.26);
    }
    strip('latch',3,12.02,3.16,1.08,.44,2.86,.11);
    strip('hinge_cap',0,12.02,4.07,1.08,.25,2.91,.06);
    strip('nose',2,.16,3.5,.65,2.2,3.45,.42);
    strip('stud',3,11.05,3.05,.88,.86,2.8,.11);
    strip('hinge',2,12,3,1.37,1.5,2.97,1.35);
    strip('pin',0,13.37,3.11,.34,1.25,3.19,.67);
    strip('arm',1,12.28,3.32,.93,1,4.32,5.24);
    strip('trim',0,13.21,3.32,.12,.43,4.32,4.12);
    strip('earpiece',4,12.19,3.26,1.11,1.2,9.56,1.53);
    strip('hook',4,12.19,4.46,1.11,1.2,10.43,.66);
  }
 }else{
  part('body',[8,14,8]);
  box('shell',0,3.54,2.3,5.47,8.92,11.76,5.06);
  box('rib',signal?0:2,3.45,1.69,5.39,9.1,1.24,5.22);
  box('waist',signal?3:5,3.42,2.91,5.31,9.16,.41,5.38);
  if(signal){
    box('storm_flap',4,7.27,1.85,5.04,1.46,12.12,.51);
    for(let s of [-1,1])box('zip_track',3,7.91+s*.68,2,4.98,.18,11.89,.12);
    for(let y of [3.8,11.65]){
      box('clasp',2,7.3,y,4.79,1.4,.51,.28);
      box('catch',7,7.69,y-.09,4.7,.62,.7,.14);
    }
  }else{
    box('zip',2,7.66,1.95,5.17,.68,11.94,.39);
    box('teeth',3,7.9,2.23,5.09,.2,11.15,.12);
    box('pull',6,7.75,10.06,4.94,.5,1.3,.19);
  }
  // Back panel and raised embroidered runs, anchored to the torso.
  const unit=.294;
  box('back',[4,68,34,102],8-15*unit,3.54,10.52,30*unit,34*unit,.11);
  chart.forEach((row,y)=>{
   for(const run of row.matchAll(signal?/g+/g:/[sw]+|h+|k+/g)){
    const x=run.index+(signal?8:0),v=y+(signal?4:2),width=run[0].length;
    const depth=signal?.14:run[0][0]==='h'?.08:run[0][0]==='k'?.055:.18;
    box('stitch',[4+x,68+v,4+x+width,69+v],8+(15-x-width)*unit,3.54+(33-v)*unit,10.625,width*unit,unit,depth);
   }
  });
  if(!signal)box('tour',[42,68,76,75],4.6,13.66,12.61,6.8,1.36,.1);
  box('collar',signal?1:2,3.38,13.46,10.24,9.24,1.87,2.38);
  const liner=[60,82,72,90],reflect=[40,82,56,86];
  if(signal)box('collar_trim',4,3.7,14.55,12.62,8.6,.34,.1);
  box('glow',liner,4.05,13.86,10.13,7.9,1.34,.14);
  for(let s of [-1,1]){
    let x=8+s*2.32;
    if(signal){
      box('yoke',1,8+s*2.59-1.81,9.39,5.16,3.62,4.66,.35);
      box('reflector',reflect,8+s*2.59-1.81,8.244,5.09,3.62,1.176,.43);
      box('tape',3,8+1.86*s-.38,11.22,5.02,.76,2.79,.16);
      for(let i=0;i<4;i++)box('chevron',3,8+s*(2.08+i*.59)-.48,10.77-i*.45,5.02,.96,.45,.16);
      box('pocket',0,8+2.55*s-1.44,4.01,5.19,2.88,2.11,.32);
      box('pocket_zip',2,8+2.55*s-1.32,5.86,5.09,2.64,.24,.14);
      box('zip_pull',4,8+3.72*s-.15,5.54,5.01,.3,.56,.11);
      for(let y of [6.79,7.47])box('snap',7,8+1.55*s-.14,y,5.35,.28,.28,.17);
    }else{
      box('yoke',1,x-1.84,10.13,5.19,3.68,3.92,.34);
      box('reflector',5,x-1.86,9.34,5.16,3.72,.8,.41);
      box('pocket',1,x-1.44,4.28,5.17,2.88,2.87,.36);
      box('flap',4,x-1.51,6.28,4.94,3.02,.92,.35);
      box('press',3,x-.2,6.56,4.85,.4,.34,.11);
      box('lapel',2,7.33+s*1.24,12.12,4.89,1.34,2.01,.44);
    }
    // Front seam and layered throat guard leave clearance for the head.
    box('pipe',signal?3:4,x-1.6,13.85,5.04,3.12,.21,.14);
    box('buckle',2,7.58+s*3.96,12.67,4.83,.84,.89,.41);
    box('catch',3,7.78+s*3.96,12.92,4.73,.44,.28,.10);
    box('tab',signal?1:4,7.72+s*3.96,12.17,4.94,.56,.5,.24);
    box('collar',4,7.57+s*4.28,13.91,4.97,.86,1.77,5.27);
    box('glow',liner,7.93+s*3.82,14.08,5.04,.14,1.39,5.13);
    box('glow',liner,7.6+s*4.28,14.08,4.82,.8,1.39,.15);
  }
  if(!signal)for(let i=0;i<3;i++)box('badge',i===2?6:3,9.3+i*.55,11.46,5.01,.31,.95,.19);
  for(let s of [-1,1]){
    part(s<0?'rightArm':'leftArm',[8+5*s,12,8]);
    let x=8+s*6.37;
    box('sleeve',0,x-2.27,3,5.55,4.54,11.15,4.9);
    box('cuff',signal?1:2,x-2.34,2.55,5.42,4.68,1.38,5.16);
    box('cap',1,x-2.38,12.05,5.4,4.76,2.23,5.2);
    box('welt',signal?4:2,x-2.29,11.74,5.42,4.58,.29,5.16);
    box('forearm',1,x-1.92,4.43,5.395,3.84,2.49,.18);
    box('forearm_zip',2,x-1.48,6.34,5.29,2.96,.21,.12);
    box('zip_pull',3,x+s*1.12-.13,5.96,5.18,.26,.59,.11);
    box('closure',4,x-1.64,2.97,5.27,3.28,.47,.16);
    box('catch',2,x+s*.84-.38,2.84,5.12,.76,.76,.15);
    box('glow',liner,x+s*.84-.22,3.05,5.03,.44,.19,.09);
    if(signal)box('band',reflect,x-2.32,8.244,5.49,4.64,1.176,5.02);
    else for(let y of [8.14,9.25])box('band',4,x-2.32,y,5.49,4.64,.71,5.02);
    box('seam',2,x+2.28*s-.13,4.16,6.65,.26,3.6,2.7);
    box('tab',signal?5:6,x+2.42*s-.08,6.82,7.06,.16,.4,1.88);
    if(signal){
      if(s>0)box('medic',[80,82,88,90],x+2.39*s-.12,8.35,7,.24,2,2);
    }else{
      box('strap',2,x-2.36,9.98,5.39,4.72,1.79,5.22);
      if(s>0){
        box('squad_patch',[80,68,104,78],x+2.35,10.07,5.77,.17,1.59,4.46);
        for(let z of [6.22,8.34]){
          box('mount',4,x+2.37,12.29,z,.18,1.57,1.57);
          box('socket',2,x+2.55,12.46,z+.17,.12,1.23,1.23);
          box('disc',1,x+2.67,12.67,z+.38,.08,.81,.81);
        }
      }else box('rank',5,x-2.44,10.54,7.06,.11,.46,1.88);
    }
  }
 }
 await new Promise(resolve=>setTimeout(resolve,150));
 output.push({name,model:Codecs.java_block.compile({raw:true}),project:Codecs.project.compile({bitmaps:true}),png});
}
return output;
})()
