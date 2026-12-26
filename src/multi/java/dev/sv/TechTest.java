package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import static dev.sv.PairProbe.*;

/** Isolated two-client test world. Times are real server ticks, independent of any time field. */
final class TechTest {
    static final BlockPos bed=new BlockPos(2,80,1),gate=new BlockPos(0,81,3);
    static int initial,spent;
    static net.minecraft.world.entity.monster.Husk one,two,shockVictim;
    static float decoyHealth;
    private static net.minecraft.world.entity.monster.Husk target(ServerPlayer p,double x){
        var h=new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK,p.serverLevel());
        h.setNoAi(true);h.moveTo(x,80,4.5,0,0);p.serverLevel().addFreshEntity(h);
        return h;
    }
    static void expect(boolean ok,String label){
        if(!ok)throw new AssertionError("Tech step "+tick+": "+label);
        System.out.println("TECH PASS "+label);
    }
    static void act(ServerPlayer p,int op){
        try {
            var revision=Surgery.class.getDeclaredField("revision");
            revision.setAccessible(true);
            var menu=Sv.user(p).menu;
            Surgery.handle(p,new Net.Action(op,revision.getLong(menu)));
        } catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    static void slot(ServerPlayer a,BodySlot slot,int k){
        a.getInventory().setItem(7,slot.item(k).getDefaultInstance());
        act(a,Surgery.operation(slot,k,slot.occupied(a)?Surgery.SWAP:Surgery.INSTALL));
        expect(slot.kind(a)==k,"slot "+slot+" variant "+k);
    }
    static void run(ServerPlayer a,ServerPlayer b){
        var level=a.serverLevel();
        var u=Sv.user(a);
        var deck=u.deck;
        switch(tick){
            case 0 -> {
                for(int x=-4;x<5;x++)for(int z=-3;z<=12;z++)
                    level.setBlock(new BlockPos(x,79,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
                a.teleportTo(level,.5,80,.5,0,0);
                b.teleportTo(level,.5,80,6.5,180,0);
                seed(b);
                var state=Clinic.COUCH.get().defaultBlockState();
                level.setBlock(bed,state,26);
                state.getBlock().setPlacedBy(level,bed,state,a,Clinic.COUCH_ITEM.get().getDefaultInstance());
                Progress.addLevels(a,64);
                // Keep repeated combat uploads below the random neural fault threshold.
                // The independent physiology tests cover failures under overload.
                Sv.data(a).putInt("shards",10);
                Surgery.open(a,bed);
                slot(a,BodySlot.DECK,1);
                a.getInventory().setItem(6,Sv.IMPLANT.get().getDefaultInstance());
                act(a,Surgery.INSTALL);
                expect(!BodySlot.SPINE.change(a,Surgery.INSTALL) && !Sv.equipped(a) && BodySlot.DECK.occupied(a)
                    && BodySlot.SPINE.count(a)==1,"deck prevents spine install");
                b.getInventory().setItem(6,Sv.DECK.get().getDefaultInstance());
                expect(!BodySlot.DECK.change(b,Surgery.INSTALL) && Sv.equipped(b) && !BodySlot.DECK.occupied(b)
                    && BodySlot.DECK.count(b)==1,"spine prevents deck install");
                slot(a,BodySlot.ARMS,1);
                slot(a,BodySlot.LEGS,1);
                act(a,Skill.FIBER.ordinal());
                expect(Progress.mask(a).equals(Skill.legacy(0)),"wire skills denied without wire");
                for(var skill:new Skill[]{Skill.RAM,Skill.BANDWIDTH,Skill.COMPILE,Skill.TALON,Skill.LUNGE,Skill.FLURRY,Skill.SPRING})
                    act(a,skill.ordinal());
                expect(Progress.mask(a).size()==7,"seven purchases");
                act(a,Skill.ECHO.ordinal());
                expect(!Skill.ECHO.owned(Progress.mask(a)),"echo blocked without prerequisites");
                for(var skill:new Skill[]{Skill.SALVAGE,Skill.SHUNT,Skill.ECHO,Skill.RIPOSTE,Skill.SUTURE,
                        Skill.SHOCKWAVE,Skill.IMPACT,Skill.CUSHION})act(a,skill.ordinal());
                var mask=Progress.mask(a);
                expect(mask.size()==15 && Skill.ECHO.owned(mask) && !Skill.ENDURANCE.owned(mask)
                        && Skill.SHUNT.owned(mask) && !Skill.MOMENTUM.owned(mask),"high skill bits independent");
                int points=Progress.points(a);
                act(a,Skill.ECHO.ordinal());
                expect(Progress.points(a)==points && Progress.mask(a).equals(mask),"duplicate high skill rejected");
                act(a,Surgery.CLOSE);
                a.getInventory().selected=0;
            }
            case 20 -> {
                expect(Scan.trace(a).entity()==b.getId(),"player acquired");
                initial=deck.ram(a);
                deck.select(a,Deck.Program.JAM.ordinal());
                deck.request(a);
            }
            case 27 -> expect(!Sv.jammed(b),"loading before jam");
            case 49 -> {
                spent=deck.ram(a);
                expect(Sv.jammed(b)&&spent<initial,"jam and RAM debit");
                Sv.toggle(b);
                expect(!Sv.user(b).cycle.running,"jammed activation denied");
                deck.request(a);
            }
            case 75 -> {
                expect(deck.ram(a)>spent && Sv.data(a).getIntArray("deck_timers")[Deck.Program.JAM.ordinal()]>0,
                    "regen and cooldown");
                level.setBlock(gate,Blocks.IRON_TRAPDOOR.defaultBlockState()
                    .setValue(BlockStateProperties.OPEN,true),3);
                deck.select(a,Deck.Program.SWITCH.ordinal());
                deck.request(a);
            }
            case 90 -> {
                expect(!level.getBlockState(gate).getValue(BlockStateProperties.OPEN),"remote trapdoor");
                level.removeBlock(gate,false);
                u.arms.handle(a,Arms.TOGGLE);
            }
            case 93 -> u.legs.handle(a,true);
            case 101 -> {
                a.setOnGround(false);
                var velocity=a.getDeltaMovement();
                u.legs.handle(a,false);
                expect(a.getDeltaMovement().equals(velocity),"no air jump on release");
                a.setOnGround(true);
            }
            case 104 -> {
                expect(u.arms.kind==1,"blades deployed");
                a.setDeltaMovement(Vec3.ZERO);
                a.setOnGround(false);
                u.arms.handle(a,Arms.DASH);
                expect(a.getDeltaMovement().lengthSqr()==0,"no air dash");
                a.setOnGround(true);
                u.arms.handle(a,Arms.DASH);
                expect(a.getDeltaMovement().z>1,"ground dash");
            }
            case 135 -> {
                expect(!Sv.jammed(b),"jam expires");
                expect(a.getZ()>1.5,"client dash displacement");
                a.teleportTo(level,.5,80,.5,0,0);
                a.setDeltaMovement(Vec3.ZERO);
            }
            case 148 -> {
                expect(a.onGround(),"jump starts grounded");
                u.legs.handle(a,true);
            }
            case 170 -> {
                shockVictim=target(a,-1.05);
                shockVictim.teleportTo(-1.05,80,.5);
                shockVictim.getAttribute(Attributes.ARMOR).setBaseValue(0);
                for(var slot:net.minecraft.world.entity.EquipmentSlot.values())
                    if(slot.isArmor())shockVictim.setItemSlot(slot,net.minecraft.world.item.ItemStack.EMPTY);
                u.legs.handle(a,false);
                expect(a.getDeltaMovement().y>.9 && !a.onGround(),"charged jump");
            }
            case 175 -> {
                expect(a.getY()>80.5,"client jump displacement");
                u.legs.handle(a,true);
                u.legs.handle(a,false);
            }
            case 203 -> {
                expect(shockVictim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) &&
                    shockVictim.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier()==1,"shockwave slowness II");
                expect(Math.abs(shockVictim.getHealth()-(20-Legs.SHOCK_DAMAGE))<.01,"shockwave single damage");
                shockVictim.discard();
                a.teleportTo(level,.5,80,.5,0,0);
                b.teleportTo(level,.5,80,4.5,180,0);
                Legs.fall(new net.neoforged.neoforge.event.entity.living.LivingFallEvent(a,8,1));
                expect(a.hasEffect(MobEffects.DAMAGE_RESISTANCE),"cushion grants resistance");
                Surgery.open(a,bed);
                slot(a,BodySlot.ARMS,2);
                for(var skill:new Skill[]{Skill.FIBER,Skill.ARC,Skill.RELAY,Skill.SNARE,Skill.SIPHON})act(a,skill.ordinal());
                slot(a,BodySlot.LEGS,2);
                for(var skill:new Skill[]{Skill.STRIDE,Skill.PARKOUR,Skill.SLIPSTREAM,Skill.MOMENTUM})act(a,skill.ordinal());
                expect(Progress.mask(a).size()==24 && Skill.MOMENTUM.owned(Progress.mask(a)),"all secondary skill branches");
                act(a,Surgery.CLOSE);
            }
            case 217 -> {
                double height=a.getAttributeValue(Attributes.STEP_HEIGHT);
                a.setSprinting(true);
                u.legs.tick(a);
                expect(a.getAttributeValue(Attributes.STEP_HEIGHT)>height+.49,"parkour increases step height");
                a.setSprinting(false);
                u.legs.tick(a);
                expect(a.getAttributeValue(Attributes.STEP_HEIGHT)==height,"parkour removed after sprint");
            }
            case 220 -> {
                expect(a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)>.13,"enhanced speed");
                deck.select(a,Deck.Program.BLIND.ordinal());
                u.arms.handle(a,Arms.ROUTE+Deck.Program.RESET.ordinal());
                expect(Rig.route(a)==Deck.Program.RESET.ordinal(),"route to hostile program");
                u.arms.handle(a,Arms.TOGGLE);
            }
            case 236 -> {
                expect(u.arms.kind==2,"wire deployed");
                u.arms.handle(a,Arms.HIT);
                expect(b.getHealth()<20,"wire damage");
            }
            case 257 -> {
                expect(Sv.user(b).cycle.lock>0 && Sv.jammed(b),"wire program relay");
                var shadow=new Deck();
                expect(shadow.ram(a)==deck.ram(a),"RAM restored from player NBT");
                expect(has("techProfile")&&has("techJam")&&has("techWire"),"two client profiles and jam");
                b.teleportTo(level,3.5,80,8.5,180,0);
                one=target(a,.5);two=target(a,1.8);
                u.arms.handle(a,Arms.ROUTE+Deck.Program.BLIND.ordinal());
                expect(Rig.route(a)==Deck.Program.BLIND.ordinal(),"route changed for mobs");
                deck.select(a,Deck.Program.BLIND.ordinal());
            }
            case 270 -> {
                int before=deck.ram(a);
                u.arms.handle(a,Arms.HIT);
                expect(one.getHealth()<20 && two.getHealth()<20,"wire multi hit");
                expect(one.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && two.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"wire snare");
                expect(deck.ram(a)==before+10,"wire siphon refunds one RAM");
            }
            case 286 -> {
                expect(one.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),"blind relayed");
                expect(two.hasEffect(MobEffects.BLINDNESS),"deck echo affects secondary enemy");
                expect(a.hasEffect(MobEffects.DAMAGE_RESISTANCE),"deck shunt grants resistance");
                one.teleportTo(.5,80,4.5);
                deck.select(a,Deck.Program.SCRAMBLE.ordinal());
                deck.request(a);
            }
            case 308 -> expect(one.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),"disorientation");
            case 312 -> {
                deck.select(a,Deck.Program.SURGE.ordinal());
                deck.request(a);
                expect(deck.locked()==one,"direct host acquired");
                level.setBlock(gate,Blocks.STONE.defaultBlockState(),3);
            }
            case 318 -> {
                expect(deck.locked()==null && one.getHealth()>10,"wall cancels in-progress upload");
                level.removeBlock(gate,false);
            }
            case 346 -> {
                one.teleportTo(1.06,80,4.5);
                two.teleportTo(2,80,4.5);
                expect(Scan.trace(a).entity()!=one.getId(),"off-axis mob outside hard ray");
                deck.select(a,Deck.Program.SURGE.ordinal());
                deck.request(a);
            }
            case 347 -> {
                expect(deck.locked()==one,"soft deck acquisition, load="+Chrome.load(a)+" stress="+Neural.stress(a)+" offline="+Neural.offline(a,BodySlot.DECK)+" ram="+deck.ram(a)+" position="+a.position());
                one.teleportTo(1.18,80,4.5);
                two.teleportTo(.5,80,3);
                decoyHealth=two.getHealth();
            }
            case 353 -> expect(deck.locked()==one,"moving host retained over directly targeted decoy");
            case 375 -> {
                expect(two.getHealth()==decoyHealth,"decoy untouched");
                expect(one.getHealth()<11,"surge hits mob");one.discard();two.discard();
                level.setBlock(gate,Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,net.minecraft.core.Direction.EAST),3);
            }
            case 405 -> {deck.select(a,0);deck.request(a);}
            case 422 -> expect(level.getBlockState(gate).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED),"piston extended");
            case 440 -> {
                expect(!level.getBlockState(gate).getValue(net.minecraft.world.level.block.piston.PistonBaseBlock.EXTENDED),"piston reverted");
                level.setBlock(gate,Blocks.DISPENSER.defaultBlockState(),3);
                ((net.minecraft.world.level.block.entity.DispenserBlockEntity)level.getBlockEntity(gate)).setItem(0,net.minecraft.world.item.Items.APPLE.getDefaultInstance());
                deck.request(a);
            }
            case 456 -> {
                expect(((net.minecraft.world.level.block.entity.DispenserBlockEntity)level.getBlockEntity(gate)).isEmpty(),"dispenser fired");
                level.removeBlock(gate,false);
                var door=Blocks.IRON_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH);
                level.setBlock(gate.below(),door,2);
                level.setBlock(gate,door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),3);
            }
            case 483 -> deck.request(a);
            case 498 -> {
                expect(level.getBlockState(gate.below()).getValue(BlockStateProperties.OPEN),"iron door");
                expect(has("remoteCharge"),"remote deck, blades and leg charge");
                expect(has("remoteSwap"),"remote wire and runners after swap");
                expect(has("techHighSkills"),"client receives all high bits without aliasing");
                expect(Rig.program(a,0)==0 && Rig.program(a,6)==6,"legacy programs");
                for(int i=1;i<=5;i++)expect(Rig.of(i).ordinal()==i-1,"hardware "+i);
                expect(!Rig.edit(a,18+Rig.WIRE),"no block program on wire");
                expect(Rig.edit(a,32+18+Rig.WIRE) && Rig.program(a,Rig.WIRE)==1 && Rig.program(a,1)==-1,"wire move");
                expect(Rig.edit(a,Rig.WIRE*32+19) && Rig.program(a,1)==1,"wire swap back");
                for(int i=7;i<17;i++){
                    a.getInventory().setItem(8,Sv.CHIPS.get(i).get().getDefaultInstance());
                    expect(Rig.edit(a,32+i) && Rig.program(a,1)==i && !Rig.edit(a,32+i),"replace "+i);
                }
                a.getInventory().setItem(8,Sv.CHIPS.get(11).get().getDefaultInstance());
                expect(Rig.edit(a,64+11),"install ping");
                level.setBlock(gate.south(),Blocks.DISPENSER.defaultBlockState(),3);
                deck.refund(a,20);
                deck.enqueue(a,11);
                deck.enqueue(a,16);
                deck.enqueue(a,16);
                expect(deck.reserved()==4 && !Rig.edit(a,49),"reservation, duplicate and hot swap "+deck.reserved());
                deck.cancel();
                expect(deck.reserved()==0,"cancel releases RAM");
            }
            case 505 -> {
                initial=deck.ram(a);
                deck.enqueue(a,11);
                deck.enqueue(a,16);
            }
            case 540 -> {
                expect(!deck.busy() && deck.ram(a)<initial-20,"both programs completed");
                expect(Network.execute(a,gate.below(),Deck.Program.DISABLE),"disable");
                expect(!level.getBlockState(gate.below()).getValue(BlockStateProperties.OPEN),"disabled door");
            }
            case 605 -> {
                Sv.data(a).remove("shards");
                expect(level.getBlockState(gate.below()).getValue(BlockStateProperties.OPEN),"restored door");
                Surgery.open(a,bed);
                Progress.addPoints(a,10);
                Progress.addPoints(a,30);
                int budget=Progress.points(a);
                expect(Chrome.capacity(a)==48,"untrained late game tolerance");
                act(a,Skill.SYMBIOSIS.ordinal());
                expect(Progress.points(a)==budget,"missing adaptation prerequisites");
                for(var skill:Skill.values())if(skill.slot()==BodySlot.EDGE)act(a,skill.ordinal());
                act(a,Skill.SYMBIOSIS.ordinal());
                expect(Chrome.breakdown(a).training()==72 && Chrome.capacity(a)==88 && Progress.points(a)==budget-30,"clinic adaptation and duplicate protection");
                act(a,Skill.AIR_DASH.ordinal());
                expect(Skill.AIR_DASH.owned(Progress.mask(a)),"dash learned at clinic");
                expect(!u.legs.move(a,Legs.DASH_BASE+8),"bad direction rejected");
                expect(u.legs.move(a,Legs.DASH_BASE+2) && !u.legs.move(a,Legs.DASH_BASE+2),"dash cooldown");
            }
            case 617 -> {
                expect(a.getX()<-.5,"client responded to dash");
                a.teleportTo(level,.5,80,.5,0,0);
            }
            case 628 -> {
                Surgery.open(a,bed);
                slot(a,BodySlot.LEGS,1);
                act(a,Skill.DOUBLE_JUMP.ordinal());
                expect(Skill.DOUBLE_JUMP.owned(Progress.mask(a)),"double jump learned at clinic");
                a.teleportTo(level,.5,83,.5,0,0);
            }
            case 632 -> {
                expect(u.legs.move(a,Legs.SECOND) && !u.legs.move(a,Legs.SECOND),"one jump in air");
            }
            case 637 -> {
                expect(a.getY()>83,"client responded to second jump");
                a.teleportTo(level,.5,80,.5,0,0);
            }
            case 648 -> {
                BlockPos bench=new BlockPos(-1,80,2);
                level.setBlock(bench,Ripper.STATION.get().defaultBlockState(),3);
                a.getInventory().clearContent();
                a.getInventory().setItem(a.getInventory().selected,Sv.BLADES.get().getDefaultInstance());
                a.getInventory().setItem(12,new net.minecraft.world.item.ItemStack(Ripper.ALLOY.get(),4));
                a.getInventory().setItem(13,new net.minecraft.world.item.ItemStack(Clinic.PROCESSOR.get(),2));
                a.inventoryMenu.broadcastChanges();
                u.practice.open(a,bench,null);
                var stolen=new Practice.Order(u.practice.revision(),0);
                Sv.user(b).practice.order(b,stolen);
                expect(Practice.tuning(a.getMainHandItem()).getInt(Practice.QUALITY)==0,"other player cannot use session");
            }
            case 696 -> {
                expect(Practice.tuning(a.getMainHandItem()).getInt(Practice.QUALITY)==1 && a.getInventory().countItem(Ripper.ALLOY.get())==2,"remote upgrade exact payment");
                expect(has("upgradeSynced"),"upgraded item synced");
                for(var user:java.util.List.of(a,b)){
                    user.getInventory().clearContent();
                    Contracts.accept(user);
                    Contracts.objective(user,1);
                    Contracts.claim(user);
                }
                var core=bed.above(3);
                level.setBlock(core,Security.CORE.get().defaultBlockState(),3);
                var site=(Security)level.getBlockEntity(core);
                site.site=2;
                b.teleportTo(level,a.getX()+1,a.getY(),a.getZ(),0,0);
                for(var user:java.util.List.of(a,b))Contracts.accept(user);
                expect(Security.hack(a,core,Deck.Program.DISABLE),"team shutdown");
                for(var user:java.util.List.of(a,b)){
                    expect(Sv.data(user).getBoolean("contract_ready"),"nearby participant credited");
                    var doc=net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                    doc.setVillagerData(doc.getVillagerData().setProfession(Ripper.JOB.get()));
                    doc.moveTo(user.getX(),user.getY(),user.getZ(),0,0);
                    doc.setNoAi(true);level.addFreshEntity(doc);
                    var service=Sv.user(user).practice;
                    service.open(user,null,doc);
                    var order=new Practice.Order(service.revision(),Practice.CLAIM);
                    service.order(user,order);service.order(user,order);
                    service.order(user,new Practice.Order(service.revision(),Practice.CLAIM));
                    doc.discard();
                    expect(user.getInventory().countItem(net.minecraft.world.item.Items.EMERALD)==2*Settings.bounty.get(),"one payout per participant");
                }
                System.out.println("SV TECH PASS");
                send("finish");
            }
        }
    }
}
