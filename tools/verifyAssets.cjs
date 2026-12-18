const fs=require('fs'),assert=require('node:assert/strict');
const path='src/main/resources/assets/sandevistan/';
const json=f=>JSON.parse(fs.readFileSync(f));
const ru=json(path+'lang/ru_ru.json'),en=json(path+'lang/en_us.json');
assert.deepEqual(Object.keys(ru).sort(),Object.keys(en).sort());
console.log('Language keys RU/EN',Object.keys(ru).length);
let total=0;
for(const name of ['signal_jacket','riot_jacket','smoke_shades','eyes','implant','blades','springs','runners','wire','deck',...Object.keys(require('./implantRecipes.cjs'))]){
 let m=json(path+'models/item/'+name+'.json'),bb=json('blockbench/'+(['signal_jacket','riot_jacket','smoke_shades'].includes(name)?'street/':'')+name+'.bbmodel');
 assert.equal(bb.elements.length,m.elements.length);
 assert.equal(bb.meta.model_format,'java_block');
 assert.equal(m.textures[0],'sandevistan:item/'+name);
 assert.equal(bb.textures[0].source.split(',')[1],fs.readFileSync(path+'textures/item/'+name+'.png').toString('base64'));
 for(let e of m.elements){
  assert(e.to.every((x,i)=>x>e.from[i]&&x<=32&&e.from[i]>=-16));
  for(let f of Object.values(e.faces)){
   assert.equal(f.texture,'#0');
   assert(f.uv.every(x=>x>=0&&x<=16));
  }
 }
 total+=m.elements.length;
 console.log(name,m.elements.length,'elements',bb.groups.length,'groups');
}
console.log('Blockbench geometry and embedded textures PASS',total);const expansion=Object.keys(require('./implantRecipes.cjs'));
const data='src/main/resources/data/sandevistan/';
const challenge=json(data+'advancement/integration.json');
const shapes=new Set();
for(const name of expansion){
 const id='sandevistan:'+name;
 const r=json(data+'recipe/'+name+'.json');
 const unlock=json(data+'advancement/recipes/'+name+'.json');
 assert.deepEqual(r.result,{id,count:1});
 assert.deepEqual(unlock.rewards.recipes,[id]);
 if(!Object.hasOwn(require('./implantRecipes.cjs').edgerunner,name))assert.equal(challenge.criteria[name].conditions.items[0].items,id);
 assert.equal(r.pattern.length,3);
 for(const row of r.pattern)assert.equal(row.length,3);
 const shape=r.pattern.map(row=>[...row].map(s=>r.key[s].item));
 for(const item of shape.flat())assert.match(item,/^(minecraft|sandevistan):[a-z_]+$/);
 assert(shape.flat().includes(unlock.criteria.material.conditions.items[0].items));
 for(const view of [shape,shape.map(row=>row.slice().reverse())])assert(!shapes.has(JSON.stringify(view)));
 shapes.add(JSON.stringify(shape));
}
const rig=json('blockbench/rigs/gorilla.bbmodel');
assert.equal(rig.meta.model_format,'free');
assert(rig.textures[0].source.startsWith('data:image/png;base64,'));
const tracks=Object.values(rig.animations[0].animators);
assert.equal(tracks.length,5);
for(const track of tracks)assert(track.keyframes.length>=4);
console.log('PASS',expansion.length,'new recipes, advancement criteria and animated gorilla rig');
