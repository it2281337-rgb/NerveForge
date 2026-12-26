package dev.sv;

import net.neoforged.neoforge.common.ModConfigSpec;
import static net.neoforged.neoforge.common.ModConfigSpec.*;

final class Settings {
    private static final Builder s = new Builder(), c = new Builder();
    static final IntValue duration = s.comment("Maximum cycle in ticks (20 ticks per second)").defineInRange("durationTicks",200,10,12000);
    static final DoubleValue speed = s.comment("Fraction of normal time inside the field").defineInRange("timeScale",0.20,0.001,1.0);
    static final DoubleValue gain = s.comment("Percentage points per second").defineInRange("heatPerSecond",10.0,0.01,200.0);
    static final DoubleValue xpRate = s.comment("Cyber XP per positive vanilla XP point; fractional credit is retained").defineInRange("cyberXpRate",0.10,0.0,100.0);
    static final IntValue lock = s.comment("Minimum time after critical overheating before restart, in ticks").defineInRange("criticalLockTicks",160,1,72000);
    static final IntValue cooldown = s.comment("Cooling from 100% to 0% in ticks, independent of critical lock").defineInRange("cooldownTicks",400,1,72000);
    static final IntValue radius = s.defineInRange("radius",32,2,128);
    static final IntValue fade = s.defineInRange("recoveryTicks",24,1,100);
    static final IntValue penalty = s.defineInRange("overloadTicks",120,0,1200);
    static final IntValue weak = s.comment("Effect levels. Zero disables the effect").defineInRange("weakness",2,0,5);
    static final IntValue nausea = s.defineInRange("nausea",1,0,5);
    static final IntValue slow = s.defineInRange("slowness",2,0,5);
    static final IntValue x = c.comment("Negative offsets anchor to right / bottom").defineInRange("hudX",10,-8192,8192);
    static final IntValue y = c.defineInRange("hudY",10,-8192,8192);
    static final BooleanValue intro=c.comment("Show the short flashing spinal sequence on Sandevistan activation.").define("sandevistanIntro",true);
    static final DoubleValue fx = c.defineInRange("visualStrength",0.8,0.0,1.0);
    static final DoubleValue volume = c.defineInRange("volume",0.75,0.0,1.0);
    static final IntValue fullBonus=s.defineInRange("fullToleranceBonus",48,0,500),
        migrationTicks=s.defineInRange("legacySafetyTicks",12000,0,72000);
    static final DoubleValue bonusRate=s.defineInRange("extraToleranceRate",1.0/3,0.0,1.0);
    static final IntValue baseLoad=s.defineInRange("baseCapacity",32,1,1000);
    static final DoubleValue maxLoad=s.defineInRange("installationLimit",1.5,1.0,4.0),
        stressGain=s.defineInRange("stressGain",1.0,0.0,10.0),
        relief=s.defineInRange("stressRecovery",1.0,0.0,10.0),
        failureChance=s.defineInRange("failureChance",0.18,0.0,1.0);
    static final IntValue blindnessInterval=s.comment("Base interval for vision loss in ticks. Legacy config key retained for existing worlds.").defineInRange("crisisDamageIntervalTicks",60,20,600);
    static final IntValue apogeeBonus=s.defineInRange("apogeeExtensionTicks",60,0,200);
    static final DoubleValue falconDamage=s.defineInRange("falconMeleeMultiplier",1.25,1.0,3.0);
    static final BooleanValue reduceFlash=c.define("reduceFlashing",false);
    static final DoubleValue noise=c.defineInRange("neuralInterference",0.75,0.0,1.0),
        distortion=c.defineInRange("neuralAudio",0.5,0.0,1.0);
    static final BooleanValue hostileHacks=s.define("allowPlayerHacks",true);
    static final IntValue queueSize=s.defineInRange("queueSize",3,1,4),
        traceLimit=s.defineInRange("traceBlocks",48,4,96),
        hackGuard=s.defineInRange("hackGuardTicks",40,20,600);
    static final IntValue wheelHold=c.defineInRange("wheelHoldMillis",250,120,800);
    static final IntValue legDashTicks=s.defineInRange("legDashCooldownTicks",50,10,600);
    static final DoubleValue legDashSpeed=s.defineInRange("legDashSpeed",1.65,.5,2.4),
        secondJump=s.defineInRange("secondJumpVelocity",.48,.3,.85);
    static final boolean combat=CombatConfig.configure(s);
    static final IntValue episodeRecovery=s.defineInRange("episodeRecoveryTicks",2400,200,72000);
    static final DoubleValue episodePenalty=s.defineInRange("episodeFaultIncrease",.25,0.0,1.0);
    static final IntValue serviceCooldown=s.defineInRange("therapyCooldownTicks",2400,200,72000);
    static final DoubleValue discovery=s.defineInRange("discoveryXpMultiplier",1.0,0.0,10.0);
    static final IntValue serviceFee=s.defineInRange("medicalFee",6,1,16);
    static final BooleanValue operationAnimation=c.define("surgeryAnimation",true);
    static final java.util.List<IntValue> siteRates=java.util.Arrays.stream(Corporations.SITES)
        .map(id->s.defineInRange("facilityPercent_"+id,65,0,100)).toList();
    static final IntValue detectRadius=s.defineInRange("facilitySensorRadius",10,4,16),
        uploadDelay=s.defineInRange("hostileUploadTicks",50,20,160),
        bypassTime=s.defineInRange("securityBypassTicks",60,20,180);
    static final IntValue alarmReset=s.defineInRange("alarmResetTicks",600,100,7200),
        bounty=s.defineInRange("contractEmeralds",6,1,64),specialDelay=s.defineInRange("agentCooldownTicks",100,40,1200);
    static final ModConfigSpec SERVER=s.build(), CLIENT=c.build();
}