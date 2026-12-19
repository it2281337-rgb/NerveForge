// Palette, five-row display glyph, functional ingredient, substrate.
const chips={
 switch:['#58ffbe','00100/10101/10001/10001/01110','lever'],
 hold:['#62eaff','11011/11011/11011/11011/11011','slime_ball'],
 blind:['#ed92ff','01001/10110/10101/01101/10010','ink_sac'],
 surge:['#ffe652','00110/01100/11111/00110/01100','lightning_rod'],
 scramble:['#8aff4e','10011/01001/00100/01001/10011','fermented_spider_eye'],
 jam:['#ff5eae','10101/00100/10101/00100/10101','comparator'],
 reset:['#ffa647','01110/10001/10000/10101/01110','ender_pearl','diamond'],
 overheat:['#ff5426','00100/01100/01101/11011/01110','blaze_powder','gold_ingot'],
 lure:['#5bff8e','00111/00100/00100/10100/11100','fishing_rod'],
 reboot:['#7dbfff','01111/10000/10111/10001/01110','recovery_compass','diamond'],
 psychosis:['#ff2754','01110/11111/01010/11111/01010','ghast_tear','diamond'],
 ping:['#43fffc','01110/10001/00100/10001/01110','spyglass'],
 hijack:['#d390ff','01000/01100/11110/01100/01000','ender_eye','diamond'],
 silence:['#a4aaff','00100/01101/11100/01101/00100','white_wool'],
 disable:['#ff8250','10001/01010/00100/01010/10001','redstone_torch'],
 repeat:['#ffd071','00110/01001/10001/01001/00110','repeater','gold_ingot'],
 trace:['#cdf546','00111/00101/11111/10100/11100','compass']
};
const specs=module.exports={
 deck_raven:['#bd83ff','10001/11011/01110/00100/00110','phantom_membrane'],
 deck_tetratronic:['#ffd838','11111/00100/10101/10101/00100','blaze_rod'],
 deck_netwatch:['#42dfff','10101/11111/10101/11011/10001','echo_shard'],
 deck_arasaka:['#ff364d','00100/10101/01010/00100/01110','ender_eye'],
 network_node:['#72ffcc'],
 ...Object.fromEntries(Object.entries(chips).map(([id,v])=>['chip_'+id,v]))
};
if(require.main===module){
 const fs=require('fs');
 const write=(path,obj)=>fs.writeFileSync('src/main/resources/'+path+'.json',JSON.stringify(obj,null,2)+'\n');
 const data='data/sandevistan/',assets='assets/sandevistan/';
 for(const [name,[,,active,base='copper_ingot']] of Object.entries(specs)){
  const id='sandevistan:'+name,deck=name.startsWith('deck_'),node=name==='network_node';
  const pattern=node?['IRI','CBC','III']:deck?['GAG','XDX','BKB']:[' R ','CAC',' B '];
  const items={I:'iron_ingot',R:'redstone',C:node?'copper_ingot':base,B:'sandevistan:circuit',
   G:'diamond',X:'sandevistan:processor',K:'sandevistan:coolant',D:'sandevistan:deck',A:active};
  const key={};
  for(const c of pattern.join('').trim())if(c!==' ')key[c]={item:items[c].includes(':')?items[c]:'minecraft:'+items[c]};
  write(data+'recipe/'+name,{type:'minecraft:crafting_shaped',category:node?'redstone':'equipment',pattern,key,result:{id,count:1}});
  write(data+'advancement/recipes/'+name,{parent:'minecraft:recipes/root',criteria:{
   material:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:(key.D||key.B).item}]}},
   known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:id}}
  },requirements:[['material','known']],rewards:{recipes:[id]}});
 }
 const name='sandevistan:network_node',model='sandevistan:block/network_node';
 write(assets+'blockstates/network_node',{variants:{'':{model}}});
 write(assets+'models/item/network_node',{parent:model});
 write(data+'loot_table/blocks/network_node',{type:'minecraft:block',pools:[{rolls:1,
  entries:[{type:'minecraft:item',name}],conditions:[{condition:'minecraft:survives_explosion'}]}]});
}
