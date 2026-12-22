const fs=require('fs'),assert=require('node:assert/strict');
const path='src/main/resources/assets/sandevistan/';
const json=f=>JSON.parse(fs.readFileSync(f));
const ru=json(path+'lang/ru_ru.json'),en=json(path+'lang/en_us.json');
assert.deepEqual(Object.keys(ru).sort(),Object.keys(en).sort());
console.log('Language keys RU/EN',Object.keys(ru).length);
let total=0;
const network=Object.keys(require('./network.cjs'));
for(const name of ['medical_terminal','upgrade_station','blueprint','alloy','signal_jacket','riot_jacket','smoke_shades','eyes','implant','blades','springs','runners','wire','deck',...Object.keys(require('./implantRecipes.cjs')),...network]){
 const loc=(['network_node','upgrade_station','medical_terminal'].includes(name)?'block/':'item/')+name;
 let m=json(path+'models/'+loc+'.json'),bb=json('blockbench/'+(['signal_jacket','riot_jacket','smoke_shades'].includes(name)?'street/':'')+name+'.bbmodel');
 assert.equal(bb.elements.length,m.elements.length);
 assert.equal(bb.meta.model_format,'java_block');
 assert.equal(m.textures[0],'sandevistan:'+loc);
 assert.equal(bb.textures[0].source.split(',')[1],fs.readFileSync(path+'textures/'+loc+'.png').toString('base64'));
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
for(const name of [...expansion,...network]){
 const id='sandevistan:'+name;
 const r=json(data+'recipe/'+name+'.json');
 const unlock=json(data+'advancement/recipes/'+name+'.json');
 assert.deepEqual(r.result,{id,count:1});
 assert.deepEqual(unlock.rewards.recipes,[id]);
 if(!network.includes(name)&&!Object.hasOwn(require('./implantRecipes.cjs').edgerunner,name))assert.equal(challenge.criteria[name].conditions.items[0].items,id);
 assert.equal(r.pattern.length,3);
 for(const row of r.pattern)assert.equal(row.length,3);
 const shape=r.pattern.map(row=>[...row].map(s=>s===' '?null:r.key[s].item));
 for(const item of shape.flat())if(item!==null)assert.match(item,/^(minecraft|sandevistan):[a-z_]+$/);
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
assert.equal(json(path+'blockstates/network_node.json').variants[''].model,'sandevistan:block/network_node');
assert.equal(json(path+'models/item/network_node.json').parent,'sandevistan:block/network_node');
assert.equal(json(data+'loot_table/blocks/network_node.json').pools[0].entries[0].name,'sandevistan:network_node');
console.log('PASS',expansion.length+network.length,'recipes, advancement criteria, network node and animated gorilla rig');

for(const brand of ['arasaka','militech','biotechnica','zetatech','kiroshi','netwatch']){
  for(const suffix of ['_core','_plan']){
    const name=brand+suffix, model=json(path+'models/item/'+name+'.json');
    assert(model.elements.length>=9 && model.elements.every(e=>Math.min(...e.from)>=0 && Math.max(...e.to)<=16));
    assert(ru['item.sandevistan.'+name]);
  }
  assert.equal(json(data+'advancement/recipes/'+brand+'_core.json').rewards.recipes[0], 'sandevistan:'+brand+'_core');
}
for(const id of ['corporate_soldier','hostile_netrunner','cyberpsycho','combat_drone']){
  const rig=json(path+'rig/'+id+'.json');
  assert(rig.body && rig.left && rig.right && Object.values(rig).every(g=>g.boxes.length>0));
  assert.equal(json('blockbench/'+id+'.bbmodel').meta.model_format,'free');
}
assert(json(path+'models/block/security_core.json').elements.every(e=>Math.min(...e.from)>=0 && Math.max(...e.to)<=16));
console.log('PASS corporate models, recipes and entity rigs');

const silhouettes=new Set();
for(const name of ['spine','dynalar','zetatech','qiant','falcon','apogee']){
 const p=json('blockbench/rigs/'+name+'.bbmodel');
 assert.equal(p.meta.model_format,'free');
 assert(p.elements.some(e=>e.name.startsWith('Pulse_')));
 assert(Object.keys(p.animations[0].animators).length>0);
 assert(p.elements.every(e=>e.from.every((x,j)=>Number.isFinite(x)&&x<e.to[j])));
 silhouettes.add(JSON.stringify(p.elements.map(e=>[e.from,e.to])));
}
assert.equal(silhouettes.size,6);
let checked=0;
for(const folder of ['item','block'])for(const file of fs.readdirSync(path+'models/'+folder)){
 const model=json(path+'models/'+folder+'/'+file);
 for(const cube of model.elements||[]){
  assert(cube.from.every((v,i)=>v>=-16 && v<=cube.to[i] && cube.to[i]<=32),file);
  for(const face of Object.values(cube.faces))if(face.uv)assert(face.uv.every(v=>Number.isFinite(v)&&v>=0&&v<=16),file);
 }
 checked++;
}
console.log('PASS six animated spine assemblies and bounds/UV on',checked,'model files');
