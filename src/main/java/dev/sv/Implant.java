package dev.sv;

import net.minecraft.world.item.*;

/** All implant descriptions share a client-only ItemTooltipEvent listener in Tips. */
final class Implant extends Item {
    Implant(Properties properties) { super(properties.stacksTo(1).rarity(Rarity.EPIC)); }
}