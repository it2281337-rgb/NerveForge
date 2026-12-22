// Rebuild the five 1.21.1 structure templates, their optional pool additions and the shared loot table.
// node tools/villageClinics.cjs --write     (omit --write for byte comparison and NBT validation)
const fs=require('node:fs'),zlib=require('node:zlib'),assert=require('node:assert/strict');
function read(file){
    const data=zlib.gunzipSync(fs.readFileSync(file));
    let i=0;
    const byte=()=>data[i++],int=()=>{i+=4;return data.readInt32BE(i-4)};
    function text(){const n=data.readUInt16BE(i);i+=2;return data.toString('utf8',i,i+=n)}
    function get(t){
        switch(t){
            case 1:return byte();
            case 3:return int();
            case 4:i+=8;return data.readBigInt64BE(i-8);
            case 6:i+=8;return data.readDoubleBE(i-8);
            case 8:return text();
            case 9:{const type=byte();return Array.from({length:int()},()=>get(type))}
            case 10:{const obj={};for(let id;(id=byte());)obj[text()]=get(id);return obj}
            default:throw Error('NBT '+t)
        }
    }
    assert.equal(byte(),10);text();
    const result=get(10);assert.equal(i,data.length);return result;
}
const root=require('node:path').resolve(__dirname,'../src/main/resources/data/sandevistan');
const path=require('node:path');
function output(name,bytes){
    const file=path.join(root,name);
    if(process.argv.includes('--write')){
        fs.mkdirSync(path.dirname(file),{recursive:true});
        fs.writeFileSync(file,bytes);
    }
    assert.ok(fs.readFileSync(file).equals(bytes),name+' is stale');
    return file;
}
function json(name,data){output(name+'.json',Buffer.from(JSON.stringify(data,null,2)+'\n'))}

// Only types used by the templates. All strings and names here are ASCII.
function serialize(structure){
    const pieces=[];
    const byte=n=>pieces.push(Buffer.from([n]));
    function int(n){const b=Buffer.alloc(4);b.writeInt32BE(n);pieces.push(b)}
    function text(s){const b=Buffer.from(s);byte(b.length>>8);byte(b.length);pieces.push(b)}
    const tag=x=>typeof x==='number'?3:typeof x==='string'?8:Array.isArray(x)?9:10;
    function put(x){
        switch(tag(x)){
            case 3:return int(x);
            case 8:return text(x);
            case 9:byte(x.length?tag(x[0]):10);int(x.length);for(const v of x)put(v);break;
            case 10:for(const [k,v] of Object.entries(x)){byte(tag(v));text(k);put(v)}byte(0);
        }
    }
    byte(10);text('');put(structure);
    return zlib.gzipSync(Buffer.concat(pieces),{level:9});
}

