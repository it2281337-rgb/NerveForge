const fs=require('fs'),{execFileSync:exec}=require('child_process'),assert=require('assert');
const {brands,sites,save,json,assets,ns,rolls,item}=require('./corporations.cjs');
const mobs=['cyberpsycho','corporate_soldier','combat_drone','hostile_netrunner'];
const titles=['Arasaka','Militech','Biotechnica','Zetatech','Kiroshi','NetWatch'];
const read=p=>JSON.parse(fs.readFileSync(p,'utf8'));
const model=(name,folder='item')=>assets+'models/'+folder+'/'+name+'.json';
const langs=['ru_ru','en_us'].map(i=>read(assets+'lang/'+i+'.json'));
function t(key,ru,en){langs[0][key]=ru;langs[1][key]=en}
function c(key,ru,en){t('corp.'+key,ru,en)}
const kits=[
 ['Буфер памяти','RAM bank','Дека • +20% к восстановлению RAM','Deck • +20% RAM regeneration'],
 ['Боевой привод','Strike actuator','Руки • +25% прямого урона по охране и киберпсихам','Arms • +25% direct damage against guards and cyberpsychos'],
 ['Биокапсула','Biocapsule','Кровь • +1 здоровья каждые 5 с при здоровье ниже 50%','Blood • heal 1 HP every 5 s below half health'],
 ['Векторная турбина','Vector turbine','Ноги • Скорость I при спринте','Legs • Speed I while sprinting'],
 ['Призма','Prism','Оптика • +8 блоков к сканированию','Eyes • +8 blocks scan range'],
 ['Барьер','Barrier','Нервы • сбой от нетраннера длится 1 с','Nerves • reduce hostile upload disruption to 1 s']
];
for(const [i,name] of brands.entries()){
 const [ru,en,a,b]=kits[i];c('brand'+i,titles[i],titles[i]);c('bonus'+i,a,b);
 t('item.sandevistan.'+name+'_core',titles[i]+' • '+ru,titles[i]+' • '+en);
 t('item.sandevistan.'+name+'_plan','Чертёж • '+titles[i],titles[i]+' • Schematic');
}
for(const name of [...brands.flatMap(b=>[b+'_core',b+'_plan']),'security_core']){
 const path=model(name,name==='security_core'?'block':'item'),m=read(path);
 delete m.format_version;
 for(const e of m.elements){assert(Math.min(...e.from)>=0 && Math.max(...e.to)<=16);if(e.rotation?.angle===0)delete e.rotation}
 if(name!=='security_core')m.parent='minecraft:block/block';
 save(path,m);
}
save(assets+'blockstates/security_core.json',{variants:{'':{model:ns+'block/security_core'}}});
save(model('security_core'),{parent:ns+'block/security_core'});
t('block.sandevistan.security_core','Узел охраны','Security core');
const sound=read(assets+'sounds.json');
const names=[['Киберпсих','Cyberpsycho'],['Корпоративный солдат','Corporate soldier'],['Боевой дрон','Combat drone'],['Вражеский нетраннер','Hostile netrunner']];
for(const [index,name] of mobs.entries()){
 const bb=read('blockbench/'+name+'.bbmodel'),rig={};
 assert.equal(bb.meta.model_format,'free');
 for(const g of bb.groups){
  const [x,y,z]=g.origin;
  const boxes=bb.outliner.find(a=>a.uuid===g.uuid).children.map(uuid=>{
   const e=bb.elements.find(e=>e.uuid===uuid),[a,b,d]=e.from,[u,v,w]=e.to,[s,t]=e.faces.north.uv;
   return [a-x,y-v,d-z,u-a,v-b,w-d,s-(w-d),t-(w-d),e.name.startsWith("LED_")?1:0].map(n=>Math.round(n*100)/100);
  });
  rig[g.name]={pivot:[x-8,24-y,z-8],boxes};
 }
 save(assets+'rig/'+name+'.json',rig);
 const png=Buffer.from(bb.textures[0].source.split(',')[1],'base64');
 exec('ffmpeg',['-loglevel','error','-y','-i','pipe:0','-vf','scale=256:256:flags=neighbor','-threads','1',assets+'textures/entity/'+name+'.png'],{input:png});
 const [ru,en]=names[index];t('entity.sandevistan.'+name,ru,en);
 t('item.sandevistan.'+name+'_spawn_egg','Яйцо призыва • '+ru,en+' Spawn Egg');
 save(model(name+'_spawn_egg'),{parent:'minecraft:item/template_spawn_egg'});
 json('loot_table/entities/'+name,{type:'minecraft:entity',pools:[rolls([item('redstone',2,1,2),item('copper_ingot'),item(ns+'circuit')]),rolls([item(ns+brands[[1,1,4,0][index]]+'_core')],1,.22)]});
}
const ruSites=['Заброшенная лаборатория','Бункер Militech','Серверный комплекс Arasaka','Лаборатория Biotechnica','Тайник нетраннера','Технологическая мастерская','Станция NetWatch'];
sites.forEach(([n],i)=>c('site'+i,ruSites[i],n.split('_').join(' ')));
for(const [i,n] of brands.entries()){
 const unlock=read('src/main/resources/data/sandevistan/advancement/recipes/circuit.json');
 unlock.criteria.material.conditions.items[0].items=ns+n+'_plan';
 unlock.criteria.known.conditions.recipe=ns+n+'_core';
 unlock.rewards.recipes=[ns+n+'_core'];
 json('advancement/recipes/'+n+'_core',unlock);
 const ing=['ender_pearl','iron_block','glistering_melon_slice','rabbit_foot','amethyst_shard','obsidian'][i];
 json('recipe/'+n+'_core',{type:'minecraft:crafting_shapeless',category:'misc',ingredients:[ns+n+'_plan',ns+'circuit',ns+'alloy','minecraft:'+ing].map(item=>({item})),result:{id:ns+n+'_core',count:2}});
}
for(const [i,id] of ['discover','decrypt','bounty'].entries()){
 const key='corp.adv.'+id;
 c('adv.'+id,['Посторонним вход воспрещён','Фирменная сборка','Заказ выполнен'][i],['Restricted area','Factory spec','Contract settled'][i]);
 c('adv.'+id+'.desc',['Найдите активный узел охраны','Установите корпоративный модуль в имплант','Получите награду за контракт'][i],['Discover a live security core','Fit a corporate module to an implant','Collect a contract reward'][i]);
 json('advancement/corp/'+id,{parent:i===0?'minecraft:adventure/root':ns+'corp/discover',display:{icon:{id:ns+['security_core','kiroshi_core','netwatch_plan'][i]},title:{translate:key},description:{translate:key+'.desc'},frame:i===2?'goal':'task',show_toast:true,announce_to_chat:false,hidden:false},criteria:{done:{trigger:'minecraft:impossible'}}});
}
const txt={
 egg:['ПКМ • Призвать противника','Use • Spawn an enemy'],
 inert:['Без связи вне сгенерированного объекта','Offline outside generated facilities'],
 role0:['Рывок, усиление или ярость','Dash, power strike or rage'],
 role1:['Стрелок или командир отряда','Marksman or squad leader'],
 role2:['Патруль • Уязвим к скачку напряжения','Patrol • Vulnerable to Surge'],
 role3:['Прервите взлом уроном или укрытием','Stop uploads with damage or cover'],
 read:['ПКМ • Изучить навсегда','Use • Learn permanently'],
 fit:['ПКМ • Нужен чертёж и имплант во второй руке','Use • Learn schematic and hold implant in offhand'],
 known:['Уже изучено или установлено','Already learned or fitted'],need:['Сначала изучите чертёж производителя','Learn the manufacturer schematic first'],
 wrong:['Возьмите совместимый имплант во вторую руку','Hold a compatible implant in your offhand'],
 learned:['Изучена технология %s','Learned %s technology'],modded:['Установлен модуль %s','Fitted %s module'],
 manual:['ПКМ • Статус. Shift + ПКМ • Отключить','Use • Status. Sneak + use • Disable'],
 board:['Shift + ПКМ пустой рукой • Контракты','Sneak + use with empty hand • Contracts'],
 paid:['Контракт выполнен • %s изумрудов и модуль','Contract paid • %s emeralds and a module'],
 job1:['Контракт • Найдите активный узел охраны','Contract • Discover an active security core'],
 job2:['Контракт • Отключите охрану объекта','Contract • Disable facility security'],
 job3:['Контракт • Устраните бойца охраны','Contract • Kill a facility guard'],
 job4:['Контракт • Устраните киберпсиха','Contract • Eliminate a cyberpsycho'],
 return:['Цель выполнена • Shift + ПКМ по риперу → Контракты','Objective complete • Sneak + use ripperdoc → Contracts'],
 offline:['Охрана отключена','Security offline'],hold:['Не вставайте и оставайтесь у узла %s с','Stay crouched at the core for %s s'],
 progress:['Отключение охраны • %s%%','Disabling protection • %s%%'],busy:['Узел занят','Terminal busy'],
 info:['%s • Тревога %s/3 • Shift + ПКМ для отключения','%s • Alert %s/3 • Sneak + use to disable'],
 alarm:['Тревога %s/3 • Вы отмечены','Alert %s/3 • You are marked'],
 warn0:['Киберпсих • Отойдите!','Cyberpsycho • Fall back!'],warn1:['Солдат • В укрытие!','Soldier • Take cover!'],
 warn2:['Дрон захватил цель • В укрытие!','Drone locked on • Take cover!'],
 warn3:['Взлом! Скройтесь или нанесите 3 урона','Upload! Break sight or deal 3 damage'],
 breach:['Взлом • Помехи в кибердеке','Breach • Deck disrupted'],ice:['Самолёд • Взлом отражён','Self-ICE • Upload blocked']
};
for(const [key,pair] of Object.entries(txt))c(key,...pair);
for(const [index,id] of [...mobs,'alarm','override','contract'].entries()){
 const key='corp.sound.'+id;
 c('sound.'+id,index<4?names[index][0]+' готовит атаку':['Тревога','Охрана отключается','Контракт обновлён'][index-4],index<4?names[index][1]+' prepares attack':['Alarm','Security shutting down','Contract updated'][index-4]);
 const sounds=[];
 for(let v=0;v<2;v++){
  const out=id+'_'+v;sounds.push(ns+out);
  const dur=[.78,.57,.45,1.3,1,.75,.49][index],rate=44100,len=dur*rate|0,pcm=Buffer.alloc(len*2);
  let seed=index*13+1+v,phase=0,hum=0,low=0;
  for(let i=0;i<len;i++){
   let t=i/rate,x=i/len;
   let f=[62+110*(1-x)**3,124+330*Math.exp(-t*18),440+620*x,136+740*x*x,333+116*Math.sign(Math.sin(t*18)),680*(1-x)+51,330*[1,1.5,2][Math.floor(x*3)]][index]*(1+.035*v);
   let gate=.45+.55*Math.pow(Math.sin(Math.PI*t*[7,10,26,6,3,7,3][index]),2);
   phase+=Math.PI*2*f/rate;hum+=Math.PI*f/rate;
   seed=(Math.imul(seed,1664525)+1013904223)>>>0;let noise=seed/2147483648-1;low+=.1*(noise-low);
   let attack=Math.min(1,t*160),release=Math.min(1,(dur-t)*6),env=attack*release*(1-x*.45);
   let value=(Math.sin(phase+.8*Math.sin(phase*2.013))*.24+Math.sin(hum)*.18+Math.sin(phase*3.01)*.07)*gate;
   value+=(noise*.32*Math.exp(-t*48)+low*(index<2?.92:.27))*gate;
   pcm.writeInt16LE(Math.round(29600*value*env),2*i);
  }
  exec('ffmpeg',['-loglevel','error','-y','-f','s16le','-ar','44100','-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','5',assets+'sounds/'+out+'.ogg'],{input:pcm});
 }
 sound[id]={subtitle:key,sounds};
}
save(assets+'sounds.json',sound);langs.forEach((v,i)=>save(assets+'lang/'+['ru_ru','en_us'][i]+'.json',v));
