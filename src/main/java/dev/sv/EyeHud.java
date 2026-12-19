package dev.sv;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import static dev.sv.EyeClient.*;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class EyeHud {
    private static final int AQUA=0xff51f4f4, SKY=0xff9ae6ff, RED=0xffff605b, GOLD=0xffffcd57, WHITE=0xffffe7de;
    private static int focusRight;
    static final PanelMotion motion=new PanelMotion(215);
    // Keep only presentation data during retraction. Gameplay targeting clears immediately.
    private static Scan.Result displayed;
    private static boolean acquired;
    private static float progress;
    static void resetPanel(){
        motion.reset();
        displayed=null;
    }
    static int panelTop(int screenHeight,int panelHeight){
        return Math.max(4,(screenHeight-panelHeight)/2);
    }

    // Smoked glass with a clipped lower right and a coloured status rail.
    static void glass(GuiGraphics g,int x,int y,int width,int height,int rail){
        int r=x+width,b=y+height,edge=0xccbd504f;
        g.fillGradient(x,y,r,b-4,0xe43b1421,0xe411101d);
        g.fill(x,y,r,y+1,edge);
        g.fill(r-1,y,r,b-4,edge);
        for(int i=0;i<4;i++){
            g.fill(x,b-4+i,r-i-1,b-3+i,i==3?edge:0xe411101d);
            g.fill(r-1-i,b-4+i,r-i,b-3+i,edge);
        }
        g.fill(x,y,x+1,b,edge);
        g.fill(x,y,x+2,y+Math.min(14,height-2),rail);
        g.fill(x,y,x+width/5,y+1,rail);
    }
    private static final Matrix4f view=new Matrix4f();
    private static final Vector4f point=new Vector4f();
    private static Vec3 camera=Vec3.ZERO;
    private static float partial;
    private static int w,h;
    private static String tr(String id,Object... values){return I18n.get("optic.sv."+id,values);}

    // Save the actual world matrices, including view bob and the optical FOV.
    @SubscribeEvent public static void projection(RenderLevelStageEvent e){
        if(!active || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        view.set(e.getProjectionMatrix()).mul(e.getModelViewMatrix());
        camera=e.getCamera().getPosition();
        partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
    }
    private static boolean project(double x,double y,double z){
        point.set((float)(x-camera.x),(float)(y-camera.y),(float)(z-camera.z),1).mul(view);
        if(point.w<=.05f)return false;
        point.x=(1+point.x/point.w)*w*.5f;
        point.y=(1-point.y/point.w)*h*.5f;
        return true;
    }
    private static void corners(GuiGraphics g,int l,int t,int r,int b,int color,int len){
        for(int i=0;i<4;i++){
            int dx=(i&1)==0?1:-1, dy=i<2?1:-1;
            int x=dx>0?l:r,y=dy>0?t:b;
            g.fill(x,y,x+dx*len,y+dy,color);
            g.fill(x,y,x+dx,y+dy*len,color);
        }
    }
    private static void bracket(GuiGraphics g,AABB box,int color,boolean focus,long now){
        float l=w,r=0,t=h,b=0;
        for(int mask=0;mask<8;mask++){
            if(!project((mask&1)==0?box.minX:box.maxX,(mask&2)==0?box.minY:box.maxY,(mask&4)==0?box.minZ:box.maxZ))continue;
            l=Math.min(l,point.x);r=Math.max(r,point.x);
            t=Math.min(t,point.y);b=Math.max(b,point.y);
        }
        if(l>=r || t>=b)return;
        int pad=focus?3+(int)(4*(1-analysis())):2;
        int x0=Math.max(2,(int)l-pad),x1=Math.min(w-2,(int)r+pad),
            y0=Math.max(2,(int)t-pad),y1=Math.min(h-2,(int)b+pad);
        if(x1<=x0 || y1<=y0)return;
        if(focus)focusRight=x1;
        corners(g,x0,y0,x1,y1,color,Math.min(focus?10:5,Math.min(x1-x0,y1-y0)/2));
        if(focus && Visual.strength>0){
            int mid=(y1+y0)/2;
            if(y1-y0>=32){
                g.fill(x0-1,mid-3,x0+1,mid+4,color);
                g.fill(x1-1,mid-3,x1+1,mid+4,color);
            }
            int scan=y0+(int)((y1-y0)*(locked()?now%2100/2100f:analysis()));
            if(!locked())g.fillGradient(x0,Math.max(y0,scan-9),x1,scan,color&0xffffff,
                (color&0xffffff)|((int)(Visual.strength*57)<<24));
            g.fill(x0,scan,x1,scan+1,(color&0xffffff)|((int)(Visual.strength*(locked()?55:158))<<24));
        }
    }
    private static AABB bounds(Entity e){
        return e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
    }
    private static float analysis(){return Mth.clamp((lockTicks+partial)/stats().delay(),0,1);}
    private static String num(double n){
        long v=Math.round(n*10);
        return (v/10)+(v%10==0?"":"."+v%10);
    }
    private static void marker(GuiGraphics g,Vec3 at,int color,boolean important){
        if(!project(at.x,at.y,at.z))return;
        int x=Math.round(point.x),y=Math.round(point.y);
        if(x<4 || y<4 || x>=w-4 || y>=h-4)return;
        corners(g,x-4,y-4,x+4,y+4,color,3);
        if(important){
            String value=tr("marked",num(at.distanceTo(camera)));
            var font=Minecraft.getInstance().font;
            int width=font.width(value);
            // Keep the distance readout clear of the analysis panel on the right.
            int right=w-Math.min(157,w*34/100)-10;
            int left=Math.max(2,Math.min(x-width/2,right-width-2));
            int top=Math.max(2,y-14);
            int deckTop=panelTop(h,DeckClient.PANEL_HEIGHT);
            if(Client.profile.deck() && top>deckTop-12 && top<deckTop+DeckClient.PANEL_HEIGHT+4){
                int safe=Math.min(139,w*34/100)+16;
                left=Math.max(left,safe);
                if(left+width+2>right){
                    // Long localized distance labels can use the space above both cards.
                    left=(w-width)/2;
                    top=Math.max(2,deckTop-13);
                }
            }
            g.fill(left-3,top-2,left+width+2,top+9,0xe321101c);
            g.fill(left-4,top-2,left-3,top+9,RED);
            g.drawString(font,value,left,top,color,false);
        }
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(mc.options.hideGui || (mc.screen!=null && !(mc.screen instanceof HackScreen)) || mc.player==null || mc.player.isSpectator() || mc.level==null)return;
        long now=Util.getMillis(),elapsed=now-changed;
        if(!active && elapsed>=300 && factor()<=1.001f){resetPanel();return;}
        var g=event.getGuiGraphics();
        w=g.guiWidth();h=g.guiHeight();
        if(elapsed<300 && Visual.strength>0){
            int opacity=(int)(Visual.strength*(300-elapsed)/3);
            for(int i=0;i<8;i++){
                int y=(int)((i*47+now/9)%h),x=(int)((i*117+now/13)%w);
                g.fill(x,y,x+w/4,y+1+(i%3),(opacity<<24)|((active?AQUA:RED)&0xffffff));
            }
        }
        if(Client.profile==null)return;
        if(factor()>1.001f || zoom>1){
            int cx=w/2,cy=h/2,limit=stats().zoom();
            int extent=14+Math.round(9/factor());
            for(int side:new int[]{-1,1}){
                int edge=cx+extent*side;
                g.fill(edge,cy-5,edge+1,cy+6,0xb05ad8cb);
                g.fill(Math.min(edge,edge+3*side),cy,Math.max(edge,edge+3*side)+1,cy+1,AQUA);
            }
            if(!active){
                glass(g,cx-19,cy+16,40,16,RED);
                g.drawCenteredString(mc.font,num(factor())+"×",cx,cy+19,AQUA);
                for(int i=1;i<=limit;i++){
                    int l=cx-16+(i-1)*32/limit;
                    g.fill(l,cy+29,cx-17+i*32/limit,cy+30,i<=zoom?AQUA:0xff743543);
                }
            }
        }
        if(!mc.player.isAlive() || !Client.profile.eyes() || Client.profile.jam()>0){resetPanel();return;}
        if(active && stats().track())trajectories(g,mc);
        long position=motion.advance(now,active);
        if(active){
            displayed=EyeClient.target;
            acquired=locked();
            progress=analysis();
        }else if(position==0){displayed=null;return;}
        var target=displayed;
        if(nightPower>.1f)g.fill(0,0,w,h,0x0d15f7a8);
        for(var e:enemies)if(e.isAlive() && !e.isInvisible() && (target==null || target.entity()!=e.getId()))
            bracket(g,bounds(e),0xdaff5362,false,now);
        for(var pos:ores)marker(g,pos.getCenter(),GOLD,false);
        if(pin!=null)marker(g,pin.getCenter(),SKY,true);
        if(tagged!=null && !tagged.isInvisibleTo(mc.player))
            marker(g,bounds(tagged).getCenter().add(0,tagged.getBbHeight()*.5+.15,0),SKY,true);

        focusRight=-1;
        LivingEntity mob=null;
        ItemEntity loot=null;
        BlockState block=null;
        int threat=0,tone=AQUA;
        double distance=0;
        if(target!=null){
            if(target.entity()>=0 && mc.level.getEntity(target.entity()) instanceof LivingEntity e && !e.isInvisibleTo(mc.player)){
                mob=e;
                threat=e instanceof Player?1:e instanceof Enemy?(target.maxHealth()>=35 || target.armor()>=10?3:2):0;
                tone=!acquired?SKY:switch(threat){case 1->SKY;case 2->GOLD;case 3->RED;default->AQUA;};
                if(active)bracket(g,bounds(e),tone,true,now);
                distance=e.distanceTo(mc.player);
            } else if(target.entity()>=0 && mc.level.getEntity(target.entity()) instanceof ItemEntity item &&
                    item.isAlive() && !item.isInvisibleTo(mc.player) && !item.getItem().isEmpty()){
                loot=item;
                distance=item.distanceTo(mc.player);
                var color=item.getItem().getRarity().getStyleModifier().apply(net.minecraft.network.chat.Style.EMPTY).getColor();
                tone=!acquired?SKY:color==null || color.getValue()==0xffffff?AQUA:0xff000000|color.getValue();
                if(active)bracket(g,bounds(item).expandTowards(0,.32,0).inflate(.09),tone,true,now);
            } else if(target.entity()==-1){
                var pos=target.pos();
                block=mc.level.getBlockState(pos);
                if(block.isAir())block=null;
                else {
                    var shape=block.getShape(mc.level,pos);
                    if(active)bracket(g,shape.isEmpty()?new AABB(pos):shape.bounds().move(pos),SKY,true,now);
                    distance=pos.getCenter().distanceTo(mc.player.getEyePosition());
                }
            }
        }
        int width=Math.min(157,w*34/100),x=w-width-6;
        int height=mob!=null || block!=null || loot!=null ? (acquired?(mob==null?71:94):37):16;
        int y=panelTop(h,height);
        float slide=position/215f;
        x+=Math.round((1-slide)*(1-slide)*(width+6));
        // Keep the link outside the reticle and away from the target itself.
        if(focusRight>0 && focusRight<x-12){
            int end=Math.max(focusRight+3,x-29);
            g.fill(end,y+8,x,y+9,0xc4ff625c);
            g.fill(end-1,y+7,end+2,y+10,tone);
        }
        glass(g,x,y,width,height,RED);
        g.fill(x+2,y+1,x+width-1,y+14,0x353e101c);
        // Pulse inside the header instead of moving the panel on every new target.
        if(target!=null && Visual.strength>0 && now-focusedAt<170){
            int a=Math.round(65*(1-Mth.clamp((now-focusedAt)/170f,0f,1f)));
            g.fill(x+2,y+1,x+width-1,y+14,(tone&0xffffff)|(a<<24));
        }
        if(acquired && height>37){
            int strip=y+height-14;
            g.fill(x+2,strip,x+width-4,y+height-2,0x594a1823);
            g.fill(x+2,strip,x+width-4,strip+1,0x9cff625d);
            g.fill(x,strip,x+2,y+height-1,tone);
            g.fill(x+6,y+41,x+width-6,y+42,0x73c85055);
        }
        // Pixel lens with a moving aperture during acquisition.
        int iris=x+10;
        g.fill(iris-5,y+6,iris+6,y+9,RED);
        g.fill(iris-3,y+5,iris+4,y+10,RED);
        g.fill(iris-1,y+4,iris+2,y+11,RED);
        int shift=target!=null && !acquired && Visual.strength>0?(int)(2*Math.sin(now*.023)):0;
        g.fill(iris-1+shift,y+6,iris+2+shift,y+9,0xff200f1c);
        g.fill(iris+shift,y+7,iris+1+shift,y+8,AQUA);
        label(g,x+13,y+4,width-13,"OC // "+stats().tier()+"    "+(zoom>1?num(factor())+"×":"["+zoomKey.getTranslatedKeyMessage().getString()+"]")+"   "+stats().range()+tr("m")+
            (nightOn?"   "+tr("nv"):""),0xffff8880);
        if(height==16)return;
        g.fill(x+2,y+14,x+width-2,y+15,0xff743543);
        g.fill(x+2,y+14,x+2+Math.round((width-4)*progress),y+15,acquired?0xffd94846:tone);
        if(!acquired){
            label(g,x,y+21,width,tr("busy",Math.min(99,Math.round(100*progress))),WHITE);return;
        }
        String range=num(distance)+tr("m");
        if(loot!=null){
            ItemStack stack=loot.getItem();
            String rarity=stack.getRarity().getSerializedName();
            var spec=Chrome.of(stack.getItem());
            String key=spec==null?"optic.sv.rarity."+rarity:spec.key();
            g.fill(x+5,y+18,x+23,y+38,0x59431727);
            g.renderItem(stack,x+6,y+20);
            label(g,x+21,y+19,width-21,stack.getHoverName().getString(),AQUA);
            label(g,x+21,y+31,width-21,tr("stack",stack.getCount(),range),SKY);
            label(g,x,y+44,width,tr("grade",I18n.exists(key)?I18n.get(key):rarity),spec==null?tone:spec.color());
            label(g,x,y+height-11,width,tr(tagged==loot?"clear":"mark",mark.getTranslatedKeyMessage().getString()),AQUA);
        } else if(block!=null){
            var id=BuiltInRegistries.BLOCK.getKey(block.getBlock());
            String mod=ModList.get().getModContainerById(id.getNamespace())
                .map(c->c.getModInfo().getDisplayName()).orElse(id.getNamespace());
            float hard=block.getDestroySpeed(mc.level,target.pos());
            label(g,x,y+19,width,block.getBlock().getName().getString(),AQUA);
            label(g,x,y+31,width,mod+"  /  "+range,SKY);
            label(g,x,y+44,width,tr("hard",hard<0?"∞":num(hard)),WHITE);
            label(g,x,y+height-11,width,tr("tool",hard<0?"—":tool(block)),AQUA);
        } else if(mob!=null){
            label(g,x,y+19,width,mob.getName().getString()+"  /  "+range,AQUA);
            String type=mob instanceof Player?tr("player"):mob.getType().getDescription().getString();
            label(g,x,y+31,width,type+"  ·  "+tr("threat"+threat),tone);
            label(g,x,y+43,width,tr("vitals",num(target.health()),num(target.maxHealth()),target.armor()),WHITE);
            g.fill(x+6,y+54,x+width-6,y+56,0xff652f40);
            float hp=Mth.clamp(target.health()/Math.max(1,target.maxHealth()),0,1);
            g.fill(x+6,y+54,x+6+(int)((width-12)*hp),y+56,hp<.25f?RED:AQUA);
            for(int i=1;i<10;i++){
                int edge=x+6+i*(width-12)/10;
                g.fill(edge,y+54,edge+1,y+56,0xff170f19);
            }
            var effects=target.effects();
            int idx=effects.isEmpty()?0:(lockTicks/38)%effects.size();
            String fx=effects.isEmpty()?"—":I18n.get(effects.get(idx))+(effects.size()>1?" "+(idx+1)+"/"+effects.size():"");
            label(g,x,y+60,width,tr("effects",fx),WHITE);
            String category=target.resist()==100?"protected":mob instanceof Player?"cyber":
                target.resist()==40?"machine":"organic";
            String classification=I18n.get("net."+category)+" / "+I18n.get("net.resist",target.resist());
            label(g,x,y+71,width,classification,SKY);
            String detail=target.upload()>=0?I18n.get("deck.msg1")+" "+I18n.get("deck.name"+target.upload()):
                target.modules().isEmpty()?tr(mob instanceof Enemy?"hostile":"neutral"):
                I18n.get(target.modules().get((lockTicks/25)%target.modules().size()));
            label(g,x,y+82,width,detail,tone);
        }
    }

    private static void trajectories(GuiGraphics g,net.minecraft.client.Minecraft mc){
        int count=0;
        for(var arrow:mc.level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class,
            mc.player.getBoundingBox().inflate(14),a->a.getDeltaMovement().lengthSqr()>.05 && a.getOwner()!=mc.player)){
            if(++count>5)break;
            if(!mc.player.hasLineOfSight(arrow))continue;
            var at=arrow.getPosition(partial);
            var v=arrow.getDeltaMovement();
            if(v.dot(mc.player.getEyePosition().subtract(at))<=0)continue;
            for(int i=0;i<9;i++){
                if(project(at.x,at.y,at.z)){
                    int x=(int)point.x,y=(int)point.y;
                    g.fill(x-1,y-1,x+1,y+1,0xc0ff6944);
                }
                at=at.add(v);
                if(!mc.level.getBlockState(net.minecraft.core.BlockPos.containing(at)).isAir())break;
                v=v.scale(.99).add(0,arrow.isNoGravity()?0:-.05,0);
            }
        }
    }
    private static String gear(int mask){
        if(mask<4)return tr("implants"+mask);
        java.util.List<String> names=new java.util.ArrayList<>();
        for(int bit=0;bit<10;bit++)if((mask&(1<<bit))!=0)names.add(tr("part"+bit));
        return String.join(" · ",names);
    }
    private static String tool(BlockState b){
        return tr(b.is(BlockTags.MINEABLE_WITH_PICKAXE)?"pick":b.is(BlockTags.MINEABLE_WITH_AXE)?"axe":
            b.is(BlockTags.MINEABLE_WITH_SHOVEL)?"shovel":b.is(BlockTags.MINEABLE_WITH_HOE)?"hoe":
            b.is(BlockTags.SWORD_EFFICIENT)?"sword":b.requiresCorrectToolForDrops()?"special":"hand");
    }
    private static void label(GuiGraphics g,int x,int y,int width,String value,int color){
        var font=Minecraft.getInstance().font;
        int size=font.width(value);
        if(size>(width-12)*1.5f){value=font.plainSubstrByWidth(value,(int)((width-12)*1.5)-10)+"…";size=font.width(value);}
        g.pose().pushPose();
        g.pose().translate(x+6,y,0);
        g.pose().scale(Math.min(1,(width-12f)/Math.max(size,1)),1,1);
        g.drawString(font,value,0,0,color,false);
        g.pose().popPose();
    }
}
