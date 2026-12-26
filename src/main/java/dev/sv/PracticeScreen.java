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
    private PracticeScreen(Practice.Panel panel){super(Component.translatable("rp.title"+panel.mode()));data=panel;cooldownEnd=opened+50L*panel.timer();Client.play("link_open");}
    static void show(Practice.Panel panel){
        var mc=Minecraft.getInstance();
        if(panel.feedback()==14){
            if(mc.screen instanceof PracticeScreen s && s.data.revision()==panel.revision())mc.setScreen(null);
            return;
        }
        if(panel.feedback()==0)mc.setScreen(new PracticeScreen(panel));
        else if(mc.screen instanceof PracticeScreen s && s.data.mode()==panel.mode()){
            if(panel.feedback()==15 && panel.revision()!=s.data.revision())return;
            s.data=panel;
            if(panel.feedback()==15){s.changed=net.minecraft.Util.getMillis();return;}
            s.cooldownEnd=net.minecraft.Util.getMillis()+50L*panel.timer();
            if(panel.feedback()==10 || panel.feedback()==2 && s.doc())s.liveUntil=net.minecraft.Util.getMillis()+1100;
            if(panel.feedback()!=10 || s.pending){
                s.pending=false;s.confirm=-1;
                if(panel.feedback()>=12)s.changed=net.minecraft.Util.getMillis();
                s.feedback=panel.feedback()>=10?0:panel.feedback();
                s.feedbackAt=net.minecraft.Util.getMillis();
            }
        }
    }
    static void details(ItemStack stack,List<Component> lines){
        if(stack.is(Security.ITEM.get())){
            lines.add(Corporations.tr("manual").withColor(AQUA));
            lines.add(Corporations.tr("inert").withColor(MUTED));
        }
        if(stack.getItem() instanceof net.minecraft.world.item.SpawnEggItem)
            for(int i=0;i<Agent.eggs.size();i++)if(stack.is(Agent.eggs.get(i).get())){
                lines.add(Corporations.tr("role"+i).withColor(AQUA));
                lines.add(Corporations.tr("egg").withColor(MUTED));
            }
        if(stack.is(Ripper.TERMINAL_ITEM.get()))lines.add(Corporations.tr("board").withColor(AMBER));
        if(stack.is(Clinic.COUCH_ITEM.get()))lines.add(Component.translatable("block.sandevistan.medical_couch.use").withColor(AQUA));
        if(stack.is(Ripper.PRINT.get()) || stack.is(Ripper.ALLOY.get()) || stack.is(Ripper.STATION_ITEM.get()) || stack.is(Ripper.TERMINAL_ITEM.get())){
            lines.add(Component.translatable(stack.getDescriptionId()+".desc").withColor(AQUA));
            lines.add(Component.translatable(stack.getDescriptionId()+".use").withColor(MUTED));
        }
        if(!stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA))return;
        var tag=Practice.tuning(stack);
        int series=tag.getInt("nf_series")-1;
        if(series>=0 && series<6){
            lines.add(Corporations.tr("brand"+series).withColor(AMBER));
            lines.add(Corporations.tr("bonus"+series).withColor(AQUA));
        }
        int q=tag.getInt(Practice.QUALITY),m=tag.getInt(Practice.MOD);
        boolean passive=Practice.passive(Chrome.of(stack.getItem()));
        if(q>0)lines.add(Component.translatable(passive?"rp.passive":"rp.quality",q,(passive?6:12)*q).withColor(AMBER));
        if(m>0 && m<=3)lines.add(Component.translatable(passive && m!=2?"rp.passive"+m:"rp.mod"+m).withColor(AQUA));
    }
    private boolean lab(){return data.mode()==Practice.STATION;}
    private int count(){return lab()?5:data.mode()==Practice.DOC?4:1;}
    private int op(){return choice==4?Practice.CHIP+chip:choice;}
    private String label(int i){return I18n.get("rp."+data.mode()+"."+i);}
    private String residualRisk(){
        if(data.residue()==0)return ui("recovered");
        return ui("residue",data.penalty());
    }
    private String diagnosis(){
        return ui("episodes",data.episodes(),data.stacks(),(data.residue()+19)/20);
    }
    private String description(){
        if(doc() && choice==1)return ui("therapy",Math.max(0,data.stress()-Neural.RELIEF));
        if(doc() && choice==0 && monitoring())return diagnosis()+"\n"+residualRisk();
        if(Practice.passive(Chrome.of(minecraft.player.getMainHandItem().getItem()))){
            if(lab() && choice==0)return I18n.get("rp.calibratePassive");
            if(lab() && choice==1)return I18n.get("rp.passive1");
            if(!lab() && choice==3)return I18n.get("rp.passive3");
        }
        return I18n.get("rp."+data.mode()+"."+choice+".desc");
    }
    private static final BodySlot[] SLOTS=BodySlot.values();
    private static final int[][] SYMBOLS={
        {0,0,32,80,345,10,4,0,0}, {0,56,56,254,254,254,56,56,0},
        {0,124,130,194,224,2,130,124,0}, {16,40,68,170,273,170,68,40,16},
        {16,16,56,68,341,68,56,16,16}, {511,130,68,40,16,16,16,16,0},
        {16,108,130,130,146,68,68,40,16}, {0,130,68,40,16,40,68,130,0},
        {84,254,130,186,170,186,130,254,84}
    };
    private boolean equipment,contracts;
    private long last=opened,changed=opened,feedbackAt,liveUntil,cooldownEnd;
    private boolean monitoring(){return doc() && last<liveUntil;}
    private float turn,tilt,load=-1,stress=-1;
    private int lastOp=-1,lastQuality=-1,lastFee=-1,feedback;
    private java.util.Map<net.minecraft.world.item.Item,Integer> bill=java.util.Map.of();
    private final java.util.Map<net.minecraft.world.item.Item,ItemStack> icons=new java.util.HashMap<>();
    private ItemStack icon(net.minecraft.world.item.Item i){return icons.computeIfAbsent(i,k->k.getDefaultInstance());}
    private static String ui(String k,Object... args){return I18n.get("rp.ui."+k,args);}
    private static String result(int id){return I18n.get("rp.result"+id);}
    private boolean doc(){return data.mode()==Practice.DOC;}
    private boolean list(){return equipment || data.mode()==Practice.TERMINAL;}
    private boolean destructive(){return lab() && choice==3 || doc() && choice==2;}
    private int row(int i){return 35+i*(lab()?21:25);}
    private int rowHeight(){return lab()?19:23;}
    private int quality,mod;
    private String blocked="";
    private void refresh(){
        var item=minecraft.player.getMainHandItem();
        var tag=Practice.tuning(item);
        quality=Math.clamp(tag.getInt(Practice.QUALITY),0,2);
        mod=Math.clamp(tag.getInt(Practice.MOD),0,3);
        if(lastOp!=op() || lastQuality!=quality || lastFee!=data.fee()){
            lastOp=op();lastQuality=quality;lastFee=data.fee();
            bill=Practice.cost(data.mode(),op(),data.fee(),quality);
        }
        blocked=restriction(item);
        if(blocked.isEmpty() && !Practice.pay(minecraft.player,bill,false))blocked=ui("materials");
    }
    private String restriction(ItemStack item){
        if(doc()){
            if(choice==0 && monitoring())return ui("monitor");
            if(choice==1 && cooldownEnd>last)return ui("waitTime",(cooldownEnd-last+999)/1000);
            if(choice==1 && data.stress()==0 && data.residue()==0 && monitoring())return ui("cool");
            if(choice==2 && data.refund()==0)return ui("pts");
            if(choice==3 && data.rank()<4)return ui("rankNeed");
        }
        if(lab() && choice!=4 || doc() && choice==3){
            var spec=Chrome.of(item.getItem());
            if(spec==null || spec.load==0 || item.getCount()!=1)return result(4);
            if(choice==0?quality==2:(!lab() || choice!=3) && choice==mod)return result(5);
        }
        return "";
    }
    private void select(){
        changed=net.minecraft.Util.getMillis();
        confirm=-1;feedback=0;
        Client.play("select");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){
        CyberScreen.closeTrace();
        Client.play("link_close");
        if(minecraft.getConnection()!=null)PacketDistributor.sendToServer(new Practice.Order(data.revision(),-1));
    }
    @Override protected void init(){
        scale=Math.min(width/(float)W,height/(float)H);
        left=Math.round((width-W*scale)/2);top=Math.round((height-H*scale)/2);
    }
    private void tab(CyberScreenCanvas c,int id,String name,boolean active){
        int x=154+id*77;
        float h=c.approach(6+id,c.hit(x,2,76,24));
        c.box(x,3,76,22,alpha(AQUA,(active?35:0)+(int)(28*h)));
        c.center(name,x+38,10,72,active?AQUA:h>.1f?PAPER:MUTED);
        if(active)c.box(x,24,76,2,AQUA);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        if(minecraft.player==null || minecraft.level==null)return;
        long now=net.minecraft.Util.getMillis();
        float dt=Math.clamp((now-last)*.001f,.001f,.1f);
        last=now;
        if(!list() && !contracts)refresh();
        g.fillGradient(0,0,width,height,0xff300e1a,0xff050b14);
        var c=new CyberScreenCanvas(g,font,mx,my,left,top,scale,hover,dt);
        g.fillGradient(0,0,W,127,0x923c101e,0x00070a12);
        c.box(10,25,400,1,EDGE);
        c.box(10,25,400-CyberScreen.transition(now-opened,220)*400/255,1,RED);
        c.rail(12,11,3,RED);
        c.text(title.getString(),32,10,119,PAPER);
        if(doc()){
            tab(c,0,ui("services"),!equipment && !contracts);
            tab(c,1,ui("slots"),equipment);
            tab(c,2,ui("contracts"),contracts);
        }else c.right(lab()?ui("workshop"):ui("vitals"),379,10,160,SKY);
        c.center("×",400,10,12,c.hit(387,0,29,25)?RED:PAPER);
        g.fillGradient(11,34,153,222,0x38164f63,0x40122431);
        c.frame(11,34,142,188,6,alpha(SKY,130));
        if(doc())portrait(c,now,dt);
        if(lab())hardware(c,now);
        else vitals(c,dt);
        if(contracts)contract(c,now);
        else if(list())equipment(c);
        else operations(c,now);
        int start=CyberScreen.transition(now-opened,200);
        if(start>0){
            g.pose().pushPose();g.pose().translate(0,0,450);
            int y=H-H*start/255;
            c.box(0,y,W,H-y,alpha(INK,start));
            c.box(0,y,W,1,alpha(AQUA,start));
            g.pose().popPose();
        }
        c.end();
    }
    private void meter(CyberScreenCanvas c,int y,String label,float ratio,int tone){
        c.text(label,20,y,124,tone);
        c.box(20,y+12,124,3,0xff3d2937);
        c.box(20,y+12,Math.round(124*Math.clamp(ratio,0f,1f)),3,tone);
        for(int i=1;i<10;i++)c.box(20+i*124/10,y+12,1,3,INK);
    }
    private void vitals(CyberScreenCanvas c,float dt){
        float target=data.load()/(float)Math.max(1,data.capacity()),s=data.stress()*.01f;
        float blend=1-(float)Math.exp(-dt*12);
        load=load<0?target:load+(target-load)*blend;
        stress=stress<0?s:stress+(s-stress)*blend;
        int y=doc()?175:91;
        meter(c,y,I18n.get("rp.load",data.load(),data.capacity()),load,target>1?RED:AQUA);
        meter(c,y+(doc()?23:31),I18n.get("rp.stress",data.stress()),stress,data.severity()>1?RED:AMBER);
        if(doc()){
            if(c.hit(11,171,142,51))c.tooltip(status(),diagnosis(),residualRisk(),ui("therapy",Math.max(0,data.stress()-Neural.RELIEF)));
        }else{
            c.glyph(82,53,AQUA,SYMBOLS[0]);
            c.center(status(),82,68,126,data.severity()>0?RED:AQUA);
            c.box(20,151,124,1,EDGE);
            c.wrap(ui("hint"),20,164,124,5,MUTED);
        }
    }
    private String status(){return data.severity()==0?ui("stable"):I18n.get("edge.stage."+data.severity());}
    private void portrait(CyberScreenCanvas c,long now,float dt){
        if(!(minecraft.level.getEntity(data.doctorId()) instanceof net.minecraft.world.entity.npc.Villager v)){
            c.center(ui("signal"),82,96,125,MUTED);return;
        }
        c.text(v.getName().getString(),19,42,76,PAPER);
        c.right(ui("rank",data.rank()),145,42,43,AMBER);
        for(int i=0;i<5;i++)c.box(105+8*i,53,6,2,i<data.rank()?AMBER:EDGE);
        for(int i=0;i<=10;i++)c.box(21,62+i*10,i%5==0?7:3,1,alpha(SKY,100));
        c.box(54,162,56,2,alpha(AQUA,80));
        float ease=1-(float)Math.exp(-dt*9);
        turn+=(Math.clamp((float)(82-c.x)*.11f,-21,18)-turn)*ease;
        tilt+=(Math.clamp((float)(c.y-88)*.11f,-10,11)-tilt)*ease;
        float body=v.yBodyRot,head=v.yHeadRot,yaw=v.getYRot(),pitch=v.getXRot(),
              ob=v.yBodyRotO,oh=v.yHeadRotO,oy=v.yRotO,op=v.xRotO;
        c.clip(12,56,140,111);
        try{
            v.yBodyRot=v.yBodyRotO=180+turn*.42f;
            v.yHeadRot=v.yHeadRotO=v.yRotO=180+turn;
            v.setYRot(v.yRotO);v.setXRot(tilt);v.xRotO=tilt;
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventory(c.g,82,110,51f/v.getScale(),
                new org.joml.Vector3f(0,v.getBbHeight()/2,0),new org.joml.Quaternionf().rotateZ((float)Math.PI),new org.joml.Quaternionf(),v);
        }finally{
            v.yBodyRot=body;v.yBodyRotO=ob;v.yHeadRot=head;v.yHeadRotO=oh;
            v.setYRot(yaw);v.setXRot(pitch);v.yRotO=oy;v.xRotO=op;
            c.g.disableScissor();
        }
        if(monitoring()){
            int y=60+(int)(now%2200)*100/2200;
            c.box(28,y,107,1,alpha(AQUA,90));
            c.box(132,y-1,5,3,AQUA);
        }
    }
    private void hardware(CyberScreenCanvas c,long now){
        boolean program=choice==4;
        var stack=program?icon(Sv.CHIPS.get(chip).get()):minecraft.player.getMainHandItem();
        c.center(program?ui("chip"):ui("hand"),82,45,125,SKY);
        c.frame(42,65,80,74,8,alpha(AQUA,130));
        if(!stack.isEmpty()){
            var pose=c.g.pose();
            pose.pushPose();
            float size=3.45f+.07f*(float)Math.sin(now*.003);
            pose.translate(82-8*size,102-8*size,0);
            pose.scale(size,size,1);
            c.g.renderItem(stack,0,0);
            pose.popPose();
            if(c.hit(42,65,80,74))c.tooltip(stack.getHoverName().getString());
        }else c.center("+",82,98,22,MUTED);
        c.center(stack.isEmpty()?I18n.get("rp.hand"):stack.getHoverName().getString(),82,149,130,PAPER);
        if(program){
            for(int i=0;i<2;i++){
                int x=18+106*i;
                c.box(x,87,22,28,alpha(AQUA,20+(int)(70*c.approach(8+i,c.hit(x,87,22,28)))));
                c.center(i==0?"<":">",x+11,97,16,AQUA);
                if(c.hit(x,87,22,28))c.tooltip(ui(i==0?"back":"next"));
            }
            c.center((chip+1)+" / "+Sv.CHIPS.size(),82,181,108,AQUA);
        }else if(Chrome.of(stack.getItem())!=null){
            c.text(ui("quality"),19,177,88,MUTED);
            c.right(quality+" / 2",145,177,35,AQUA);
            c.text(ui("mod"),19,197,72,MUTED);
            c.right(ui(mod==0?"none":"mod"+mod),145,197,50,mod>0?AMBER:SKY);
        }
    }
    private void equipment(CyberScreenCanvas c){
        int n=0;
        for(var slot:SLOTS){
            int k=data.slots()[slot.ordinal()];
            if(k<=0)continue;
            int y=34+n++*17;
            boolean fault=data.fault()==slot.ordinal();
            var item=slot.item(k);
            boolean over=c.hit(165,y,242,16);
            c.box(165,y,242,16,alpha(fault?RED:AQUA,over?46:14));
            c.box(165,y,2,16,fault?RED:AQUA);
            c.g.renderItem(icon(item),171,y);
            c.text(item.getDescription().getString(),193,y+4,153,fault?RED:PAPER);
            c.right(fault?"! "+ui("time",(data.duration()+19)/20):"+"+Chrome.cost(slot,k),401,y+4,49,fault?RED:SKY);
            if(over)c.tooltip(item.getDescription().getString(),fault?ui("fault"):I18n.get("rp.load",Chrome.cost(slot,k),data.capacity()));
        }
        if(n==0)c.center(I18n.get("rp.empty"),286,103,210,MUTED);
        if(doc())c.text(monitoring()?ui("monitor"):status(),165,211,235,data.severity()>0?RED:AQUA);
        else{
            if(feedback>0)c.text(result(feedback),165,210,111,feedback==2?AQUA:RED);
            c.action(pending?I18n.get("rp.busy"):label(0),282,205,125,!pending,AQUA,true);
        }
    }
    private void contract(CyberScreenCanvas c,long now){
        int job=data.active()==0?Contracts.next(data.completed()):data.active();
        int tone=data.ready()?AMBER:data.active()==0?RED:AQUA;
        int x=165+CyberScreen.transition(now-changed,150)*9/255;
        c.box(x,35,406-x,84,alpha(tone,18));
        c.frame(x,35,406-x,84,6,tone);
        c.text(ui(data.ready()?"complete":data.active()==0?"offer":"active"),x+8,43,173,tone);
        c.right(data.ready()?"1 / 1":"0 / 1",398,43,45,PAPER);
        c.wrap(ui("task"+job),x+8,60,391-x,2,PAPER);
        c.wrap(ui("hint"+job),x+8,86,391-x,2,MUTED);
        c.box(x,116,Math.max(1,(406-x)*(255-CyberScreen.transition(now-changed,210))/255),2,data.ready()?AMBER:EDGE);
        c.text(ui("reward"),166,129,111,AMBER);
        c.right(ui("done",data.completed()),405,129,120,MUTED);
        var core=icon(Corporations.cores.get(Contracts.reward(data.completed())).get());
        c.g.renderItem(core,166,143);
        c.text(core.getHoverName().getString(),188,147,217,PAPER);
        c.g.renderItem(icon(net.minecraft.world.item.Items.EMERALD),166,163);
        c.text("× "+data.bounty(),188,167,61,AQUA);
        c.text(ui("cxp",Contracts.XP),252,167,154,AQUA);
        c.box(165,193,242,1,EDGE);
        if(data.active()!=0 && !data.ready())c.wrap(ui("track"),166,201,240,2,PAPER);
        else c.action(pending?I18n.get("rp.busy"):ui(data.ready()?"claim":"accept"),275,203,132,!pending,data.ready()?AMBER:AQUA,true);
    }
    private void operations(CyberScreenCanvas c,long now){
        int reveal=CyberScreen.transition(now-changed,175);
        for(int i=0;i<count();i++){
            int y=row(i),h=rowHeight();
            boolean active=i==choice;
            float over=c.approach(i,c.hit(165,y,242,h));
            int tone=active?AQUA:over>.25?PAPER:MUTED;
            c.box(165,y,242,h,alpha(active?AQUA:RED,(active?42:16)+(int)(over*30)));
            c.box(165,y,active?3:1,h,active?AQUA:EDGE);
            c.glyph(179,y+h/2,active?AQUA:RED,SYMBOLS[(lab()?4:0)+i]);
            c.text(label(i),193+Math.round(over*3),y+(h-8)/2,187,tone);
            if(active){
                c.right(">",400,y+(h-8)/2,9,tone);
                c.box(168,y+h-1,239*(255-reveal)/255,1,alpha(AQUA,130));
            }
        }
        int shift=reveal/34;
        c.wrap(description(),166+shift,145,240-shift,3,PAPER);
        String note="";
        int color=AMBER;
        if(confirm>=0){note=result(11)+(doc()?"  "+ui("refund",data.refund()):"");color=RED;}
        else if(feedback>0 && now-feedbackAt<2300){note=result(feedback);color=feedback<=2?AQUA:RED;}
        else if(monitoring() && choice==0){note=status();color=data.severity()>0?RED:AQUA;}
        else if(!blocked.isEmpty())note=blocked;
        else if(doc() && choice==2)note=ui("refund",data.refund());
        else if(doc() && choice==1){note=diagnosis();color=AQUA;}
        else if(monitoring()){note=ui("monitor");color=AQUA;}
        c.text(note,166,178,240,color);
        c.box(165,193,242,1,EDGE);
        int x=165;
        if(monitoring() && choice==0)c.text(ui("live"),x,207,130,AQUA);
        else if(bill.isEmpty())c.text(ui("free"),x,207,107,MUTED);
        else for(var e:bill.entrySet()){
            boolean enough=Practice.pay(minecraft.player,java.util.Map.of(e.getKey(),e.getValue()),false);
            c.g.renderItem(icon(e.getKey()),x,203);
            c.text("×"+e.getValue(),x+17,207,27,enough?AQUA:RED);
            if(c.hit(x,201,44,21))c.tooltip(ui("cost")+" • "+e.getKey().getDescription().getString()+" ×"+e.getValue());
            x+=45;
        }
        String apply=monitoring() && choice==0?ui("monitor"):pending?I18n.get("rp.busy"):confirm>=0?ui("confirm"):I18n.get("rp.apply");
        c.action(apply,306,203,101,!pending && blocked.isEmpty(),destructive()?RED:AQUA,true);
        if(c.hit(306,203,101,17) && !blocked.isEmpty())c.tooltip(blocked);
    }
    private void cycleChip(int by){
        chip=Math.floorMod(chip+by,Sv.CHIPS.size());
        select();
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(!pending && lab() && choice==4 && dy!=0 && inside((mx-left)/scale,(my-top)/scale,11,34,142,188)){
            cycleChip(dy>0?-1:1);return true;
        }
        return false;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0 || scale==0)return false;
        double x=(mx-left)/scale,y=(my-top)/scale;
        if(inside(x,y,387,0,29,25)){onClose();return true;}
        if(pending)return false;
        if(doc())for(int i=0;i<3;i++)if(inside(x,y,154+i*77,2,76,24)){
            equipment=i==1;contracts=i==2;select();return true;
        }
        if(contracts){
            if(!inside(x,y,275,203,132,17) || data.active()!=0 && !data.ready())return false;
            pending=true;
            PacketDistributor.sendToServer(new Practice.Order(data.revision(),data.ready()?Practice.CLAIM:Practice.ACCEPT));
            return true;
        }
        if(!list()){
            for(int i=0;i<count();i++)if(inside(x,y,165,row(i),242,rowHeight())){
                choice=i;select();return true;
            }
            if(lab() && choice==4)for(int i=0;i<2;i++)if(inside(x,y,18+106*i,87,22,28)){
                cycleChip(i==0?-1:1);return true;
            }
            if(!inside(x,y,306,203,101,17))return false;
            refresh();
            if(!blocked.isEmpty()){Client.play("denied");return true;}
            if(destructive() && confirm!=choice){confirm=choice;Client.play("select");return true;}
        }else if(doc() || !inside(x,y,282,205,125,17))return false;
        pending=true;
        PacketDistributor.sendToServer(new Practice.Order(data.revision(),op()));
        return true;
    }
}
