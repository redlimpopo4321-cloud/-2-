package dev.inertiahands.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.inertiahands.InertiaHandsClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Убирает ванильное покачивание только у рук, чтобы оно не складывалось с нашим. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @WrapOperation(method = "renderHand", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;bobView(Lnet/minecraft/client/util/math/MatrixStack;F)V"))
    private void inertiahands$noHandBob(GameRenderer self, MatrixStack matrices, float tickProgress, Operation<Void> original) {
        if (!InertiaHandsClient.enabled) original.call(self, matrices, tickProgress);
    }
}
