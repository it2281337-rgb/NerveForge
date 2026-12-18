const fs=require('fs');
const out='src/main/resources/data/sandevistan/';
const key={M:'sandevistan:implant',U:'nether_star',J:'netherite_ingot',Y:'echo_shard',Z:'blaze_rod',V:'blue_ice',D:'diamond',N:'netherite_scrap',I:'iron_ingot',B:'iron_block',R:'redstone_block',A:'amethyst_shard',T:'totem_of_undying',G:'golden_apple',F:'fermented_spider_eye',H:'heart_of_the_sea',O:'obsidian',E:'ender_pearl',P:'packed_ice',S:'sandevistan:servo',C:'sandevistan:circuit',X:'sandevistan:processor',K:'sandevistan:coolant',L:'sandevistan:lens'};
const edge=process.argv[2]==='edgerunner';
const edgerunner={
 dynalar:['ICI','SMS','IRI'],
 zetatech:['VKV','XMX','PKP'],
 qiant:['EYE','SMS','DXD'],
 falcon:['DZD','JMJ','SXS'],
 apogee:['YUY','XMX','JKJ'],
 capacity_shard:['YDY','XUX','YJY']
};
const expansion={
 gorilla_arms:['BDB','SNS','ICI'],
 berserk:['RNR','DXD','SKS'],
 biomonitor:['IGI','RCR','IKI'],
 second_heart:['GNG','XTX','KHK'],
 subdermal_armor:['IOI','DCD','IOI'],
 optical_camo:['ALA','EXE','FKF'],
 titanium_bones:['BIB','SNS','BCB'],
 self_ice:['PKP','AXA','PCP'],
 kerenzikov:['ESE','KXK','DND']
};
const recipes=edge?edgerunner:expansion;
module.exports={...expansion,...edgerunner};
Object.defineProperty(module.exports,'edgerunner',{value:edgerunner});
function write(path,data){fs.writeFileSync(out+path+'.json',JSON.stringify(data,null,2)+'\n')}
const have=items=>({trigger:'minecraft:inventory_changed',conditions:{items:[{items}]}});
if(require.main===module){
 const criteria={};
 for(const [name,pattern] of Object.entries(recipes)){
   const id='sandevistan:'+name;
   const ingredients=Object.fromEntries([...new Set(pattern.join(''))].map(c=>[c,{item:key[c].includes(':')?key[c]:'minecraft:'+key[c]}]));
   write('recipe/'+name,{type:'minecraft:crafting_shaped',category:'equipment',key:ingredients,pattern,result:{id,count:1}});
   write('advancement/recipes/'+name,{parent:'minecraft:recipes/root',criteria:{material:have(ingredients.M?key.M:ingredients.X?key.X:key.C),known:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:id}}},requirements:[['material','known']],rewards:{recipes:[id]}});
   criteria[name]=have(id);
 }
 if(!edge)write('advancement/integration',{parent:'minecraft:adventure/root',display:{icon:{id:'sandevistan:gorilla_arms'},title:{translate:'advancement.sandevistan.integration'},description:{translate:'advancement.sandevistan.integration.desc'},frame:'challenge'},criteria});
}
