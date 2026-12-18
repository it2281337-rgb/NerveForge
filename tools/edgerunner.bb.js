 // Each segmented spine uses a shared socket pitch but its own cooling and actuator topology.
 if(name==='capacity_shard'){
  part('Cartridge');
  panel('Ceramic wafer',8,3.8,2.4,6.83,8.4,11.3,2.4,1.14);
  for(let i=0;i<6;i++)box('Edge contact',6,4.96+i*1.08,1.16,7.23,.7,1.42,1.6);
  for(let sign of [-1,1]){
   part('Trace bank '+sign);
   box('Retention jaw',2,7.45+sign*3.93,4.4,6.48,1.1,7.46,3.1);
   for(let j=0;j<4;j++)box('Capacitor',13,7.55+sign*3.64,5.02+j*1.63,6.19,.9,.82,.39);
   box('Signal path',6,7.68+sign*1.35,3.3,6.43,.64,9.21,.55);
  }
  part('Resonator');
  box('Socket',1,5.65,5.79,6,4.7,4.7,.64,45);
  box('Crystal',5,6.19,6.33,5.39,3.62,3.62,.77,45);
  box('Positive',11,7.63,6.52,5.28,.74,3.2,.19);
  box('Positive',11,6.41,7.75,5.26,3.18,.74,.18);
 }else{
  part('Nerve bus');
  box('Dorsal cable',8,7.13,.77,7.37,1.74,14.06,1.57);
  for(const s of [-1,1]){
   box('Cervical fork',2,7.52+s*1.02,13.3,7.04,.96,2.37,1.92,-22.5*s);
   box('Optical feed',5,7.58+s*1.45,14.65,6.88,.84,.69,2.22,-22.5*s);
  }
  hub(8,1.12,6.85,.89);
  const count=name==='qiant'?5:name==='zetatech'?3:4;
  const pitch=11.7/count;
  for(let i=0;i<count;i++){
   const y=1.94+i*pitch, center=y+pitch*.5, span=2.63+.62*Math.sin(Math.PI*(i+.22)/count);
   part('Link '+(i+1),[8,center,8]);
   box('Crossbar',0,8-span,y+pitch*.28,7.02,span*2,pitch*.45,2.12);
   for(const s of [-1,1]){
    let x=8+s*span;
    if(name==='dynalar'){
     box('Ceramic wedge',9,x-.63,center-.98,6.79,1.26,1.96,2.56,-22.5*s);
     box('Bolt',8,x-.33,center-.33,6.47,.66,.66,.43,45);
    }else if(name==='zetatech'){
     box('Copper jacket',12,x-1,center-1.42,6.42,2,2.84,2.85);
     for(let j=0;j<3;j++)box('Heat sink',j===1?5:3,x+s*.28-1.14,center-1.18+j*.96,6.13,2.28,.49,3.41);
    }else if(name==='qiant'){
     box('Rotor',1,x-.73,center-.73,6.56,1.46,1.46,2.84,45);
     box('Pulse',5,x-.36,center-.36,6.36,.72,.72,.27,45);
     box('Rib',13,7.75+1.91*s,center-.72,6.31,.5,1.44,.95,22.5*s);
    }else if(name==='falcon'){
     box('Wing',1,x-.99,center-.83,6.35,1.98,1.66,3.05,22.5*s);
     box('Talon',2,x+s*1.21-.64,center-.36,6.27,1.28,1.47,3.19,22.5*s);
     box('Insignia',5,x-.62,center-.12,6.13,1.24,.39,.27,22.5*s);
    }else{
     box('Blade',6,x-.71,center-1.13,6.42,1.42,2.26,2.97,-22.5*s);
     box('Filament',11,x-.21,center-.76,6.27,.42,1.52,.23,-22.5*s);
     box('Return line',2,7.74+s*1.97,center-1.04,6.66,.52,2.08,2.77);
    }
   }
   const w=name==='zetatech'?3.88:name==='qiant'?2.29:3.18;
   panel('Vertebra',name==='dynalar'?1:name==='zetatech'?2:8,8-w/2,y+.18,6,w,pitch-.36,3.86,.42);
   if(name==='falcon'){
    for(let s of [-1,1])box('V indicator',5,7.42+s*.54,center-.27,5.71,1.16,.54,.39,s*22.5);
   }else if(name==='apogee'){
    box('Iris',5,7.28,center-.72,5.62,1.44,1.44,.61,45);
    box('Flare',11,7.7,center-.3,5.48,.6,.6,.25,45);
   }else{
    box('Status bar',5,8-w*.31,center-.32,5.74,w*.62,.64,.34);
    box('Latch',3,7.55,y+.18,5.86,.9,.41,.29);
   }
  }
 }
