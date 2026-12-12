package dev.twoworlds.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.twoworlds.TwoWorlds;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class Hands {
    @Inject(method="renderArmWithItem",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",ordinal=0,shift=At.Shift.AFTER))
    private void twoworlds$hands(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,
            float swing,ItemStack stack,float equip,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci) {
        dev.twoworlds.Choreo.hand(player,hand,pose,swing);
    }
}
