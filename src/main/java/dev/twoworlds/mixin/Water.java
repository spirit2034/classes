package dev.twoworlds.mixin;

import dev.twoworlds.Salon;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
abstract class Water {
    @Inject(method="getCollisionShape",at=@At("HEAD"),cancellable=true)
    private void twoworlds$surface(BlockState state,BlockGetter level,BlockPos pos,CollisionContext ctx,CallbackInfoReturnable<VoxelShape> ci){
        if(ctx instanceof EntityCollisionContext c && c.getEntity() instanceof Player p && Salon.walking(p)
            && state.getFluidState().is(FluidTags.WATER)&&!level.getFluidState(pos.above()).is(FluidTags.WATER)
            && p.getY()>=pos.getY()+.88)ci.setReturnValue(Shapes.block());
    }
}
