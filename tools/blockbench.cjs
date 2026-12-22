// Run against a separate local Blockbench session.
const fs=require("fs");
async function run(){
 const page=(await (await fetch("http://127.0.0.1:39458/json/list")).json()).find(p=>p.title.includes("Blockbench")&&p.url.endsWith("app.asar/index.html"));
 if(!page)throw Error('Blockbench 5.2 not found');
 const ws=new WebSocket(page.webSocketDebuggerUrl);
 let code=process.argv[2]==='export'?fs.readFileSync('tools/export.bb.js','utf8'):'[Blockbench.version, Object.keys(Codecs), typeof newProject,typeof Cube,typeof Group,typeof Texture,typeof Formats.java_block, ModelProject.all.length]';
 if(process.argv[3]==='corp'){
   const names=['arasaka','militech','biotechnica','zetatech','kiroshi','netwatch'];
   const specs=Object.fromEntries(names.flatMap((id,k)=>[[id+'_core',k],[id+'_plan',k]]));
   Object.assign(specs,{security_core:0,cyberpsycho:1,corporate_soldier:0,combat_drone:4,hostile_netrunner:5});
   code=code.replace(/for\(const name of \[.*?\]\)/,'for(const [name,brand] of Object.entries('+JSON.stringify(specs)+'))')
     .replace(' for(let i=0;i<16;i++){'," colors[5]=['#f82a46','#ff8921','#65db3c','#af6aff','#38e6ff','#256bff'][brand]; for(let i=0;i<16;i++){")
     .replace('newProject(Formats.java_block);',"const mob=!name.endsWith('_core')&&!name.endsWith('_plan');newProject(mob?Formats.free:Formats.java_block);")
     .replace('const model=Codecs.java_block.compile','const model=mob?{}:Codecs.java_block.compile')
     .replace("folder:'item'","folder:name==='security_core'?'block':'item'")
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/corp.bb.js','utf8')+' await new Promise');
 }
 if(process.argv[3]==='ripper'){
   code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['medical_terminal','upgrade_station','blueprint','alloy'])")
     .replace("folder:'item'","folder:['blueprint','alloy'].includes(name)?'item':'block'")
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/ripper.bb.js','utf8')+' await new Promise');
 }
 if(process.argv[3]==='network'){
   const specs=require('./network.cjs');
   code=code.replace(/for\(const name of \[.*?\]\)/,'for(const [name,spec] of Object.entries('+JSON.stringify(specs)+'))')
     .replace(' for(let i=0;i<16;i++){',' colors[5]=spec[0]; for(let i=0;i<16;i++){')
     .replace("folder:'item'","folder:name==='network_node'?'block':'item'")
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/network.bb.js','utf8')+' await new Promise');
 }
 if(process.argv[3]==='edgerunner'){
   const lights={dynalar:'#42f7a8',zetatech:'#39dbff',qiant:'#ff3279',falcon:'#ff7314',apogee:'#ffd851',capacity_shard:'#bf72ff'};
   code=code.replace(/for\(const name of \[.*?\]\)/,'for(const name of '+JSON.stringify(Object.keys(lights))+')')
     .replace(' for(let i=0;i<16;i++){',' colors[5]='+JSON.stringify(lights)+'[name]; for(let i=0;i<16;i++){')
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/edgerunner.bb.js','utf8')+' await new Promise');
 }
 if(process.argv[3]==='expansion'){
   const all=require('./implantRecipes.cjs');
   const names=Object.keys(all).filter(id=>!Object.hasOwn(all.edgerunner,id));
   code=code.replace(/for\(const name of \[.*?\]\)/,'for(const name of '+JSON.stringify(names)+')')
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/expansion.bb.js','utf8')+' await new Promise');
 }
 if(process.argv[3]==='gear')code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['implant','eyes','blades','wire','springs','runners'])");
 if(process.argv[3]==='deck')code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['deck'])");
 ws.onopen=()=>ws.send(JSON.stringify({id:1,method:"Runtime.evaluate",params:{expression:code,returnByValue:true,awaitPromise:true}}));
 ws.onmessage=e=>{
 let v=JSON.parse(e.data);if(v.id!==1)return;ws.close();
 if(v.result?.exceptionDetails)throw Error(v.result.exceptionDetails.exception.description);
 let data=v.result.result.value;
 if(process.argv[2]!=='export')return console.log(data);
 fs.mkdirSync("blockbench",{recursive:true});
 for(let {name,project,model,png} of data){
  let base='src/main/resources/assets/sandevistan/';
  fs.writeFileSync("blockbench/"+name+".bbmodel",project);
  const folder=['network_node','medical_terminal','upgrade_station','security_core'].includes(name)?'block/':'item/';
  if(['cyberpsycho','corporate_soldier','combat_drone','hostile_netrunner'].includes(name)){
   fs.mkdirSync(base+'textures/entity',{recursive:true});
   fs.writeFileSync(base+'textures/entity/'+name+'.png',Buffer.from(png.split(',')[1],'base64'));
   continue;
  }
  if(folder==='block/'){
   delete model.format_version;
   model.parent='minecraft:block/block';
   model.textures.particle='#0';
   for(const e of model.elements)if(e.rotation?.angle===0)delete e.rotation;
  }
  fs.writeFileSync(base+'models/'+folder+name+'.json',JSON.stringify(model,null,2));
  fs.writeFileSync(base+'textures/'+folder+name+'.png',Buffer.from(png.split(',')[1],'base64'));
  console.log(name,model.elements.length,model.textures);
 }
 };
}
run();
