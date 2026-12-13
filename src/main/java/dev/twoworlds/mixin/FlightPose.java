package dev.twoworlds.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.twoworlds.Choreo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class FlightPose {
    @Inject(method="setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",at=@At("RETURN"))
    private void twoworlds$root(AbstractClientPlayer p,PoseStack stack,float bob,float yaw,float pt,float scale,CallbackInfo ci){
        Choreo.root(p,stack,pt);
    }
}
