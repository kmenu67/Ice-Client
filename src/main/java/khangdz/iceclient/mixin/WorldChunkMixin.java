package khangdz.iceclient.mixin;

import khangdz.iceclient.IceClient;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers placing, breaking and block updates sent by the server. */
@Mixin(WorldChunk.class)
public abstract class WorldChunkMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void iceclient$changed(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> info) {
        if (info.getReturnValue() != null && ((WorldChunk) (Object) this).getWorld() instanceof ClientWorld) {
            IceClient.onBlockChanged(pos, state);
        }
    }
}
