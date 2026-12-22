const fs=require('fs'),path=require('path'),zlib=require('zlib'),assert=require('assert');
const root='src/main/resources/',data=root+'data/sandevistan/',assets=root+'assets/sandevistan/';
function save(file,obj){fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,Buffer.isBuffer(obj)?obj:JSON.stringify(obj,null,2)+'\n')}
const json=(name,o)=>save(data+name+'.json',o);
const ns='sandevistan:',mc='minecraft:';
const brands=['arasaka','militech','biotechnica','zetatech','kiroshi','netwatch'];
const sites=[
 ['abandoned_lab',4,'cracked_stone_bricks','cyan_terracotta','cyan','forest birch_forest dark_forest meadow','lab','storage'],
 ['militech_bunker',1,'deepslate_bricks','polished_andesite','orange','plains savanna badlands desert stony_peaks windswept_hills','guard','storage','server'],
 ['arasaka_servers',0,'polished_blackstone_bricks','smooth_basalt','red','plains forest snowy_plains taiga','server','guard','storage'],
 ['biotechnica_research',2,'white_concrete','green_terracotta','lime','jungle sparse_jungle birch_forest sunflower_plains meadow savanna','lab','garden','storage'],
 ['netrunner_cache',3,'tuff_bricks','dark_oak_planks','purple','taiga old_growth_pine_taiga windswept_forest snowy_taiga forest','server'],
 ['tech_workshop',3,'bricks','terracotta','yellow','plains desert savanna wooded_badlands','storage','lab'],
 ['netwatch_outpost',5,'stone_bricks','gray_concrete','blue','snowy_plains grove taiga windswept_hills cherry_grove plains','guard','server']
];
const serialized=fs.readFileSync('tools/villageClinics.cjs','utf8');
const serialize=Function('zlib',serialized.slice(serialized.indexOf('function serialize('),serialized.indexOf('const themes='))+'return serialize')(zlib);
function pool(key,ids){json('worldgen/template_pool/'+key,{name:ns+key,fallback:'minecraft:empty',elements:ids.map(i=>({weight:1,element:{element_type:'minecraft:single_pool_element',location:ns+i,processors:'minecraft:empty',projection:'rigid'}}))})}
// The hub centre and first three rows of each wing are a fixed interface:
// rotated doors sit eight blocks from the core, with the lever one block deeper.
function room(site,index,role,variant){
 const [id,,wall,trim,color,,...wings]=site,hub=role==='hub',base='corp/'+id+'/';
 const states=new Map(),palette=[],cells=new Map();
 const depth=hub?10:([10,14,13,12,10,11,12][index]+variant+(role==='storage'?-1:0));
 const c=hub?5:role==='storage'||index===4?3:role==='guard'||role==='lab'?4:5;
 const w=2*c,band=color+'_concrete',glass=color+'_stained_glass';
 function b(x,y,z,n,p,nbt){
  assert(Number.isInteger(x)&&Number.isInteger(y)&&Number.isInteger(z)&&x>=0&&x<=w&&z>=0&&z<=depth&&y>=0&&y<18);
  const a={Name:n.includes(':')?n:mc+n};if(p)a.Properties=p;
  const key=JSON.stringify(a);if(!states.has(key))states.set(key,palette.push(a)-1);
  const pos=[x,y,z];cells.set(pos.join(),{pos,state:states.get(key),...(nbt?{nbt}:{})});
 }
 function stack(x,y,z,...list){list.forEach((v,i)=>b(x,y+i,z,v))}
 function link(x,z,dir,entry,branch){
  for(let t=-1;t<=1;t++)for(let y=1;y<=3;y++)b(x+(z%depth===0?t:0),y,z+(x%w===0?t:0),'air');
  b(x,1,z,'jigsaw',{orientation:dir+'_up'},{id:'minecraft:jigsaw',name:ns+'link',target:ns+'link',pool:entry?'minecraft:empty':ns+base+branch,joint:'aligned',final_state:'minecraft:air',selection_priority:0,placement_priority:0});
 }
 const top=[5,5,hub?10:7,5,4,6,hub?8:5][index];
 const floor=['mossy_stone_bricks','polished_deepslate','gray_concrete','calcite','spruce_planks','polished_andesite','stone_bricks'][index];
 for(let x=0;x<=w;x++)for(let z=0;z<=depth;z++){
  const dx=Math.abs(x-c),edge=x===0||x===w||z===0||z===depth;
  const side=dx===c,u=side?z:x,rib=u%4===0||side&&(z===0||z===depth);
  const dome=index===3?Math.min(3,c-dx,z,depth-z):0;
  const roof=top+dome+(index===5?Math.min(3,c-dx):0);
  const aisle=dx===1||hub&&Math.abs(z-5)===1;
  b(x,0,z,edge?trim:aisle&&(u+z+variant)%3===0?band:floor);
  for(let y=1;y<roof;y++){
   let n='air';
   if(edge){
    n=trim;
    if(!rib)n=[
     y===2?glass:wall,
     y===3&&u%2?band:wall,
     y%4===0?band:y%4===1?wall:'tinted_glass',
     y===1?wall:'glass',
     y===2&&u%2?'chiseled_tuff':wall,
     y===4||y===5?glass:wall,
     y===3||y===6?glass:y===4?band:wall
    ][index];
    if(index===0&&!rib&&(u+y+variant)%6===1)n=y===1?'mossy_cobblestone':'air';
   }
   if(index===3&&y>=top&&y>=roof-1)n=dx===0||z%4===0?trim:'glass';
   if(index===5&&y>=top&&(z===0||z===depth))n=dx===0?glass:wall;
   b(x,y,z,n);
  }
  let cap=edge?trim:wall;
  if(index===0)cap=(z*7+x*3+variant)%8<2?'air':(x+z)%2?'moss_block':wall;
  if(index===3)cap=dx===0||z%4===0?trim:'glass';
  if(index===5)cap=dx===0?'glass':z%4?'bricks':'polished_deepslate';
  if(!edge&&dx===c-2&&z%4===1)cap='sea_lantern';
  b(x,roof,z,cap);
  if(index===5&&dx===0&&z%4===1)b(x,roof-1,z,'cut_copper');
 }
 if(hub){
  for(let y=1;y<=3;y++)for(let x=4;x<=6;x++)b(x,y,0,'air');
  for(const x of [3,7])stack(x,2,0,'sea_lantern',band);
  const exits=[[5,10,'south'],[0,5,'west'],[10,5,'east']];
  wings.forEach((role,i)=>link(...exits[(i+variant)%3],false,i===0?'wings':role));
  b(5,1,5,ns+'security_core',null,{id:ns+'security_core',site:index});
  b(5,0,5,'sea_lantern');
  if(index===4||index===1)for(let x of [3,7])stack(x,1,1,'tuff_bricks','iron_bars','iron_bars');
  const a=variant?8:2,f=10-a;
  switch(index){
   case 0: // Collapsed isolation ward with a ruptured specimen tank.
    for(let i=1;i<=3;i++){
     stack(a,1,i,'moss_block',i===2?'cobweb':'fern');
     stack(f,1,6+i,'prismarine',i===2?'air':glass,i===1?'cobweb':glass);
    }
    stack(a,1,8,'mossy_cobblestone','mossy_stone_bricks','cobweb');
    b(a,0,7,'rooted_dirt');b(f,1,2,'bone_block');
    break;
   case 1: // Blast funnel, alternating firing bays and overhead cable trays.
    for(let z of [2,8])for(let x of [1,2,3,7,8,9]){
     stack(x,1,z,wall,x%2?'iron_bars':'polished_deepslate');
     b(x,4,z,'polished_deepslate_slab',{type:'top'});
    }
    for(let z=1;z<=9;z++)for(let x of [4,6])b(x,4,z,z%3?'black_concrete':'shroomlight');
    for(let z of [1,9])b(a,1,z,'target');
    break;
   case 2: // Tall data centre with a suspended optical ring.
    for(let x=2;x<=8;x++)for(let z=2;z<=8;z++){
     let X=Math.abs(x-5),Z=Math.abs(z-5);
     if(X===3&&Z===3)for(let y=1;y<=10;y++)b(x,y,z,y%3?wall:band);
     if(Math.max(X,Z)===3)stack(x,6,z,'black_concrete',(x+z)%3?glass:'sea_lantern');
     if(X===2&&Z===2)for(let y=8;y<=11+variant;y++)b(x,y,z,trim);
    }
    for(let x=3;x<=7;x++)stack(x,11,5,'blackstone',x===5?'sea_lantern':band);
    break;
   case 3: // Cross-shaped greenhouse walkways between propagation beds.
    for(let x of [1,2,8,9])for(let z of [1,2,8,9])
     stack(x,1,z,'moss_block',(x+z+variant)%2?'azalea':'flowering_azalea');
    for(let z of [2,8]){stack(a,2,z,'oak_log','oak_log','oak_log');b(a,5,z,'flowering_azalea_leaves',{persistent:'true'});}
    break;
   case 4: // Low clandestine den, sleeping mat and paper maps.
    for(let z=1;z<=3;z++)stack(a,1,z,'spruce_planks',z===3?'lantern':'bookshelf');
    for(let x of [2,3,7,8])b(x,1,9,x===a?'white_wool':'purple_wool');
    stack(f,1,2,'dark_oak_planks','lantern');
    for(let z=2;z<=8;z++)b(f,3,z,'black_concrete');
    break;
   case 5: // Travelling workshop crane and open inspection trench under glass.
    for(let z=1;z<=9;z++){
     for(let x of [2,8])b(x,5,z,'polished_deepslate');
     if(z!==5)b(5,0,z,z%2?'orange_stained_glass':'black_concrete');
    }
    for(let x=2;x<=8;x++)b(x,6,a,band);
    stack(f,3,a,'iron_bars','chain','chain');
    for(let x of [2,8])stack(x,1,10-x,'stripped_oak_log','dark_oak_pressure_plate');
    for(let y=6;y<12;y++)b(1,y,f,'bricks');
    break;
   case 6: // Watch mast and paired receivers.
    for(let y=9;y<=14;y++)b(5,y,5,y%3?trim:band);
    for(let x=3;x<=7;x++)b(x,13,5,'iron_bars');
    b(5,15,5,'lightning_rod');
    for(let x of [2,8])for(let z of [2,8]){
     stack(x,1,z,trim,'chiseled_tuff',glass);
     stack(x,9,z,'stone_bricks','iron_bars',x===a?'sea_lantern':'blue_concrete');
    }
    for(let z=2;z<=8;z++)b(a,5,z,'polished_andesite');
    break;
  }
 }else{
  link(c,0,'north',true);
  for(let x=1;x<w;x++)for(let y=1;y<top;y++)b(x,y,2,y===3?band:trim);
  for(let y=1;y<=2;y++)b(c,y,2,'iron_door',{facing:'south',half:y===1?'lower':'upper',hinge:'left',open:'false',powered:'false'});
  b(c-1,2,1,'red_stained_glass');
  b(c+1,2,3,'lever',{face:'wall',facing:'south',powered:'false'});
  const l=variant?w-1:1,r=w-l,sign=variant?-1:1;
  for(let z=4;z<depth-1;z++){
   if(role==='lab'){
    stack(l,1,z,'white_concrete',z%3?'light_blue_stained_glass':'sea_lantern');
    if(z%3)stack(l,3,z,index===0?'cobweb':glass,'polished_andesite');
    if(z%2===0)stack(r,1,z,'calcite',z===4?'brewing_stand':'potted_fern');
   }else if(role==='storage'){
    for(let y=1;y<=3;y++)if((z+y+variant)%4)b(l,y,z,y===2?trim:'stripped_spruce_log');
    if(z%3)stack(r,1,z,'spruce_planks',z%2?'brown_wool':'air');
   }else if(role==='garden'){
    for(let x of [1,3,w-3,w-1])stack(x,1,z,'moss_block',(z+x)%3?'fern':'flowering_azalea');
    if(z%4===0)for(let x=1;x<w;x++)b(x,4,z,x%2?'shroomlight':trim);
   }else if(role==='guard'){
    if(z%3)stack(l,1,z,z%3===1?'white_wool':'gray_wool','air',trim,z%3===1?'white_carpet':'gray_carpet');
    if(z%3===0)stack(r,1,z,'polished_andesite','iron_bars',band);
    else b(r,1,z,'dark_oak_slab');
   }else{
    for(let x of [l,r])for(let y=1;y<top;y++)
     b(x,y,z,y===3?band:z%2?'chiseled_deepslate':'polished_blackstone');
    if(z%2)b(l+sign,2,z,'redstone_wall_torch',{facing:variant?'west':'east'});
    if(c>=4&&z%4<2)for(let y=1;y<=4;y++)b(r-2*sign,y,z,y===3?glass:'smooth_basalt');
   }
  }
  if(role==='lab')b(l+sign,1,5,ns+'medical_terminal',{facing:variant?'west':'east'});
  if(role==='storage'&&index===5)b(l+sign,1,6,ns+'upgrade_station',{facing:variant?'west':'east'});
  if(role==='guard')b(r-sign,1,6,'polished_blackstone_slab',{type:'bottom'});
  if(index===4)stack(l+sign,1,depth-1,'dark_oak_planks','lantern');
  if(index===6)b(c,3,depth,'target');
  b(c,1,depth-1,'chest',{facing:'north',type:'single'},{id:'minecraft:chest',LootTable:ns+'chests/corp/'+id});
  b(c,2,depth,'sea_lantern');
 }
 const at=(x,y,z)=>palette[cells.get([x,y,z].join()).state].Name;
 const clear=(x,z)=>{for(let y=1;y<=2;y++)assert.equal(at(x,y,z),mc+'air')};
 if(hub){
  for(const [x,z] of [[3,6],[7,4],[6,7]])for(let turn=0,X=x,Z=z;turn<4;turn++,[X,Z]=[10-Z,X])clear(X,Z);
  for(let i=1;i<10;i++)if(i!==5){clear(5,i);clear(i,5)}
 }else{
  assert.equal(at(c,1,2),mc+'iron_door');assert.equal(at(c+1,2,3),mc+'lever');
  for(let z=1;z<depth-1;z++)if(z!==2)clear(c,z);
  assert.equal(at(c,2,depth-1),mc+'air');
 }
 const key=base+role+variant,blocks=[...cells.values()],height=1+Math.max(...blocks.map(v=>v.pos[1]));
 save(data+'structure/'+key+'.nbt',serialize({DataVersion:3955,size:[w+1,height,depth+1],palette,blocks,entities:[]}));
 return key;
}
const item=(name,weight=1,min=1,max=1)=>({type:'minecraft:item',name:name.includes(':')?name:mc+name,weight,...(max===1?{}:{functions:[{function:'minecraft:set_count',count:{type:'minecraft:uniform',min,max}}]})});
const rolls=(entries,n=1,chance=1)=>({rolls:n,entries,conditions:chance===1?[]:[{condition:'minecraft:random_chance',chance}]});
for(const [i,s] of sites.entries()){
 const [id,k,,,color,biomes,...wings]=s,key='corp/'+id+'/',underground=i===1||i===4;
 pool(key+'hub',[0,1].map(n=>room(s,i,'hub',n)));
 wings.forEach((role,n)=>pool(key+(n===0?'wings':role),[0,1].map(n=>room(s,i,role,n))));
 json('worldgen/structure/'+id,{type:mc+'jigsaw',biomes:biomes.split(' ').map(b=>mc+b),step:underground?'underground_structures':'surface_structures',spawn_overrides:{},terrain_adaptation:underground?'bury':'beard_thin',start_pool:ns+key+'hub',size:1,start_height:{absolute:underground?(i===1?16:32):-1},...(!underground?{project_start_to_heightmap:'WORLD_SURFACE_WG'}:{}),max_distance_from_center:32,use_expansion_hack:false});
 json('worldgen/structure_set/'+id,{structures:[{structure:ns+id,weight:1}],placement:{type:ns+'corporate',site:i,spacing:[48,56,60,54,38,43,57][i],salt:713951+i*7901}});
 // Single-wing hideouts pay more per cache. The workshop is common and unfortified.
 const kit=[
  [item('glass_bottle',3,1,3),item('spider_eye',2),item(ns+'lens',2),item(ns+'coolant',3)],
  [item('arrow',4,4,10),item('iron_ingot',3,2,4),item(ns+'servo',3),item('shield')],
  [item('repeater',3),item('quartz',3,1,4),item(ns+'circuit',4),item('comparator',2)],
  [item('honey_bottle',3),item('melon_seeds',2,2,4),item('golden_carrot',2,1,3),item(ns+'coolant',3)],
  [item('ender_pearl',2),item('glow_ink_sac',2),item(ns+'circuit',4),item('amethyst_shard',2,1,4)],
  [item('iron_nugget',4,3,7),item('copper_ingot',3,1,3),item(ns+'servo',2),item('chain',2,1,2)],
  [item('spyglass',1),item('compass',2),item(ns+'lens',4),item('redstone_torch',3,1,3)]
 ][i];
 const supplies=[item('redstone',4,2,5),item('iron_ingot',2,1,3),item(ns+'circuit',2),item(ns+'alloy'),item('emerald',2,1,2)];
 json('loot_table/chests/corp/'+id,{type:mc+'chest',pools:[
  rolls(kit,2),rolls(supplies,[1,2,2,1,3,1,2][i]),
  rolls([item(ns+brands[k]+'_core',1,1,[1,2,2,1,2,1,2][i])]),
  rolls([item(ns+brands[k]+'_plan')],1,[.14,.21,.23,.15,.34,.09,.22][i])
 ]});
}
json('tags/worldgen/structure/facilities',{values:sites.map(s=>ns+s[0])});
module.exports={brands,sites,save,json,assets,ns,rolls,item};
