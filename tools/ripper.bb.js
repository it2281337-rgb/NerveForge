 if(name==='medical_terminal'||name==='upgrade_station'){
  const lab=name==='upgrade_station', c=lab?6:5;
  part('Isolation chassis');
  box('Recessed plinth',8,.5,0,.5,15,1,15);
  box('Carbon shell',0,.25,1,.25,15.5,8,15.5);
  for(const x of [0,14])for(const z of [0,14])box('Bumper',2,x,.75,z,2,8.5,2);
  for(const x of [2.4,8.2]){
   box('Cassette',1,x,2,0,5.4,5,.3);
   box('Grip',9,x+.8,6,-.25,3.8,.4,.25);
   box('Lock',c,x+.5,2.4,-.17,.7,.5,.17);
  }
  for(const x of [0,15.75])for(let i=0;i<5;i++)box('Heat sink',1,x,2,3+2*i,.25,5,1.3);
  box('Seal',c,.35,9,.35,15.3,.4,15.3);
  box('Porcelain worktop',3,0,9.4,0,16,1.1,16);
  if(lab){
   part('Micro assembly');
   box('Bed',8,2,10.5,1,12,.5,10);
   for(let i=0;i<5;i++)box('Index',2,3,11,2+i*1.6,10,.15,.55);
   for(const x of [1,12]){
    box('Vice',1,x,11.15,3,3,1.5,6);
    box('Warning',6,x+.3,12.65,4,2.4,.15,4);
   }
   for(const x of [1,13])box('Support',2,x,10.5,12,2,4,3);
   box('Gantry',0,1,14.5,11,14,1.5,4);
   box('Servo',10,6,13.2,6,4,2.7,5);
   box('Nozzle',9,7.3,12.1,6.6,1.4,1.1,1.4);
   box('Pilot',5,7.6,11.7,6.9,.8,.4,.8);
  }else{
   part('Telemetry');
   box('Display',0,1,10.5,10,14,5.5,4);
   box('LCD',12,1.5,11,9.86,13,4.5,.15);
   for(let i=0;i<11;i++)box('ECG',5,2.3+i,11.7+[1,1,1,2,0,3,1,1,1,2,1][i]*.76,9.7,.98,.46,.17);
   box('Keypad',1,1,10.5,2,8,.6,5);
   for(let i=0;i<3;i++)for(let j=0;j<5;j++)box('Key',j===4?5:9,1.6+j*1.46,11.1,2.6+i*1.35,1,.3,.85);
   box('Trauma kit',3,10,10.5,2,5,2,5);
   box('Cross',4,12,12.5,2.5,1,.2,4);
   for(const x of [10.5,13])box('Cross',4,x,12.5,4,1.5,.2,1);
  }
 }else if(name==='blueprint'){
  part('Encrypted film');
  box('Substrate',12,2,2,7.8,12,12,.4);
  for(const y of [1.5,13.5])box('Clip',9,1,y,7,14,1,2);
  part('Circuit traces');
  for(const x of [4,10])for(const y of [5,8,11])box('Contact',5,x,y,7.5,2,.6,.3);
  box('Bus',13,6,4,7.4,4,8,.4);
  for(const y of [5,7.5,10])box('Junction',11,7,y,7,2,1.3,.4);
 }else{
  part('Layered billet');
  box('Titanium',1,1,5,4,14,5,8);
  box('Vanadium',9,2,10,4.5,12,1,7);
  for(const y of [6,8.5])box('Laminate',13,1.5,y,3.65,13,.7,.35);
  part('Assay mark');
  for(const x of [3,11])box('Band',6,x,4.6,3.4,2,6.8,9.2);
 }
