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
 }
