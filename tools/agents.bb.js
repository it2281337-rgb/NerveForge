(async()=>{
const output=[];
for(const name of ['cyberpsycho','corporate_soldier','combat_drone','hostile_netrunner']){
 newProject(Formats.free);
 Project.name=name;
 Project.texture_width=Project.texture_height=256;
 const brute=name==='cyberpsycho',hack=name==='hostile_netrunner',drone=name==='combat_drone';
 const colors=['#171b27','#384254','#738198','#e3e3da','#a71f36',
 brute?'#ff8b21':hack?'#26dbff':drone?'#6cffff':'#ff163b',
 '#ffc348','#c65437','#090d18','#b9cada','#722622','#fffcd7','#22294a','#535292','#524466','#253039'];
 const canvas=document.createElement('canvas');
 canvas.width=canvas.height=256;
 const ctx=canvas.getContext('2d');
 let u=1,v=1,row=0,g;
 const bone=(label,x,y,z)=>g=new Group({name:label,origin:[x,y,z]}).init();
 // Paint each unfolded box in Minecraft texels. Pad fractional bevels to avoid sampling neighbours.
 function b(label,m,x,y,z,w,h,d){
   const span=Math.ceil(2*(w+d)),height=Math.ceil(h+d);
   if(u+span>255){u=1;v+=row+2;row=0}
   if(v+height>255)throw Error('Atlas overflow '+name);
   row=Math.max(row,height);
   const led=m===5||m===11;
   const cube=new Cube({name:(led?'LED_':'')+label,from:[x,y,z],to:[x+w,y+h,z+d],autouv:0}).addTo(g).init();
   const paint=(x,y,w,h,c)=>{ctx.fillStyle=c;ctx.fillRect(x,y,w,h)};
   paint(u-1,v-1,span+2,height+2,colors[m]);
   const face=(f,a,t,l,k)=>{
     cube.faces[f].uv=[u+a,v+t,u+a+l,v+t+k];
     let X=Math.round(u+a),Y=Math.round(v+t),W=Math.round(u+a+l)-X,H=Math.round(v+t+k)-Y;
     if(W<2||H<2||led)return;
     paint(X,Y,W,1,'#e0f9ff38');paint(X,Y+H-1,W,1,'#00041455');
     if(W>=3)paint(X+W-1,Y,1,H,'#06102439');
     for(let i=1;i<W-1;i++)for(let j=1;j<H-1;j++){
       const t=(i*17+j*31+label.length*7+i*j)%19;
       if(t<5)paint(X+i,Y+j,1,1,t<2?'#ffffff18':'#02071933');
     }
     if(W>=6&&H>=4){
       paint(X+1,Y+1,1,1,'#fff9ef4f');paint(X+W-2,Y+1,1,1,'#fff9ef4f');
       paint(X+1,Y+H-2,Math.floor(W/2),1,'#00041555');
     }
   };
   face('east',0,d,d,h);face('north',d,d,w,h);face('west',d+w,d,d,h);face('south',2*d+w,d,w,h);
   face('up',d+w,d,-w,-d);face('down',d+2*w,0,-w,d);
   u+=span+2;
 }
 const sides=[-1,1];
 if(drone){
   bone('body',8,7,8);
   b('Keel',0,4,5,3,8,5,11);
   b('Ceramic nose',3,5,9,2,6,2,9);
   b('Gimbal',1,5,5,1,6,4,2);
   b('Aperture',8,6,5.25,.4,4,3.5,.6);
   b('Iris',5,7,6,0,2,2,.4);b('Glass',11,7,7,-.2,1,1,.2);
   b('Chin mount',2,6,3,4,4,2,6);b('Rail',0,6.5,2,-1,3,2,7);
   b('Muzzle',8,7,2.4,-1.2,2,1.2,.2);
   b('Cooling',5,6,6,14,4,1,.3);
   for(const s of sides){
     let x=8+s*9;
     bone(s<0?'motorL':'motorR',x,8,8);
     b('Spar',1,x-s*4-2.5,6,6,5,3,5);
     b('Nacelle',0,x-3,5,4,6,5,8);
     b('Cowling',3,x-3.5,8,3,7,2,10);
     b('Intake',8,x-2,5,3,4,3,1);
     for(let i=0;i<2;i++)b('Fin',2,x-2,5.5+i*1.25,2.7,4,.5,.3);
     b('ID stripe',7,x-2,8,2.7,4,1,.3);
     b('Beacon',5,x+s*3-.5,7,3,1,1,1);
     b('Jet',5,x-2,4,6,4,1,4);
     b('Skid strut',2,x+s*2.5-.5,2,7,1,3,2);
     b('Landing pad',0,x+s*2.5-1,1,5,2,1,6);
     b('Tail root',1,x-1,6,12,2,2,1.5);b('Tail',7,x-1,6,13.5,2,7,1.5);
     b('Bearing',1,x-1,10,7,2,1,2);
     bone(s<0?'left':'right',x,10,8);
     b('Rotor',0,x-5,11,7,10,.5,2);b('Rotor',1,x-1,11.5,3,2,.5,10);
     for(let j of sides)b('Stripe',6,x+4.5*j-.5,11.5,7,1,.15,2);
     b('Axle',2,x-1,12,7,2,.5,2);
   }
 }else{
   bone('body',8,24,8);
   b('Suit',hack?12:0,4,12,5,8,12,6);
   b('Belt',8,3.75,12,4.5,8.5,2,7);
   b('Buckle',2,7,12.3,4,2,1.4,.5);
   if(brute){
     b('Yoke',10,3.5,20,3.5,9,4,9);
     b('Reactor',8,6,15,3,4,7,2);
     for(let i=0;i<3;i++){
       b('Heat sink',5,7,16+2*i,2.7,2,1,.3);
       for(let s of sides)b('Rib',i===2?7:1,6.5+s*3,15+i*2,3.35,3,1.5,1.65);
     }
     b('Pump',1,5,15,11,6,5,2);
     for(let x of [4,10]){
       b('Reservoir',2,x,16,13,2,8,2);
       b('Pressure',5,x+.5,18,15,1,4,.4);b('Cap',0,x,24,13,2,1,2);
     }
   }else if(hack){
     b('Mantle',13,3.5,21,4,9,3,8);
     b('Cowl',12,4,20,3,8,3,1);
     b('Console',8,5,15,4,6,5,1);
     for(let i=0;i<3;i++)b('Meter',i===1?5:13,6,16+i,3.6,4-i,.5,.4);
     b('Scarf',13,9,10,2.5,2,12,.5);
     b('Hem',5,9,11,2.3,2,.5,.2);
     b('Pack',0,5,16,12,6,7,2);
     for(let x of [6,8])b('Cartridge',13,x,18,14,1,4,.5);
     b('Antenna',2,10,20,14,.5,8,.5);
   }else{
     b('Vest',1,4,15,4,8,8,8);
     b('Ballistic plate',0,5,19,3,6,4,1);
     b('Insignia',4,6,20,2.7,4,1,.3);b('Status',5,9,21,2.7,1,.5,.3);
     for(let i=0;i<3;i++){
       let x=4.5+i*2.5;
       b('Magazine',15,x,15,2.5,2,4,1.5);b('Latch',2,x,17,2.25,2,1,.25);
     }
     b('Pack',0,5,15,12,6,7,2);
     b('ID',4,6,19,14,4,1,.25);
     for(let x of [4,10])b('Pouch',1,x,12,3,2,2,1.5);
   }
   bone('head',8,24,8);
   if(hack){
     b('Mask',8,4,24,4,8,7,8);
     b('Hood',12,3,30,3,10,2,10);b('Fold',13,4,32,4,8,1,8);
     b('Peak',13,4,30,2,8,1,1);
     b('Lining',0,3.5,24,12,9,6,1);
     for(const x of [3,11]){
       b('Drape',12,x,24,3,2,6,8);b('Trim',13,x+.5,25,2.6,1,5,.4);
     }
     for(let i=0;i<5;i++){
       let h=[2,3,1,3,2][i];
       b('Wave',5,5.25+i*1.2,28-h/2,3.65,.65,h,.35);
     }
     b('Voice grille',1,6,24,3.5,4,2,.5);b('Mute',8,7,25,3.2,2,.55,.3);
   }else if(brute){
     b('Cranium',10,4,24,4,8,7,8);b('Crown',1,5,31,5,6,1,6);
     for(let i=0;i<3;i++)b('Fin',i===1?7:0,6.6+i,32,5,.8,1,6);
     b('Brow',0,4,29,3,8,2,1);b('Socket',8,4,26,3,8,3,1);
     for(const s of sides){
       let x=7+s*2;
       b('Eye',5,x,27,2.65,2,1,.35);
       b('Cheek',7,x+s,25,2.5,2,1.5,1.5);
       b('Ear',1,7+4*s,26,6,2,4,4);
     }
     b('Jaw',1,5,23.8,2,6,2,2);
     for(let i=0;i<5;i++)b('Fang',i%2?2:3,5.6+i,24.5,1.7,.8,i%2?1:1.75,.3);
   }else{
     b('Balaclava',0,4,24,4,8,7,8);
     b('Helmet',1,3.5,29,3,9,2,9.5);b('Crown',15,4,31,4,8,1,8);
     b('Rim',8,3.5,28.8,2,9,.65,2);
     b('Glass',8,4,26.5,3,8,2.3,1);b('Sight',5,5,27.2,2.7,6,.8,.3);
     b('Scope',1,4,26.6,2,2,2,1);b('Laser',11,4.5,27.1,1.75,1,1,.25);
     b('Respirator',15,6,24,2.5,4,2.5,1.5);
     for(let x of [5,10])b('Filter',2,x,24.5,2,1,1.5,2);
     for(let x of [3,12])b('Comms',0,x,26,5,1,3,4);
     b('Radio',2,12,29,8,.5,4,.5);
   }
   for(let s of sides){
     const x=8+s*6,l=8+s*2;
     bone(s<0?'left':'right',x,22,8);
     b('Sleeve',hack?12:1,x-1.8,14,6,3.6,9,4);
     b('Glove',8,x-1.75,11,6,3.5,3,4);
     if(brute){
       b('Pauldron',10,x-2.75,20,4.5,5.5,5,7);
       b('Ridge',7,x-2,25,5,4,1,6);
       b('Hydraulics',2,x-1,15,5,2,5,1);
       b('Brace',0,x-2.25,13,5.5,4.5,4,5);
       b('Hub',7,x-1.5,13,4,3,3,1.5);
       b('Pivot',2,x-1,13.5,3,2,2,1);
       b('Pin',5,x-.5,14,2.7,1,1,.3);
       b('Blade spine',1,x-1.25,8,3,2.5,5.5,1);
       b('Bevel',9,x-.75,7,2.7,1.5,6,.3);
       b('Hot edge',5,x+s*.75-.4,6,2.35,.8,7,.65);
       b('Hook',3,x+s*.4-.6,5,2.7,1.2,2,.75);
       b('Point',5,x-.3,4,2.6,.6,1,.6);
     }else if(hack){
       b('Sash',13,x-2,19,5.5,4,2,5);
       b('Cuff',0,x-2,13,5,4,4,6);
       b('Deck',1,x-1.5,13,4.5,3,4,.5);
       for(let i=0;i<3;i++)b('Key',5,x-1,14+i,4.2,2,.5,.3);
     }else{
       b('Shoulder',0,x-2.25,19,5,4.5,5,6);b('Unit',4,x-2,20,4.7,4,1,.3);
       b('Bracer',15,x-2,13,5.5,4,4,5);
       if(s===1){
         b('Launcher',0,x-1.5,10,3.5,3,7,2);
         b('Bore',2,x-1,9,4,2,1,1);b('Safety',5,x-.5,14,3.2,1,2,.3);
       }else b('Shield',1,x-2,12,4,4,5,1.5);
     }
     bone(s<0?'legL':'legR',l,12,8);
     b('Thigh',hack?12:0,l-1.8,6,6,3.6,6,4);
     if(hack){
       b('Split coat',12,l-2,5,10,4,7,2);
       b('Piping',13,l-2,5,12,4,1,.3);
     }else b('Plate',brute?10:15,l-1.5,8,5.5,3,3,.5);
     bone(s<0?'shinL':'shinR',l,6,8);
     b('Shin',1,l-1.6,1,6,3.2,5,4);
     b('Knee',brute?7:hack?13:2,l-1.5,4,5,3,3,1);
     b('Tread',8,l-1.9,0,4,3.8,1,6.5);b('Boot',0,l-1.85,1,5,3.7,2,5.5);
     b('Toe',brute?2:15,l-1.8,1,4,3.6,1,1);
   }
 }
 const png=canvas.toDataURL();
 const tex=new Texture({name:name+'.png',id:'0',namespace:'sandevistan',folder:'entity'}).fromDataURL(png).add();
 for(const cube of Cube.all)for(const face of Object.values(cube.faces))face.texture=tex.uuid;
 await new Promise(resolve=>setTimeout(resolve,150));
 output.push({name,project:Codecs.project.compile({bitmaps:true}),png});
}
return output;
})()
