const fs=require('fs'),path=require('path'),cp=require('child_process');
const base=path.resolve(__dirname,"../../build/pair");
const run=process.argv[2]||"test";
if(!/^[a-z0-9_-]+$/i.test(run))throw Error("Invalid run name");
const root=path.join(base,'mp',run);
if(fs.existsSync(root))throw Error('Use a new run name.');
if(!fs.existsSync(path.join(base,'server.args')))throw Error('Run exportMP first.');
fs.mkdirSync(root,{recursive:true});
const port=process.argv[3]||'35972';
if(!/^[0-9]+$/.test(port) || Number(port)<1024 || Number(port)>65535)throw Error('Invalid port');
const mode=process.argv[4]||"test";
if(mode==="reload"){
  const source=process.argv[5];
  if(!/^[a-z0-9_-]+$/i.test(source||""))throw Error("Specify a previous save run");
  fs.cpSync(path.join(base,"mp",source,"server","world"),path.join(root,"server","world"),{recursive:true});
}
const children=[];
let failed=false;
function launch(name) {
  const isS=name==='server', dir=path.join(root,name);
  fs.mkdirSync(dir,{recursive:true});
  if(isS)fs.writeFileSync(path.join(dir,'server.properties'),`server-ip=127.0.0.1
server-port=${port}
online-mode=false
enforce-secure-profile=false
view-distance=4
simulation-distance=4
level-type=minecraft:flat
generate-structures=false
spawn-protection=0
difficulty=${mode==="tech"?"normal":"peaceful"}
max-players=2
`);
  else fs.writeFileSync(path.join(dir,'options.txt'),`version:3955
renderDistance:4
simulationDistance:5
enableVsync:false
maxFps:36
onboardAccessibility:false
pauseOnLostFocus:false
tutorialStep:none
graphicsMode:0
soundCategory_master:0.0
`);
  const log=fs.createWriteStream(path.join(root,name+'.log'));
  const child=cp.spawn('java',['-Xmx'+(isS?'1024':'1536')+'m','-XX:ActiveProcessorCount=4','-Dorg.lwjgl.system.SharedLibraryExtractPath='+dir+'/dll','-Djava.io.tmpdir='+dir,'-Dpair.mode='+mode,'-Dpair.walk='+(process.argv[4]==='walk'),'-Dpair.dir='+root,'-Dpair.port='+port,'@'+path.resolve(base,(isS?'server':'client')+'.args'),...(isS?[]:['--username',name,'--width','640','--height','400'])],{cwd:dir,windowsHide:true});
  children.push(child);
  child.stdout.on('data',d=>{
    log.write(d);
    if(isS && d.toString().includes('For help, type'))fs.writeFileSync(path.join(root,'listening'),'ok');
  });
  child.stderr.on('data',d=>log.write(d));
  child.on('exit',code=>{
    log.end();
    console.log(name,code);
    if(code!==0 || (isS && !fs.existsSync(path.join(root,'finish')))){ failed=true;if(children[0].stdin.writable)children[0].stdin.write('stop\n');fs.writeFileSync(path.join(root,'finish'),'failed'); }
    if(children.length===3 && children.every(p=>p.exitCode!==null || p.signalCode))process.exit(failed?1:0);
  });
}
launch('server');launch('PulseA');setTimeout(()=>launch('PulseB'),10500);
setTimeout(()=>{fs.writeFileSync(path.join(root,'finish'),'timeout');if(children[0].stdin.writable)children[0].stdin.write('stop\n')},150000);
setTimeout(()=>{for(const child of children)if(child.exitCode===null)child.kill();},170000);

