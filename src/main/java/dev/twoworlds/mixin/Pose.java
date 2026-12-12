package dev.twoworlds.mixin;

import dev.twoworlds.TwoWorlds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class Pose {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void twoworlds$pose(LivingEntity entity,float stride,float amount,float age,float yaw,float pitch,CallbackInfo ci) {
        if(entity instanceof net.minecraft.world.entity.player.Player p) dev.twoworlds.Choreo.body(p,(PlayerModel<?>)(Object)this);
    }
}
