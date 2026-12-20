const fs=require('fs'),path=require('path'),exec=require('child_process').execFileSync;
const res=path.resolve(__dirname,'../src/main/resources'),asset=res+'/assets/sandevistan/',data=res+'/data/sandevistan/';
function save(file,obj){fs.mkdirSync(path.dirname(file),{recursive:true});fs.writeFileSync(file,JSON.stringify(obj,null,2)+'\n')}
const mod=id=>'sandevistan:'+id;
const terminal='medical_terminal',station='upgrade_station';
for(const id of [terminal,station]){
 const model=mod('block/'+id);
 save(asset+'models/item/'+id+'.json',{parent:model});
 save(asset+'blockstates/'+id+'.json',{variants:Object.fromEntries(['north','east','south','west'].map((f,i)=>['facing='+f,{model,y:90*i}]))});
 save(data+'loot_table/blocks/'+id+'.json',{type:'minecraft:block',pools:[{rolls:1,entries:[{type:'minecraft:item',name:mod(id)}],conditions:[{condition:'minecraft:survives_explosion'}]}]})
}
function recipe(id,pattern,keys,count){
 const key=Object.fromEntries(Object.entries(keys).map(([k,item])=>[k,{item:item.includes(':')?item:'minecraft:'+item}]));
 save(data+'recipe/'+id+'.json',{type:'minecraft:crafting_shaped',category:'misc',pattern,key,result:{id:mod(id),count}});
 const adv=JSON.parse(fs.readFileSync(data+'advancement/recipes/implant.json'));
 adv.criteria.material.conditions.items[0].items=Object.values(key)[0].item;
 adv.criteria.known.conditions.recipe=mod(id);adv.rewards.recipes=[mod(id)];
 save(data+'advancement/recipes/'+id+'.json',adv)
}
recipe('alloy',['ICI','GQG'],{I:'iron_ingot',C:'copper_ingot',G:'gold_nugget',Q:'quartz'},2);
recipe(terminal,['GLG','ACA','IRI'],{C:mod('circuit'),A:mod('alloy'),G:'glass_pane',L:'sea_lantern',I:'iron_ingot',R:'redstone'},1);
recipe(station,['APA','SCS','IBI'],{P:mod('processor'),A:mod('alloy'),S:mod('servo'),C:'crafting_table',B:'blast_furnace',I:'iron_ingot'},1);
const ru={},en={};
function t(key,a,b){ru[key]=a;en[key]=b}
function rp(key,a,b){t('rp.'+key,a,b)}
function item(name,a,b,d,e,u,v){
 const k=(name===terminal||name===station?'block.':'item.')+'sandevistan.'+name;
 t(k,a,b);t(k+'.desc',d,e);t(k+'.use',u,v)
}
t('block.sandevistan.medical_couch.use','Рабочее место рипера','Ripperdoc job site');
item(terminal,'Медицинский терминал','Medical terminal','Показывает нагрузку, стресс и отказы.','Displays load, stress and faults.','ПКМ • Диагностика имплантов.','Use • Implant diagnostics.');
item(station,'Станция улучшения','Upgrade station','Калибровка • Модификации • Чипы','Calibration • Mods • Chips','ПКМ с имплантом в основной руке.','Use with an implant in your main hand.');
item('alloy','Биосовместимый сплав','Biocompatible alloy','Изоляция интерфейсов имплантов.','Insulates implant interfaces.','Материал для станции и услуг рипера.','Used at the upgrade station and ripperdoc.');
item('blueprint','Чертёж нейроинтерфейса','Neural interface blueprint','Нужен для ранга II или буфера.','Required for tier II or a buffer.','Одно применение • Клиники и мастера.','Single use • Clinics and master trades.');
t('entity.minecraft.villager.sandevistan.ripperdoc','Рипер','Ripperdoc');
t('entity.minecraft.villager.sandevistan:ripperdoc','Рипер','Ripperdoc');
t('entity.minecraft.villager.ripperdoc','Рипер','Ripperdoc');
for(const [id,a,b] of [['work','Рипер настраивает терминал','Ripperdoc calibrates terminal'],['scan','Завершено сканирование','Scan completes'],['forge','Станция сваривает контакты','Station welds contacts']])t('subtitles.sandevistan.ripper_'+id,a,b);
for(const [k,a,b] of [
 ['title0','ДИАГНОСТИКА','DIAGNOSTICS'],['title1','СТАНЦИЯ УЛУЧШЕНИЯ','UPGRADE STATION'],['title2','РИПЕР','RIPPERDOC'],
 ['load','НАГРУЗКА  %s / %s','LOAD  %s / %s'],['stress','СТРЕСС  %s%%','STRESS  %s%%'],['hand','Возьмите имплант в руку','Hold an implant'],
 ['empty','Импланты не установлены','No implants installed'],['stats','Ранг %s/2  •  Мод %s','Tier %s/2  •  Mod %s'],
 ['help','Слева установленное оборудование. Красным отмечен отказ и время до восстановления. Обновите показания кнопкой ниже. Для услуг нажмите Shift + ПКМ по риперу.','Installed hardware appears on the left. Faults show in red with recovery time. Refresh the readings below. Sneak and use a ripperdoc for services.'],
 ['wait','Терапия %s с • Возврат %s очк.','Therapy %s s • Refund %s pts'],['apply','Применить','Apply'],['busy','Ожидание','Waiting'],
 ['passive','Ранг %s • восстановление +%s%%','Tier %s • recovery +%s%%'],
 ['calibratePassive','+6%% к восстановлению за ранг. Ранг II требует чертёж.','+6%% recovery per tier. Tier II consumes a blueprint.'],
 ['passive1','Фильтр • восстановление +10%%','Filter • recovery +10%%'],
 ['passive3','Гибрид • ёмкость +3, восстановление +14%%','Hybrid • capacity +3, recovery +14%%'],
 ['quality','Ранг %s • стресс от модуля −%s%%','Tier %s • module stress −%s%%'],
 ['mod1','Мод 1 • фильтр, стресс −20%%','Mod 1 • filter, stress −20%%'],['mod2','Мод 2 • буфер, ёмкость +3','Mod 2 • buffer, capacity +3'],
 ['mod3','Мод 3 • гибрид, ёмкость +3 и стресс −28%%','Mod 3 • hybrid, capacity +3 and stress −28%%'],
 ['result10','Мониторинг • данные в реальном времени','Monitoring • live data'],['result11','Необратимо! Нажмите ещё раз.','Irreversible! Press again.'],['result0','Проверьте цену и подтвердите.','Check price before confirming.'],['result1','Операция выполнена','Operation complete'],
 ['result2','Показания обновлены','Readings updated'],['result3','Недоступно','Unavailable'],['result4','Нужен имплант в основной руке','Hold a single implant'],
 ['result5','Уже установлено или макс. ранг','Already installed or max tier'],['result6','Нет стресса или идёт откат','No stress or therapy recharging'],
 ['result7','Нет навыков или система занята','No skills or systems busy'],['result8','Нужен эксперт и имплант без гибрида','Expert and non-hybrid implant required'],
 ['result9','Не хватает обычных материалов','Missing plain materials']])rp(k,a,b);
