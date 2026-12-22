// Run against a separate local Blockbench session.
const fs=require("fs");
async function run(){
 const page=(await (await fetch("http://127.0.0.1:39458/json/list")).json()).find(p=>p.title.includes("Blockbench")&&p.url.endsWith("app.asar/index.html"));
 if(!page)throw Error('Blockbench 5.2 not found');
 const ws=new WebSocket(page.webSocketDebuggerUrl);
 let code=fs.readFileSync('tools/export.bb.js','utf8');
   const specs={cyberpsycho:1,corporate_soldier:0,combat_drone:4,hostile_netrunner:5};
   code=code.replace(/for\(const name of \[.*?\]\)/,'for(const [name,brand] of Object.entries('+JSON.stringify(specs)+'))')
     .replace(' for(let i=0;i<16;i++){'," colors[5]=['#f82a46','#ff8921','#65db3c','#af6aff','#38e6ff','#256bff'][brand]; for(let i=0;i<16;i++){")
     .replace('newProject(Formats.java_block);',"const mob=!name.endsWith('_core')&&!name.endsWith('_plan');newProject(mob?Formats.free:Formats.java_block);")
     .replace('const model=Codecs.java_block.compile','const model=mob?{}:Codecs.java_block.compile')
     .replace("folder:'item'","folder:name==='security_core'?'block':'item'")
     .replace(/ if\(name==='implant'\)[\s\S]*? await new Promise/,fs.readFileSync('tools/corp.bb.js','utf8')+' await new Promise');
 ws.onopen=()=>ws.send(JSON.stringify({id:1,method:"Runtime.evaluate",params:{expression:code,returnByValue:true,awaitPromise:true}}));
 ws.onmessage=e=>{
 let v=JSON.parse(e.data);if(v.id!==1)return;ws.close();
 if(v.result?.exceptionDetails)throw Error(v.result.exceptionDetails.exception.description);
 let data=v.result.result.value;

 fs.mkdirSync("blockbench",{recursive:true});
 for(let {name,project,png} of data){
  let base='src/main/resources/assets/sandevistan/';
  fs.writeFileSync("blockbench/"+name+".bbmodel",project);

  const bb=JSON.parse(project);
  const rig={};
  for(const g of bb.groups){
   const [x,y,z]=g.origin;
   const boxes=bb.outliner.find(a=>a.uuid===g.uuid).children.map(uuid=>{
    const e=bb.elements.find(e=>e.uuid===uuid),[a,b,d]=e.from,[u,v,w]=e.to,[s,t]=e.faces.north.uv;
    return [a-x,y-v,d-z,u-a,v-b,w-d,s*4+1,t*4+1].map(n=>Math.round(n*100)/100);
   });
   rig[g.name]={pivot:[x-8,24-y,z-8],boxes};
  }
  fs.writeFileSync(base+'rig/'+name+'.json',JSON.stringify(rig,null,2)+'\n');
  require('child_process').execFileSync('ffmpeg',['-loglevel','error','-y','-i','pipe:0','-vf','scale=256:256:flags=neighbor','-threads','1',base+'textures/entity/'+name+'.png'],{input:Buffer.from(png.split(',')[1],'base64')});
  console.log(name,bb.elements.length);
 }
 };
}
run();
