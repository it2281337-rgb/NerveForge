(async()=>{
const output=[];
for(const name of ['implant','eyes','deck','blades','wire','springs','runners']){
 newProject(Formats.java_block);
 Project.name=name;
 const size=name==='deck'?128:64;
 Project.texture_width=size; Project.texture_height=size;
 const canvas=document.createElement('canvas');
 canvas.width=canvas.height=size;
 const ctx=canvas.getContext('2d');
 const colors=['#142130','#344150','#71849a','#e4e6d9','#ff465c','#43f4d0','#fdb659','#ff238a','#071520','#9bb9c5','#a92347','#d6ffff','#254a59','#567583','#473040','#332330'];
 // Graphite, steel, warm copper and neural phosphors share a pixel atlas.
 if(name!=='deck')colors.splice(0,16,'#20222b','#464956','#8792a3','#e2e8ef','#f35242','#64f7cc','#ffba41','#ff7116','#0c101b','#afc6d6','#913121','#efffff','#185477','#288cb0','#b4fa64','#293841');
 for(let i=0;i<16;i++){
   let x=i%4*16,y=(i>>2)*16;
   ctx.fillStyle=colors[i];ctx.fillRect(x,y,16,16);
   ctx.fillStyle='#ffffff35';ctx.fillRect(x,y,16,1);ctx.fillRect(x,y,1,16);
   ctx.fillStyle='#00000046';ctx.fillRect(x,y+15,16,1);ctx.fillRect(x+15,y,1,16);
   for(let j=2;j<15;j+=3){
     ctx.fillStyle=i===5||i===7?'#ffffff44':'#040b1516';ctx.fillRect(x+1,y+j,14,1);
   }
   if(i===1||i===3||i===12||i===10){
     ctx.fillStyle='#00000044';ctx.fillRect(x+2,y+2,2,2);ctx.fillRect(x+12,y+12,2,2);
     ctx.fillRect(x+2,y+12,7,1);
   }
 }
 if(name!=='deck'){
  function ink(x,y,w,h,c){ctx.fillStyle=c;ctx.fillRect(x,y,w,h)}
  for(let i=0;i<16;i++){
   const x=i%4*16,y=(i>>2)*16;
   ink(x,y,16,16,colors[i]);
   if([5,6,7,11,14].includes(i)){
    ink(x,y+3,16,9,'#ffffff25');ink(x+3,y+1,9,13,'#fff6bb33');
    ink(x+6,y,4,16,'#ffffd960');
   }else{
    ink(x,y,16,2,'#ffffff29');ink(x,y,2,16,'#ffffff18');
    ink(x,y+14,16,2,'#00000046');ink(x+14,y+1,2,15,'#00000035');
    for(let k=0;k<8;k++)ink(x+2+(k*7+i)%10,y+2+(k*3+i*7)%11,2,1,k%2?'#ffffff0d':'#11122316');
    if([1,2,9,13].includes(i))for(let j=0;j<5;j++)ink(x+3+j*2,y+10-j*2,2,3,'#ffffff18');
   }
  }
 }
 if(name==='deck'){
  ctx.fillStyle='#21232a';ctx.fillRect(66,0,58,128);
  ctx.save();ctx.translate(98,123);ctx.rotate(-Math.PI/2);ctx.scale(.88,1);
  ctx.fillStyle='#ffffff';ctx.font='bold 30px Arial';ctx.fillText('arasaka',1,0,130);
  ctx.fillStyle='#c2ccd6';ctx.font='bold 10px Arial';ctx.fillText('MK. 5   ►',80,13);ctx.restore();
  ctx.fillStyle='#cd0c32';ctx.fillRect(0,64,64,64);
  for(let i=0;i<6;i++){
    ctx.fillStyle=i%2?'#9c102a':'#fe2c49';
    ctx.fillRect(i*10+2,74+i%3*3,2,37-i%2*4);
    ctx.fillRect(i*10+2,72+i%3*3,7,2);
    ctx.fillRect(i*10+7,68+i%3*3,2,6);
    ctx.fillRect(i*10+1,109-i%2*4,5,4);
  }
 }
 const png=canvas.toDataURL();
 const tex=new Texture({name:name+'.png',id:'0',namespace:'sandevistan',folder:'item'}).fromDataURL(png).add();
 let group;
 function part(label,origin=[8,8,8]){group=new Group({name:label,origin}).init()}
 function box(label,m,x,y,z,w,h,d,angle=0){
  let cube=new Cube({name:label,from:[x,y,z],to:[x+w,y+h,z+d],origin:[x+w/2,y+h/2,z+d/2],rotation:[0,0,angle],autouv:0}).addTo(group).init();
  for(let f of Object.values(cube.faces)){
    let a=m%4*16,b=(m>>2)*16;
    f.texture=tex.uuid; f.uv=label==='Brand'?[66,0,124,128]:label==='Cartridge'?[0,64,64,128]:[a,b,a+16,b+16];
  }
 }
 // Stepped bevels avoid diagonal UV stretching and a dense fan of rotated faces.
 function panel(label,m,x,y,z,w,h,d,c){
  box(label,m,x+c,y,z,w-2*c,h,d);
  for(const a of [x,x+w-c])box(label+' shoulder',m,a,y+c,z,c,h-2*c,d);
 }
 function hub(x,y,z,r){
  panel('Ceramic race',8,x-r,y-r,z,2*r,2*r,.55,.44*r);
  box('Brushed axle',2,x-r*.64,y-r*.64,z-.14,r*1.28,r*1.28,.2,45);
  box('Key',0,x-r*.34,y-r*.34,z-.23,.68*r,.68*r,.14);
 }
 if(name==='implant'){
  part('Cervical interface',[8,14,8]);
  box('Spine',8,7.22,1,7.17,1.56,13.55,1.72);
  for(let s of [-1,1]){
   box('Neural input',0,7.36+s*1.26,14.01,6.93,1.28,1.43,2.25,22.5*s);
   box('Ferrule',2,7.65+s*1.44,14.72,6.8,.7,.5,.5);
  }
  for(let i=0;i<3;i++)box('Flex coupling',2,7.41,12.86+i*.4,6.98,1.18,.21,2.07);
  part('Sacral port',[8,1,8]);hub(8,1.1,6.6,.79);
  for(let i=0;i<4;i++){
   let y=1.64+i*2.85, w=[2.6,2.88,2.54,2.11][i];
   part('Ganglion '+(i+1),[8,y+1.32,8]);
   box('Mount',8,8-w,y+1.17,7.03,2*w,1.28,1.97);
   for(let s of [-1,1]){
    box('Clamp',0,7.45+s*w,y+1.24,6.78,1.1,1.15,2.21,45);
    box('Rivet',3,7.86+s*w,y+1.66,6.51,.28,.28,.08);
    box('Socket',1,7.69+s*w,y+1.5,6.59,.62,.62,.43);
    box('Trapezius fin',0,7.65+s*1.22,y+.9,6.12,.7,1.47,2.89,-s*22.5);
   }
   box('Lower lip',8,6.94,y+.05,6.05,2.12,.78,3);
   panel('Graphite shield',1,6.74,y+.69,5.86,2.52,2.02,3.32,.42);
   box('Spinal crest',0,7.52,y+.73,5.68,.96,1.93,.29);
   box('Pulse slit',i===3 ? 5 : 14,7.76,y+.97,5.56,.48,1.23,.21);
   box('Status lamp',14,7.24,y+.19,5.8,1.52,.42,.33);
  }
 }else if(name==='eyes'){
  part('Optic nerve',[8,8,11]);
  panel('Flex port',0,5,5,10,6,6,2,1);
  for(let i=0;i<4;i++)box('Gold contact',6,6.03+i*1.13,6.22,12,.56,3.55,.37);
  part('Orbital chassis');
  panel('Sclera',3,2.32,2.32,6,11.36,11.36,4.6,2);
  panel('Ceramic bezel',2,3.03,3.03,5.4,9.94,9.94,1.16,1.65);
  for(let s of [-1,1]){
   box('I/O bus',0,7.36+s*5.79,5.35,5.81,1.28,5.3,3.42);
   for(let j=0;j<3;j++)box('Channel',j===1?6:5,7.59+s*5.79,6.22+j*1.46,5.6,.82,.59,.32);
  }
  for(let s of [-1,1]){
    for(let i=0;i<3;i++)box('Aperture scale',i===1?5:1,6.78+i*.94,7.87+s*4.86,5.25,.58,.26,.15);
    box('Bayonet',0,7.74+s*4.56,7.22,5.14,.52,1.56,.26);
  }
  part('Sapphire iris',[8,8,5]);
  panel('Ring',8,3.55,3.55,4.86,8.9,8.9,.8,1.81);
  panel('Filter',13,4.14,4.14,4.4,7.72,7.72,.65,1.58);
  panel('Light guide',5,4.88,4.88,4.23,6.24,6.24,.42,1.29);
  panel('Aperture',12,5.54,5.54,4,4.92,4.92,.47,1.01);
  panel('Pupil',8,6.15,6.15,3.79,3.7,3.7,.32,.72);
  box('Catchlight',11,8.27,8.47,3.62,1.86,1.71,.24);
  box('Glint',11,6.04,6.52,3.58,.73,.62,.36);
  box('Range indicator',5,7.21,3.97,4.15,1.58,.64,.32);
 }else if(name==='wire'){
  part('Wrist cartridge',[6,6,8]);
  panel('Wrist plate',0,1.27,1.63,7.33,9.14,9.12,2.19,1.29);
  box('Emitter tube',1,1.94,9.58,6.04,1.86,2.26,2.9);
  box('Feed collar',9,1.75,11.22,5.9,2.24,.73,3.02);
  for(let s of [-1,1]){
   box('Locking strut',2,5.35+s*3.84,3.6,6.63,.93,5.24,3.12);
   box('Release',4,5.44+s*3.84,5.06,6.46,.75,2.32,.32);
  }
  for(let i=0;i<3;i++)box('Feed window',i?7:11,2.2+i*.46,9.98,5.93,.27,.87,.11);
  for(let x of [2.91,8.48])box('Latch',3,x,2.19,7.04,.63,.61,.29);
  part('Induction spool',[5.83,6.1,6.2]);
  panel('Race',8,2.07,2.35,6.27,7.52,7.5,1.29,1.42);
  panel('Copper turns',7,2.43,2.71,5.73,6.8,6.78,.74,1.46);
  panel('Filament',6,2.98,3.26,5.51,5.7,5.68,.61,1.22);
  panel('Hub',0,3.65,3.93,5.22,4.36,4.34,.66,.99);
  hub(5.83,6.1,4.88,1.7);
  part('Free filament',[2.86,11.92,7.25]);
  // One continuous lead. Flat caps at each change of direction touch the adjacent segment.
  const path=[[2.86,11.92],[2.86,13],[4.66,14.8],[11.68,14.8],[14.12,12.36],[14.12,4.6],[12.52,3],[11.02,3]];
  for(let i=1;i<path.length;i++){
   const [u,v]=path[i-1],[x,y]=path[i],a=x===u?0:y===v?0:(x-u)*(y-v)>0?45:-45;
   const length=Math.hypot(x-u,y-v)+.23;
   let w=x===u ? .5:length,h=x===u?length:.5;
   box('Amber line',7,(x+u-w)/2,(y+v-h)/2,6.95+i*.012,w,h,.51,a);
   box('Hot core',6,(x+u-w)/2+(x===u ? .13:0),(y+v-h)/2+(x===u?0:.13),6.87+i*.012,x===u ? .24:w,x===u?h:.24,.15,a);
  }
  box('Palm coupler',1,10.06,2.34,6.52,1.77,1.32,1.44);
  box('Lock pin',9,11.39,2.23,6.42,.51,1.54,1.64);
 }else if(name==='deck'){
  part('Graphite carrier');
  box('Board',8,5.84,.75,7.54,4.32,14.5,.85);
  box('Armor',0,5.65,1.1,7.16,4.7,6.06,.53);
  box('Brand',12,6.86,1.64,7.13,1.94,5.2,.12);
  box('Return rail',1,5.66,7.16,7.24,.39,6.88,.53);
  box('Cutout',8,6.1,4.3,7.06,.54,1.78,.11);
  box('Diode',10,6.2,4.47,7.03,.34,1.46,.06);
  part('Ruby module');
  box('Cartridge',10,6.17,7.19,7.12,3.96,7.98,1.32);
  box('Tab',4,8.92,6.28,7,.54,1.48,.2);
  for(let x of [6.15,9.84])box('Lip',4,x,7.55,6.98,.29,7.63,.43);
  box('End',4,6.47,14.84,7,3.34,.4,.32);
  for(let i=0;i<3;i++)box('Vent',8,6.6,13.57+.4*i,6.97,3.07,.27,.25);
  for(let i=0;i<4;i++){
    box('Trace',4,6.66+i*.73,8.1+i%2,7.04,.1,3.96-i%2,.14);
    box('Via',10,6.51+i*.73,12.02,6.96,.4,.39,.2);
  }
  part('Fasteners and bus');
  for(let x of [5.94,9.61])for(let y of [1.71,3.66,6.39]){
    box('Bolt',10,x,y,7.04,.39,.39,.17);
    box('Recess',8,x+.1,y+.1,7,.19,.19,.08);
  }
  box('Terminal',2,5.77,.57,7.2,4.46,.47,1.14);
  for(let i=0;i<9;i++)box('Contact',3,5.98+i*.47,.48,7.1,.24,.53,.44);
 }else if(name==='blades'){
  part('Forearm rail',[10.7,2.4,8]);
  panel('Carriage',0,8.52,.68,7.23,4.52,4.08,2.64,.77);
  box('Recoil housing',1,11.02,1.19,7,1.22,5.63,2.39,-22.5);
  box('Slide',9,11.23,1.63,6.83,.48,5.6,.68,-22.5);
  for(let i=0;i<3;i++)box('Vent',8,9.54+.25*i,1.17+.59*i,6.84,1.13,.37,.45);
  part('Actuator',[9.42,3.8,8]);
  box('Radius',0,9.9,3.32,7.21,1.59,6.91,1.81,-22.5);
  box('Cylinder',2,9.06,3.49,6.78,1.25,4.06,2.22,-22.5);
  box('Piston',3,10.45,6.52,7.05,.63,3.41,1.27,-22.5);
  hub(9.14,3.72,6.26,1.22);
  part('Talon',[12,9.53,7]);
  box('Hilt',1,11.14,8.64,6.72,1.86,3.98,2.52,-22.5);
  box('Blade stock',2,6.06,11.82,6.76,8.54,1.82,1.47,22.5);
  box('Polished edge',11,5.64,12.84,6.73,9.13,.45,1.04,22.5);
  box('Fuller',0,6.32,11.88,6.43,7.61,.38,.42,22.5);
  box('Spur',9,3.92,10.46,6.9,5.49,1.17,1.2,22.5);
  box('Foible',3,2.42,10.33,6.56,6.22,.72,.92,22.5);
  box('Point',11,.49,9.34,6.74,4.66,.35,.73,22.5);
  for(let i=0;i<3;i++)box('Rivet',8,5.16+i*1.52,10.3+i*.63,6.32,.29,.29,.34);
  for(let i=0;i<3;i++)box('Tang vents',1,8.84+i*.92,11.67+i*.38,6.3,.41,.69,.14,22.5);
  box('Pressure gauge',4,9.51,5.09,6.61,.4,1.13,.17,-22.5);
  hub(11.98,9.61,6.06,1.18);
  box('Lock',4,11.7,9.34,5.75,.54,.54,.26);
 }else if(name==='springs'){
  part('Tibial backbone');
  box('Bus',0,6.73,1.86,7,2.54,11.32,2.89);
  panel('Knee yoke',1,3.83,11.32,5.66,8.34,3.69,4.74,.72);
  panel('Patella',3,5.41,9.96,5.28,5.18,4.41,1.17,.92);
  for(let i=0;i<3;i++)box('Load bar',i===2?5:12,6.52+i*.98,11.63,4.98,.8,1.83,.45,-22.5);
  for(let s of [-1,1]){
   const x=8+s*2.34;
   part(s===1?'Outer coil':'Inner coil',[x,11,8]);
   box('Strut',3,x-.57,2.94,6.3,1.14,8.2,2.15);
   box('Cylinder',0,x-1,5.73,5.95,2,5.17,2.97);
   for(let i=0;i<4;i++)box('Coil',5,x-1.23,6.09+i*1.12,5.7,2.46,.46,3.42,s*22.5);
   box('Dust seal',2,x-1.1,5.08,5.88,2.2,.73,3.08);
   hub(x,3.01,5.39,1.29);
  }
  for(let i=0;i<4;i++)box('Bellows',2,7.12,4.36+i*1.14,6.72,1.76,.49,.28);
  part('Suspended bridge',[8,2,8]);
  panel('Damper',1,3.96,1.01,5.97,8.08,2.73,4,.54);
  box('Absorber',5,6.59,1.68,5.67,2.82,1.22,.44);
  for(let i=0;i<4;i++)box('Grip',0,4.47+1.9*i,.56,6.14,1.33,.67,3.6);
 }else if(name==='runners'){
  part('Tendon',[6.5,8,8]);
  box('Carbon strip',8,5.6,3.14,6.52,2.43,10.6,2.92,-22.5);
  box('Gold braid',6,5.95,4.02,6.33,.47,8.12,.42,-22.5);
  box('Shin',1,6.18,6.8,6.61,3.51,7.44,2.95,-22.5);
  panel('Calf mount',0,5.6,11.64,6.2,6.54,3.38,4,.68);
  for(let i=0;i<3;i++)box('Louver',2,6.6+i*1.4,12.24,5.95,.79,2,.56,-22.5);
  part('Swept vanes',[7.75,9.3,8.6]);
  for(let i=0;i<3;i++){
   box('Aerofoil',0,8.5-i*.84,9.76-i*1.96,7.14,6.91-i*.81,1.38,2.14,22.5);
   box('Amber strip',6,8.57-i*.84,10.14-i*1.96,6.94,6.75-i*.81,.61,.41,22.5);
  }
  for(let i=0;i<3;i++)box('Tip ferrule',3,14.16-i*1.65,11-i*2.12,6.81,.63,.91,.15,22.5);
  part('Ankle',[4.79,4.16,7.8]);
  panel('Heel lock',1,2.38,2.21,6.28,5.32,4.31,3.79,.93);
  hub(4.79,4.16,5.84,1.83);
  box('Governor',6,4.42,3.79,5.49,.74,.74,.38);
  part('Foot arch',[4.79,2.62,7.9]);
  box('Blade spring',2,2.27,.85,6.35,7.44,1.44,3.2);
  box('Rocker',0,8.34,1.31,6.42,5.17,1.48,3.08,22.5);
  box('Band',6,8.38,1.79,6.22,5.05,.52,.36,22.5);
  for(let i=0;i<4;i++)box('Stud',8,2.45+i*1.79,.42,6.45,1.14,.56,3);
 }
 await new Promise(resolve=>setTimeout(resolve,130));
 const model=Codecs.java_block.compile({raw:true});
 const project=Codecs.project.compile({bitmaps:true});
 output.push({name,model,project,png});
}
return output;
})()