for(const [k,a,b,d,e] of [
 ['0.0','Обновить показания','Refresh readings','',''],
 ['1.0','Калибровка','Calibrate','−12%% стресса от импланта за ранг. Ранг II требует чертёж.','−12%% stress from this implant per tier. Tier II consumes a blueprint.'],
 ['1.1','Мод 1 • Фильтр','Mod 1 • Filter','−20%% стресса от импланта. Заменяет прежний мод.','−20%% stress from this implant. Replaces current mod.'],
 ['1.2','Мод 2 • Буфер','Mod 2 • Buffer','+3 к толерантности при установке. Заменяет мод, расходует чертёж.','+3 tolerance while equipped. Replaces current mod. Uses one blueprint.'],
 ['1.3','Разобрать','Recycle','Безвозвратно уничтожает имплант в руке и все моды. Выход — 1 слиток меди.','Permanently destroys the held implant and all upgrades. Yields one copper ingot.'],
 ['1.4','Собрать чип','Fabricate chip','Выберите программу стрелками. Чип поступит в инвентарь.','Use the arrows to select a program. Output goes to your inventory.'],
 ['2.0','Диагностика','Diagnosis','30 с мониторинга стресса и сбоев.','Live stress and fault monitoring for 30 s.'],
 ['2.1','Нейротерапия','Neural therapy','−45 стресса. Не снимает перегрузку и откаты.','−45 stress. Load and cooldowns persist.'],
 ['2.2','Сброс всех навыков','Reset all skills','Сброс всех веток. Возврат очков указан ниже.','Resets every branch. See refund below.'],
 ['2.3','Мод 3 • Гибрид','Mod 3 • Hybrid','Эксперт. В руке. Заменяет мод. +3 ёмкости, −28%% стресса.','Expert. Hold implant. Replaces mod. +3 capacity, −28%% stress.']]){
 rp(k,a,b);rp(k+'.desc',d,e)
}
for(const [id,parent,icon,a,b,d,e] of [
 ['start',null,'circuit','Первая схема','First circuit','Изготовьте плату или сплав','Craft a circuit or alloy'],
 ['craft','start','implant','Моя первая сборка','First build','Изготовьте имплант','Craft an implant'],
 ['clinic','start',terminal,'Приёмный покой','Check-in','Откройте сундук в новой клинике','Inspect an unopened clinic chest'],
 ['memorial','start','capacity_shard','Архив памяти','Memory archive','Исследуйте сундук мемориала','Inspect a memorial chest'],
 ['upgrade','craft',station,'Тонкая настройка','Fine tuning','Улучшите имплант','Upgrade an implant'],
 ['build','upgrade','apogee','В пределах нормы','Within limits','Установите пять имплантов без перегруза','Fit five implants within tolerance'],
 ['warden','build','eyes','Тихий сектор','Silent sector','Победите хранителя','Defeat a warden'],
 ['wither','build','berserk','Разрыв контура','Circuit breaker','Победите иссушителя','Defeat a wither']]){
 const k='rp.adv.'+id; t(k,a,b);t(k+'.desc',d,e);
 const display={icon:{id:mod(icon)},title:{translate:k},description:{translate:k+'.desc'},frame:id==='build'?'challenge':'task'};
 if(!parent)display.background='minecraft:textures/block/deepslate_tiles.png';
 save(data+'advancement/ripper/'+id+'.json',{parent:parent?mod('ripper/'+parent):undefined,display,criteria:{done:{trigger:'minecraft:impossible'}}})
}
for(const [locale,dict] of [['ru_ru',ru],['en_us',en]]){
 const f=asset+'lang/'+locale+'.json';save(f,{...JSON.parse(fs.readFileSync(f)),...dict})
}
// Transparent vanilla 64x64 villager overlay: surgical visor, shoulder tabs, split sterile coat.
const pixels=Buffer.alloc(64*64*4);
function rect(x,y,w,h,hex){for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)pixels.writeUInt32BE(parseInt(hex+'ff',16),(i+j*64)*4)}
const cloth='c7d6d6',shade='80919f',ink='1d2434',mint='44ffdc',red='eb394b';
rect(0,12,32,3,ink);rect(8,13,8,1,mint);rect(9,12,2,1,'ebffff');rect(16,11,3,5,shade);
rect(0,38,28,18,cloth);rect(0,54,28,2,shade);rect(6,38,8,4,ink);rect(9,41,2,15,shade);
for(let i=0;i<4;i++){rect(6+i,38+i,1,1,shade);rect(13-i,38+i,1,1,shade)}
rect(11,44,3,4,ink);rect(12,45,1,2,mint);rect(20,41,6,2,red);rect(22,39,2,6,red);
rect(44,22,16,6,shade);rect(44,24,16,2,red);rect(44,28,16,2,ink);rect(40,42,16,3,ink);rect(43,43,9,1,mint);
for(const type of ['villager','zombie_villager']){
 const dir=asset+'textures/entity/'+type+'/profession/';fs.mkdirSync(dir,{recursive:true});
 exec('ffmpeg',['-v','error','-y','-f','rawvideo','-pix_fmt','rgba','-s','64x64','-i','pipe:0','-frames:v','1',dir+'ripperdoc.png'],{input:pixels})
}
const cues={};
for(const [id,len] of [['work',.58],['scan',.52],['forge',.74]]){
 const name='ripper_'+id;
 cues[name]={subtitle:'subtitles.sandevistan.'+name,sounds:[]};
 for(let variant=0;variant<2;variant++){
  const file=name+(variant?'_1':'');cues[name].sounds.push(mod(file));
  let seed=327+variant,lp=0;const pcm=Buffer.alloc(Math.round(len*48000)*4);
  for(let i=0;i<pcm.length/4;i++){
   const t=i/48000,u=t/len,osc=f=>Math.sin(6.283185*t*f*(1+.042*variant));
   seed=(Math.imul(seed,1664525)+1013904223)>>>0;lp+=.31*(seed/2147483648-1-lp);
   const env=(at,decay)=>t<at?0:(1-Math.exp((at-t)*400))*Math.exp((at-t)*decay);
   let v=.38*env(.01,30)*(lp+osc(1970)+osc(312));
   if(id==='scan')v+=.21*osc(320+460*u)*Math.sin(Math.PI*u)+.2*env(.29,16)*osc(1320);
   else v+=.16*osc(145+120*u)*env(.04,4)+.44*lp*env(.04,4)+.31*env(.32,18)*(osc(690)+osc(2120));
   if(id==='forge')v+=.6*env(.42,12)*(osc(171-87*u)+lp)+.25*env(.52,22)*osc(950);
   pcm.writeFloatLE(.63*Math.tanh(v)*Math.min(1,(len-t)*24),i*4)
  }
  exec('ffmpeg',['-v','error','-y','-f','f32le','-ar','48000','-ac','1','-i','pipe:0','-c:a','libvorbis','-q:a','6',asset+'sounds/'+file+'.ogg'],{input:pcm})
 }
}
save(asset+'sounds.json',{...JSON.parse(fs.readFileSync(asset+'sounds.json')),...cues});
