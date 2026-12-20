package dev.sv;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import static dev.sv.CyberScreenCanvas.*;

final class PracticeScreen extends Screen {
    private Practice.Panel data;
    private final float[] hover=new float[12];
    private int choice,chip;
    private boolean pending;
    private int confirm=-1;
    private float scale;
    private int left,top;
    private final long opened=net.minecraft.Util.getMillis();
    private PracticeScreen(Practice.Panel panel){super(Component.translatable("rp.title"+panel.mode()));data=panel;}
    static void show(Practice.Panel panel){
        var mc=Minecraft.getInstance();
        if(panel.feedback()==0)mc.setScreen(new PracticeScreen(panel));
        else if(mc.screen instanceof PracticeScreen s && s.data.mode()==panel.mode()){
            if(panel.feedback()==10 && s.confirm>=0)return;
            s.data=panel;s.pending=false;s.confirm=-1;
        }
    }
    static void details(ItemStack stack,List<Component> lines){
        if(stack.is(Clinic.COUCH_ITEM.get()))lines.add(Component.translatable("block.sandevistan.medical_couch.use").withColor(AQUA));
        if(stack.is(Ripper.PRINT.get()) || stack.is(Ripper.ALLOY.get()) || stack.is(Ripper.STATION_ITEM.get()) || stack.is(Ripper.TERMINAL_ITEM.get())){
            lines.add(Component.translatable(stack.getDescriptionId()+".desc").withColor(AQUA));
            lines.add(Component.translatable(stack.getDescriptionId()+".use").withColor(MUTED));
        }
        if(!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA))return;
        var tag=Practice.tuning(stack);
        int q=tag.getInt(Practice.QUALITY),m=tag.getInt(Practice.MOD);
        boolean passive=Practice.passive(Chrome.of(stack.getItem()));
        if(q>0)lines.add(Component.translatable(passive?"rp.passive":"rp.quality",q,(passive?6:12)*q).withColor(AMBER));
        if(m>0 && m<=3)lines.add(Component.translatable(passive && m!=2?"rp.passive"+m:"rp.mod"+m).withColor(AQUA));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){PacketDistributor.sendToServer(new Practice.Order(data.revision(),-1));}
    private boolean unavailable(){
        if(!lab() || choice==4)return false;
        var item=minecraft.player.getMainHandItem();
        var spec=Chrome.of(item.getItem());
        if(spec==null || spec.load==0)return true;
        var t=Practice.tuning(item);
        return choice==0?t.getInt(Practice.QUALITY)>=2:choice!=3 && choice==t.getInt(Practice.MOD);
    }
    private boolean lab(){return data.mode()==Practice.STATION;}
    private int count(){return lab()?5:data.mode()==Practice.DOC?4:1;}
    private int op(){return choice==4?Practice.CHIP+chip:choice;}
    private String label(int i){return I18n.get("rp."+data.mode()+"."+i);}
    private String description(){
        if(Practice.passive(Chrome.of(minecraft.player.getMainHandItem().getItem()))){
            if(lab() && choice==0)return I18n.get("rp.calibratePassive");
            if(lab() && choice==1)return I18n.get("rp.passive1");
            if(!lab() && choice==3)return I18n.get("rp.passive3");
        }
        return I18n.get("rp."+data.mode()+"."+choice+".desc");
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xab06050e);
        scale=Math.min(width/424f,height/236f);
        left=(int)((width-W*scale)/2);top=(int)((height-H*scale)/2);
        var c=new CyberScreenCanvas(g,font,mx,my,left,top,scale,hover,.02f);
        long age=net.minecraft.Util.getMillis()-opened;
        c.box(0,0,W,H,0xfb090b15);
        g.fillGradient(0,0,W,100,0x993c0e1e,0x00050511);
        c.stroke(0,0,W,H,EDGE);c.frame(0,0,W,H,13,RED);
        c.text("NF  //  "+title.getString(),12,10,285,RED);
        c.right(data.mode()==Practice.DOC?"MD  /  0"+data.rank():"RX  /  0"+data.mode(),380,10,78,AQUA);
        c.text("X",397,10,12,c.hit(390,2,28,22)?RED:PAPER);
        c.box(10,25,(int)Math.min(400,age*3),1,RED);
        int color=data.load()>data.capacity()?RED:AQUA;
        c.text(I18n.get("rp.load",data.load(),data.capacity()),12,34,183,color);
        c.box(12,48,182,3,EDGE);c.box(12,48,Math.min(182,182*data.load()/data.capacity()),3,color);
        c.text(I18n.get("rp.stress",data.stress()),211,34,120,AMBER);
        c.right(I18n.get("edge.stage."+data.severity()),408,34,106,data.severity()>0?RED:AQUA);
        c.box(211,48,197,3,EDGE);c.box(211,48,197*data.stress()/100,3,AMBER);
        if(lab()){
            var item=minecraft.player.getMainHandItem();
            var spec=Chrome.of(item.getItem());
            c.frame(12,62,182,51,6,AQUA);
            g.renderItem(item,19,69);
            c.text(item.isEmpty()?I18n.get("rp.hand"):item.getHoverName().getString(),40,72,148,PAPER);
            var tag=Practice.tuning(item);
            c.text(I18n.get("rp.stats",tag.getInt(Practice.QUALITY),tag.getInt(Practice.MOD)),18,94,171,AQUA);
            if(choice!=4 && (spec==null || spec.load==0))c.wrap(I18n.get("rp.result4"),13,121,181,4,AMBER);
            else if(unavailable())c.wrap(I18n.get("rp.result5"),13,121,181,4,AMBER);
            else c.wrap(description(),13,121,181,4,MUTED);
            if(choice==4){
                var result=Sv.CHIPS.get(chip).get();
                c.box(12,166,182,24,0xff14252f);
                g.renderItem(result.getDefaultInstance(),29,170);
                c.text("<",16,174,10,AQUA);c.text(">",182,174,10,AQUA);
                c.center(result.getDescription().getString(),112,174,132,PAPER);
            }
        }else{
            int y=61;
            for(var slot:BodySlot.values()){
                int k=data.slots()[slot.ordinal()];
                if(k<=0)continue;
                boolean fault=data.fault()==slot.ordinal();
                var item=slot.item(k);
                c.box(12,y,2,14,fault?RED:AQUA);
                g.renderItem(item.getDefaultInstance(),17,y-1);
                c.text(item.getDescription().getString(),37,y+3,122,fault?RED:PAPER);
                c.right(fault?"! "+(data.duration()+19)/20+"s":"+"+Chrome.cost(slot,k),194,y+3,33,fault?RED:SKY);
                y+=17;
            }
            if(y==61)c.text(I18n.get("rp.empty"),12,68,181,MUTED);
            if(data.mode()==Practice.TERMINAL)c.wrap(I18n.get("rp.help"),211,97,190,7,SKY);
            else{
                c.wrap(description(),211,154,192,3,MUTED);
                c.text(I18n.get("rp.wait",(data.timer()+19)/20,data.refund()),211,186,193,AMBER);
            }
        }
        for(int i=0;i<count();i++){
            int y=61+23*i;
            boolean over=c.hit(209,y,198,21);
            int tone=choice==i?AQUA:over?PAPER:RED;
            c.box(209,y,198,21,alpha(tone,choice==i?44:over?32:17));
            c.box(209,y,3,21,tone);
            c.text("0"+(i+1)+"  /  "+label(i),218,y+6,186,tone);
        }
        boolean blocked=unavailable();
        var bill=Practice.cost(data.mode(),op(),data.fee(),Math.clamp(Practice.tuning(minecraft.player.getMainHandItem()).getInt(Practice.QUALITY),0,2));
        int x=210,y=lab()?178:204;
        if(!blocked)for(var e:bill.entrySet()){
            g.renderItem(e.getKey().getDefaultInstance(),x,y);
            c.text("x"+e.getValue(),x+18,y+4,26,Practice.pay(minecraft.player,java.util.Map.of(e.getKey(),e.getValue()),false)?AQUA:RED);
            if(c.hit(x,y,39,16))c.tooltip(e.getKey().getDescription().getString());
            x+=43;
        }
        int tone=lab() && choice==3?RED:AQUA;
        c.box(340,201,67,21,pending || blocked?MUTED:c.hit(340,201,67,21)?PAPER:tone);
        c.center(blocked?"—":I18n.get(pending?"rp.busy":"rp.apply"),374,207,65,INK);
        int result=confirm>=0?11:data.feedback();
        c.wrap(I18n.get("rp.result"+result),12,201,183,2,result>2 && result!=10?RED:AQUA);
        c.end();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0 || pending || scale==0)return false;
        int x=(int)((mx-left)/scale),y=(int)((my-top)/scale);
        if(inside(x,y,390,2,28,22)){onClose();return true;}
        for(int i=0;i<count();i++)if(inside(x,y,209,61+23*i,198,21)){choice=i;confirm=-1;Client.play("select");return true;}
        if(choice==4 && inside(x,y,12,166,182,24)){chip=Math.floorMod(chip+(x<100?-1:1),Sv.CHIPS.size());return true;}
        if(!unavailable() && inside(x,y,340,201,67,21)){
            if(((lab() && choice==3) || (data.mode()==Practice.DOC && choice==2)) && confirm!=choice){
                confirm=choice;return true;
            }
            pending=true;
            PacketDistributor.sendToServer(new Practice.Order(data.revision(),op()));
            return true;
        }
        return false;
    }
}
