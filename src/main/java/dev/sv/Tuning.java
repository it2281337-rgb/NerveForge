package dev.sv;

/** Pure gameplay values shared by targeting, cooldowns and item inspection. */
final class Tuning {
    private Tuning(){}
    static final int LOCAL_RANGE=8, UNITS_PER_RAM=40;
    static int regen(java.util.Set<String> mask){return Skill.BANDWIDTH.owned(mask)?3:2;}

    record Arm(double range,int damage,int recovery,int targets,int dashRange,int dashDelay){}
    static Arm arm(java.util.Set<String> skills,boolean wire){
        if(wire){
            boolean arc=Skill.ARC.owned(skills);
            return new Arm(Skill.FIBER.owned(skills)?7:5,arc?7:5,16,arc?5:3,0,0);
        }
        return new Arm(3.2,Skill.TALON.owned(skills)?10:7,Skill.FLURRY.owned(skills)?9:12,
            1,Skill.LUNGE.owned(skills)?9:6,60);
    }
}