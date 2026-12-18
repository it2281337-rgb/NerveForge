// From the mod directory run node tools/verifyCouch.cjs
const fs=require('node:fs'),assert=require('node:assert/strict');
const root=__dirname+'/../src/main/resources/assets/sandevistan/';
const read=f=>JSON.parse(fs.readFileSync(root+f+'.json'));
const atlas=fs.readFileSync(root+'textures/block/medical_couch.png');
assert.equal(atlas.readUInt32BE(16),64);
assert.equal(atlas.readUInt32BE(20),64);
const parts=['head','foot'];
const blocks=parts.map(part=>read('models/block/medical_couch_'+part));
const item=read('models/item/medical_couch');
const states=read('blockstates/medical_couch').variants;
const combined=blocks.flatMap((model,i)=>model.elements.map(e=>{
    const shift=([x,y,z])=>[x,y,z+(i?8:-8)];
    return {...e,from:shift(e.from),to:shift(e.to)};
}));
assert.deepEqual(item.elements,combined,'item must match joined halves');
const axes={west:[0,-1],east:[0,1],down:[1,-1],up:[1,1],north:[2,-1],south:[2,1]};
for(const model of [...blocks,item]){
    assert.equal(model.textures.skin,'sandevistan:block/medical_couch');
    for(const e of model.elements){
        assert(e.from.every((p,i)=>p<e.to[i]));
        if(model!==item){
            assert(e.from.every(x=>x>=0)&&e.to.every(x=>x<=16));
            assert(e.from[0]>0&&e.to[0]<16);
            assert(model===blocks[0]?e.from[2]>0:e.to[2]<16);
        }
        for(const face of Object.values(e.faces)){
            assert.equal(face.texture,'#skin');
            const [u,v,U,V]=face.uv;
            assert(0<=u&&u<U&&U<=16&&0<=v&&v<V&&V<=16,'bad UV range');
            assert(U<=(Math.floor(u/4)+1)*4&&V<=(Math.floor(v/4)+1)*4,'atlas bleed');
        }
    }
}
// Test all projected cells for each principal direction. Along every ray the
// closed mesh must strictly alternate entry/exit. Includes the middle seam.
for(let axis=0;axis<3;axis++){
    const u=(axis+1)%3,v=(axis+2)%3;
    const faces=[];
    for(const e of combined)for(const d of Object.keys(e.faces)){
        const [a,sign]=axes[d];
        if(a===axis)faces.push({sign,p:sign>0?e.to[a]:e.from[a],from:e.from,to:e.to});
    }
    const grid=i=>[...new Set(faces.flatMap(f=>[f.from[i],f.to[i]]))].sort((a,b)=>a-b);
    const xs=grid(u),ys=grid(v);
    for(let i=1;i<xs.length;i++)for(let j=1;j<ys.length;j++){
        const x=(xs[i-1]+xs[i])/2,y=(ys[j-1]+ys[j])/2;
        const hits=faces.filter(f=>x>f.from[u]&&x<f.to[u]&&y>f.from[v]&&y<f.to[v]).sort((a,b)=>a.p-b.p);
        assert.equal(hits.length%2,0,'open surface');
        for(let k=0;k<hits.length;k++){
            assert.equal(hits[k].sign,k%2?1:-1,'incorrect winding');
            if(k)assert(hits[k].p-hits[k-1].p>.01,'coincident surfaces');
        }
    }
}
for(const [i,d] of ['north','east','south','west'].entries())for(const part of parts){
    const variant=states['facing='+d+',part='+part];
    assert.equal(variant.y,90*i);
    assert.equal(variant.model,'sandevistan:block/medical_couch_'+part);
}
console.log('PASS: closed couch mesh on XYZ, UV, block clearance, four rotations and inventory');
