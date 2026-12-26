package dev.sv;

import net.neoforged.neoforge.common.ModConfigSpec.*;

final class CombatConfig {
    static IntValue windup,comboWindow,bind,immune,miss;
    static DoubleValue heavy,plunge,finisher,fullStress,bonusScale;
    static IntValue duration,rest,charge,slamDelay,stun;
    static DoubleValue melee,arms,projectile,absorb,knockback,base,extra,slam,radius,wood;
    static boolean configure(Builder b){
        b.push("berserk");
        duration=b.defineInRange("durationTicks",160,20,2400);
        rest=b.defineInRange("cooldownTicks",700,20,72000);
        melee=b.defineInRange("meleeMultiplier",1.35,1,4);
        arms=b.defineInRange("armMultiplier",1.15,1,3);
        projectile=b.defineInRange("projectileMultiplier",.5,.1,1);
        absorb=b.defineInRange("absorption",.25,0,.65);
        knockback=b.defineInRange("knockbackMultiplier",.4,.1,1);
        b.pop().push("gorilla");
        base=b.defineInRange("punchDamage",6.,1,50);
        extra=b.defineInRange("chargeDamage",8.,1,50);
        charge=b.defineInRange("chargeTicks",20,8,80);
        slamDelay=b.defineInRange("slamCooldownTicks",100,20,2400);
        slam=b.defineInRange("slamDamage",5.,1,50);
        radius=b.defineInRange("slamRadius",3.,1,6);
        wood=b.defineInRange("logSpeed",4.,1,10);
        stun=b.defineInRange("stunTicks",12,1,40);
        fullStress=b.defineInRange("fullPunchStress",8.,0,50);
        bonusScale=b.defineInRange("punchSkillScale",.5,0.,1.);
        miss=b.defineInRange("missRecoveryTicks",22,10,80);
        b.pop().push("armTechniques");
        windup=b.defineInRange("windupTicks",12,5,50);
        comboWindow=b.defineInRange("chainTicks",32,16,80);
        bind=b.defineInRange("wireHoldTicks",10,2,20);
        immune=b.defineInRange("controlImmunityTicks",40,20,200);
        heavy=b.defineInRange("bladeHeavyMultiplier",1.65,1,3);
        plunge=b.defineInRange("bladeDropMultiplier",1.4,1,3);
        finisher=b.defineInRange("bladeThirdMultiplier",1.35,1,3);
        b.pop();
        return true;
    }
}
