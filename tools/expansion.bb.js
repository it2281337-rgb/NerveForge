 // Original modular housings. Inputs follow the front (-Z) face of each assembly.
 function lug(x,y,z,m=2){box('Socket',m,x-.45,y-.45,z,.9,.9,.36);box('Slot',8,x-.25,y-.11,z-.04,.5,.22,.07)}
 function contacts(x,y,z,n){
  for(let i=0;i<n;i++)box('Pin',6,x+.89*i,y,z,.54,1.27,.63);
 }
 if(name==='gorilla_arms'){
  part('Carpal rack');
  panel('Palm',0,2.4,6.1,5.6,10.8,5.2,5,.88);
  box('Pressure plate',2,3.8,6.3,5.11,7.44,2.55,.53);
  part('Thumb');
  box('Grip',1,.84,7.01,6,2.49,4.68,3.9,-22.5);
  box('Grip cap',2,1.52,10,5.63,2.38,1.69,4.36,-22.5);
  part('Wrist');
  panel('Belt',8,3.1,3.8,5.4,9.3,2.61,5.4,.51);
  for(let i=0;i<3;i++){
   let x=4.25+i*2.9;
   box('Ram',2,x,1.22,6.71,1.38,3.27,2.9);
   box('Warning',7,x-.23,2,6.41,1.84,.77,3.5);
   box('Lifter',1,x-.27,4.14,4.84,1.92,3.42,1.23);
   lug(x+.67,5.55,4.48);
  }
  for(let i=0;i<4;i++){
   part('Knuckle '+i);
   let x=3.12+2.55*i,y=13.7+[0,.72,.44,-.14][i];
   panel('Digit',1,x,9.12,5,2.36,y-9.12,5.53,.39);
   box('Chrome',3,x+.16,y-1.11,4.67,2.04,1.11,5.97);
   box('Pawl',8,x+.28,9.4,4.65,1.8,y-10.66,.35);
   box('Lamp',7,x+.67,y-2.36,4.51,1.03,.96,.16);
  }
 }else if(name==='berserk'){
  part('OS cartridge');
  panel('Case',8,3.3,1.59,6.5,9.4,12.76,3,1.09);
  contacts(5.1,.55,7,7);
  for(let s of [-1,1]){
   part('Tungsten rail '+s);
   box('Rail',2,7.41+s*4.76,4.74,6,1.18,7.53,4);
   for(let i=0;i<5;i++)box('Fin',0,7.02+s*5.59,5.1+1.41*i,6.42,1.96,.79,3.16);
   box('Impact vane',10,7.1+s*2.34,6.91,5.49,1.8,6.45,1.44,-s*22.5);
   box('Chevron',4,7.44+s*1.25,4.08,5.11,1.12,3.51,1.48,-s*45);
   lug(8+s*3.23,3.16,6.14);
  }
  part('Power channel');
  box('Core',7,7.38,7.66,5.41,1.24,5.05,1.18);
  for(let j=0;j<3;j++)box('Step',6,7.51,8.2+1.3*j,5.23,.98,.46,.18);
 }else if(name==='biomonitor'){
  part('Pulse monitor');
  panel('Shell',3,1.35,4.5,6.6,13.3,7.92,3.35,.93);
  panel('Glass',8,2.2,5.58,6.25,11.6,5.88,.37,.45);
  for(let i=0;i<4;i++)box('Baseline',15,2.8,6.28+i*1.39,6.16,10.4,.18,.1);
  part('EKG');
  for(const [x,y,w,h,ang] of [[2.6,8,2.72,.56,0],[4.8,8.04,.61,1.12,0],[5.29,8.51,.81,.65,0],[6.02,6.58,.65,2.55,0],[6.6,6.58,.81,.63,0],[7.38,6.58,.67,4.11,0],[8,10.05,1,.65,0],[8.93,8,.69,2.69,0],[9.55,8,3.71,.56,0]])box('Pulse',5,x,y,5.96,w,h,.28,ang);
  part('Electrodes');
  for(let i=0;i<3;i++){
   box('Clamp',1,3+i*3.9,3.2,6.78,2.2,1.3,2.41);
   box('Pad',i===1?4:2,3.4+i*3.9,2,7,1.4,1.2,1.92);
  }
  box('Cap',4,9.8,12.42,7,2.91,.73,2.12);
 }else if(name==='second_heart'){
  part('Ventricles');
  for(let i=0;i<4;i++){
   let x=7.6-i*1.32;
   panel('Myocardium',i%2?10:4,x,1.04+1.35*i,6.53-i*.31,2.12+i*2.08,1.35,3.3+.68*i,.25);
  }
  panel('Atrium',10,2.29,6.44,5.46,10.83,4.53,5.12,.8);
  part('Artificial valves');
  for(let i=0;i<3;i++){
   let x=3.46+i*3.17,y=[12.15,14,13][i];
   box('Vessel',i===0?13:4,x,10,7,1.8,y-10,2.17);
   box('Collar',2,x-.32,y,6.65,2.44,.95,2.88);
   box('Throat',8,x,y+.95,7,1.8,.46,2.17);
  }
  part('Rotor');
  hub(7.71,7.79,4.93,2.67);
  box('Beat',4,7.11,7.19,4.46,1.2,1.2,.46,45);
  for(let s of [-1,1]){
   box('Suture',3,7.38+3.99*s,6.21,5.03,.69,3.88,.69,-s*22.5);
   lug(7.73+3.99*s,8.07,4.69);
  }
 }else if(name==='subdermal_armor'){
  part('Weave');
  panel('Mesh',8,3.01,3.57,7,9.98,9.22,2,.8);
  for(let j=0;j<3;j++){
   part('Lamella '+j);
   for(let s of [-1,1]){
    let x=8+s*(2.18+.41*j),w=3.8+.79*j;
    box('Slab',1,x-w/2,2.6+j*3.29,5.76+.25*j,w,3.17,3.53,-s*22.5);
    box('Lip',2,x-w/2,2.67+j*3.29,5.54+.25*j,w,.57,.45,-s*22.5);
    lug(x,4.4+j*3.29,5.4+.25*j);
   }
   box('Seam',6,7.47,3+j*3.29,5.32,1.06,1.82,1);
  }
  part('Neck');
  box('Tab',0,5.93,12.24,6.85,4.14,1.89,2.38);
  contacts(6.34,13.61,7.67,4);
 }else if(name==='optical_camo'){
  part('Prism lattice');
  panel('Wall',12,2.47,2.47,6.6,11.06,11.06,2.94,2.82);
  for(let s of [-1,1]){
   part('Emitter '+s);
   for(let j=0;j<4;j++)box('Mirror',j%2?13:9,7.35+s*(5.3+j*.31),4.59+j*1.82,6.18,1.3,1.35,3.88);
   box('Beam',5,7.66+4.59*s,5.16,5.96,.68,5.68,.64);
   box('Shield',2,5.1,7.14+5.49*s,6.01,5.8,1.72,4);
  }
  part('Iris');
  box('Carriage',1,4.58,4.58,5.6,6.84,6.84,1.4,45);
  hub(8,8,5.11,3.5);
  panel('Lens',13,5.79,5.79,4.63,4.42,4.42,.61,.97);
  box('Reflection',5,6.8,6.8,4.33,2.4,2.4,.31,45);
  box('Glint',11,6.58,8.58,4.26,.84,.84,.11);
 }else if(name==='titanium_bones'){
  part('Spinal strut');
  box('Spine',1,7.14,1.38,7,1.72,13.24,2);
  for(let j=0;j<4;j++){
   part('Ribs '+j);
   let y=2.15+j*3.25,w=[3.03,4.48,5.31,4.47][j];
   box('Knuckle',2,6.68,y,6.41,2.64,2.18,3.18);
   box('Slot',5,7.31,y+.5,6.18,1.38,.54,.24);
   for(let s of [-1,1]){
    box('Strut',3,8+(s<0?-w-.81:.81),y,6.84,w,1.25,2.52,22.5*s);
    box('Anchor',1,7.28+s*(w+.45),y+.24,6.53,1.44,2.18,3.01);
    lug(8+s*(w+.45),y+1.28,6.17);
   }
  }
 }else if(name==='self_ice'){
  part('Controller');
  panel('Die',0,3.03,3.03,6.25,9.94,9.94,3.51,1.42);
  for(let s of [-1,1]){
   contacts(4.21,s===1?12.97:1.76,7.76,9);
   for(let j=0;j<6;j++)box('Trace',2,7.18+5.79*s,4.61+j*1.21,7.5,1.64,.59,1.16);
  }
  part('Firewall');
  box('Gate',12,4.86,4.86,5.55,6.28,6.28,.82,45);
  for(let ang of [0,45,-45])box('Crystal',5,7.68,4.55,5.24+ang*.002,.64,6.9,.42,ang);
  box('Vault',3,6.61,6.61,4.92,2.78,2.78,.56,45);
  box('Center',13,7.35,7.35,4.81,1.3,1.3,.14,45);
 }else if(name==='kerenzikov'){
  part('Reflex arc');
  panel('Pulse bus',0,1.2,6.17,6.3,13.6,3.66,3.4,.58);
  for(let s of [-1,1]){
   part('Neural sockets '+s);
   for(let i=0;i<3;i++){
    let x=7.2+s*(1.81+i*1.86),y=8+2.66*s;
    box('Prong',1,x,y-2.8,6.88,1.6,5.6,2.16,-22.5);
    box('Tip',i===0?7:2,x+s*.84,y+2.32*s-.52,6.66,1.6,1.04,2.6);
   }
   box('Cap',6,7.41+5.15*s,7.4,6,1.18,1.2,.3);
  }
  part('Trigger');
  hub(8,8,5.86,2.67);
  box('Flash',7,7.42,6.12,5.27,1.16,3.76,.49,-22.5);
 }
