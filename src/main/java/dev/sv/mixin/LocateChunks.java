package dev.sv.mixin;

import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The public getChunkFuture calls managedBlock on the server thread. Only enqueue here. */
@Mixin(ServerChunkCache.class)
public interface LocateChunks {
    @Invoker("getChunkFutureMainThread")
    CompletableFuture<ChunkResult<ChunkAccess>> sv$enqueue(int x,int z,ChunkStatus status,boolean load);
}
