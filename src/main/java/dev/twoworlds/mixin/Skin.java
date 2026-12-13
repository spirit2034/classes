package dev.twoworlds.mixin;

import dev.twoworlds.TwoWorlds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class Skin {
    @Inject(method="getSkin", at=@At("RETURN"), cancellable=true)
    private void twoworlds$skin(CallbackInfoReturnable<PlayerSkin> ci) {
        var id = TwoWorlds.skin((AbstractClientPlayer)(Object)this);
        if (id == null) return;
        var skin = ci.getReturnValue();
        ci.setReturnValue(new PlayerSkin(id,null,skin.capeTexture(),skin.elytraTexture(),dev.twoworlds.TwoWorlds.slim((AbstractClientPlayer)(Object)this)?PlayerSkin.Model.SLIM:PlayerSkin.Model.WIDE,false));
    }
}
