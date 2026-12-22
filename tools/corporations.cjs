const fs=require('fs'),path=require('path'),zlib=require('zlib'),assert=require('assert');
const root='src/main/resources/',data=root+'data/sandevistan/',assets=root+'assets/sandevistan/';
function save(file,obj){fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,Buffer.isBuffer(obj)?obj:JSON.stringify(obj,null,2)+'\n')}
const json=(name,o)=>save(data+name+'.json',o);
const ns='sandevistan:',mc='minecraft:';
const brands=['arasaka','militech','biotechnica','zetatech','kiroshi','netwatch'];
const sites=[
 ['abandoned_lab',4,'cracked_stone_bricks','oxidized_copper','cyan','forest birch_forest dark_forest meadow','lab','storage'],
 ['militech_bunker',1,'deepslate_bricks','polished_andesite','orange','plains savanna badlands desert stony_peaks windswept_hills','guard','storage','server'],
 ['arasaka_servers',0,'polished_blackstone_bricks','smooth_basalt','red','plains forest snowy_plains taiga','server','guard','storage'],
 ['biotechnica_research',2,'smooth_quartz','waxed_cut_copper','lime','jungle sparse_jungle birch_forest sunflower_plains meadow savanna','lab','garden','storage'],
 ['netrunner_cache',3,'tuff_bricks','dark_oak_planks','purple','taiga old_growth_pine_taiga windswept_forest snowy_taiga forest','server'],
 ['tech_workshop',3,'bricks','cut_copper','yellow','plains desert savanna wooded_badlands','storage','lab'],
 ['netwatch_outpost',5,'stone_bricks','gray_concrete','blue','snowy_plains grove taiga windswept_hills cherry_grove plains','guard','server']
];
const serialized=fs.readFileSync('tools/villageClinics.cjs','utf8');
const serialize=Function('zlib',serialized.slice(serialized.indexOf('function serialize('),serialized.indexOf('const themes='))+'return serialize')(zlib);
function pool(key,ids){json('worldgen/template_pool/'+key,{name:ns+key,fallback:'minecraft:empty',elements:ids.map(i=>({weight:1,element:{element_type:'minecraft:single_pool_element',location:ns+i,processors:'minecraft:empty',projection:'rigid'}}))})}
function room(site,index,role,variant){
 const [id,brand,wall,trim,color,,...wings]=site,hub=role==='hub',base='corp/'+id+'/',bunker=index===1;
 const states=new Map(),palette=[],cells=new Map();
 function b(x,y,z,n,p,nbt){
  assert(x>=0&&x<11&&z>=0&&z<11&&y>=0&&y<=9);
  const a={Name:n.includes(':')?n:mc+n};if(p)a.Properties=p;
  const key=JSON.stringify(a);if(!states.has(key))states.set(key,palette.push(a)-1);
  const pos=[x,y,z];cells.set(pos.join(),{pos,state:states.get(key),...(nbt?{nbt}:{})});
 }
 const band=color+'_concrete',glass=color+'_stained_glass';
 for(let x=0;x<=10;x++)for(let z=0;z<=10;z++){
  let edge=x===0||x===10||z===0||z===10,pillar=(x%10===0&&[0,3,7,10].includes(z))||(z%10===0&&[0,3,7,10].includes(x));
  b(x,0,z,edge?'polished_deepslate':(x===3||x===7)&&z%3===0?band:'smooth_stone');
  for(let y=1;y<=5;y++){
   let n=!edge?'air':pillar?trim:y===4?band:y===1||y===5||bunker?wall:glass;
   if(index===0&&edge&&!pillar&&(x*7+z*13+y+variant)%13===0)n='air';
   b(x,y,z,n);
  }
  b(x,6,z,edge?trim:role==='garden'?'glass':x%4===1&&z%4===1?'sea_lantern':wall);
 }
 function connection(x,z,dir,entry,branch){
  for(let t=-1;t<=1;t++)for(let y=1;y<=3;y++)b(x+(z%10===0?t:0),y,z+(x%10===0?t:0),'air');
  b(x,1,z,'jigsaw',{orientation:dir+'_up'},{id:'minecraft:jigsaw',name:ns+'link',target:ns+'link',pool:entry?'minecraft:empty':ns+base+branch,joint:'aligned',final_state:'minecraft:air',selection_priority:0,placement_priority:0});
 }
 if(hub){
  for(let y=1;y<=3;y++)for(let x=4;x<=6;x++)b(x,y,0,'air');
  for(const x of [3,7]){b(x,2,0,'sea_lantern');b(x,3,0,'tinted_glass')}
  const exits=[[5,10,'south'],[0,5,'west'],[10,5,'east']];
  for(let i=0;i<wings.length;i++)connection(...exits[(i+variant)%3],false,i===0?'wings':wings[i]);
  b(5,1,5,ns+'security_core',null,{id:ns+'security_core',site:index});
  b(5,5,5,'sea_lantern');b(5,4,5,'lightning_rod',{facing:'down'});
  for(const x of [2,8])for(const z of [2,8]){
   b(x,1,z,trim);b(x,2,z,'tinted_glass');b(x,3,z,band);
   if(index===0)b(x,4,z,'cobweb');
  }
  if(!bunker && index!==4){
   for(let y=7;y<=9;y++)b(2,y,8,y===9?'lightning_rod':'iron_bars');
   for(let x=4;x<=6;x++)b(x,7,1,x===5?'sea_lantern':band);
   if(index===6)for(let z=4;z<=6;z++){b(8,7,z,trim);b(9,8,z,'iron_trapdoor',{half:'top'})}
  }
 }else{
  connection(5,0,'north',true);
  for(let x=1;x<10;x++)for(let y=1;y<5;y++)b(x,y,2,y===3?band:trim);
  for(let y=1;y<=2;y++)b(5,y,2,'iron_door',{facing:'south',half:y===1?'lower':'upper',hinge:'left',open:'false',powered:'false'});
  b(4,2,1,'red_stained_glass');
  b(6,2,3,'lever',{face:'wall',facing:'south',powered:'false'});
  for(let x of [1,8])for(let z=4;z<=8;z++){
   if(role==='server'){
    for(let y=1;y<=4;y++)b(x,y,z,y===3?band:z%2?'chiseled_deepslate':'polished_blackstone');
    if(z%2)b(x===1?2:7,2,z,'redstone_wall_torch',{facing:x===1?'east':'west'});
   }else if(role==='garden'){
    b(x,1,z,'moss_block');b(x,2,z,z%2?'azalea':'flowering_azalea');
    b(x,4,z,'glowstone');
   }else if(role==='storage'){
    b(x,1,z,z%2?'stripped_spruce_log':'cut_copper');if(z%2)b(x,2,z,trim);
   }else if(role==='guard'){
    b(x,1,z,'gray_wool');if(z===8)b(x,2,z,'white_carpet');if(z===4)b(x,2,z,'iron_bars');
   }else{
    b(x,1,z,'smooth_quartz');b(x,2,z,z===6?'brewing_stand':glass);
    if(z===5||z===7)b(x,3,z,'sea_lantern');
   }
  }
  b(5,1,8,'chest',{facing:'north',type:'single'},{id:'minecraft:chest',LootTable:ns+'chests/corp/'+id});
  b(5,2,9,'sea_lantern');
  if(role==='lab')b(4,1,6,ns+'medical_terminal',{facing:'north'});
  if(role==='storage'&&index===5)b(4,1,6,ns+'upgrade_station',{facing:'north'});
  if(role==='guard')b(4,1,6,'polished_blackstone_slab',{type:'bottom'});
  if(role==='server')b(4,1,6,'redstone_lamp');
 }
 const key=base+role+variant;
 save(data+'structure/'+key+'.nbt',serialize({DataVersion:3955,size:[11,hub&&!bunker&&index!==4?10:7,11],palette,blocks:[...cells.values()],entities:[]}));
 return key;
}
const item=(name,weight=1,min=1,max=1)=>({type:'minecraft:item',name:name.includes(':')?name:mc+name,weight,...(max===1?{}:{functions:[{function:'minecraft:set_count',count:{type:'minecraft:uniform',min,max}}]})});
const rolls=(entries,n=1,chance=1)=>({rolls:n,entries,conditions:chance===1?[]:[{condition:'minecraft:random_chance',chance}]});
for(const [i,s] of sites.entries()){
 const [id,k,,,color,biomes,...wings]=s,key='corp/'+id+'/',underground=i===1||i===4;
 pool(key+'hub',[0,1].map(n=>room(s,i,'hub',n)));
 wings.forEach((role,n)=>pool(key+(n===0?'wings':role),[room(s,i,role,0)]));
 json('worldgen/structure/'+id,{type:mc+'jigsaw',biomes:biomes.split(' ').map(b=>mc+b),step:underground?'underground_structures':'surface_structures',spawn_overrides:{},terrain_adaptation:underground?'bury':'beard_thin',start_pool:ns+key+'hub',size:1,start_height:{absolute:underground?(i===1?16:32):-1},...(!underground?{project_start_to_heightmap:'WORLD_SURFACE_WG'}:{}),max_distance_from_center:32,use_expansion_hack:false});
 json('worldgen/structure_set/'+id,{structures:[{structure:ns+id,weight:1}],placement:{type:ns+'corporate',site:i,spacing:[48,56,60,54,38,43,57][i],salt:713951+i*7901}});
 json('loot_table/chests/corp/'+id,{type:mc+'chest',pools:[rolls([item('copper_ingot',4,2,6),item('redstone',4,2,6),item('iron_ingot',2,1,3),item(ns+'circuit',2),item(ns+'alloy'),item('emerald',2,1,3)],3),rolls([item(ns+brands[k]+'_core',4,1,2),item(ns+brands[(k+1)%6]+'_core')]),rolls([item(ns+brands[k]+'_plan')],1,.17)]});
}
json('tags/worldgen/structure/facilities',{values:sites.map(s=>ns+s[0])});
module.exports={brands,sites,save,json,assets,ns,rolls,item};
