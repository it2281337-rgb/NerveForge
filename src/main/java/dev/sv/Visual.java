package dev.sv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.sv.mixin.EchoRendererAccess;
import java.util.ArrayDeque;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.joml.Matrix4f;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public final class Visual {
    public static float strength = 1;
    private static PostChain chain;
    private static boolean failed;
    private static int width, height, ticks;
    private static float amount, oldAmount, pulse, oldPulse, danger, oldDanger;
    private static boolean on;
    private static ClientLevel scene;
    private static Rig slim, wide;
    private static final ArrayDeque<Echo> trail = new ArrayDeque<>();
    private record Echo(AbstractClientPlayer player, Vec3 point, Matrix4f root, RenderType type,
                        Rig rig, PartPose[] poses, int visible, int start) {}

    // Two baked meshes shared across all players. No reference to the live renderer model.
    private static final class Rig {
        final PlayerModel<AbstractClientPlayer> model;
        final ModelPart[] parts;
        Rig(boolean narrow) {
            var layers = Minecraft.getInstance().getEntityModels();
            model = new PlayerModel<>(layers.bakeLayer(narrow ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), narrow);
            // EntityModel starts with young=true. Players always use adult proportions.
            model.young = false;
            parts = new ModelPart[]{model.body, model.head, model.leftArm, model.rightArm,
                model.leftLeg, model.rightLeg, model.hat, model.jacket, model.leftSleeve,
                model.rightSleeve, model.leftPants, model.rightPants};
        }

        void restore(Echo echo) {
            for (int i=0; i<parts.length; i++) {
                parts[i].loadPose(echo.poses[i]);
                parts[i].visible = (echo.visible & (1 << i)) != 0;
            }
        }
    }

    private static void capture(AbstractClientPlayer p) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
        var vanilla = (EchoRendererAccess)renderer;
        var skin = p.getSkin();
        boolean narrow = skin.model() == PlayerSkin.Model.SLIM;
        if (narrow && slim == null) slim = new Rig(true);
        if (!narrow && wide == null) wide = new Rig(false);
        Rig rig = narrow ? slim : wide;
        var m = rig.model;
        // t=1 is the end of the sampled simulation tick. Replay never reads live animation state.
        float yaw = p.yBodyRot;
        m.riding = p.isPassenger() && p.getVehicle() != null && p.getVehicle().shouldRiderSit();
        if (m.riding && p.getVehicle() instanceof LivingEntity vehicle) {
            float delta = Mth.clamp(Mth.wrapDegrees(p.yHeadRot - vehicle.yBodyRot), -85f, 85f);
            yaw = p.yHeadRot - delta + (delta * delta > 2500 ? delta * .2f : 0f);
        }
        float age = p.tickCount + 1f, scale = p.getScale();
        PoseStack root = new PoseStack();
        root.scale(scale, scale, scale);
        vanilla.sv$rotate(p, root, age, yaw, 1, scale);
        root.scale(-1, -1, 1);
        vanilla.sv$scale(p, root, 1);
        root.translate(0, -1.501f, 0);
        for (var part : rig.parts) part.resetPose();
        m.setAllVisible(true);
        m.hat.visible = p.isModelPartShown(PlayerModelPart.HAT);
        m.jacket.visible = p.isModelPartShown(PlayerModelPart.JACKET);
        m.leftSleeve.visible = p.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        m.rightSleeve.visible = p.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        m.leftPants.visible = p.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        m.rightPants.visible = p.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        m.crouching = p.isCrouching();
        m.attackTime = p.getAttackAnim(1);
        ArmPose main = EchoRendererAccess.sv$arm(p, InteractionHand.MAIN_HAND);
        ArmPose off = main.isTwoHanded() ? (p.getOffhandItem().isEmpty() ? ArmPose.EMPTY : ArmPose.ITEM)
            : EchoRendererAccess.sv$arm(p, InteractionHand.OFF_HAND);
        m.rightArmPose = p.getMainArm() == HumanoidArm.RIGHT ? main : off;
        m.leftArmPose = p.getMainArm() == HumanoidArm.RIGHT ? off : main;
        float walk = m.riding ? 0 : p.walkAnimation.position(1);
        float speed = m.riding ? 0 : Math.min(1, p.walkAnimation.speed(1));
        float sign = LivingEntityRenderer.isEntityUpsideDown(p) ? -1 : 1;
        m.prepareMobModel(p, walk, speed, 1);
        m.setupAnim(p, walk, speed, age, Mth.wrapDegrees((p.yHeadRot - yaw)*sign), p.getXRot()*sign);
        PartPose[] pose = new PartPose[rig.parts.length];
        int visible = 0;
        for (int i=0; i<pose.length; i++) {
            pose[i] = rig.parts[i].storePose();
            if (rig.parts[i].visible) visible |= 1 << i;
        }
        trail.addLast(new Echo(p, p.position().add(renderer.getRenderOffset(p,1)),
            root.last().pose(), RenderType.entityTranslucent(skin.texture()), rig, pose, visible, ticks));
        if (trail.size() > 48) trail.removeFirst();
    }

    public static void tick(float intensity, float heat, boolean overloaded) {
        Minecraft mc = Minecraft.getInstance();
        if (scene != mc.level || mc.player == null) {
            scene = mc.level;
            trail.clear();
            on = false;
            amount = danger = pulse = oldAmount = oldDanger = oldPulse = 0;
        }
        if (scene == null || mc.player == null || mc.isPaused()) return;
        oldAmount = amount;
        oldPulse = pulse;
        oldDanger = danger;
        boolean active = !overloaded && intensity > 0;
        pulse = active && !on ? intensity : !active && on ? intensity * .32f : pulse * .74f;
        on = active;
        amount = Mth.lerp(active ? .36f : .21f, amount, active ? intensity : 0f);
        float critical = Mth.clamp((heat - .78f) / .22f, 0f, 1f);
        danger = Mth.lerp(.27f, danger, intensity * (overloaded ? 1f : .58f * critical));
        ticks++;
        while (!trail.isEmpty() && ticks - trail.peekFirst().start >= 11) trail.removeFirst();
        if (strength <= 0 || ticks % 2 != 0) return;
        for (AbstractClientPlayer p : scene.players()) {
            if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > 1600 ||
                    !Sv.active(p) || !p.isAlive() || p.isSleeping()) continue;
            if (p.position().distanceToSqr(p.xOld, p.yOld, p.zOld) < .001) continue;
            capture(p);
        }
    }

    // Independent chain keeps the vanilla camera effect and resource reload lifecycle intact.
    public static void filter(DeltaTracker delta) {
        if (failed || Math.max(oldAmount, oldDanger) + amount + danger + pulse < .004f) return;
        Minecraft mc = Minecraft.getInstance();
        var target = mc.getMainRenderTarget();
        try {
            if (chain == null) {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), target,
                        Sv.id("shaders/post/optic.json"));
                width = -1;
            }
            if (target.width != width || target.height != height) {
                width = target.width;
                height = target.height;
                chain.resize(width, height);
            }
            float t = delta.getGameTimeDeltaPartialTick(false);
            chain.setUniform("Power", Mth.lerp(t, oldAmount, amount));
            chain.setUniform("Shock", Mth.lerp(t, oldPulse, pulse));
            chain.setUniform("Danger", Mth.lerp(t, oldDanger, danger));
            chain.setUniform("Phase", ((ticks % 8192) + t) / 20f);
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            chain.process(delta.getGameTimeDeltaTicks());
        } catch (Exception ex) {
            dispose();
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("Nerveforge optics disabled until resource reload", ex);
        } finally {
            target.bindWrite(true);
        }
    }

    public static void dispose() {
        if (chain != null) chain.close();
        chain = null;
        slim = wide = null;
        trail.clear();
        failed = false;
    }

    static boolean visibleToCamera(AbstractClientPlayer subject,Minecraft mc){
        return subject!=mc.getCameraEntity() || !mc.options.getCameraType().isFirstPerson();
    }

    @SubscribeEvent
    public static void echoes(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || trail.isEmpty() || strength <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (scene != mc.level) return;
        var stack = event.getPoseStack();
        var source = mc.renderBuffers().bufferSource();
        var eye = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        RenderType batch = null;
        for (Echo e : trail) {
            AbstractClientPlayer p = e.player;
            // Hide only the camera owner's own afterimages in first person.
            // Keep capturing so switching perspective does not break the trail.
            if (!visibleToCamera(p,mc)) continue;
            if (!p.isAlive() || p.isInvisible() || p.isSpectator() || e.point.distanceToSqr(eye) < .81) continue;
            float age = (ticks - e.start + partial) / 11f;
            double fade = Mth.smoothstep(Math.min(1,age*5)) * (1-Mth.smoothstep(Mth.clamp(age,0,1)));
            int alpha = (int)(122 * strength * fade);
            if (alpha < 2) continue;
            int color = (alpha << 24) | ((int)(100-16*age) << 16) | ((int)(255-115*age) << 8) | (int)(224+31*age);
            Vec3 offset = e.point.subtract(eye);
            stack.pushPose();
            stack.translate(offset.x, offset.y, offset.z);
            stack.mulPose(e.root);
            e.rig.restore(e);
            if (batch != null && batch != e.type) source.endBatch(batch);
            batch = e.type;
            e.rig.model.renderToBuffer(stack, source.getBuffer(batch), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
            stack.popPose();
        }
        if (batch != null) source.endBatch(batch);
    }

    @SubscribeEvent
    public static void implant(RenderPlayerEvent.Post event) {
        Wear.render(event);
    }
}