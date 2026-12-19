package dev.sv.mixin;

import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StructureTemplatePool.class)
public interface VillagePoolAccess {
    @Accessor("templates")
    ObjectArrayList<StructurePoolElement> sv$entries();

    @Accessor("rawTemplates")
    List<Pair<StructurePoolElement,Integer>> sv$weights();

    @Mutable @Accessor("rawTemplates")
    void sv$weights(List<Pair<StructurePoolElement,Integer>> weights);

    @Accessor("maxSize")
    void sv$maxSize(int value);
}
