package dev.sv;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Test fixture for isolated, fresh survival profiles only. Run on the logical server thread. */
final class SaveTest {
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError("SAVE TEST: " + label);
    }

    // Read the same revision the server sends in Net.Profile without adding a release-only test API.
    private static long revision(ServerPlayer p) {
        try {
            var field = Surgery.class.getDeclaredField("revision");
            field.setAccessible(true);
            return field.getLong(Sv.user(p).menu);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
    }

    private static void act(ServerPlayer p, int op) {
        Surgery.handle(p, new Net.Action(op, revision(p)));
    }

    private static ItemStack chip(String name) {
        var stack = Sv.IMPLANT.get().getDefaultInstance();
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static boolean named(ItemStack stack, String name) {
        return stack.is(Sv.IMPLANT.get()) && stack.getCount() == 1
            && name.equals(stack.getHoverName().getString());
    }

    private static ItemStack installed(ServerPlayer p) {
        return ItemStack.parseOptional(p.registryAccess(), Sv.data(p).getCompound("slot_spine"));
    }

    static void setup(ServerPlayer p) {
        var inv = p.getInventory();
        var world = p.serverLevel();
        check(p.getServer().isSameThread() && !p.isCreative() && !p.isSpectator(), "test mode");
        check(inv.isEmpty() && !Sv.equipped(p) && Progress.level(p) == 0, "fresh fixture required");
        var pos = new BlockPos(2, 80, 1);
        var foot = Clinic.COUCH.get().defaultBlockState();
        world.setBlock(pos, foot, 26);
        foot.getBlock().setPlacedBy(world, pos, foot, p, Clinic.COUCH_ITEM.get().getDefaultInstance());
        check(Clinic.intact(world, pos), "intact couch");

        int before = p.totalExperience;
        p.giveExperiencePoints(7);
        check(Math.abs(Progress.xp(p) - .7) < 1e-6, "fractional XP");
        p.giveExperiencePoints(1980);
        check(p.totalExperience == before + 1987, "vanilla XP untouched");
        p.giveExperiencePoints(-1987);
        check(Progress.level(p) == 10 && Progress.points(p) == 10 &&
                Math.abs(Progress.xp(p) - 8.7) < 1e-6, "award, thresholds and negative XP");

        p.setItemSlot(EquipmentSlot.CHEST, chip("SV-alpha"));
        Surgery.migrate(p);
        check(p.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && named(inv.getItem(0), "SV-alpha"),
                "legacy chest migration");
        inv.setItem(1, chip("SV-beta"));
        act(p, Surgery.VIEW);
        act(p, Surgery.INSTALL);
        check(!Sv.equipped(p) && BodySlot.SPINE.count(p) == 2, "read-only view");
        Surgery.open(p, pos);
        check(revision(p) != 0, "open session");
        act(p, Skill.ENDURANCE.ordinal());
        check(Progress.mask(p) == 0, "no implant");

        for (int i = 2; i < inv.items.size(); i++) inv.setItem(i, new ItemStack(Items.STONE, 64));
        var first = new Net.Action(Surgery.INSTALL, revision(p));
        Surgery.handle(p, first);
        Surgery.handle(p, first);
        check(named(installed(p), "SV-alpha") && inv.getItem(0).isEmpty() && BodySlot.SPINE.count(p) == 1,
                "install replay");
        inv.setItem(0, new ItemStack(Items.STONE,64));
        check(inv.getFreeSlot() == -1, "full inventory");
        act(p, Surgery.REMOVE);
        check(named(installed(p), "SV-alpha") && BodySlot.SPINE.count(p) == 1, "full bag preserves chip");
        var swap = new Net.Action(Surgery.SWAP, revision(p));
        Surgery.handle(p, swap);
        Surgery.handle(p, swap);
        check(named(installed(p), "SV-beta") && named(inv.getItem(1), "SV-alpha")
                && BodySlot.SPINE.count(p) == 1, "full bag swap and replay");
        inv.setItem(0, ItemStack.EMPTY);
        var remove = new Net.Action(Surgery.REMOVE, revision(p));
        Surgery.handle(p, remove);
        Surgery.handle(p, remove);
        check(!Sv.equipped(p) && BodySlot.SPINE.count(p) == 2 && named(inv.getItem(0), "SV-beta"),
                "extract once");
        act(p, Surgery.INSTALL);
        check(named(installed(p), "SV-beta") && BodySlot.SPINE.count(p) == 1, "reinstall");
        act(p, Skill.ECONOMY.ordinal());
        check(Progress.points(p) == 10 && Progress.mask(p) == 0, "missing prerequisite");
        var buy = new Net.Action(Skill.ENDURANCE.ordinal(), revision(p));
        Surgery.handle(p, buy);
        Surgery.handle(p, buy);
        act(p, Skill.ENDURANCE.ordinal());
        check(Progress.points(p) == 9 && Progress.mask(p) == 1, "both stale and fresh duplicate purchases");
        Surgery.handle(p,new Net.Action(Surgery.CLOSE,buy.revision()));
        check(!Sv.user(p).menu.viewing(),"close while waiting for receipt");
        Surgery.open(p,pos);
        act(p, Skill.ECONOMY.ordinal());
        act(p, Skill.CAPACITY.ordinal());
        check(Progress.points(p) == 7 && Progress.mask(p) == 3, "missing cross-branch prerequisite");
        act(p, Skill.COOLANT.ordinal());
        act(p, Skill.CAPACITY.ordinal());
        act(p, Skill.RANGE.ordinal());
        check(Progress.points(p)==3 && Progress.mask(p)==15,"no eye skills without eyes");
        var eyes=Sv.EYES.get().getDefaultInstance();
        eyes.set(DataComponents.CUSTOM_NAME,Component.literal("SV-vision"));
        inv.setItem(0,eyes);
        var installEyes=new Net.Action(Surgery.EYE_INSTALL,revision(p));
        Surgery.handle(p,installEyes);
        Surgery.handle(p,installEyes);
        check(BodySlot.EYES.occupied(p) && inv.getItem(0).isEmpty(),"eye replay");
        act(p,Surgery.EYE_REMOVE);
        check(!BodySlot.EYES.occupied(p) && BodySlot.EYES.count(p)==1 && Sv.equipped(p),"independent eye removal");
        act(p,Surgery.EYE_INSTALL);
        act(p,Skill.RANGE.ordinal());
        act(p,Skill.RANGE.ordinal());
        act(p,Skill.FOCUS.ordinal());

        world.removeBlock(pos.north(), false);
        check(!Clinic.intact(world, pos), "couch removed");
        act(p, Surgery.EYE_REMOVE);
        check(BodySlot.EYES.occupied(p) && BodySlot.EYES.count(p)==0,"detached eye session");
        act(p, Surgery.REMOVE);
        act(p, Skill.DAMPER.ordinal());
        act(p, Surgery.CLOSE);
        check(BodySlot.SPINE.count(p) == 1 && named(inv.getItem(1), "SV-alpha"), "detached session");
        // Discard the fixture's spare and filler, leaving only the installed component for the restart.
        for (int i = 0; i < inv.items.size(); i++) inv.setItem(i, ItemStack.EMPTY);
        inv.setChanged();
        p.inventoryMenu.broadcastChanges();
        verify(p);
        System.out.println("SV SAVE SETUP PASS");
    }

    static void verify(ServerPlayer p) {
        check(Progress.level(p) == 10 && Math.abs(Progress.xp(p) - 8.7) < 1e-6, "persisted XP");
        check(Progress.points(p) == 0 && Progress.mask(p) == 12303, "persisted points and skills");
        var eyes=ItemStack.parseOptional(p.registryAccess(),Sv.data(p).getCompound("slot_eyes"));
        check(BodySlot.EYES.occupied(p) && BodySlot.EYES.count(p)==0 && eyes.is(Sv.EYES.get()) &&
              eyes.getHoverName().getString().equals("SV-vision") && EyeStats.of(Progress.mask(p)).tier()==2,
              "persisted named eyes and tier");
        check(Sv.equipped(p) && named(installed(p), "SV-beta"), "persisted stack with CUSTOM_NAME");
        check(BodySlot.SPINE.count(p) == 0, "no duplicate after restart");
        System.out.println("SV SAVE VERIFY PASS level=10 xp=8.7 points=0 mask=12303 stack=SV-beta eyes=SV-vision tier=2");
    }
}
