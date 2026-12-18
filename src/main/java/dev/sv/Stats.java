package dev.sv;

import static dev.sv.Skill.*;

/** Effective limits after applying player upgrades to the server's base configuration. */
record Stats(int duration, double gain, int cooldown, int radius, double speed, int fade,
             int penalty, int weak, int nausea, int slow, int lock) {
    static Stats of(java.util.Set<String> mask) {
        // Scale the safety timer together with thermal endurance. Otherwise a longer
        // cycle would still hit the old heat ceiling at exactly ten seconds.
        double endurance = ENDURANCE.owned(mask) ? 1.20 : 1;
        double efficiency = ECONOMY.owned(mask) ? 0.85 : 1;
        double capacity = CAPACITY.owned(mask) ? 1.15 : 1;
        double thermalBudget = endurance * capacity / efficiency;
        double cool = COOLANT.owned(mask) ? 0.8 : 1;
        double lock = RESTART.owned(mask) ? 0.75 : 1;
        if (RECOVERY.owned(mask)) cool *= 0.75;
        int damp = DAMPER.owned(mask) ? 1 : 0;
        int resistance = RESILIENCE.owned(mask) ? 1 : 0;

        return new Stats(
            (int) Math.ceil(Settings.duration.get() * thermalBudget),
            Settings.gain.get() / thermalBudget,
            Math.max(1, (int) Math.round(Settings.cooldown.get() * cool)),
            Settings.radius.get() + (REACH.owned(mask) ? 8 : 0),
            Settings.speed.get() * (DILATION.owned(mask) ? 0.70 : 1),
            Math.max(1, (int) Math.round(Settings.fade.get() * (STABILITY.owned(mask) ? 0.5 : 1))),
            (int) Math.round(Settings.penalty.get() * (ADAPTATION.owned(mask) ? 0.65 : 1)),
            Math.max(0, Settings.weak.get() - damp),
            resistance > 0 ? 0 : Settings.nausea.get(),
            Math.max(0, Settings.slow.get() - resistance),
            Math.max(1, (int) Math.round(Settings.lock.get() * lock))
        );
    }
}
