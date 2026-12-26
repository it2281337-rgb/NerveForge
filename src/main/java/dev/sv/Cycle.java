package dev.sv;

import net.minecraft.nbt.CompoundTag;

/** One player's thermal history. Uses server ticks even while inside another field. */
final class Cycle {
    boolean running;
    int left, total, shock, lock, recovery;
    double heat;
    private double phase, initialHeat;
    private int used, fade, extended;

    void extend(Stats stats){
        if(!running)return;
        int ticks=Math.clamp(Settings.apogeeBonus.get()-extended,0,Math.min(20,used));
        extended+=ticks;
        used-=ticks;
        heat=Math.max(initialHeat,heat-ticks*stats.gain()/20);
        updateCooling(stats);
    }

    int state() { return running ? 1 : lock > 0 ? 2 : heat > 0 ? 3 : 0; }

    String reflexBlock(){
        if(lock>0 || shock>0)return "lock";
        if(running || recovery>0)return "field";
        if(heat>50+1e-8)return "heat";
        return null;
    }

    boolean start() {
        if (running || lock > 0 || heat >= 100) return false;
        if (recovery == 0) phase = 0;
        recovery = 0;
        used = extended = 0;
        if(heat==0)total=0;
        initialHeat = heat;
        running = true;
        return true;
    }

    void stop(Stats stats) {
        if (!running) return;
        running = false;
        recovery = fade = stats.fade();
        updateCooling(stats);
    }

    void setHeat(int amount, Stats stats) {
        running=false;
        shock=lock=recovery=used=fade=0;
        phase=initialHeat=0;
        total=0;
        heat=amount;
        updateCooling(stats);
    }

    private void updateCooling(Stats stats) {
        // A hot restart on a faster implant cannot erase the previous cooling cost.
        total = Math.max(total,stats.cooldown());
        left = Math.max(0, (int) Math.ceil(heat * total / 100 - 1e-8));
    }

    /** Returns true exactly once on crossing the critical threshold. */
    boolean advance(Stats stats) {
        if (shock > 0) shock--;
        if (lock > 0) lock--;
        if (running) {
            used++;
            heat = Math.min(100, heat + stats.gain() / 20);
            updateCooling(stats);
            if (heat >= 100 - 1e-8) {
                heat = 100;
                shock = stats.penalty();
                lock = stats.lock();
                stop(stats);
                return true;
            }
            if (remaining(stats) == 0) stop(stats);
        } else {
            if (recovery > 0) recovery--;
            heat = Math.max(0, heat - 100.0 / Math.max(1,total));
            if (heat < 1e-8) heat = 0;
            left=Math.max(0,(int)Math.ceil(heat*total/100-1e-8));
        }
        return false;
    }

    int remaining(Stats stats) {
        double base = running ? initialHeat : heat;
        int timer = (int) Math.ceil((100 - base) * stats.duration() / 100 - 1e-8);
        int thermal = (int) Math.ceil((100 - heat) * 20 / stats.gain() - 1e-8);
        return Math.max(0, Math.min(timer - (running ? used : 0), thermal));
    }

    double effectiveSpeed(double speed) {
        double f = running ? 0 : 1 - recovery / (double) Math.max(1, fade);
        return speed + (1 - speed) * f * f * (3 - 2 * f);
    }

    boolean pulse(double effectiveSpeed) {
        phase += effectiveSpeed;
        if (phase < 1 - 1e-9) return false;
        phase = Math.max(0, phase - 1);
        return true;
    }

    // Never persist an active field, its phase or its release animation.
    void save(CompoundTag data) {
        data.putDouble("heat", heat);
        data.putInt("cooling", total);
        data.putInt("lock", lock);
        data.putInt("shock", shock);
    }

    void load(CompoundTag data) {
        running = false;
        recovery = fade = used = 0;
        phase = initialHeat = 0;
        double stored = data.getDouble("heat");
        heat = Double.isFinite(stored) ? Math.clamp(stored, 0.0, 100.0) : 0;
        total = Math.clamp(data.getInt("cooling"), 1, 144000);
        left = Math.max(0, (int) Math.ceil(heat * total / 100 - 1e-8));
        lock = Math.clamp(data.getInt("lock"), 0, 72000);
        shock = Math.clamp(data.getInt("shock"), 0, 1200);
    }
}
