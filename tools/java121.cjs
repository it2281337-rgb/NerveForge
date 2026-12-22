const fs=require("fs"),dir="src/main/resources/assets/sandevistan/models/item/";
for(let item of fs.readdirSync("blockbench").filter(x=>x.endsWith(".bbmodel"))){
 const name=item.split('.')[0];
 if(name==='network_node'||(process.argv[2]==='network'&&!Object.hasOwn(require('./network.cjs'),name)))continue;
 if(process.argv[2]==='gear'&&!['implant','eyes','blades','wire','springs','runners'].includes(name))continue;
 const file=dir+name+'.json',m=JSON.parse(fs.readFileSync(file));
 const recipes=require('./implantRecipes.cjs');
 const edge=Object.hasOwn(recipes.edgerunner,name);
 if(process.argv[2]==='edgerunner' && !edge)continue;
 if(process.argv[2]==='expansion' && (edge || !Object.hasOwn(recipes,name)))continue;
 delete m.format_version;
 m.textures.particle='#0';
 m.gui_light='front';
 for(let b of m.elements){
  if(b.rotation?.angle===0)delete b.rotation;
  if(b.rotation&&![22.5,-22.5,45,-45].includes(b.rotation.angle))throw Error(JSON.stringify(b.rotation));
 }
 let view=(rotation,s)=>({rotation,translation:[0,0,0],scale:[s,s,s]});
 const viewports={
  implant:[[7,162,-14],.97],eyes:[[6,163,-6],1.06],deck:[[14,154,39],1.01],
  wire:[[9,169,-11],.99],blades:[[8,167,-5],.99],springs:[[11,158,13],.94],runners:[[10,156,-12],.93]
 };
 const [rotation,scale]=viewports[name]||(name.startsWith('chip_')?[[4,172,-5],1]:[[12,157,-12],.86]);
 m.display={gui:view(rotation,scale),ground:view([0,0,0],.42),fixed:view([0,180,0],.8)};
 for(let side of ['left','right']){
  m.display['firstperson_'+side+'hand']=view([0,155,0],.46);
  m.display['thirdperson_'+side+'hand']=view([0,165,0],.43);
 }
 fs.writeFileSync(file,JSON.stringify(m,null,2));
}
if(!['network','gear'].includes(process.argv[2]))fs.writeFileSync(dir+'dampers.json',JSON.stringify({parent:'sandevistan:item/springs'}));
