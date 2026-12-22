package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dragonminez.client.render.layer.DMZWeightCapeLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer;

@Mixin(value = ItemArmorGeoLayer.class, remap = false)
public abstract class ItemArmorGeoLayerMixin<T extends LivingEntity & GeoAnimatable> {
    private static final ResourceLocation CARDBOARD_HELMET = ResourceLocation.tryParse("create:cardboard_helmet");

    @Shadow
    protected abstract ModelPart getModelPartForBone(
            GeoBone bone,
            EquipmentSlot slot,
            ItemStack stack,
            T entity,
            HumanoidModel<?> baseModel
    );

    @Shadow
    protected abstract EquipmentSlot getEquipmentSlotForBone(GeoBone bone, ItemStack stack, T entity);

    @Shadow
    protected abstract ItemStack getArmorItemForBone(GeoBone bone, T entity);

    @Inject(method = "renderForBone", at = @At("HEAD"), cancellable = true)
    private void dmzcpm$skipDuplicateArmorRender(
            PoseStack poseStack,
            T entity,
            GeoBone bone,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            float partialTick,
            int packedLight,
            int packedOverlay,
            CallbackInfo ci
    ) {
        if (!Client.shouldSkipDuplicatePlayerLayerRender(entity)) {
            return;
        }

        if ((Object) this instanceof DMZWeightCapeLayer<?>) {
            return;
        }

        ItemStack stack = getArmorItemForBone(bone, entity);
        if (stack != null
                && getEquipmentSlotForBone(bone, stack, entity) == EquipmentSlot.HEAD
                && CARDBOARD_HELMET.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            return;
        }

        ci.cancel();
    }

    @ModifyArg(
            method = "getVanillaArmorResource",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraftforge/client/ForgeHooksClient;getArmorTexture(" +
                            "Lnet/minecraft/world/entity/Entity;" +
                            "Lnet/minecraft/world/item/ItemStack;" +
                            "Ljava/lang/String;" +
                            "Lnet/minecraft/world/entity/EquipmentSlot;" +
                            "Ljava/lang/String;)Ljava/lang/String;"
            ),
            index = 4
    )
    private String dmzcpm$normalizeBlankArmorTextureSuffix(String suffix) {
        return suffix == null || suffix.isBlank() ? null : suffix;
    }

    @Redirect(
            method = "renderForBone",
            at = @At(
                    value = "INVOKE",
                    target = "Lsoftware/bernie/geckolib/renderer/layer/ItemArmorGeoLayer;getModelPartForBone(" +
                            "Lsoftware/bernie/geckolib/cache/object/GeoBone;" +
                            "Lnet/minecraft/world/entity/EquipmentSlot;" +
                            "Lnet/minecraft/world/item/ItemStack;" +
                            "Lnet/minecraft/world/entity/LivingEntity;" +
                            "Lnet/minecraft/client/model/HumanoidModel;)" +
                            "Lnet/minecraft/client/model/geom/ModelPart;"
            )
    )
    private ModelPart dmzcpm$useCardboardHelmetHatOverlay(
            ItemArmorGeoLayer<T> armorLayer,
            GeoBone bone,
            EquipmentSlot slot,
            ItemStack stack,
            T entity,
            HumanoidModel<?> baseModel
    ) {
        ModelPart modelPart = getModelPartForBone(bone, slot, stack, entity, baseModel);
        if (slot != EquipmentSlot.HEAD ||
                !CARDBOARD_HELMET.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            return modelPart;
        }

        return baseModel.hat;
    }
}