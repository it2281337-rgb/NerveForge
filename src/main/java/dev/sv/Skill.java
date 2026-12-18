package dev.sv;

import java.util.Locale;

/** Stable persisted bit positions and network indices. Append new skills, never reorder. */
enum Skill {
    ENDURANCE(1, 1, 0), ECONOMY(2, 4, 1 << 0), CAPACITY(3, 8, (1 << 1) | (1 << 3)),
    COOLANT(1, 1, 0), RESTART(2, 4, 1 << 3), RECOVERY(3, 8, (1 << 4) | (1 << 0)),
    DILATION(1, 2, 0), REACH(2, 5, 1 << 6), STABILITY(3, 9, (1 << 7) | (1 << 9)),
    DAMPER(1, 1, 0), ADAPTATION(2, 4, 1 << 9), RESILIENCE(3, 8, (1 << 10) | (1 << 6)),
    RANGE(1,1,0), FOCUS(2,3,1<<12), ZOOM(3,6,1<<13),
    NIGHT(1,2,0), TRACK(2,5,1<<15), ORE(3,9,(1<<16)|(1<<13)),
    RAM(1,2,0), BANDWIDTH(2,5,1<<18), COMPILE(3,9,1<<19),
    TALON(1,2,0), LUNGE(2,5,1<<21), FLURRY(3,9,1<<22),
    FIBER(1,2,0), ARC(2,5,1<<24), RELAY(3,9,1<<25),
    SPRING(2,4,0), STRIDE(2,4,0), IMPACT(2,4,0),
    SALVAGE(2,4,RAM.bit()), SHUNT(2,7,SALVAGE.bit()), ECHO(3,11,SHUNT.bit()),
    RIPOSTE(2,5,TALON.bit()), SUTURE(3,9,RIPOSTE.bit()),
    SNARE(2,5,FIBER.bit()), SIPHON(3,9,SNARE.bit()),
    SHOCKWAVE(3,8,SPRING.bit()), CUSHION(2,7,IMPACT.bit()),
    PARKOUR(2,6,STRIDE.bit()), SLIPSTREAM(2,6,STRIDE.bit()), MOMENTUM(3,10,SLIPSTREAM.bit());

    boolean optical(){return slot()==BodySlot.EYES;}
    BodySlot slot(){
        if(ordinal()>=30)return switch(this){
            case SALVAGE,SHUNT,ECHO -> BodySlot.DECK;
            case RIPOSTE,SUTURE,SNARE,SIPHON -> BodySlot.ARMS;
            default -> BodySlot.LEGS;
        };
        return switch(ordinal()/3){
            case 4,5 -> BodySlot.EYES;
            case 6 -> BodySlot.DECK;
            case 7,8 -> BodySlot.ARMS;
            case 9 -> BodySlot.LEGS;
            default -> BodySlot.SPINE;
        };
    }
    int kind(){
        return switch(this){
            case FIBER,ARC,RELAY,SNARE,SIPHON,STRIDE,PARKOUR,SLIPSTREAM,MOMENTUM -> 2;
            default -> 1;
        };
    }

    private final int cost, level;
    private final long requires;
    private final String key;

    Skill(int cost, int level, long requires) {
        this.cost = cost;
        this.level = level;
        this.requires = requires;
        this.key = "skill.sandevistan." + name().toLowerCase(Locale.ROOT);
    }

    int cost() { return cost; }
    int level() { return level; }
    long requires() { return requires; }
    long bit() { return 1L << ordinal(); }
    boolean owned(long mask) { return (mask & bit()) != 0; }
    String key() { return key; }

    boolean canBuy(long mask, int playerLevel, int points) {
        return !owned(mask) && playerLevel >= level && points >= cost && (mask & requires) == requires;
    }
}
