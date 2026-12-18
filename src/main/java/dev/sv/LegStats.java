package dev.sv;

record LegStats(int charge, int cooldown, int speed, int reduction, double velocity) {
    static final int SAFE=3;
    static LegStats of(java.util.Set<String> mask){
        return new LegStats(20,24,Skill.STRIDE.owned(mask)?38:23,
            Skill.IMPACT.owned(mask)?80:55,Skill.SPRING.owned(mask)?.98:.83);
    }
}