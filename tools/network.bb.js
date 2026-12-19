 if(name==='network_node'){
  part('Shielded enclosure');
  box('Core',0,1,1,1,14,14,14);
  for(const y of [0,15])box('Guard',1,0,y,0,16,1,16);
  for(const x of [0,14])for(const z of [0,14])box('Rail',2,x,1,z,2,14,2);
  for(let i=0;i<4;i++){
   part('Router bay '+(i+1));
   function face(label,m,x,y,w,h,d){
    const z=1-d;
    if(i===0)box(label,m,x,y,z,w,h,d);
    if(i===1)box(label,m,16-w-x,y,15,w,h,d);
    if(i===2)box(label,m,z,y,16-w-x,d,h,w);
    if(i===3)box(label,m,15,y,x,d,h,w);
   }
   for(let j=0;j<3;j++){
    face('Rack',8,2.4,2+j*3,11.2,2.56,.54);
    face('Optical link',j===1?6:5,3,2.6+j*3,1.3,1.3,.86);
    face('Drive',1,5,2.6+j*3,8,1.3,.82);
   }
   face('Carrier',5,3,12,10,1.2,.72);
  }
 }else{
  const deck=name.startsWith('deck_');
  if(deck){
   part('Logic board');
   panel('Frame',0,1,2.5,6.3,14,11,3.8,1);
   for(let j=0;j<7;j++)box('Pin',6,3+j*1.48,1.65,7,1,1.1,2);
   panel('Display rim',5,4,4,5.75,8,8,1,.75);
   panel('Display',8,4.35,4.35,5.42,7.3,7.3,.53,.6);
   for(const s of [-1,1]){
    part('Heat exchanger '+s);
    const x=6.9+s*5.45;
    if(name==='deck_raven'){
     for(let j=0;j<4;j++)box('Quill',j===3?5:2,x,4+j*2,5.64,2.4,1.2,4.8,22.5*s);
    }else if(name==='deck_tetratronic'){
     box('Ceramic',3,x,3,5.66,2.2,10,4.6);
     for(let j=0;j<3;j++)box('Capacitor',5,x+.3,4+j*3,5.24,1.6,1.86,.52);
    }else if(name==='deck_netwatch'){
     for(let j=0;j<2;j++)hub(x+1.1,5.6+j*4.8,5.83,1.55);
     box('Aerial',5,x+.66,11.9,6.9,.88,3.2,1.4);
    }else{
     box('Lacquer',10,x,3,5.66,2.2,10,4.6);
     for(let j=0;j<3;j++)box('Slash',5,x+.7,4+j*3,5.34,.8,2.3,.53,-45*s);
    }
   }
  }else{
   part('Keyed cartridge');
   panel('Substrate',12,2.3,3,7.15,11.4,11.9,1.9,1.15);
   for(let j=0;j<6;j++)box('Contact',6,3.95+j*1.4,1.2,7.35,1,2.1,1.5);
   for(const x of [2,12.5]){
    box('Clamp',2,x,4.5,6.68,1.5,8,2.77);
    box('Signal',5,x+.3,8,6.44,.9,4,.34);
   }
   panel('Die',8,3.6,4.6,6.45,8.8,8.8,1,.92);
   box('Index',5,4,13.58,6.9,5,.88,.4);
  }
  part('Program symbol');
  spec[1].split('/').forEach((row,i)=>{
   for(const run of row.matchAll(/1+/g)){
    const pitch=deck?1.18:1.42;
    box('Pixel run',5,8+(2.5-run.index-run[0].length)*pitch,(deck?8:9)+(1.5-i)*pitch,deck?5.15:6.14,run[0].length*pitch,pitch,.34);
   }
  });
 }
