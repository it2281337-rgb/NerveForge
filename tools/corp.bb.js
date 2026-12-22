 const b=box;
 if(name==='security_core'){
   part("Fortified plinth");b("Ceramic",8,0,0,0,16,2,16);b("Cabinet",1,1,2,1,14,9,14);
   part("Optical array");b("Ring",0,.22,11,.22,15.56,4,15.56);b("Lid",2,1,15,1,14,.8,14);
   for(let a of [0,15.8]){
    b("Laser",5,3,12,a,10,1.8,.2);b("Sensor",5,a,12,3,.2,1.8,10);
   }
   for(let a of [0,15])for(let i=0;i<4;i++){b("Vent",0,3,3+i*1.9,a,10,.7,1);b("Rib",8,a,3+i*1.9,3,1,.7,10)}
   for(let i of [1.1,13.7])for(let j of [1.1,13.7])b("Lid screw",3,i,15.8,j,1.2,.19,1.2);
   b("Manual release",5,5,15.8,5,6,.2,6);
 }else if(name.endsWith('_plan')){
   part("Folded schematic");panel("Wafer",12,2,1,7,12,14,1.6,1);
   b("Blueprint",13,3,3,6.8,10,10,.2);
   for(let i=0;i<4;i++){b("Bit",i===brand%4?5:3,4+i*2,2,6.6,1,.6,.4)}
   for(let i=0;i<3;i++)b("Trace",5,4,5+i*2.7,6.5,2+(brand+i*3)%6,.7,.3);
   b("Bus",5,11,4,6.5,.6,8,.3);
   for(let i=0;i<3;i++)b("Key",brand>>i&1?5:8,4+2*i,12,6.48,1,.78,.32);b("Seal",6,2,13,6.5,12,1,1);
 }else if(name.endsWith('_core')){
   part("Connector");
   for(let i=0;i<4;i++)b("Contact",6,5+i*1.7,.6,7.3,1,3,1.2);
   b("Base",0,3,3,6,10,2,4);
   for(let x of [3.4,11.6])b("Clamp",3,x,3.32,5.75,1,1.28,.25);
   for(let i=0;i<3;i++)b("Grade",i===brand%3?5:2,6+i*1.55,3.65,5.77,1,.65,.23);part("Active chamber");
   if(brand===0){for(let i=0;i<3;i++){b("Stack",1,2+i,5+i*3,5,12-i*2,2.7,6);b("Cache",5,3+i,5.6+i*3,4.7,7-i*2,1,.3)}}
   if(brand===1){for(let x of [3,9]){b("Piston",2,x,5,6,4,7,4);b("Sleeve",5,x-.25,6,5.75,4.5,3,4.5);b("Bolt",8,x+1,12,7,2,3,2)}}
   if(brand===2){b("Ampoule",3,5,4,5,6,10,6);b("Serum",5,6,5,4.8,4,7,.2);b("Stopper",0,4,13,4,8,2,8);for(let y of [6,8,10])b("Scale",1,5,y,4.5,2,.4,.5)}
   if(brand===3){for(let i=0;i<4;i++){b("Vane",i%2?5:2,2+i*3,4,6,2,6+i*1.5,4,-22.5)}}
   if(brand===4){panel("Lens",1,1,3,6,14,12,5,3);panel("Iris",5,3,4,5,10,10,1,2);panel("Pupil",8,5,6,4,6,6,1,1);b("Reflection",3,5,9,3.8,2,2,.2)}
   if(brand===5){for(let i=0;i<5;i++){let x=2+i*2.5;b("Barrier",0,x,4,6,2,10-Math.abs(2-i)*2,4);b("Gate",5,x,6,5.5,2,6-Math.abs(2-i),.5)}}
 }else{
   // Articulated parts are exported separately for the Minecraft mob renderer.
   function bone(n,x,y,z){part(n,[x,y,z])}
   if(name==='combat_drone'){
     bone('body',8,7,8);
     b('Lens',8,6,5.5,1.4,4,3,.6);b('Reticle',5,7,6,1.1,2,2,.3);
     for(const x of [4,11])b('Aerial',3,x,10,10,1,3,1);panel('Hull',0,2,4,3,12,6,10,2);b('Eye',5,5,6,2,6,2,1);b('Emitter',2,7,3,0,2,2,6);
     for(const side of [-1,1]){
       let x=8+side*9;
       bone(side<0?'motorL':'motorR',x,8,8);

       b('Engine',1,x-3,5,4,6,5,8);
       b('Front intake',0,x-2.5,5.4,3.8,5,4,.2);
       for(let j=0;j<3;j++)b('Grille',2,x-1.6,6.4+j*.88,2.77,3.2,.36,.25);
       b('Tip',3,x+side*3-.32,6,5,.64,3,6);
       b('Running lamp',side>0?4:5,x+side*3-.3,7,4,.6,.85,1);
       b('Leg',2,x-.5,2,7,1,2,1.5);
       b('Skid',0,x-1,1.4,5,2,.6,6);b('Intake',8,x-2,6,3,4,3,1);b('Jet',5,x-2,4,5,4,1,6);
       bone(side<0?'left':'right',x,10,8);
       b('Rotor',3,x-5,10,7,10,.7,2);b('Blade',2,x-1,10.06,3,2,.58,10);b('Axis',6,x-1,10.7,7,2,.6,2);
     }
   }else{
     let brute=name==='cyberpsycho',hack=name==='hostile_netrunner';
     bone('body',8,24,8);b('Armour',hack?0:1,4,12.25,5,8,11.75,6);b('Belt',8,3.7,12,4.5,8.6,2,7);
     for(let i=0;i<3;i++){b('Ribs',brute?2:0,4,15+i*2,4,8,1.6,1);b('Spinal node',5,7,14+i*3,11,2,2,1.1)}

     b('ID',5,5,21,4,4,1,1);
     if(hack){
       b('Collar',12,3,22,3.6,10,2.5,6);
       b('Sash',13,8,11,3.43,2,13,.57);
       for(let j=0;j<5;j++)b('Key',j%2?5:3,8.5,14+j*1.6,3.2,1,.41,.23);
     }else if(brute){
       b('Heart',0,6,15,3.5,4,6,.5);
       for(let i=0;i<3;i++)b('Burner',5,6.5,16+i*1.5,3.2,3,.66,.3);
     }else{
       b('Carrier',0,4.2,16,3.1,7.6,4.6,.9);
       for(let j=0;j<3;j++){b('Mag',1,4.6+j*2.35,16.3,2.44,2,3.75,.66);b('Mag cap',2,4.5+j*2.35,19,2.28,2.2,.77,.81)}
     }
     if(brute){
       for(let x of [4.5,10.5]){b('Tank',2,x,15,12.2,1.25,8,2);b('Fuel',5,x,17,14.2,1.25,3,.4)}
       b('Frame',0,4.2,20,11.01,7.6,1,1.19);
     }else if(!hack){
       for(let x of [4.2,6.9,9.6])b('Pouch',1,x,12.2,3.1,2.1,2,1.4);
       b('Beacon',5,10,22,3.9,1,1,1.1);
     }
     if(hack){b('Coat',0,3,9,10,10,14,2.22);b('Radio',2,10,19,12.22,2,9,1)}
     bone('head',8,24,8);b('Skull',brute?10:8,4,24,4,8,8,8);b('Visor',0,3.7,27,3,8.6,2,1);
     for(const side of [-1,1]){
       let x=8+side*2;
       b('Optic',5,x-1.6,27.38,2.7,3.2,.95,.3);
       b('Glint',11,x+.32,27.54,2.52,.62,.62,.18);
       if(brute)b('Jaw',10,x-.8,24.3,2.78,1.6,2.3,1.22);
       if(hack)b('Headset',13,8+side*5-.57,25,5,1.14,4,5);
     }
     if(brute)for(let k=0;k<3;k++)b('Crest',k===1?5:10,6.6+k,31.9,4,.8,2,7);
     if(hack){
       for(let i=0;i<3;i++)b('Vocoder',3,6,24.5+i*.72,3.5,4,.34,.5);
       b('Hood',1,3,30,2,10,3,11);for(let x of [3,12])b('Shroud',1,x,23,3,1,7,10)}
     else{
       if(brute){for(let x of [4,10])b('Jack',6,x,32,7,2,1,3);}
       else{b('Helmet',1,3.75,31,3.75,8.5,1.6,8.5);b('Scope',0,4,26.8,2,2.2,2.2,1);b('Dot',5,4.5,27.3,1.6,1.2,1.2,.4);}
       b('Brow',brute?2:0,3.6,29,3,8.8,2,9.15);b('Filter',2,6,24.1,2,4,2.9,2)}
     for(let s of [-1,1]){
       const x=8+s*6;
       bone(s<0?'left':'right',x,22,8);
       b('Arm',1,x-2,12,6,4,12,4);b('Gauntlet',0,x-2.2,11.9,5.5,4.4,5.1,5);
       b('Shoulder',brute?2:0,x-2.5,20,4.9,5,4.1,6.2);b('Band',5,x-2.3,16,5,4.6,1,6);
       if(brute){b('Pauldron',10,x-2.75,22,4.6,5.5,3,6.8);b('Claw',3,x-1,6,3,2,12,2);b('Tip',2,x-.5,4,2.6,1,2,1.6);b('Edge',5,x-.5,6,2.5,1,10,.5)}
       else if(hack){b('Deck',12,x-1.5,12,4,3,4,1.5);for(let i=0;i<3;i++)b('Bars',5,x-1,13+i*.83,3.6,2,.32,.4);}
       else b('Shield',2,x-2,11,4,4,5,1);
       let l=8+s*2;
       bone(s<0?'legL':'legR',l,12,8);b('Thigh',hack?12:0,l-1.84,5.8,6,3.68,6.2,4);
       b('Plate',brute?10:1,l-1.54,8.6,5.6,3.08,2.76,.4);
       bone(s<0?'shinL':'shinR',l,6,8);
       b('Shin',0,l-1.8,.2,6,3.6,5.84,4);
       b('Toe',0,l-1.8,.05,4,3.6,1.44,1);
       b('Joint',brute?5:hack?13:2,l-1,6.5,4.7,2,.66,.3);b('Knee',1,l-1.6,5,5,3.2,3,1);b('Boot',2,l-1.9,-.04,5,3.8,3.04,5.1);
     }
   }
 }
