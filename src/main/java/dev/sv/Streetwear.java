package dev.sv;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;

final class Streetwear extends ArmorItem {
    final ResourceLocation texture;
    Streetwear(String name,Type type){
        super(type==Type.HELMET?ArmorMaterials.GOLD:ArmorMaterials.IRON,type,
            new Item.Properties().rarity(type==Type.HELMET?Rarity.RARE:Rarity.EPIC)
                .durability(type.getDurability(type==Type.HELMET?18:32)));
        texture=Sv.id("textures/item/"+name+".png");
    }
    @Override public ResourceLocation getArmorTexture(ItemStack stack,Entity e,EquipmentSlot slot,ArmorMaterial.Layer layer,boolean inner){
        return texture;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable(getDescriptionId()+".lore").withColor(0x66eddb));
    }
}