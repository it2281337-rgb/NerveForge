// Run against a separate local Blockbench session.
const fs=require("fs");
async function run(){
 const page=(await (await fetch("http://127.0.0.1:39458/json/list")).json()).find(p=>p.title.includes("Blockbench")&&p.url.endsWith("app.asar/index.html"));
 if(!page)throw Error('Blockbench 5.2 not found');
 const ws=new WebSocket(page.webSocketDebuggerUrl);
 let code=process.argv[2]==='export'?fs.readFileSync('tools/rigs.bb.js','utf8'):'[Blockbench.version, Object.keys(Codecs), typeof newProject,typeof Cube,typeof Group,typeof Texture,typeof Formats.java_block, ModelProject.all.length]';
 if(process.argv[3]==='spines')code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['dynalar','zetatech','qiant','falcon','apogee'])");
 if(process.argv[3]==='gorilla')code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['gorilla'])");
 if(process.argv[3]==='deck')code=code.replace(/for\(const name of \[.*?\]\)/,"for(const name of ['deck'])");
 ws.onopen=()=>ws.send(JSON.stringify({id:1,method:"Runtime.evaluate",params:{expression:code,returnByValue:true,awaitPromise:true}}));
 ws.onmessage=e=>{
 let v=JSON.parse(e.data);if(v.id!==1)return;ws.close();
 if(v.result?.exceptionDetails)throw Error(v.result.exceptionDetails.exception.description);
 let data=v.result.result.value;
 if(process.argv[2]!=='export')return console.log(data);
 fs.mkdirSync('blockbench/rigs',{recursive:true});
 for(const {name,project} of data){
  let p=typeof project==='string'?project:JSON.stringify(project);
  if(!/^[a-z_]+$/.test(name))throw Error(name);
  fs.writeFileSync('blockbench/rigs/'+name+'.bbmodel',p);
  console.log(name,JSON.parse(p).elements.length,JSON.parse(p).animations?.length);
 }
 };
}
run();