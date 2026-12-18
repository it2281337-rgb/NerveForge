package dev.sv;

import com.mojang.authlib.GameProfile;
import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.joml.Matrix4f;

/** Check the same capture method used by the live effect, without registering test entities in the world. */
final class EchoCheck {
    static Object field(Object o,String name) throws ReflectiveOperationException {
        var f=o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }
    static void run(Minecraft mc){
        try {
            var sample=Visual.class.getDeclaredMethod("capture",AbstractClientPlayer.class);
            sample.setAccessible(true);
            var f=Visual.class.getDeclaredField("trail");
            f.setAccessible(true);
            var trail=(ArrayDeque<?>)f.get(null);
            Object first=null;
            for(var variant:PlayerSkin.Model.values()){
                var p=new RemotePlayer(mc.level,new GameProfile(UUID.randomUUID(),"EchoCheck")){
                    @Override public PlayerSkin getSkin(){
                        return new PlayerSkin(mc.player.getSkin().texture(),null,null,null,variant,true);
                    }
                };
                if(Visual.visibleToCamera(mc.player,mc) || !Visual.visibleToCamera(p,mc))throw new AssertionError("first person trail");
                p.moveTo(0,120,0,0,20);
                p.yHeadRot=37;
                p.yBodyRot=0;
                sample.invoke(null,p);
                var echo=trail.removeLast();
                var rig=field(echo,"rig");
                var model=(PlayerModel<?>)field(rig,"model");
                var parts=(PartPose[])field(echo,"poses");
                var root=(Matrix4f)field(echo,"root");
                p.yHeadRot=0;
                if(rig==first || model.young || parts.length!=12 || Math.abs(parts[1].yRot-Math.toRadians(37))>.001 ||
                   Math.abs(parts[1].xRot-Math.toRadians(20))>.001 || Math.abs(root.getScale(new org.joml.Vector3f()).y-.9375f)>.0001f)
                    throw new AssertionError("incorrect echo "+variant);
                first=rig;
                System.out.println("SV PASS echo "+variant+" adult, skin rig, head pose and scale");
            }
        } catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
}