// Reads only the explicit coordinate traces from the test profiles.
const assert=require("node:assert/strict"), fs=require("node:fs"), path=require("node:path");
const root=path.resolve(__dirname,process.argv.includes("--recorded")?"results20":"../../build/pair/mp",process.argv[2]||"test");
function rows(name,kind){
  return fs.readFileSync(path.join(root,name+".log"),"utf8").split(/\r?\n/)
    .filter(x=>x.startsWith(kind+" ")).map(x=>x.split(" ").slice(1).map(v=>v==="true"?1:v==="false"?0:Number(v)));
}
let s=rows("server","PAIR"),a=rows("PulseA","VIEW"),b=rows("PulseB","VIEW");
assert(s.length>=450 && a.length>400 && b.length>350, "incomplete run");
if(process.argv[3]==="walk"){
  const ticks=(i,j,k)=>s[j][k]-s[i][k];
  assert.equal(ticks(95,195,1),100);
  assert.equal(ticks(95,195,5),5);
  const out=s.find(r=>r[3] && Math.hypot(r[2]-r[6],4)>32);
  assert(out,"players did not separate");
  const release=s.find(r=>r[0]>200 && !r[3]);
  assert(release && release[0]>out[0],"overheat after walking past edge");
  assert(a.some(r=>r[8]===2) && a.some(r=>r[8]===3),"overload then cooling");
  assert.equal(ticks(325,425,5),100);
  assert(s.slice(325,425).every(r=>!r[9]),"field removed");
  console.log("Exit",out[0],"owner stopped",release[0],"B ticks after release",ticks(325,425,5));
  console.log("PASS");
  process.exit(0);
}
for(const [start,end,ta,tb] of [[30,70,40,40],[95,195,100,5],[211,234,23,23],[285,310,25,25],[335,375,2,40],[405,445,40,0]]){
  const ds=s[end].map((x,i)=>x-s[start][i]);
  console.log(start,end,ds[1],ds[2].toFixed(3),ds[5],ds[6].toFixed(3));
  assert.equal(ds[1],ta,"A clock");assert.equal(ds[5],tb,"B clock");
  if(ta>=23)assert(Math.abs(ds[2]/ta-.216)<.05,"A movement");
  if(tb>=23)assert(Math.abs(ds[6]/tb-.216)<.05,"B movement");
  if(start===95)assert(Math.abs(ds[6]/ds[2]-.05)<.015,"time scale");
}
assert(s.slice(244,254).some(r=>r[8]),"re-entry");
assert(s[285][9]===0 && s[405][9]===0,"manual stop and logout");
assert(a.some(r=>r[8]===3) && b.some(r=>r[8]===1),"state delivery");
const i=a.findIndex(r=>r[9]>80 && r[3]===1);
assert(i>=0,"missing remote position");
const settled=a.slice(i+6,i+20);
assert.equal(settled.length,14);
const error=Math.max(...settled.map(r=>Math.abs(r[6]-r[9])));
console.log("Max Z error after 6 ticks:",error.toFixed(3));
assert(error<1,"remote interpolation stalled");
console.log("PASS");
