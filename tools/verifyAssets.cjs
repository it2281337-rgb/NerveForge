const fs=require('fs'),assert=require('node:assert/strict');
const path='src/main/resources/assets/sandevistan/';
const json=f=>JSON.parse(fs.readFileSync(f));
const ru=json(path+'lang/ru_ru.json'),en=json(path+'lang/en_us.json');
assert.deepEqual(Object.keys(ru).sort(),Object.keys(en).sort());
console.log('Language keys RU/EN',Object.keys(ru).length);
let total=0;
for(const name of ['signal_jacket','riot_jacket','smoke_shades','eyes','implant','blades','springs','runners','wire','deck']){
 let m=json(path+'models/item/'+name+'.json'),bb=json('blockbench/'+(name.includes('_')?'street/':'')+name+'.bbmodel');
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
console.log('Blockbench geometry and embedded textures PASS',total);