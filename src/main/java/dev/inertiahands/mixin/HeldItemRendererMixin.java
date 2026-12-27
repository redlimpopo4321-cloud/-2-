package dev.inertiahands.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.inertiahands.InertiaHands;
import dev.inertiahands.InertiaHandsClient;
import dev.inertiahands.anim.AnimationController.Style;
import dev.inertiahands.anim.Pose;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Shadow
    private void renderArmHoldingItem(MatrixStack matrices, VertexConsumerProvider consumers, int light,
                                      float equip, float swing, Arm arm) {
        throw new AssertionError();
    }

    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At("HEAD"))
    private void inertiahands$frame(float tickProgress, MatrixStack matrices, VertexConsumerProvider.Immediate consumers,
                                    ClientPlayerEntity player, int light, CallbackInfo ci) {
        InertiaHandsClient.frame(player, tickProgress);
    }

    @WrapMethod(method = "renderFirstPersonItem")
    private void inertiahands$animate(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand,
                                      float swing, ItemStack stack, float equip, MatrixStack matrices,
                                      VertexConsumerProvider consumers, int light, Operation<Void> original) {
        // карты держат двумя руками: оставляем ванильное поведение
        if (!InertiaHandsClient.enabled || stack.isOf(Items.FILLED_MAP)) {
            original.call(player, tickProgress, pitch, hand, swing, stack, equip, matrices, consumers, light);
            return;
        }
        boolean main = hand == Hand.MAIN_HAND;
        // Оружие TACZ: у него свои анимации, добавляем только мягкую инерцию
        var id = Registries.ITEM.getId(stack.getItem());
        if (id.getNamespace().equals("tacz") && id.getPath().contains("gun")) {
            Pose g = InertiaHandsClient.CONTROLLER.gun();
            matrices.push();
            matrices.translate(g.x, g.y, g.z);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(g.ry));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(g.rx));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(g.rz));
            original.call(player, tickProgress, pitch, hand, swing, stack, equip, matrices, consumers, light);
            matrices.pop();
            return;
        }
        Arm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == Arm.RIGHT ? 1 : -1;
        ItemStack real = main ? player.getMainHandStack() : player.getOffHandStack();
        Style style = stack.isEmpty() ? Style.HAND
                : stack.isOf(InertiaHands.KARAMBIT) ? Style.KARAMBIT
                : stack.isIn(ItemTags.SWORDS) ? Style.SWORD
                : stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.PICKAXES)
                  || stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.HOES) ? Style.TOOL : Style.OTHER;
        Pose p = InertiaHandsClient.CONTROLLER.hand(main, side, stack.getItem(), player.getInventory().selectedSlot,
                real.getItem() != stack.getItem(), equip, swing, style,
                player.isUsingItem() && player.getActiveHand() == hand);

        // рука видна и с предметом; при еде, луке и т.п. остаётся ванильный вид
        boolean showArm = !stack.isEmpty() && !player.isInvisible()
                && !(player.isUsingItem() && player.getActiveHand() == hand)
                && !stack.isOf(Items.CROSSBOW) && !stack.isOf(Items.SHIELD);
        boolean knife = style == Style.KARAMBIT;

        matrices.push();
        if (showArm && !knife) matrices.translate(0f, 0.15f, 0f); // поднимаем, чтобы руку было видно
        float px = 0.56f * side, py = -0.52f, pz = -0.72f; // вращаем вокруг кисти
        matrices.translate(p.x + px, p.y + py, p.z + pz);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(p.ry));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(p.rx));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(p.rz));
        matrices.translate(-px, -py, -pz);
        if (showArm) {
            matrices.push();
            matrices.translate((knife ? -0.14f : -0.08f) * side, knife ? 0.29f : -0.07f, knife ? 0.25f : 0.3f);
            renderArmHoldingItem(matrices, consumers, light, 0f, 0f, arm);
            matrices.pop();
        }
        if (style == Style.KARAMBIT) { // прокрут вокруг кольца
            float kx = px + 0.029f * side, ky = py + 0.502f, kz = pz + 0.089f;
            matrices.translate(kx, ky, kz);
            matrices.multiply(RotationAxis.of(new Vector3f(-0.500f * side, 0f, 0.866f))
                    .rotationDegrees(InertiaHandsClient.CONTROLLER.spin(main) * side));
            matrices.translate(-kx, -ky, -kz);
        }
        // ванильные удар и опускание заменены нашими
        original.call(player, tickProgress, pitch, hand, 0f, stack, 0f, matrices, consumers, light);
        matrices.pop();
    }
}