const themes={
    plains:['oak','white_terracotta','cobblestone','dark_oak','gable'],
    taiga:['spruce','spruce_planks','mossy_cobblestone','spruce','steep'],
    snowy:['spruce','snow_block','stone_bricks','dark_oak','steep'],
    savanna:['acacia','orange_terracotta','terracotta','acacia','canopy'],
    desert:['birch','smooth_sandstone','cut_sandstone','birch','flat']
};
const loot='sandevistan:chests/clinic';
function clinic(style,[wood,wall,base,roof,shape]){
    const cell=new Map(),palette=[],states=new Map();
    function block(x,y,z,id,Properties,nbt){
        const p={Name:id.includes(':')?id:'minecraft:'+id};
        if(Properties)p.Properties=Properties;
        const key=JSON.stringify(p);
        if(!states.has(key))states.set(key,palette.push(p)-1);
        const b={pos:[x,y,z],state:states.get(key)};
        if(nbt)b.nbt=nbt;
        cell.set(b.pos.join(),b);
    }
    function joint(z,orientation,name,pool,joint,final_state){
        block(4,0,z,'jigsaw',{orientation},{name:'minecraft:'+name,target:'minecraft:'+name,
            id:'minecraft:jigsaw',pool:'minecraft:village/'+style+'/'+pool,joint,final_state,
            selection_priority:0,placement_priority:0});
    }
    const floor=wood+'_planks';
    joint(0,'north_up','building_entrance','streets','aligned','minecraft:'+wood+'_stairs[facing=south]');
    const column=style==='desert'?'chiseled_sandstone':'stripped_'+wood+'_log';
    for(let x=0;x<=8;x++)for(let z=1;z<=8;z++){
        const side=x===0||x===8,end=z===1||z===8;
        block(x,0,z,side||end?base:floor);
        for(let y=1;y<=4;y++){
            const pane=y>=2&&y<=3&&(side&&[3,4,6].includes(z)||end&&[2,6].includes(x));
            block(x,y,z,side&&end?column:pane?'cyan_stained_glass':
                side||end?(y===1?base:y===4?floor:wall):'air');
        }
        // A flat, sealed ceiling prevents rain or snow in the treatment area.
        block(x,5,z,shape==='flat'?'smooth_sandstone':floor);
    }
    joint(5,'up_north','bottom','villagers','rollable','minecraft:'+floor);
    for(let y=1;y<=2;y++)block(4,y,1,wood+'_door',{facing:'south',half:y===1?'lower':'upper',hinge:'left'});
    for(const x of [3,5]){
        block(x,1,0,base);
        for(let y=1;y<=4;y++)block(x,y,1,'polished_deepslate');
        block(x,2,0,'lantern');
    }
    for(let x=2;x<=6;x++)block(x,3,0,'polished_deepslate_slab',{type:'top'});
    for(let y=3;y<=5;y++)for(let x=3;x<=5;x++)block(x,y,1,x===4||y===4?'sea_lantern':'cyan_concrete');

    if(shape==='flat'){
        for(let x=0;x<=8;x++)for(let z=1;z<=8;z++){
            if(x===0||x===8||z===1||z===8)block(x,6,z,(x%4===0&&z%7===1)?'cut_sandstone':'smooth_sandstone_slab');
        }
    }else if(shape==='canopy'){
        for(let x=0;x<=8;x++)for(let z=0;z<=8;z++){
            block(x,6,z,(x===0||x===8||z===0||z===8)?'acacia_slab':'acacia_planks');
            if(x>1&&x<7&&z>1&&z<7)block(x,7,z,'acacia_slab');
        }
    }else{
        for(let x=0;x<=8;x++)for(let z=0;z<=8;z++){
            const rise=Math.min(x,8-x);
            const h=6+(shape==='steep'?rise:Math.floor(rise/2));
            if(z>0)for(let y=6;y<h;y++)block(x,y,z,z===1||z===8?wall:'air');
            if(shape==='steep'&&x!==4)block(x,h,z,roof+'_stairs',{facing:x<4?'east':'west'});
            else block(x,h,z,rise%2===0?roof+'_slab':roof+'_planks');
            if(style==='snowy'&&x===4)block(x,h,z,'snow_block');
        }
    }

    // One resident bed, a separate treatment couch and a clear aisle to all workstations.
    for(const [z,part] of [[6,'foot'],[7,'head']])block(1,1,z,'cyan_bed',{facing:'south',part},{id:'minecraft:bed'});
    for(const [z,part] of [[5,'foot'],[4,'head']])block(2,1,z,'sandevistan:medical_couch',{facing:'north',part});
    block(7,1,3,'sandevistan:medical_terminal',{facing:'west'});
    block(7,1,5,'sandevistan:upgrade_station',{facing:'west'});
    block(7,1,6,'chest',{facing:'west',type:'single'},{id:'minecraft:chest',LootTable:loot});
    block(1,1,2,'light_blue_stained_glass');
    block(1,2,2,'light_blue_stained_glass');
    block(2,1,2,'polished_deepslate');
    const sample={plains:'potted_oxeye_daisy',taiga:'potted_fern',snowy:'potted_spruce_sapling',
        desert:'potted_cactus',savanna:'potted_acacia_sapling'};
    block(2,2,2,sample[style]);
    // Distinct local practices, leaving the central aisle and workstation approaches unobstructed.
    if(style==='plains'){
        for(let z=3;z<=5;z++)block(1,3,z,'oak_slab',{type:'top'});
        block(1,4,4,'potted_lily_of_the_valley');
        block(1,4,5,'potted_poppy');
        for(const x of [1,7])block(x,1,0,'oak_leaves',{persistent:'true'});
    }else if(style==='taiga'){
        for(let y=1;y<=10;y++)block(6,y,7,y%3===0?'mossy_cobblestone':'cobblestone');
        block(6,11,7,'stone_brick_slab');
        block(6,1,7,'shroomlight');block(6,2,7,'iron_bars');
        for(let z=3;z<=5;z++)block(1,4,z,'stripped_spruce_log',{axis:'z'});
    }else if(style==='snowy'){
        for(let z=3;z<=5;z++){
            block(1,1,z,'packed_ice');block(1,2,z,'white_carpet');
            block(1,3,z,'light_blue_stained_glass');
        }
        for(const x of [1,7])for(let y=1;y<=3;y++)block(x,y,0,y===3?'snow_block':'blue_stained_glass');
    }else if(style==='desert'){
        for(const x of [1,7])for(const z of [2,7]){
            block(x,6,z,'chiseled_sandstone');block(x,7,z,'smooth_sandstone_slab');
        }
        for(let z=3;z<=5;z++){
            block(1,1,z,'cut_sandstone');
            block(1,2,z,z===4?'potted_dead_bush':'flower_pot');
        }
        for(let x=3;x<=5;x++)block(x,5,4,'cyan_stained_glass');
    }else{
        for(const x of [0,8])for(let y=1;y<=5;y++)block(x,y,0,'acacia_fence');
        for(let x=1;x<=7;x++)block(x,5,0,x%2?'orange_wool':'white_wool');
        for(let z=3;z<=5;z++)block(1,3,z,'acacia_trapdoor',{half:'top'});
        block(1,4,4,'lantern');
    }
    block(3,1,7,'bookshelf');
    block(4,1,7,'polished_deepslate');
    block(5,1,7,'bookshelf');
    block(4,2,7,'cyan_stained_glass');
    block(4,3,7,'lightning_rod',{facing:'down'});
    block(4,4,7,'polished_deepslate');
    block(4,3,8,'sea_lantern');
    for(let x=1;x<=7;x++)for(const z of [3,6])block(x,5,z,x===2||x===6?'sea_lantern':'polished_deepslate');
    for(const z of [2,3,4,5,6,7])block(5,1,z,'cyan_carpet');
    const order=b=>b.nbt?2:/(door|carpet|hook|lantern|couch|pot)$/.test(palette[b.state].Name)?1:0;
    const blocks=[...cell.values()].sort((a,b)=>order(a)-order(b)||a.pos[1]-b.pos[1]);
    return {DataVersion:3955,size:[9,1+Math.max(...blocks.map(b=>b.pos[1])),9],palette,blocks,entities:[]};
}

