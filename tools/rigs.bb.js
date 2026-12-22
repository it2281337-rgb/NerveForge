(async()=>{
const output=[];
for(const name of ['spine','mantis','filament','tendons','sprint','gorilla','dynalar','zetatech','qiant','falcon','apogee']){
 newProject(Formats.free);Project.name=name;Project.texture_width=Project.texture_height=16;
 const canvas=document.createElement('canvas');canvas.width=canvas.height=16;
 const ctx=canvas.getContext('2d');
 const colors=['#10131c','#222632','#404754','#7a8798','#c0cfe4','#f4f7ff','#b8372b','#dd9054',
 '#95e96c','#40ffc0','#e35b10','#ffb433','#fff3b2','#5097c7','#526152','#98705d'];
 colors.forEach((v,i)=>{ctx.fillStyle=v;ctx.fillRect(i%4*4,(i>>2)*4,4,4)});
 const tex=new Texture({name:name+'.png',id:'0'}).fromDataURL(canvas.toDataURL()).add();
 const a=new Animation({name:({spine:'activation',mantis:'deploy',filament:'feed',tendons:'compression',sprint:'stride',gorilla:'overdrive'})[name]||'activation',length:1,loop:'hold',snapping:100}).add();
 let g;
 function group(label,x=0,y=0,z=0,parent){
  g=new Group({name:label,origin:[x,12-y,z]}).init();if(parent)g.addTo(parent);return g;
 }
 function box(label,m,x,y,z,w,h,d){
  const c=new Cube({name:label,from:[x,12-y-h,z],to:[x+w,12-y,z+d],origin:g.origin.slice(),autouv:0}).addTo(g).init();
  for(const f of Object.values(c.faces)){
   const u=m%4*4,v=(m>>2)*4;f.texture=tex.uuid;f.uv=[u,v,u+4,v+4];
  }
 }
 function keys(channel,...steps){
  const b=a.getBoneAnimator(g);
  for(const [time,x,y,z] of steps)b.addKeyframe({time,channel,data_points:[{x,y,z}]});
 }
 const grade=['dynalar','zetatech','qiant','falcon','apogee'].indexOf(name);
 if(grade>=0){
  const count=[5,3,4,3,5][grade],light=[13,11,9,6,12][grade];
  group('Harness');
  for(const s of [-1,1])box('Rail',grade===1?7:2,s*.32-.14,.22,.02,.28,11.38,.38);
  box('Collar',1,-1.23,.08,.08,2.46,.65,.76);
  box('Pulse_0',light,-.74,.22,.84,1.48,.3,.12);
  for(const s of [-1,1]){
    box('Bus',0,s*.64-.09,.21,.03,.18,11.38,.22);
    box('Link',3,s*.92-.16,.21,.84,.32,.31,.095);
  }
  box('Ground',2,-.68,11.22,.04,1.36,.63,.61);
  for(let i=0;i<count;i++){
   const h=10/count,y=1+i*h,t=i*.076,w=.83+.24*Math.sin((i+.5)*Math.PI/count);
   group('Actuator_'+i,0,y+h/2,.32);
   keys('position',[0,0,0,0],[.09+t,0,0,0],[.38+t,0,.06,.37],[.61+t,0,0,.12],[1,0,0,.12]);
   box('Housing',1,-w,y,.28,2*w,h-.21,.73);
   box('Link',2,-.54,y+h-.21,.34,1.08,.21,.43);
   for(const side of [-1,1]){
     box('Rivet',3,side*(w-.17)-.075,y+.15,1.013,.15,.18,.06);
     box('Return',0,side*(w-.18)-.08,y+h-.62,1.013,.16,.28,.05);
   }
   if(grade===0){
    box('Porcelain',4,-w+.28,y+.11,1.01,2*w-.56,h-.45,.26);
    box('Pulse_'+i,light,-.18,y+.19,1.27,.36,h-.62,.1);
   }else if(grade===1){
    box('Exchanger',7,-.64,y+.12,1.01,1.28,h-.46,.18);
    for(let n=0;n<3;n++)box('Pulse_'+i,light,-.42,y+.39+n*.75,1.19,.84,.29,.1);
   }else if(grade===2){
    box('Inset',0,-.6,y+.13,1.01,1.2,h-.48,.16);
    box('Pulse_'+i,light,-.16,y+.28,1.17,.32,h-.78,.1);
   }else if(grade===3){
    box('Keel',2,-.72,y+.06,1.01,1.44,h-.39,.36);
    for(let n=0;n<3;n++)box('Pulse_'+i,light,-.62+n*.15,y+.55+n*.56,1.37,1.24-n*.3,.24,.1);
   }else{
    box('Gold_bezel',7,-.68,y+.1,1.01,1.36,1.42,.21);
    box('Lens',0,-.52,y+.26,1.22,1.04,1.1,.15);
    box('Pulse_'+i,light,-.27,y+.53,1.37,.54,.56,.14);
   }
   for(const s of [-1,1]){
    group((s<0?'Left_':'Right_')+i,s*w,y+.24,.4,undefined);
    // Outer actuators fold independently from the central column.
    keys('rotation',[0,0,0,0],[.12+t,0,0,0],[.42+t,0,0,s*13],[1,0,0,s*5]);
    const rib=(label,m,offset,dy,z,width,height,depth)=>box(label,m,s===1?w+offset:-w-offset-width,y+dy,z,width,height,depth);
    if(grade===0){
     rib('Jaw',3,0,.21,.17,.54,1.08,.64);rib('Cap',4,.54,.21,.23,.36,.62,.56);
    }else if(grade===1){
     rib('Copper',6,0,.11,.14,.8,2.73,.63);
     for(let k=0;k<4;k++)rib('Fin',3,.05,.22+k*.66,.77,1.05,.26,.38);
    }else if(grade===2){
     rib('Spindle',2,0,.41,.13,1.18,1.38,.83);
     rib('Rotor',3,.19,.23,.21,.8,.18,.7);rib('Rotor',3,.19,1.79,.21,.8,.18,.7);
     rib('Pulse_'+i,light,.3,.8,.96,.58,.58,.18);
    }else if(grade===3){
     for(let n=0;n<3;n++)rib('Feather',n===1?3:2,n*.54,.16+n*.48,.18,.54,1.9-n*.32,.94-n*.17);
     rib('Tip',6,1.08,2.38,.24,.54,.38,.48);
    }else{
     rib('Brace',0,0,.18,.09,.78,1.12,.66);
     rib('Pin',7,.18,.49,.75,.44,.44,.24);
     rib('Trim',4,.78,.08,.19,.22,1.32,.42);
    }
   }
  }
 }else if(name==='gorilla'){
  group('Counterweight');
  // The dorsal plate and thumb are visible to the wearer, even at rest.
  box('Cuff',2,-1.86,5.63,-2.27,3.72,.79,.34);
  box('Heat sink',0,-1.68,6.42,-2.35,3.36,.71,.3);
  for(let i=0;i<5;i++)box('Vent',i===2?11:3,-1.41+i*.61,6.55,-2.44,.38,.38,.09);
  box('Thumb',2,-2.58,8.05,-1.93,.44,1.86,1.77);
  box('Thumb hinge',3,-2.7,8.32,-1.56,.12,.67,.67);
  box('Lock',0,-2.76,8.46,-1.42,.06,.39,.39);
  for(const s of [-1,1]){
    box('Brace',3,s*1.66-.22,7.36,-2.33,.44,1.81,.32);
    box('Oil',6,s*1.66-.13,7.68,-2.41,.26,.45,.08);
  }
  box('Bracer',0,-2.14,6,-2.14,4.28,1.26,4.28);
  box('Braid',2,-2.19,7.26,-2.19,4.38,.29,4.38);
  box('Palm',1,-2.2,7.55,-2.2,4.4,2.52,4.4);
  box('Metacarpal',0,2.2,7.65,-1.89,.32,2.1,3.78);
  for(const z of [-1.22,1.22]){
    box('Piston housing',1,2.01,3.66,z-.48,.84,2.78,.96);
    box('Stem',3,2.24,6.44,z-.28,.47,1.2,.56);
    box('Sleeve',6,2.11,5.75,z-.53,.82,.39,1.06);
    box('Pin',2,2.85,4.13,z-.21,.06,.42,.42);
  }
  group('Compressor',2.4,7.02,0);
  keys('position',[0,0,0,0],[.25,.25,0,0],[.73,.19,-.4,0],[1,.09,-.25,0]);
  box('Slide',2,-1.23,7.35,-2.47,2.46,1.64,.34);
  box('Window',0,-.96,7.54,-2.56,1.92,.88,.09);
  for(let i=0;i<3;i++)box('Pulse_'+i,10,-.78+i*.56,7.72,-2.66,.42,.49,.10);
  box('Bridge',2,2.36,5.13,-.63,.69,3.36,1.26);
  box('Warning',10,3.05,5.32,-.37,.11,1.68,.74);
  for(let i=0;i<3;i++)box('Oil',0,3.05,7.16+i*.38,-.4,.09,.19,.8);
  for(let i=0;i<4;i++){
    let z=-2.11+i*1.07;
    group('Hammer_'+i,2,9,z+.5);
    keys('position',[0,0,0,0],[.15+i*.06,0,0,0],[.56+i*.06,0,-.8,0],[1,0,-.6,0]);
    const x=-1.98+i;
    box('Knuckle',2,x,8.98,-2.44,.92,1.43,.36);
    box('Titanium',3,x+.06,9.37,-2.57,.8,.82,.13);
    box('Stud',4,x+.19,9.81,-2.64,.54,.24,.07);
    box('Barrel',2,2.21,8.17,z,.55,2.01,.99);
    box('Pawl',0,2.76,8.41,z+.14,.12,1.55,.71);
    box('Pulse_'+i,11,2.88,8.67,z+.32,.1,.76,.35);
    box('Return rod',1,-1.23,8.52,z+.2,3.35,1.3,.59);
    box('Digit',0,-1.68,9.82,z,4.34,.71,.99);
    box('Impact cap',4,1.27,10.53,z+.04,1.35,.27,.91);
    box('Screw',1,1.66,10.8,z+.32,.44,.05,.35);
  }
 }else if(name==='spine'){
  group('Nuchal_socket');
  box('Core',0,-.49,-.02,0,.98,11.58,.44);
  box('Nape',2,-1.26,.04,.12,2.52,.62,.65);
  box('Jack',3,-.67,.66,.28,1.34,.45,.58);
  box('Terminal',1,-.38,11.34,.15,.76,.62,.71);
  for(let i=0;i<4;i++){
    const y=1.27+2.52*i,w=[.83,1,1.07,.91][i],s=.1*i;
    group('Vertebra_'+i,0,y,.31);
    keys('position',[0,0,0,0],[.12+s,0,0,0],[.43+s,0,.09,.38],[.65+s,0,0,.15],[1,0,0,.15]);
    box('Trapezoid',1,-w,y,.32,2*w,1.57,.82);
    box('Crown',2,-w+.14,y+.13,1.13,2*w-.28,1.28,.32);
    box('Dorsal_ridge',3,-w+.14,y+.13,1.46,.19,1.14,.06);
    box('Terminal',0,-.64,y+1.57,.39,1.28,.66,.85);
    box('Pulse_'+i,8,-.4,y+1.69,1.24,.8,.29,.12);
    box('Pulse_'+i,14,-.13,y+.36,1.46,.26,.78,.053);
    for(const dir of [-1,1]){
     const x=dir*(w+.39);
     box('Flange',0,x-.49,y+.04,.07,.98,.69,.76);
     box('Socket',2,x-.26,y+.12,.83,.52,.52,.16);
     box('Rivet',1,x-.12,y+.26,.99,.24,.24,.055);
    }
  }
 }else if(name==='mantis'||name==='filament'){
  const wire=name==='filament';
  if(wire){
    // Reference wrist spans x,z = -2..2. Both the feed gate and the spool
    // are mounted around the skin break between palm and forearm.
    group('Wrist_band',0,7.44,0);
    for(const dir of [-1,1]){
      box('Band',0,-2.16,6.85,dir*2.03-.13,4.32,1.31,.26);
      box('Band',0,dir*2.03-.13,6.85,-1.9,.26,1.31,3.8);
      box('Trim',3,-2.18,7.96,dir*2.14-.067,4.36,.16,.134);
      box('Trim',3,dir*2.14-.067,7.96,-2.075,.134,.16,4.15);
    }
    for(let i=0;i<4;i++){
      box('Winding',i===2?11:7,.84+i*.29,6.93,-2.3,.16,.86,.14);
    }
    box('Shield',2,-1.68,6.21,-2.31,2.29,.19,.3);
    box('Shield',2,-1.68,8.32,-2.31,2.29,.17,.3);
    box('Lead',7,-2.31,7.07,-1.06,.15,.62,2.32);
    box('Clasp',2,1.96,6.73,-.84,.32,1.52,1.68);
    box('Pin',7,2.28,7.14,-.43,.09,.67,.86);
    box('Housing',1,-1.83,6.4,-2.4,2.58,1.92,.34);
    box('Lower_guide',2,-2.18,7.57,-2.35,.96,.46,.39);
    box('Marker',11,-1.86,7.05,-2.46,.63,.21,.08);
    group('Spool',-.31,7.32,-2.45);
    keys('rotation',[0,0,0,0],[.33,0,0,90],[.66,0,0,270],[1,0,0,360]);
    box('Wheel',0,-.96,6.67,-2.51,1.3,1.3,.14);
    box('Copper',7,-.81,6.82,-2.59,1,1,.08);
    box('Hub',1,-.61,7.02,-2.65,.6,.6,.07);
    box('Indicator',11,-.44,6.89,-2.72,.26,.56,.07);
    for(const s of [-1,1]){
      group(s<0?'Proximal':'Distal',-2,7.44,-1.4);
      keys('position',[0,0,0,0],[.38,0,s*.27,0],[1,0,s*.19,0]);
      box('Lip',3,-2.37,7.45-s*.46-.19,-2.13,.37,.38,1.51);
    }
    group('Gate',-2.17,7.45,-1.46);
    keys('position',[0,0,0,0],[.25,0,0,0],[.76,-.44,-.06,-.17],[1,-.37,-.05,-.13]);
    box('Feed',2,-2.37,7.18,-2,.54,.56,1.16);
    box('Ceramic',0,-2.53,7.21,-1.96,.21,.5,1.04);
    box('Emitter',10,-2.62,7.25,-1.87,.1,.42,.86);
    box('Hot',12,-2.71,7.3,-1.72,.1,.32,.56);
  }else{
  group('Anchor');
  box('Recess',0,2.67,3.54,-1.16,.58,5.43,2.32);
  box('Casing',1,3.25,4,-.92,.17,4.69,1.84);
  for(let s of [-1,1]){
   const z=s*.92;
   group(s<0?'Front_lip':'Rear_lip',3,6,z);
   keys('position',[0,0,0,0],[.34,.08,0,s*.47],[.72,.05,0,s*.37],[1,.05,0,s*.37]);
   box('Cover',2,3.18,3.78,z-.31,.41,4.9,.62);
   box('Bevel',wire?7:4,3.59,4.25,z-.24,.08,2.9,.48);
   box('Latch',wire?10:6,3.61,7.66,z-.22,.13,.59,.44);
  }
    group('Latch');
    box('Axle',3,3.05,7.39,-1.26,1.32,1.34,1.31);
    box('Bolt',0,4.37,7.63,-1.02,.15,.86,.84);
    box('Screw',4,4.52,7.9,-.85,.06,.33,.51);
    const lever=group('Elbow',3.87,8.06,-.6);
    keys('rotation',[0,0,0,0],[.13,0,0,0],[.58,-63,0,0],[.81,-49,0,0],[1,-54,0,0]);
    box('Boom',2,3.57,3.46,-1.1,.65,4.6,1);
    box('Piston',4,3.69,4.06,-1.38,.41,3.2,.28);
    box('Oil',6,4.22,5.32,-1.06,.1,2.3,.51);
    box('Elbow',0,3.26,2.93,-1.3,1.34,1.31,1.4);
    box('Cap',3,4.6,3.14,-1.1,.14,.86,.89);
    group('Scythe',3.87,3.5,-.6,lever);
    keys('rotation',[0,0,0,0],[.13,0,0,0],[.58,82,0,0],[.81,54,0,0],[1,64,0,0]);
    keys('scale',[0,1,.02,1],[.3,1,.03,1],[.6,1,.55,1],[.9,1,1.025,1],[1,1,1,1]);
    box('Reinforcement',1,3.4,2.71,-1.29,.94,1.46,1.22);
    for(const s of [-1,1]){
      const x=3.87+s*.55;
      box('Bushing',3,x-.08,3.05,-1.13,.16,.91,.93);
      box('Rivet',0,x-.11,3.27,-.91,.22,.46,.46);
    }
    box('Spur',3,3.48,2.18,-2.14,.8,2.25,.84);
    box('Heel',2,3.51,3.5,-2.02,.74,4.52,1.62);
    box('Groove',0,3.46,4.32,-1.49,.84,3.64,.35);
    box('Channel',1,3.45,5.27,-1.93,.86,2.44,.31);
    box('Oil',6,3.43,5.67,-1.87,.9,.61,.18);
    box('Tang',3,3.55,8,-2.11,.66,4.05,1.23);
    box('Fuller',1,3.66,12,-2.31,.45,3.31,.85);
    box('Spine',3,3.74,15.25,-2.54,.29,1.52,.46);
    const edge=[[2,6,-2.48],[6,10,-2.49],[10,13,-2.58],[13,16,-2.71],[16,18,-2.89],[18,19.1,-3.05]];
    for(const [y,end,z] of edge){
      const thin=y>=18?.2:y>=16?.31:.49;
      box('Honed',4,3.875-thin/2,y,z,thin,end-y,y>=18?.21:y>=16?.4:.56);
      box('Edge',5,3.875-thin*.29,y,z-.19,thin*.58,end-y,.2);
    }
    for(let i=0;i<3;i++){
      box('Etch',2,3.51,8.46+i*.84,-1.92,.74,.45,.72);
      box('Notch',4,3.48,8.51+i*.84,-1.77,.8,.13,.43);
    }
    box('Tip',5,3.82,19.1,-3.19,.11,.73,.19);
    for(let i=0;i<3;i++)box('Pin',4,3.41,4.31+i*1.17,-1.06,.95,.32,.32);
  }
 }else{
  const spring=name==='tendons';
  group('Shin');
  box('Socket',0,1.95,4.51,-1.37,.62,5.12,2.74);
  box('Cap',2,2.57,4.42,-1.28,.64,1.87,2.56);
  box('Circlip',3,3.21,4.7,-.64,.19,1.29,1.28);
  box('Rail',0,1.04,6.05,-2.31,.61,3.95,.36);
  box('Rail face',3,1.19,6.48,-2.42,.31,2.96,.11);
  for(let i=0;i<3;i++)box('Lock',i===0?(spring?9:11):2,.86,6.65+i*.62,-2.55,.97,.24,.13);
  box('Foot',1,.21,9.75,-2.51,2.03,.82,.52);
  box('Heel lock',3,.63,9.94,-2.59,1.17,.39,.08);
  box('Bearing',1,3.4,4.95,-.39,.13,.79,.78);
  box('Knee',1,.26,4.58,-2.74,2.19,1.59,1.04);
  box('Shell',4,.51,4.87,-2.94,1.72,.98,.21);
  for(const z of [-.78,.78]){
    box('Cylinder',2,2.57,6.23,z-.27,.58,1.45,.54);
    box('Stem',3,2.62,7.68,z-.17,.35,1.48,.34);
  }
  group('Shock',2.52,9.1,1.63);
  keys('position',[0,0,0,0],[1,0,spring?1.14:.56,0]);
  box('Bridge',spring?4:3,2.56,8.88,-1.36,.74,1.56,2.72);
  box('Light',spring?9:11,3.3,9.17,-.97,.18,.43,1.94);
  if(spring){
    for(let i=0;i<3;i++)box('Bellows',2,2.65,7.57+i*.39,-.44,.52,.24,.88);
    for(let i=0;i<4;i++)box('Pulse_'+i,14,2.65,6.52+.55*i,-.3,.27,.25,.6);
    group('Heel',2.55,9.06,1.37);
    keys('rotation',[0,-12,0,0],[1,-48,0,0]);
    box('Strut',1,2.05,9.05,1.28,.91,2.44,1.14);
    box('Tread',6,2.1,10.87,2.42,.84,.39,.18);
  }else for(let i=0;i<3;i++){
    group('Fin_'+i,2.54,5.22+i*1.34,1.33);
    keys('rotation',[0,6,0,0],[.52,16+i*2,0,0],[1,36-i*4,0,0]);
    box('Vane',i===1?6:4,2.4,5.22+i*1.34,1.31,.66,.49,2.18-i*.28);
    box('Edge',7,2.41,5.25+i*1.34,3.49-i*.28,.61,.41,.19);
  }
 }
 await new Promise(resolve=>setTimeout(resolve,130));
 output.push({name,project:Codecs.project.compile({bitmaps:true})});
}
return output;
})()