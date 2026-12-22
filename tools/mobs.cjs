// Run against a separate local Blockbench session.
const fs=require("fs");
async function run(){
 const page=(await (await fetch("http://127.0.0.1:39458/json/list")).json()).find(p=>p.title.includes("Blockbench")&&p.url.endsWith("app.asar/index.html"));
 if(!page)throw Error('Blockbench 5.2 not found');
 const ws=new WebSocket(page.webSocketDebuggerUrl);
 const code=fs.readFileSync('tools/agents.bb.js','utf8');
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
    return [a-x,y-v,d-z,u-a,v-b,w-d,s-(w-d),t-(w-d),e.name.startsWith("LED_")?1:0].map(n=>Math.round(n*100)/100);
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
