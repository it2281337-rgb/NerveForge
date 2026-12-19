package dev.sv;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** Scale network one-shots on the listener's client, after the engine resolves the variant.
 * Relative UI sounds and tickable loops already apply the client gain themselves. */
@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class ImplantMix {
    @SubscribeEvent public static void onSound(PlaySoundEvent event){
        var s=event.getSound();
        if(!(s instanceof SimpleSoundInstance) || s.isRelative() || s.isLooping() ||
            !s.getLocation().getNamespace().equals("sandevistan"))return;
        float gain=Settings.volume.get().floatValue();
        if(gain<=0)event.setSound(null);
        else if(gain<1)event.setSound(new Spatial(s,gain));
    }
    private record Spatial(SoundInstance source,float gain) implements SoundInstance {
        public ResourceLocation getLocation(){return source.getLocation();}
        public WeighedSoundEvents resolve(SoundManager manager){return source.resolve(manager);}
        public Sound getSound(){return source.getSound();}
        public SoundSource getSource(){return source.getSource();}
        public boolean isLooping(){return false;}
        public boolean isRelative(){return false;}
        public int getDelay(){return source.getDelay();}
        public float getVolume(){return source.getVolume()*gain;}
        public float getPitch(){return source.getPitch();}
        public double getX(){return source.getX();}
        public double getY(){return source.getY();}
        public double getZ(){return source.getZ();}
        public Attenuation getAttenuation(){return source.getAttenuation();}
    }
}