for(const [style,theme] of Object.entries(themes)){
    const id='village/'+style+'/clinic';
    const model=clinic(style,theme);
    const file=output('structure/'+id+'.nbt',serialize(model));
    const {size,palette,blocks}=read(file);
    const positions=new Map();
    for(const b of blocks){
        assert.ok(!positions.has(b.pos.join())&&palette[b.state]&&b.pos.every((v,i)=>v>=0&&v<size[i]));
        positions.set(b.pos.join(),b);
    }
    const at=(x,y,z)=>palette[positions.get([x,y,z].join()).state];
    assert.equal(at(4,0,0).Properties.orientation,'north_up');
    assert.equal(positions.get('4,0,0').nbt.name,'minecraft:building_entrance');
    assert.equal(positions.get('4,0,5').nbt.pool,'minecraft:village/'+style+'/villagers');
    for(let z=2;z<=6;z++)for(let y=1;y<=2;y++)assert.equal(at(4,y,z).Name,'minecraft:air');
    for(const [z,part] of [[5,'foot'],[4,'head']]){
        assert.equal(at(2,1,z).Name,'sandevistan:medical_couch');
        assert.deepEqual(at(2,1,z).Properties,{facing:'north',part});
    }
    for(const [z,name] of [[3,'medical_terminal'],[5,'upgrade_station']]){
        assert.equal(at(7,1,z).Name,'sandevistan:'+name);
        assert.equal(at(6,1,z).Name,'minecraft:air');
    }
    assert.equal(at(7,1,6).Name,'minecraft:chest');
    assert.equal(positions.get('7,1,6').nbt.id,'minecraft:chest');
    assert.ok(!palette.some(b=>['minecraft:barrel','minecraft:water_cauldron','minecraft:cauldron'].includes(b.Name)));
    assert.equal(positions.get('7,1,6').nbt.LootTable,loot);
    json('worldgen/template_pool/'+id+'s',{name:'sandevistan:'+id+'s',fallback:'minecraft:empty',
        elements:[{weight:3,element:{element_type:'minecraft:single_pool_element',
            location:'sandevistan:'+id,processors:'minecraft:empty',projection:'rigid'}}]});
    console.log(style,blocks.length,'blocks',size.join('x'),'OK');
}

function item(name,weight,max=1){
    const entry={type:'minecraft:item',name,weight};
    if(max>1)entry.functions=[{function:'minecraft:set_count',count:{type:'minecraft:uniform',min:1,max}}];
    return entry;
}
json('loot_table/chests/clinic',{type:'minecraft:chest',pools:[
    {rolls:{type:'minecraft:uniform',min:2,max:4},entries:[
        item('minecraft:copper_ingot',4,3),item('minecraft:redstone',4,3),
        item('minecraft:iron_ingot',4,2),item('minecraft:honey_bottle',4),
        item('minecraft:paper',6,3),item('minecraft:golden_carrot',2),item('minecraft:glass_bottle',3,2)
    ]},
    {rolls:1,entries:[
        item('sandevistan:circuit',10),item('sandevistan:coolant',9),
        item('sandevistan:servo',4),item('sandevistan:alloy',2),item('sandevistan:blueprint',1)
    ]}
]});
