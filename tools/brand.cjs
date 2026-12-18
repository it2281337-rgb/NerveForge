const fs=require('fs'),z=require('zlib');
const n=128,row=4*n+1,b=Buffer.alloc(row*n);
function pixel(x,y,c){if(x>=0&&x<n&&y>=0&&y<n)b.writeUInt32BE(c,y*row+x*4+1)}
function rect(x,y,w,h,c){for(let i=0;i<w;i++)for(let j=0;j<h;j++)pixel(x+i,y+j,c)}
function trace(points,c,t=3){
 for(let i=1;i<points.length;i++){
   let [x,y]=points[i-1],[u,v]=points[i],d=Math.max(Math.abs(u-x),Math.abs(v-y));
   for(let j=0;j<=d;j++)rect(Math.round(x+(u-x)*j/d)-t,Math.round(y+(v-y)*j/d)-t,t*2,t*2,c);
 }
}
const teal=0x5dffdaff,coral=0xff4a66ff,ink=0x081521ff;
rect(0,0,n,n,ink);
for(let i=4;i<128;i+=8)for(let j=4;j<128;j+=8)rect(i,j,1,1,0x275360ff);
trace([[9,36],[9,9],[39,9]],coral,2);trace([[119,92],[119,119],[89,119]],teal,2);
trace([[17,96],[28,85],[28,38],[42,38],[70,86],[78,86],[78,35],[101,35],[112,24]],teal,6);
trace([[53,21],[59,21],[69,40]],coral,3);
trace([[90,61],[104,61],[114,51]],coral,4);
trace([[40,83],[40,105],[57,105]],coral,3);
for(let [x,y] of [[17,96],[112,24],[114,51],[57,105]])rect(x-3,y-3,6,6,ink);
const u=v=>{let b=Buffer.alloc(4);b.writeUInt32BE(v);return b};
function chunk(id,data){let p=Buffer.concat([Buffer.from(id),data]);return Buffer.concat([u(data.length),p,u(z.crc32(p))])}
fs.writeFileSync('src/main/resources/nerveforge.png',Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([u(n),u(n),Buffer.from([8,6,0,0,0])])),chunk('IDAT',z.deflateSync(b)),chunk('IEND',Buffer.alloc(0))]));