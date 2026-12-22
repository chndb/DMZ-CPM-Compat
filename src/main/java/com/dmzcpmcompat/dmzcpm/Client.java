package com.dmzcpmcompat.dmzcpm;

import com.dragonminez.client.render.VanillaModelSync;
import com.dragonminez.client.render.layer.DMZHairLayer;
import com.dragonminez.client.render.layer.DMZRacePartsLayer;
import com.dragonminez.common.stats.StatsCapability;
import com.dmzcpmcompat.dmzcpm.mixin.CPMClientAccessor;
import com.dmzcpmcompat.dmzcpm.mixin.CPMRenderManagerAccessor;
import com.dmzcpmcompat.dmzcpm.mixin.PlayerRendererLayersAccessor;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tom.cpl.math.BoundingBox;
import com.tom.cpl.math.Rotation;
import com.tom.cpl.math.Vec3f;
import com.tom.cpm.client.CustomPlayerModelsClient;
import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.definition.ModelDefinitionLoader;
import com.tom.cpm.shared.model.Cube;
import com.tom.cpm.shared.model.PartRoot;
import com.tom.cpm.shared.model.PlayerModelParts;
import com.tom.cpm.shared.model.RenderedCube;
import com.tom.cpm.shared.model.RootModelElement;
import com.tom.cpm.shared.model.RenderManager;
import com.tom.cpm.shared.model.render.ModelRenderManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;
import top.theillusivec4.curios.client.render.CuriosLayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class Client {
    private static final float HAIR_FRONT_BACK_HALF_TURN = (float) Math.PI;
    private static final float DMZ_HEAD_TECH_BODY_AXIS_HALF_TURN = (float) Math.PI;
    private static final float FALLBACK_BODY_HEIGHT = 12.0F / 16.0F;
    private static final float FALLBACK_HEAD_HEIGHT = 8.0F / 16.0F;
    private static final float CHOU_SHIYOKEN_BONUS_ARM_HALF_TURN = (float) Math.PI;
    private static final float CHOU_SHIYOKEN_BONUS_ARM_BACKWARD_TILT = (float) Math.toRadians(-35.0F);
    private static final float CHOU_SHIYOKEN_BONUS_ARM_OUTWARD_ANGLE = (float) Math.toRadians(35.0F);
    private static final AtomicInteger CHOU_SHIYOKEN_CUBE_IDS = new AtomicInteger(Integer.MIN_VALUE + 10_000);
    private static final ThreadLocal<Boolean> CPM_RENDER_ACTIVE = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> CPM_INSPECTOR_PREVIEW = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Integer> CPM_INSPECTOR_CUBE_ID = ThreadLocal.withInitial(() -> -1);
    private static final ThreadLocal<Set<Integer>> CPM_INSPECTOR_GROUP_CUBE_IDS =
            ThreadLocal.withInitial(Set::of);
    private static final ThreadLocal<Boolean> CPM_INSPECTOR_HIDE_GROUP_CUBES = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Integer> CPM_INSPECTOR_PICK_PASS = ThreadLocal.withInitial(() -> -1);
    private static final ThreadLocal<Deque<CPMInspectorPreviewState>> CPM_INSPECTOR_PREVIEW_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<AbstractClientPlayer> DUPLICATE_LAYER_PLAYER = new ThreadLocal<>();
    private static final ThreadLocal<Deque<DuplicateLayerRenderState>> DUPLICATE_LAYER_RENDER_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Integer> CURIO_RENDER_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Integer> DMZ_HEAD_TECH_RENDER_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Integer> DMZ_WEIGHT_RENDER_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Deque<Boolean>> CPM_WEIGHT_ANCHOR_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Boolean> SUPPRESS_DMZ_BASE_GEOMETRY = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<CPMHeadTransform> CPM_HEAD_TRANSFORM = new ThreadLocal<>();
    private static final ThreadLocal<DMZAccessoryAnchors> DMZ_ACCESSORY_ANCHORS = new ThreadLocal<>();
    private static final ThreadLocal<Matrix4f> CPM_RENDER_BASE = new ThreadLocal<>();
    private static final ThreadLocal<AbstractClientPlayer> ACTIVE_PLAYER = new ThreadLocal<>();
    private static final ThreadLocal<BakedGeoModel> ACTIVE_DMZ_MODEL = new ThreadLocal<>();

    private record DuplicateLayerRenderState(AbstractClientPlayer player) {
    }

    private record CPMInspectorPreviewState(boolean cpmRenderActive, boolean inspectorPreview,
                                            AbstractClientPlayer activePlayer, int cubeId,
                                            Set<Integer> groupCubeIds, boolean hideGroupCubes, int pickPass) {
    }

    public static boolean isCPMRenderActive() {
        return CPM_RENDER_ACTIVE.get();
    }

    public static boolean isCPMInspectorPreview() {
        return CPM_INSPECTOR_PREVIEW.get();
    }

    public static boolean isCPMInspectorCubeHighlighted(RenderedCube cube) {
        return CPM_INSPECTOR_PREVIEW.get() && cube.getId() == CPM_INSPECTOR_CUBE_ID.get();
    }

    public static boolean isCPMInspectorCubeInCurrentGroup(RenderedCube cube) {
        return CPM_INSPECTOR_PREVIEW.get() && CPM_INSPECTOR_GROUP_CUBE_IDS.get().contains(cube.getId());
    }

    public static boolean shouldHideCPMInspectorGroupCube(RenderedCube cube) {
        return CPM_INSPECTOR_PREVIEW.get() && CPM_INSPECTOR_HIDE_GROUP_CUBES.get()
                && CPM_INSPECTOR_GROUP_CUBE_IDS.get().contains(cube.getId());
    }

    public static boolean shouldHideCPMCube(RenderedCube cube) {
        if (CPM_INSPECTOR_PREVIEW.get()) {
            return false;
        }
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        if (player == null) {
            return false;
        }
        for (CubeHideGroup group : OffsetSync.getGroups(player.getUUID(), player.isLocalPlayer())) {
            if (group.shouldHide(player, cube.getId())) {
                return true;
            }
        }
        return false;
    }

    public static void beginCPMInspectorPreview(AbstractClientPlayer player, int cubeId, Set<Integer> groupCubeIds,
                                                boolean hideGroupCubes) {
        beginCPMInspectorRender(player, cubeId, groupCubeIds, hideGroupCubes, -1);
    }

    public static void beginCPMInspectorPickPass(AbstractClientPlayer player, int pickPass,
                                                 Set<Integer> groupCubeIds, boolean hideGroupCubes) {
        beginCPMInspectorRender(player, -1, groupCubeIds, hideGroupCubes, pickPass);
    }

    private static void beginCPMInspectorRender(AbstractClientPlayer player, int cubeId,
                                               Set<Integer> groupCubeIds, boolean hideGroupCubes, int pickPass) {
        CPM_INSPECTOR_PREVIEW_STACK.get().push(new CPMInspectorPreviewState(
                CPM_RENDER_ACTIVE.get(), CPM_INSPECTOR_PREVIEW.get(), ACTIVE_PLAYER.get(),
                CPM_INSPECTOR_CUBE_ID.get(), CPM_INSPECTOR_GROUP_CUBE_IDS.get(),
                CPM_INSPECTOR_HIDE_GROUP_CUBES.get(), CPM_INSPECTOR_PICK_PASS.get()
        ));
        CPM_RENDER_ACTIVE.set(true);
        CPM_INSPECTOR_PREVIEW.set(true);
        CPM_INSPECTOR_CUBE_ID.set(cubeId);
        CPM_INSPECTOR_GROUP_CUBE_IDS.set(Set.copyOf(groupCubeIds));
        CPM_INSPECTOR_HIDE_GROUP_CUBES.set(hideGroupCubes);
        CPM_INSPECTOR_PICK_PASS.set(pickPass);
        ACTIVE_PLAYER.set(player);
    }

    public static boolean isCPMInspectorPickPass() {
        return CPM_INSPECTOR_PICK_PASS.get() >= 0;
    }

    public static float getCPMInspectorPickAlpha(RenderedCube cube) {
        int firstBit = CPM_INSPECTOR_PICK_PASS.get() * 7;
        int encodedBits = (cube.getId() >>> firstBit) & 0x7F;
        return (encodedBits + 128) / 255.0F;
    }

    public static void endCPMInspectorPreview() {
        Deque<CPMInspectorPreviewState> states = CPM_INSPECTOR_PREVIEW_STACK.get();
        if (states.isEmpty()) {
            CPM_INSPECTOR_PREVIEW_STACK.remove();
            CPM_RENDER_ACTIVE.remove();
            CPM_INSPECTOR_PREVIEW.remove();
            CPM_INSPECTOR_CUBE_ID.remove();
            CPM_INSPECTOR_GROUP_CUBE_IDS.remove();
            CPM_INSPECTOR_HIDE_GROUP_CUBES.remove();
            CPM_INSPECTOR_PICK_PASS.remove();
            ACTIVE_PLAYER.remove();
            return;
        }

        CPMInspectorPreviewState state = states.pop();
        if (state.cpmRenderActive()) {
            CPM_RENDER_ACTIVE.set(true);
        } else {
            CPM_RENDER_ACTIVE.remove();
        }
        if (state.inspectorPreview()) {
            CPM_INSPECTOR_PREVIEW.set(true);
        } else {
            CPM_INSPECTOR_PREVIEW.remove();
        }
        CPM_INSPECTOR_CUBE_ID.set(state.cubeId());
        CPM_INSPECTOR_GROUP_CUBE_IDS.set(state.groupCubeIds());
        CPM_INSPECTOR_HIDE_GROUP_CUBES.set(state.hideGroupCubes());
        CPM_INSPECTOR_PICK_PASS.set(state.pickPass());
        if (state.activePlayer() == null) {
            ACTIVE_PLAYER.remove();
        } else {
            ACTIVE_PLAYER.set(state.activePlayer());
        }
        if (states.isEmpty()) {
            CPM_INSPECTOR_PREVIEW_STACK.remove();
        }
    }

    public static boolean shouldSuppressCPMNameTag(LivingEntity entity) {
        return CPM_RENDER_ACTIVE.get() && entity == ACTIVE_PLAYER.get();
    }

    public static boolean isCPMBodyReplacementActive(AbstractClientPlayer player) {
        return SUPPRESS_DMZ_BASE_GEOMETRY.get() && ACTIVE_PLAYER.get() == player;
    }

    public static boolean isCurioRenderActive() {
        return CURIO_RENDER_DEPTH.get() > 0;
    }

    public static boolean shouldSkipDuplicatePlayerLayerRender() {
        return DUPLICATE_LAYER_PLAYER.get() != null;
    }

    public static boolean shouldSkipDuplicatePlayerLayerRender(LivingEntity entity) {
        return entity != null && entity == DUPLICATE_LAYER_PLAYER.get();
    }

    public static void beginDMZPlayerRender() {
        DUPLICATE_LAYER_RENDER_STACK.get().push(new DuplicateLayerRenderState(DUPLICATE_LAYER_PLAYER.get()));
    }

    public static void endDMZPlayerRender() {
        Deque<DuplicateLayerRenderState> renderStates = DUPLICATE_LAYER_RENDER_STACK.get();
        if (renderStates.isEmpty()) {
            DUPLICATE_LAYER_RENDER_STACK.remove();
            DUPLICATE_LAYER_PLAYER.remove();
            return;
        }

        AbstractClientPlayer previousPlayer = renderStates.pop().player();
        if (previousPlayer == null) {
            DUPLICATE_LAYER_PLAYER.remove();
        } else {
            DUPLICATE_LAYER_PLAYER.set(previousPlayer);
        }
        if (renderStates.isEmpty()) {
            DUPLICATE_LAYER_RENDER_STACK.remove();
        }
    }

    public static void suppressDuplicatePlayerLayers(AbstractClientPlayer player) {
        DUPLICATE_LAYER_PLAYER.set(player);
    }

    public static void beginCurioRender() {
        CURIO_RENDER_DEPTH.set(CURIO_RENDER_DEPTH.get() + 1);
    }

    public static void endCurioRender() {
        int depth = CURIO_RENDER_DEPTH.get();
        if (depth <= 1) {
            CURIO_RENDER_DEPTH.remove();
        } else {
            CURIO_RENDER_DEPTH.set(depth - 1);
        }
    }

    public static boolean isDMZHeadTechRenderActive() {
        return DMZ_HEAD_TECH_RENDER_DEPTH.get() > 0;
    }

    public static void beginDMZHeadTechRender() {
        DMZ_HEAD_TECH_RENDER_DEPTH.set(DMZ_HEAD_TECH_RENDER_DEPTH.get() + 1);
    }

    public static void endDMZHeadTechRender() {
        int depth = DMZ_HEAD_TECH_RENDER_DEPTH.get();
        if (depth <= 1) {
            DMZ_HEAD_TECH_RENDER_DEPTH.remove();
        } else {
            DMZ_HEAD_TECH_RENDER_DEPTH.set(depth - 1);
        }
    }

    public static void beginDMZWeightRender(PoseStack poseStack, String anchorName) {
        DMZ_WEIGHT_RENDER_DEPTH.set(DMZ_WEIGHT_RENDER_DEPTH.get() + 1);
        CPM_WEIGHT_ANCHOR_STACK.get().push(pushCPMWeightAnchor(poseStack, anchorName));
    }

    public static void endDMZWeightRender(PoseStack poseStack) {
        Deque<Boolean> anchors = CPM_WEIGHT_ANCHOR_STACK.get();
        if (!anchors.isEmpty() && anchors.pop()) {
            poseStack.popPose();
        }
        if (anchors.isEmpty()) {
            CPM_WEIGHT_ANCHOR_STACK.remove();
        }
        int depth = DMZ_WEIGHT_RENDER_DEPTH.get();
        if (depth <= 1) {
            DMZ_WEIGHT_RENDER_DEPTH.remove();
        } else {
            DMZ_WEIGHT_RENDER_DEPTH.set(depth - 1);
        }
    }

    public static void captureCPMHeadTransform(PoseStack poseStack, PlayerModel<?> playerModel) {
        if (!CPM_RENDER_ACTIVE.get()) {
            return;
        }

        Matrix4f renderBase = CPM_RENDER_BASE.get();
        if (renderBase == null) {
            return;
        }

        Matrix4f modelBase = new Matrix4f(poseStack.last().pose());
        ModelHeight bodyHeight = getModelSpecificHeight(playerModel, PlayerModelParts.BODY, FALLBACK_BODY_HEIGHT);
        ModelHeight headHeight = getModelSpecificHeight(playerModel, PlayerModelParts.HEAD, FALLBACK_HEAD_HEIGHT);
        Matrix4f headPose;
        Matrix3f headNormal;
        poseStack.pushPose();
        try {
            playerModel.head.translateAndRotate(poseStack);
            headPose = new Matrix4f(poseStack.last().pose());
            headNormal = new Matrix3f(poseStack.last().normal());
        } finally {
            poseStack.popPose();
        }

        Matrix4f bodyPose;
        poseStack.pushPose();
        try {
            playerModel.body.translateAndRotate(poseStack);
            bodyPose = new Matrix4f(poseStack.last().pose());
        } finally {
            poseStack.popPose();
        }
        Matrix4f bodyTransform = new Matrix4f(modelBase).invert().mul(bodyPose);
        Matrix4f rightArmPose = captureModelPartPose(poseStack, playerModel.rightArm);
        Matrix4f leftArmPose = captureModelPartPose(poseStack, playerModel.leftArm);
        Matrix4f rightLegPose = captureModelPartPose(poseStack, playerModel.rightLeg);
        Matrix4f leftLegPose = captureModelPartPose(poseStack, playerModel.leftLeg);

        try {
            Matrix4f modelBaseInRenderBase = new Matrix4f(renderBase).invert().mul(modelBase);
            Matrix4f localHeadPose = modelBase.invert().mul(headPose);
            Vector3f headPositionInRenderBase = modelBaseInRenderBase.getTranslation(new Vector3f());
            Vector3f localHeadPosition = localHeadPose.getTranslation(new Vector3f());
            modelBaseInRenderBase.setTranslation(0.0F, 0.0F, 0.0F).transformPosition(localHeadPosition);
            headPositionInRenderBase.add(localHeadPosition);
            Vector3f anchoredHeadPosition = new Matrix4f(renderBase).transformPosition(headPositionInRenderBase);
            CPM_HEAD_TRANSFORM.set(new CPMHeadTransform(
                    new Matrix3f(headPose),
                    headNormal,
                    headPose,
                    bodyPose,
                    bodyTransform,
                    rightArmPose,
                    leftArmPose,
                    rightLegPose,
                    leftLegPose,
                    anchoredHeadPosition.x,
                    anchoredHeadPosition.y,
                    anchoredHeadPosition.z,
                    bodyHeight.renderUnits(),
                    bodyHeight.measured(),
                    headHeight.renderUnits(),
                    headHeight.measured()
            ));
        } catch (RuntimeException | Error exception) {
            CPM_HEAD_TRANSFORM.remove();
            throw exception;
        }
    }

    private static Matrix4f captureModelPartPose(PoseStack poseStack, ModelPart part) {
        poseStack.pushPose();
        try {
            part.translateAndRotate(poseStack);
            return new Matrix4f(poseStack.last().pose());
        } finally {
            poseStack.popPose();
        }
    }

    private static ModelHeight getModelSpecificHeight(
            PlayerModel<?> playerModel,
            PlayerModelParts modelPart,
            float fallbackHeight
    ) {
        if (!(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor accessor)) {
            return new ModelHeight(fallbackHeight, false);
        }

        var manager = accessor.dmzcpm$getManager();
        if (manager == null) {
            return new ModelHeight(fallbackHeight, false);
        }

        ModelRenderManager.BoundPlayer boundPlayer = manager.getPlayerFromModel(playerModel);
        if (boundPlayer == null || boundPlayer.definition == null) {
            return new ModelHeight(fallbackHeight, false);
        }

        ModelDefinition definition = boundPlayer.definition;
        PartRoot part = definition.getModelElementFor(modelPart);
        if (part == null || part.isEmpty()) {
            return new ModelHeight(fallbackHeight, false);
        }

        float[] verticalBounds = {Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY};
        try {
            part.forEach(root -> includeModelGeometry(root, 0.0F, 1.0F, verticalBounds));
        } catch (RuntimeException exception) {
            return new ModelHeight(fallbackHeight, false);
        }

        float height = verticalBounds[1] - verticalBounds[0];
        if (!Float.isFinite(height) || height <= 0.0F) {
            return new ModelHeight(fallbackHeight, false);
        }
        return new ModelHeight(height, true);
    }

    private static void includeModelGeometry(
            RenderedCube part,
            float parentY,
            float parentScaleY,
            float[] verticalBounds
    ) {
        Vec3f position = part.getPosition();
        float originY = parentY + (position == null ? 0.0F : position.y * parentScaleY / 16.0F);
        Vec3f renderScale = part.getRenderScale();
        float scaleY = parentScaleY * (renderScale == null ? 1.0F : renderScale.y);

        if (part.getCube() != null) {
            BoundingBox bounds = part.getBounds();
            float minY = originY + bounds.minY * scaleY;
            float maxY = originY + bounds.maxY * scaleY;
            verticalBounds[0] = Math.min(verticalBounds[0], Math.min(minY, maxY));
            verticalBounds[1] = Math.max(verticalBounds[1], Math.max(minY, maxY));
        }

        if (part.children != null) {
            for (RenderedCube child : part.children) {
                includeModelGeometry(child, originY, scaleY, verticalBounds);
            }
        }
    }

    public static void applyCPMHeadTransform(Matrix4f hairPose, Matrix4f headBonePose, Matrix3f hairNormal) {
        CPMHeadTransform transform = CPM_HEAD_TRANSFORM.get();
        if (transform != null) {
            Matrix4f dmzHeadBonePose = new Matrix4f(headBonePose);
            float determinant = dmzHeadBonePose.determinant();
            if (!Float.isFinite(determinant) || Math.abs(determinant) < 1.0E-6F) {
                return;
            }

            Matrix4f relativeHairPose = dmzHeadBonePose.invert().mul(hairPose);
            float hairX = transform.x();
            float hairY = transform.y();
            float hairZ = transform.z();
            Matrix3f relativeHairOrientation = new Matrix3f(relativeHairPose);
            float relativeDeterminant = relativeHairOrientation.determinant();
            if (!Float.isFinite(relativeDeterminant) || Math.abs(relativeDeterminant) < 1.0E-6F) {
                return;
            }
            Matrix3f mappedHairOrientation = new Matrix3f(transform.orientation())
                    .mul(relativeHairOrientation)
                    .rotateZ(HAIR_FRONT_BACK_HALF_TURN);
            Matrix3f relativeHairNormal = new Matrix3f(relativeHairOrientation).invert().transpose();
            Matrix3f mappedHairNormal = new Matrix3f(transform.normal())
                    .mul(relativeHairNormal)
                    .rotateZ(HAIR_FRONT_BACK_HALF_TURN);

            hairPose.set3x3(mappedHairOrientation);
            hairPose.setTranslation(hairX, hairY, hairZ);
            headBonePose.set3x3(transform.orientation());
            headBonePose.setTranslation(transform.x(), transform.y(), transform.z());
            hairNormal.set(mappedHairNormal);
        }
    }

    public static void clearCPMHeadTransform() {
        CPM_HEAD_TRANSFORM.remove();
    }

    public static boolean shouldSuppressDMZBaseGeometry(GeoEntityRenderer<?> renderer, GeoBone bone) {
        if (isDMZHeadTechRenderActive() || DMZ_WEIGHT_RENDER_DEPTH.get() > 0) {
            return false;
        }
        if (!SUPPRESS_DMZ_BASE_GEOMETRY.get() || isCurioRenderActive()) {
            return false;
        }

        if (!(renderer instanceof DMZPlayerRendererAccess accessor)) {
            return false;
        }

        GeoRenderLayer<?> caller = accessor.dmzcpm$getCaller();
        if (isDMZRacialExtraBone(bone)) {
            return false;
        }

        boolean accessoryLayer = caller instanceof DMZHairLayer<?> || caller instanceof DMZRacePartsLayer<?>;
        return !accessoryLayer;
    }

    public static boolean shouldRenderArcosianFifthFormArmDecoration(GeoBone bone) {
        if (!SUPPRESS_DMZ_BASE_GEOMETRY.get() || isCurioRenderActive() || bone == null || bone.getName() == null) {
            return false;
        }

        String boneName = bone.getName().toLowerCase(Locale.ROOT);
        return (boneName.equals("right_arm") || boneName.equals("left_arm")) && isArcosianFifthForm();
    }

    public static boolean shouldRenderArcosianFifthFormShoulderBlades(
            GeoEntityRenderer<?> renderer,
            GeoBone bone
    ) {
        return SUPPRESS_DMZ_BASE_GEOMETRY.get() && !isCurioRenderActive() &&
                renderer instanceof DMZPlayerRendererAccess accessor &&
                accessor.dmzcpm$getCaller() == null && bone != null && bone.getName() != null &&
                bone.getName().equalsIgnoreCase("body") && isArcosianFifthForm();
    }

    public static boolean pushCPMAccessoryAnchor(PoseStack poseStack, GeoEntityRenderer<?> renderer, GeoBone bone) {
        if (!SUPPRESS_DMZ_BASE_GEOMETRY.get() || !(renderer instanceof DMZPlayerRendererAccess accessor)) {
            return false;
        }

        GeoRenderLayer<?> caller = accessor.dmzcpm$getCaller();
        boolean racePartsPass = caller instanceof DMZRacePartsLayer<?>;
        if ((caller != null && !racePartsPass) || bone == null || bone.getName() == null) {
            return false;
        }

        DMZAccessoryAnchors anchors = DMZ_ACCESSORY_ANCHORS.get();
        if (anchors == null) {
            return false;
        }

        String boneName = bone.getName().toLowerCase(Locale.ROOT);
        Matrix4f currentPose = new Matrix4f(poseStack.last().pose());
        if (boneName.equals("head")) {
            if (!racePartsPass) {
                anchors.head = currentPose;
            }
            return false;
        }
        if (boneName.equals("waist")) {
            if (!racePartsPass) {
                anchors.waist = currentPose;
            }
            return false;
        }
        if (!racePartsPass) {
            switch (boneName) {
                case "body" -> anchors.body = currentPose;
                case "right_arm" -> anchors.rightArm = currentPose;
                case "left_arm" -> anchors.leftArm = currentPose;
                case "right_leg" -> anchors.rightLeg = currentPose;
                case "left_leg" -> anchors.leftLeg = currentPose;
            }
        }

        if (isGlindTrueFormArmSpike(bone)) {
            return pushGlindTrueFormArmSpikeOffset(poseStack, anchors, bone, currentPose);
        }

        if (isArcosianMetalCoreWire(boneName) && !isArcosianMetalCoreHeadWire(bone)) {
            if (anchors.waist == null) {
                return false;
            }

            Vector3f forwardOffset = anchors.waist.transformDirection(new Vector3f(
                    0.0F, 0.0F, -Config.getOffset(Config.ARCOSIAN_METAL_CORE_CABLE_FORWARD_PIXELS) / 16.0F
            ));
            Vector3f cableTranslation = currentPose.getTranslation(new Vector3f()).add(forwardOffset);
            poseStack.pushPose();
            poseStack.last().pose().set(currentPose).setTranslation(
                    cableTranslation.x, cableTranslation.y, cableTranslation.z
            );
            return true;
        }

        if (isArcosianMetalCoreWire(boneName) && isArcosianMetalCoreHeadWire(bone)) {
            return pushCPMHeadCableAnchor(poseStack, anchors, bone);
        }

        CPMHeadTransform cpmTransform = CPM_HEAD_TRANSFORM.get();
        if (cpmTransform == null) {
            return false;
        }

        String anchorType;
        Matrix4f dmzAnchor;
        Matrix4f cpmAnchor;
        if (isTailAccessoryBone(bone)) {
            anchorType = "waist";
            dmzAnchor = anchors.waist;
            cpmAnchor = cpmTransform.bodyPose();
        } else if (isBioAndroidWing(boneName)) {
            anchorType = "wing";
            dmzAnchor = anchors.waist;
            cpmAnchor = cpmTransform.bodyPose();
        } else if (isHeadAccessoryBone(boneName)) {
            anchorType = "head";
            dmzAnchor = anchors.head;
            cpmAnchor = cpmTransform.headPose();
        } else {
            return false;
        }

        if (dmzAnchor == null || cpmAnchor == null) {
            return false;
        }

        Vector3f anchorOffset = cpmAnchor.getTranslation(new Vector3f())
                .sub(dmzAnchor.getTranslation(new Vector3f()));
        if (!Float.isFinite(anchorOffset.x) || !Float.isFinite(anchorOffset.y) ||
                !Float.isFinite(anchorOffset.z)) {
            return false;
        }

        boolean mapHeadAccessory = anchorType.equals("head");
        boolean mapBioAndroidHeadPiece = anchorType.equals("head") && isBioAndroidHeadPiece(boneName);
        boolean mapBioAndroidEar = anchorType.equals("head") && isBioAndroidEar(boneName);
        boolean mapBioAndroidHeadAccessory = mapBioAndroidHeadPiece || mapBioAndroidEar;
        boolean mapDMZHeadTechToCPM = anchorType.equals("head") &&
                isDMZHeadTechAccessoryBone(boneName) && isDMZHeadTechRenderActive();
        boolean mapOtherRaceHeadAccessory = mapHeadAccessory && !isBioAndroidPlayer() && !mapDMZHeadTechToCPM;
        boolean mapHeadAccessoryToCPM = mapBioAndroidHeadAccessory || mapOtherRaceHeadAccessory || mapDMZHeadTechToCPM;
        boolean moveMajinSuperDemonCrown = boneName.equals("cabeza2") && isMajinDemonForm("superdemon");
        boolean moveGiantInnocenceDemonTail = anchorType.equals("waist") && isTailAccessoryBone(bone) &&
                isMajinDemonForm("giantinnocencedemon");
        boolean bioAndroidCrownTransform = mapBioAndroidHeadPiece && isBioAndroidCrownTransformTarget(bone);
        Matrix4f mappedPose = new Matrix4f(currentPose);
        Matrix3f mappedNormal = new Matrix3f(poseStack.last().normal());
        Vector3f mappedTranslation;
        if (mapHeadAccessoryToCPM) {
            Matrix4f inverseDMZHead = new Matrix4f(dmzAnchor);
            float determinant = inverseDMZHead.determinant();
            if (Float.isFinite(determinant) && Math.abs(determinant) >= 1.0E-6F) {
                inverseDMZHead.invert();
                mappedPose = new Matrix4f(cpmAnchor).mul(inverseDMZHead).mul(currentPose);
                mappedTranslation = mappedPose.getTranslation(new Vector3f());

                Matrix3f headTransformDelta = new Matrix3f(cpmAnchor)
                        .mul(new Matrix3f(dmzAnchor).invert());
                float normalDeterminant = headTransformDelta.determinant();
                if (Float.isFinite(normalDeterminant) && Math.abs(normalDeterminant) >= 1.0E-6F) {
                    mappedNormal = new Matrix3f(headTransformDelta).invert().transpose().mul(mappedNormal);
                }
            } else {
                mappedTranslation = currentPose.getTranslation(new Vector3f()).add(anchorOffset);
            }
        } else {
            mappedTranslation = currentPose.getTranslation(new Vector3f()).add(anchorOffset);
        }
        if (anchorType.equals("head")) {
            float headAccessoryDrop = mapDMZHeadTechToCPM ? Config.getOffset(Config.DMZ_HEAD_TECH_DROP_PIXELS)
                    : mapOtherRaceHeadAccessory ? Config.getOffset(Config.HEAD_ACCESSORY_OFFSET_PIXELS)
                    : 0.0F;
            Vector3f headLocalDrop = new Vector3f(0.0F, headAccessoryDrop / 16.0F, 0.0F);
            cpmTransform.headPose().transformDirection(headLocalDrop);
            mappedTranslation.add(headLocalDrop);
            if (bioAndroidCrownTransform || mapBioAndroidEar) {
                Vector3f headPieceDrop = new Vector3f(
                        0.0F, Config.getOffset(Config.HEAD_ACCESSORY_OFFSET_PIXELS) / 16.0F, 0.0F
                );
                cpmTransform.headPose().transformDirection(headPieceDrop);
                mappedTranslation.add(headPieceDrop);
            }
            if (moveMajinSuperDemonCrown) {
                Vector3f headLocalBack = new Vector3f(
                        0.0F, 0.0F, -Config.getOffset(Config.MAJIN_SUPER_DEMON_CROWN_BACK_PIXELS) / 16.0F
                );
                cpmTransform.headPose().transformDirection(headLocalBack);
                mappedTranslation.add(headLocalBack);
                Vector3f headLocalRaise = new Vector3f(
                        0.0F, -Config.getOffset(Config.MAJIN_SUPER_DEMON_CROWN_RAISE_PIXELS) / 16.0F, 0.0F
                );
                cpmTransform.headPose().transformDirection(headLocalRaise);
                mappedTranslation.add(headLocalRaise);
            }
            if (isGlindTrueFormHorn(boneName)) {
                Vector3f headLocalPosition = new Vector3f(mappedTranslation)
                        .sub(cpmAnchor.getTranslation(new Vector3f()));
                new Matrix4f(cpmAnchor).invert().transformDirection(headLocalPosition);
                float inwardDirection = headLocalPosition.x >= 0.0F ? -1.0F : 1.0F;
                float extraInset = headLocalPosition.x < 0.0F
                        ? Config.getOffset(Config.GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_INSET_PIXELS)
                        : 0.0F;
                float extraRaise = headLocalPosition.x < 0.0F
                        ? Config.getOffset(Config.GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_RAISE_PIXELS)
                        : Config.getOffset(Config.GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_RAISE_PIXELS);
                float extraBack = headLocalPosition.x >= 0.0F
                        ? -Config.getOffset(Config.GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_BACK_PIXELS)
                        : 0.0F;
                Vector3f headLocalOffset = new Vector3f(
                        inwardDirection * (Config.getOffset(Config.GLIND_TRUE_FORM_HORN_INSET_PIXELS) + extraInset) / 16.0F,
                        -(Config.getOffset(Config.GLIND_TRUE_FORM_HORN_RAISE_PIXELS) + extraRaise) / 16.0F,
                        (-Config.getOffset(Config.GLIND_TRUE_FORM_HORN_BACK_PIXELS) + extraBack) / 16.0F
                );
                cpmTransform.headPose().transformDirection(headLocalOffset);
                mappedTranslation.add(headLocalOffset);
            }
            if ((boneName.equals("cabeza3") || boneName.equals("cabeza4")) && isArcosianFifthForm()) {
                mappedTranslation = moveArcosianFifthFormCrownPiece(cpmAnchor, mappedTranslation, boneName);
            }
        } else if (anchorType.equals("waist") || anchorType.equals("wing")) {
            float bodyDrop = cpmTransform.bodyHeight()
                    - Config.getOffset(Config.BODY_ACCESSORY_HEIGHT_DROP_PIXELS) / 16.0F;
            Vector3f bodyLocalDrop = new Vector3f(0.0F, bodyDrop, 0.0F);
            cpmTransform.bodyPose().transformDirection(bodyLocalDrop);
            mappedTranslation.add(bodyLocalDrop);
            if (moveGiantInnocenceDemonTail) {
                Vector3f bodyLocalForward = new Vector3f(
                        0.0F, 0.0F, -Config.getOffset(Config.MAJIN_GIANT_INNOCENCE_DEMON_TAIL_FORWARD_PIXELS) / 16.0F
                );
                cpmTransform.bodyPose().transformDirection(bodyLocalForward);
                mappedTranslation.add(bodyLocalForward);
                Vector3f bodyLocalRaise = new Vector3f(
                        0.0F, -Config.getOffset(Config.MAJIN_GIANT_INNOCENCE_DEMON_TAIL_RAISE_PIXELS) / 16.0F, 0.0F
                );
                cpmTransform.bodyPose().transformDirection(bodyLocalRaise);
                mappedTranslation.add(bodyLocalRaise);
            }
        }
        if (isBioAndroidCrownSidePiece(bone)) {
            Vector3f crownOffset = mappedTranslation
                    .sub(cpmAnchor.getTranslation(new Vector3f()));
            Matrix4f inverseCpmHead = new Matrix4f(cpmAnchor).invert();
            inverseCpmHead.transformDirection(crownOffset);
            crownOffset.x = -crownOffset.x;
            cpmAnchor.transformDirection(crownOffset);
            mappedTranslation = cpmAnchor.getTranslation(new Vector3f()).add(crownOffset);
        }
        if (isBioAndroidXenoMaxCrownBranch(bone)) {
            mappedTranslation = moveCrownBranchInward(cpmAnchor, mappedTranslation, bone);
        }
        if (bioAndroidCrownTransform) {
            mappedPose.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
            mappedNormal.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
        }
        if (mapBioAndroidEar) {
            mappedPose.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
            mappedNormal.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
        }
        if (mapOtherRaceHeadAccessory) {
            mappedPose.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
            mappedNormal.rotateZ(HAIR_FRONT_BACK_HALF_TURN);
        }
        if (mapDMZHeadTechToCPM) {
            mappedPose.rotateZ(DMZ_HEAD_TECH_BODY_AXIS_HALF_TURN);
            mappedNormal.rotateZ(DMZ_HEAD_TECH_BODY_AXIS_HALF_TURN);
        }
        if (!Float.isFinite(mappedTranslation.x) || !Float.isFinite(mappedTranslation.y) ||
                !Float.isFinite(mappedTranslation.z)) {
            return false;
        }
        mappedPose.setTranslation(mappedTranslation.x, mappedTranslation.y, mappedTranslation.z);

        poseStack.pushPose();
        poseStack.last().pose().set(mappedPose);
        poseStack.last().normal().set(mappedNormal);
        return true;
    }

    public static void popCPMAccessoryAnchor(PoseStack poseStack) {
        poseStack.popPose();
    }

    private static boolean pushGlindTrueFormArmSpikeOffset(
            PoseStack poseStack,
            DMZAccessoryAnchors anchors,
            GeoBone bone,
            Matrix4f currentPose
    ) {
        if (anchors.waist == null || bone.getParent() == null || bone.getParent().getName() == null) {
            return false;
        }

        String parentName = bone.getParent().getName();
        float inwardDirection = parentName.equalsIgnoreCase("right_arm") ? 1.0F : -1.0F;
        Vector3f inwardOffset = anchors.waist.transformDirection(new Vector3f(
                inwardDirection * -Config.getOffset(Config.GLIND_TRUE_FORM_ARM_SPIKE_INSET_PIXELS) / 16.0F,
                0.0F, 0.0F
        ));
        Vector3f backwardOffset = anchors.waist.transformDirection(new Vector3f(
                0.0F, 0.0F, -Config.getOffset(Config.GLIND_TRUE_FORM_ARM_SPIKE_BACK_PIXELS) / 16.0F
        ));
        Vector3f shiftedTranslation = currentPose.getTranslation(new Vector3f())
                .add(inwardOffset)
                .add(backwardOffset);
        poseStack.pushPose();
        poseStack.last().pose().set(currentPose).setTranslation(
                shiftedTranslation.x, shiftedTranslation.y, shiftedTranslation.z
        );
        return true;
    }

    private static boolean pushCPMWeightAnchor(PoseStack poseStack, String anchorName) {
        if (!SUPPRESS_DMZ_BASE_GEOMETRY.get()) {
            return false;
        }

        DMZAccessoryAnchors anchors = DMZ_ACCESSORY_ANCHORS.get();
        CPMHeadTransform cpmTransform = CPM_HEAD_TRANSFORM.get();
        if (anchors == null || cpmTransform == null || anchorName == null) {
            return false;
        }

        Matrix4f dmzAnchor;
        Matrix4f cpmAnchor;
        switch (anchorName.toLowerCase(Locale.ROOT)) {
            case "body" -> {
                dmzAnchor = anchors.body;
                cpmAnchor = cpmTransform.bodyPose();
            }
            case "right_arm" -> {
                dmzAnchor = anchors.rightArm;
                cpmAnchor = cpmTransform.leftArmPose();
            }
            case "left_arm" -> {
                dmzAnchor = anchors.leftArm;
                cpmAnchor = cpmTransform.rightArmPose();
            }
            case "right_leg" -> {
                dmzAnchor = anchors.rightLeg;
                cpmAnchor = cpmTransform.rightLegPose();
            }
            case "left_leg" -> {
                dmzAnchor = anchors.leftLeg;
                cpmAnchor = cpmTransform.leftLegPose();
            }
            default -> {
                return false;
            }
        }
        if (dmzAnchor == null || cpmAnchor == null) {
            return false;
        }

        Matrix4f inverseDMZAnchor = new Matrix4f(dmzAnchor);
        float anchorDeterminant = inverseDMZAnchor.determinant();
        if (!Float.isFinite(anchorDeterminant) || Math.abs(anchorDeterminant) < 1.0E-6F) {
            return false;
        }
        inverseDMZAnchor.invert();

        Matrix3f normalDelta = new Matrix3f(cpmAnchor);
        Matrix3f inverseDMZNormal = new Matrix3f(dmzAnchor);
        float normalDeterminant = inverseDMZNormal.determinant();
        if (!Float.isFinite(normalDeterminant) || Math.abs(normalDeterminant) < 1.0E-6F) {
            return false;
        }
        inverseDMZNormal.invert();
        normalDelta.mul(inverseDMZNormal);

        Matrix4f mappedPose = new Matrix4f(cpmAnchor)
                .mul(inverseDMZAnchor)
                .mul(new Matrix4f(poseStack.last().pose()));
        String normalizedAnchorName = anchorName.toLowerCase(Locale.ROOT);
        boolean armWeight = normalizedAnchorName.equals("right_arm")
                || normalizedAnchorName.equals("left_arm");
        boolean legWeight = normalizedAnchorName.equals("right_leg")
                || normalizedAnchorName.equals("left_leg");
        float outwardDirection = switch (normalizedAnchorName) {
            case "right_arm", "right_leg" -> -1.0F;
            case "left_arm", "left_leg" -> 1.0F;
            default -> 0.0F;
        };
        float outwardOffsetPixels = Config.getOffset(Config.DMZ_WEIGHT_OUT_PIXELS)
                - (legWeight ? Config.getOffset(Config.DMZ_LEG_WEIGHT_INSET_PIXELS) : 0.0F);
        float backwardOffsetPixels = Config.getOffset(Config.DMZ_WEIGHT_BACK_PIXELS)
                - (legWeight ? Config.getOffset(Config.DMZ_LEG_WEIGHT_EXTRA_FORWARD_PIXELS) : 0.0F);
        if (normalizedAnchorName.equals("body")) {
            backwardOffsetPixels -= Config.getOffset(Config.DMZ_BODY_WEIGHT_FORWARD_PIXELS);
        }
        if (normalizedAnchorName.equals("right_arm") || normalizedAnchorName.equals("left_arm")) {
            outwardOffsetPixels += Config.getOffset(Config.DMZ_ARM_WEIGHT_EXTRA_OUT_PIXELS);
            backwardOffsetPixels += Config.getOffset(Config.DMZ_ARM_WEIGHT_EXTRA_BACK_PIXELS);
        }
        float verticalOffsetPixels = switch (normalizedAnchorName) {
            case "right_arm", "left_arm" -> Config.getOffset(Config.DMZ_ARM_WEIGHT_VERTICAL_OFFSET_PIXELS);
            case "right_leg", "left_leg" -> Config.getOffset(Config.DMZ_LEG_WEIGHT_VERTICAL_OFFSET_PIXELS);
            default -> 0.0F;
        };
        Vector3f weightOffset = cpmAnchor.transformDirection(new Vector3f(
                outwardDirection * outwardOffsetPixels / 16.0F,
                verticalOffsetPixels / 16.0F,
                backwardOffsetPixels / 16.0F
        ));
        Vector3f mappedTranslation = mappedPose.getTranslation(new Vector3f()).add(weightOffset);
        mappedPose.setTranslation(mappedTranslation.x, mappedTranslation.y, mappedTranslation.z);
        Matrix3f mappedNormal = new Matrix3f(normalDelta)
                .invert()
                .transpose()
                .mul(new Matrix3f(poseStack.last().normal()));
        if (armWeight) {
            Matrix4f weightFrame = new Matrix4f(cpmAnchor);
            float frameDeterminant = weightFrame.determinant();
            if (!Float.isFinite(frameDeterminant) || Math.abs(frameDeterminant) < 1.0E-6F) {
                return false;
            }
            Matrix4f inverseWeightFrame = new Matrix4f(weightFrame).invert();
            mappedPose = new Matrix4f(weightFrame)
                    .rotateX((float) Math.PI)
                    .mul(inverseWeightFrame)
                    .mul(mappedPose);

            Matrix3f weightNormalFrame = new Matrix3f(weightFrame);
            Matrix3f inverseWeightNormalFrame = new Matrix3f(weightNormalFrame);
            float normalFrameDeterminant = inverseWeightNormalFrame.determinant();
            if (!Float.isFinite(normalFrameDeterminant) || Math.abs(normalFrameDeterminant) < 1.0E-6F) {
                return false;
            }
            inverseWeightNormalFrame.invert();
            Matrix3f weightRotationNormal = new Matrix3f(weightNormalFrame)
                    .rotateX((float) Math.PI)
                    .mul(inverseWeightNormalFrame);
            mappedNormal = new Matrix3f(weightRotationNormal)
                    .invert()
                    .transpose()
                    .mul(mappedNormal);
        } else if (normalizedAnchorName.equals("body")) {
            Matrix4f weightFrame = new Matrix4f(cpmAnchor);
            float frameDeterminant = weightFrame.determinant();
            if (!Float.isFinite(frameDeterminant) || Math.abs(frameDeterminant) < 1.0E-6F) {
                return false;
            }
            Matrix4f inverseWeightFrame = new Matrix4f(weightFrame).invert();
            Matrix4f weightRotation = new Matrix4f(weightFrame)
                    .rotateZ((float) Math.PI)
                    .mul(inverseWeightFrame);
            mappedPose = weightRotation.mul(mappedPose);

            Matrix3f weightNormalFrame = new Matrix3f(weightFrame);
            float normalFrameDeterminant = weightNormalFrame.determinant();
            if (!Float.isFinite(normalFrameDeterminant) || Math.abs(normalFrameDeterminant) < 1.0E-6F) {
                return false;
            }
            Matrix3f inverseWeightNormalFrame = new Matrix3f(weightNormalFrame).invert();
            Matrix3f weightRotationNormal = new Matrix3f(weightNormalFrame)
                    .rotateZ((float) Math.PI)
                    .mul(inverseWeightNormalFrame);
            mappedNormal = new Matrix3f(weightRotationNormal)
                    .invert()
                    .transpose()
                    .mul(mappedNormal);
            Vector3f bodyWeightOffset = cpmAnchor.transformDirection(new Vector3f(
                    0.0F,
                    Config.getOffset(Config.DMZ_BODY_WEIGHT_VERTICAL_OFFSET_PIXELS) / 16.0F,
                    0.0F
            ));
            Vector3f bodyWeightTranslation = mappedPose.getTranslation(new Vector3f()).add(bodyWeightOffset);
            mappedPose.setTranslation(bodyWeightTranslation.x, bodyWeightTranslation.y, bodyWeightTranslation.z);
        }

        poseStack.pushPose();
        poseStack.last().pose().set(mappedPose);
        poseStack.last().normal().set(mappedNormal);
        return true;
    }

    public static boolean pushArcosianFifthFormArmBladeOffset(PoseStack poseStack, GeoBone bone) {
        if (!shouldRenderArcosianFifthFormArmDecoration(bone)) {
            return false;
        }

        CPMHeadTransform cpmTransform = CPM_HEAD_TRANSFORM.get();
        if (cpmTransform == null) {
            return false;
        }

        boolean rightArm = bone.getName().equalsIgnoreCase("right_arm");
        Matrix4f dmzArm = new Matrix4f(poseStack.last().pose());
        Matrix4f cpmArm = rightArm ? cpmTransform.leftArmPose() : cpmTransform.rightArmPose();
        if (cpmArm == null) {
            return false;
        }

        Matrix4f inverseDMZArm = new Matrix4f(dmzArm);
        float armDeterminant = inverseDMZArm.determinant();
        if (!Float.isFinite(armDeterminant) || Math.abs(armDeterminant) < 1.0E-6F) {
            return false;
        }
        inverseDMZArm.invert();

        Matrix3f armDelta = new Matrix3f(cpmArm);
        Matrix3f inverseDMZNormal = new Matrix3f(dmzArm);
        float normalDeterminant = inverseDMZNormal.determinant();
        if (!Float.isFinite(normalDeterminant) || Math.abs(normalDeterminant) < 1.0E-6F) {
            return false;
        }
        inverseDMZNormal.invert();
        armDelta.mul(inverseDMZNormal);

        Matrix4f mappedPose = new Matrix4f(cpmArm)
                .mul(inverseDMZArm)
                .mul(dmzArm);
        float inwardDirection = rightArm ? -1.0F : 1.0F;
        Vector3f armOffset = cpmArm.transformDirection(new Vector3f(
                inwardDirection * Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_ARM_SPIKE_INSET_PIXELS) / 16.0F,
                -Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_ARM_SPIKE_RAISE_PIXELS) / 16.0F,
                0.0F
        ));
        Vector3f bladeTranslation = mappedPose.getTranslation(new Vector3f()).add(armOffset);
        mappedPose.setTranslation(bladeTranslation.x, bladeTranslation.y, bladeTranslation.z);
        Matrix3f mappedNormal = new Matrix3f(armDelta)
                .invert()
                .transpose()
                .mul(new Matrix3f(poseStack.last().normal()));
        float mappedNormalDeterminant = mappedNormal.determinant();
        if (!Float.isFinite(mappedNormalDeterminant) || Math.abs(mappedNormalDeterminant) < 1.0E-6F) {
            return false;
        }

        mappedPose.rotateX((float) Math.PI);
        mappedNormal.rotateX((float) Math.PI);
        poseStack.pushPose();
        poseStack.last().pose().set(mappedPose);
        poseStack.last().normal().set(mappedNormal);
        return true;
    }

    private static boolean pushCPMHeadCableAnchor(
            PoseStack poseStack,
            DMZAccessoryAnchors anchors,
            GeoBone bone
    ) {
        CPMHeadTransform cpmTransform = CPM_HEAD_TRANSFORM.get();
        if (anchors.head == null || cpmTransform == null) {
            return false;
        }

        Quaternionf dmzHeadRotation = anchors.head.getNormalizedRotation(new Quaternionf());
        Quaternionf cpmHeadRotation = cpmTransform.headPose().getNormalizedRotation(new Quaternionf());
        Quaternionf orientationDelta = new Quaternionf(cpmHeadRotation)
                .mul(new Quaternionf(dmzHeadRotation).conjugate())
                .normalize();
        Matrix3f orientationDeltaMatrix = new Matrix3f().rotation(orientationDelta);
        Matrix4f currentPose = new Matrix4f(poseStack.last().pose());
        Vector3f originalTranslation = currentPose.getTranslation(new Vector3f());
        Vector3f dmzHeadPosition = anchors.head.getTranslation(new Vector3f());
        Vector3f cpmHeadPosition = new Vector3f(cpmTransform.x(), cpmTransform.y(), cpmTransform.z());
        Vector3f mappedTranslation = orientationDelta.transform(new Vector3f(originalTranslation).sub(dmzHeadPosition))
                .add(cpmHeadPosition);
        Vector3f cableUpOffset = new Vector3f(
                0.0F,
                -1.5F * cpmTransform.bodyHeight() + 0.5F * cpmTransform.headHeight(),
                0.0F
        );
        cpmTransform.headPose().transformDirection(cableUpOffset);
        mappedTranslation.add(cableUpOffset);
        Matrix4f mappedPose = new Matrix4f().rotation(orientationDelta).mul(currentPose)
                .setTranslation(mappedTranslation.x, mappedTranslation.y, mappedTranslation.z);
        Matrix3f mappedNormal = new Matrix3f(orientationDeltaMatrix)
                .mul(new Matrix3f(poseStack.last().normal()));

        poseStack.pushPose();
        poseStack.last().pose().set(mappedPose);
        poseStack.last().normal().set(mappedNormal);
        return true;
    }

    private static boolean isDMZRacialExtraBone(GeoBone bone) {
        if (bone == null || bone.getName() == null) {
            return false;
        }

        String boneName = bone.getName().toLowerCase(Locale.ROOT);
        return isTailAccessoryBone(bone) || isHeadAccessoryBone(boneName) ||
                boneName.startsWith("wing") || boneName.startsWith("ala") ||
                isBioAndroidXenoShoulderSpike(bone) || isArcosianMetalCoreWire(boneName) ||
                isGlindTrueFormArmSpike(bone);
    }

    private static boolean isBioAndroidXenoShoulderSpike(GeoBone bone) {
        GeoBone parent = bone.getParent();
        if (parent == null || parent.getName() == null) {
            return false;
        }

        String boneName = bone.getName().toLowerCase(Locale.ROOT);
        String parentName = parent.getName().toLowerCase(Locale.ROOT);
        boolean shoulderSpike = (boneName.equals("bone3") || boneName.equals("bone4")) &&
                (parentName.equals("right_arm") || parentName.equals("left_arm"));
        boolean fullPowerRightShoulder = boneName.equals("bone5") && parentName.equals("right_arm");
        if (!shoulderSpike && !fullPowerRightShoulder) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        (shoulderSpike || "xenofp".equalsIgnoreCase(data.getCharacter().getActiveForm())))
                .orElse(false);
    }

    private static boolean isBioAndroidXenoMaxCrownBranch(GeoBone bone) {
        if (bone == null || bone.getName() == null ||
                !(bone.getName().equalsIgnoreCase("bone6") || bone.getName().equalsIgnoreCase("bone7"))) {
            return false;
        }

        boolean underCrown = false;
        for (GeoBone current = bone.getParent(); current != null; current = current.getParent()) {
            if (isBioAndroidCrown(current.getName())) {
                underCrown = true;
                break;
            }
        }
        if (!underCrown) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        "xenomax".equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static Vector3f moveCrownBranchInward(Matrix4f cpmHead, Vector3f translation, GeoBone bone) {
        Matrix4f inverseCpmHead = new Matrix4f(cpmHead);
        float determinant = inverseCpmHead.determinant();
        if (!Float.isFinite(determinant) || Math.abs(determinant) < 1.0E-6F) {
            return translation;
        }

        inverseCpmHead.invert();
        Vector3f localOffset = new Vector3f(translation)
                .sub(cpmHead.getTranslation(new Vector3f()));
        inverseCpmHead.transformDirection(localOffset);
        float side = localOffset.x;
        if (Math.abs(side) < 1.0E-6F) {
            side = "bone6".equalsIgnoreCase(bone.getName()) ? -1.0F : 1.0F;
        }
        float targetX = -Math.copySign(
                Config.getOffset(Config.BIO_ANDROID_XENO_MAX_CROWN_BRANCH_CROSS_CENTER_PIXELS) / 16.0F, side
        );
        if ("bone6".equalsIgnoreCase(bone.getName())) {
            targetX += Config.getOffset(Config.BIO_ANDROID_XENO_MAX_CROWN_BRANCH_OUTSET_PIXELS) / 16.0F;
        }
        localOffset.x = targetX;
        localOffset.y -= Config.getOffset(Config.BIO_ANDROID_XENO_MAX_CROWN_BRANCH_RAISE_PIXELS) / 16.0F;
        if ("bone7".equalsIgnoreCase(bone.getName())) {
            localOffset.y -= Config.getOffset(Config.BIO_ANDROID_XENO_MAX_CROWN_BRANCH_BONE7_EXTRA_DROP_PIXELS)
                    / 16.0F;
        }
        cpmHead.transformDirection(localOffset);
        return cpmHead.getTranslation(new Vector3f()).add(localOffset);
    }

    private static boolean isTailAccessoryBone(GeoBone bone) {
        for (GeoBone current = bone; current != null && current.getName() != null; current = current.getParent()) {
            String name = current.getName().toLowerCase(Locale.ROOT);
            if (name.startsWith("tail") || isBioAndroidTailBone(name)) {
                return true;
            }
        }

        return false;
    }

    private static boolean isBioAndroidTailBone(String boneName) {
        if (!(boneName.startsWith("cola") || boneName.startsWith("xenotail"))) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()))
                .orElse(false);
    }

    private static boolean isArcosianThirdForm() {
        return isArcosianForm("third");
    }

    private static boolean isArcosianFifthForm() {
        return isArcosianForm("fifth");
    }

    private static boolean isArcosianForm(String form) {
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "frostdemon".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        form.equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static boolean isArcosianFifthFormHeadSpike(String boneName) {
        return (boneName.equals("cabeza2") || boneName.equals("cabeza3") || boneName.equals("cabeza4")) &&
                isArcosianFifthForm();
    }

    private static Vector3f moveArcosianFifthFormCrownPiece(
            Matrix4f cpmHead,
            Vector3f translation,
            String boneName
    ) {
        Matrix4f inverseCpmHead = new Matrix4f(cpmHead);
        float determinant = inverseCpmHead.determinant();
        if (!Float.isFinite(determinant) || Math.abs(determinant) < 1.0E-6F) {
            return translation;
        }

        float insetPixels = boneName.equals("cabeza3")
                ? Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_CABEZA3_INSET_PIXELS)
                : Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_CABEZA4_INSET_PIXELS);
        float raisePixels = boneName.equals("cabeza3")
                ? Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_CABEZA3_RAISE_PIXELS)
                : Config.getOffset(Config.ARCOSIAN_FIFTH_FORM_CABEZA4_RAISE_PIXELS);
        Vector3f localOffset = new Vector3f(translation)
                .sub(cpmHead.getTranslation(new Vector3f()));
        inverseCpmHead.invert().transformDirection(localOffset);
        if (Math.abs(localOffset.x) >= 1.0E-6F) {
            localOffset.x -= Math.copySign(insetPixels / 16.0F, localOffset.x);
        }

        localOffset.y -= raisePixels / 16.0F;
        cpmHead.transformDirection(localOffset);
        return cpmHead.getTranslation(new Vector3f()).add(localOffset);
    }

    private static boolean isArcosianMetalCoreWire(String boneName) {
        return boneName.startsWith("cable") && isArcosianForm("metalcore");
    }

    private static boolean isArcosianMetalCoreHeadWire(GeoBone bone) {
        for (GeoBone current = bone; current != null && current.getName() != null; current = current.getParent()) {
            String name = current.getName().toLowerCase(Locale.ROOT);
            if (name.equals("cableshead")) {
                return true;
            }
            if (name.equals("cables")) {
                return false;
            }
        }

        return false;
    }

    private static boolean isHeadAccessoryBone(String boneName) {
        if (isDMZHeadTechAccessoryBone(boneName) && isDMZHeadTechRenderActive()) {
            return true;
        }
        if (isMajinDemonHeadPiece(boneName)) {
            return true;
        }

        if (boneName.startsWith("cuerno") && isArcosianThirdForm()) {
            return boneName.equals("cuernos") || boneName.equals("cuernos2");
        }

        return boneName.startsWith("horn") || boneName.startsWith("cuerno") ||
                boneName.startsWith("antenna") || boneName.startsWith("ear") ||
                boneName.startsWith("oreja") || boneName.startsWith("majin") ||
                isBioAndroidCrown(boneName) || isBioAndroidCrownExtension(boneName) ||
                isArcosianFifthFormHeadSpike(boneName);
    }

    private static boolean isDMZHeadTechAccessoryBone(String boneName) {
        return boneName.equals("radar") || boneName.equals("pothala_right") || boneName.equals("pothala_left");
    }

    private static boolean isMajinDemonHeadPiece(String boneName) {
        if (!(boneName.equals("acces1") || boneName.equals("cabeza2"))) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> {
                    if (!"majin".equalsIgnoreCase(data.getCharacter().getRaceName())) {
                        return false;
                    }

                    String activeForm = data.getCharacter().getActiveForm();
                    if (boneName.equals("acces1")) {
                        return "innocencedemon".equalsIgnoreCase(activeForm) ||
                                "giantinnocencedemon".equalsIgnoreCase(activeForm);
                    }
                    return "superdemon".equalsIgnoreCase(activeForm) ||
                            "innocencedemon".equalsIgnoreCase(activeForm) ||
                            "giantinnocencedemon".equalsIgnoreCase(activeForm);
                })
                .orElse(false);
    }

    private static boolean isMajinDemonForm(String form) {
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "majin".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        form.equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static boolean isGlindTrueFormArmSpike(GeoBone bone) {
        if (bone == null || bone.getName() == null || bone.getParent() == null ||
                bone.getParent().getName() == null) {
            return false;
        }

        String boneName = bone.getName();
        String parentName = bone.getParent().getName();
        if (!(boneName.equalsIgnoreCase("pincho") || boneName.equalsIgnoreCase("pincho2")) ||
                !(parentName.equalsIgnoreCase("right_arm") || parentName.equalsIgnoreCase("left_arm"))) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "glind".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        "trueform".equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static boolean isGlindTrueFormHorn(String boneName) {
        if (boneName == null || !boneName.startsWith("horn")) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "glind".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        "trueform".equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static boolean isBioAndroidCrown(String boneName) {
        if (boneName == null || !boneName.matches("cabeza\\d+")) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()))
                .orElse(false);
    }

    private static boolean isBioAndroidHeadPiece(String boneName) {
        return isBioAndroidCrown(boneName) || isBioAndroidCrownExtension(boneName);
    }

    private static boolean isBioAndroidEar(String boneName) {
        if (!(boneName.startsWith("ear") || boneName.startsWith("oreja"))) {
            return false;
        }

        return isBioAndroidPlayer();
    }

    private static boolean isBioAndroidPlayer() {
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()))
                .orElse(false);
    }

    private static boolean isBioAndroidCrownSidePiece(GeoBone bone) {
        String boneName = bone.getName();
        if (boneName == null || !(boneName.equals("bone") || boneName.equals("bone2"))) {
            return false;
        }

        for (GeoBone current = bone.getParent(); current != null; current = current.getParent()) {
            if (isBioAndroidCrown(current.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBioAndroidCrownTransformTarget(GeoBone bone) {
        for (GeoBone current = bone; current != null; current = current.getParent()) {
            if (isBioAndroidCrown(current.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBioAndroidCrownExtension(String boneName) {
        if (!(boneName.equals("bone") || boneName.equals("bone2") ||
                boneName.equals("bone6") || boneName.equals("bone7"))) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()))
                .orElse(false);
    }

    private static boolean isBioAndroidWing(String boneName) {
        if (!(boneName.startsWith("wing") || boneName.startsWith("ala"))) {
            return false;
        }

        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        return player != null && player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "bioandroid".equalsIgnoreCase(data.getCharacter().getRaceName()))
                .orElse(false);
    }

    public static void setSuppressDMZBaseGeometry(boolean suppress, AbstractClientPlayer player) {
        if (suppress) {
            SUPPRESS_DMZ_BASE_GEOMETRY.set(true);
            ACTIVE_PLAYER.set(player);
            DMZ_ACCESSORY_ANCHORS.set(new DMZAccessoryAnchors());
        } else {
            SUPPRESS_DMZ_BASE_GEOMETRY.remove();
            ACTIVE_PLAYER.remove();
            DMZ_ACCESSORY_ANCHORS.remove();
            CPM_WEIGHT_ANCHOR_STACK.remove();
            DMZ_WEIGHT_RENDER_DEPTH.remove();
        }
    }


    public static void renderChouShiyokenBonusArms(
            PlayerModel<?> playerModel,
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay
    ) {
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        BakedGeoModel dmzModel = ACTIVE_DMZ_MODEL.get();
        CPMHeadTransform cpmTransform = CPM_HEAD_TRANSFORM.get();
        if (!CPM_RENDER_ACTIVE.get() || player == null || dmzModel == null || !isHumanChouShiyoken(player) ||
                cpmTransform == null ||
                !(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor clientAccessor)) {
            return;
        }

        RenderManager<GameProfile, Player, Model, MultiBufferSource> cpmManager =
                clientAccessor.dmzcpm$getManager();
        if (cpmManager == null) {
            return;
        }
        ModelRenderManager.BoundPlayer boundPlayer = cpmManager.getPlayerFromModel(playerModel);
        if (boundPlayer == null || boundPlayer.definition == null ||
                !(cpmManager instanceof CPMRenderManagerAccessor renderManagerAccessor)) {
            return;
        }

        Vector3f rightPivot = getChouShiyokenArmPivot(dmzModel, "arm");
        Vector3f leftPivot = getChouShiyokenArmPivot(dmzModel, "arm2");
        if (rightPivot == null || leftPivot == null) {
            return;
        }

        ModelDefinition definition = boundPlayer.definition;
        RootModelElement rightRoot = ensureChouShiyokenArmRoot(
                definition, ChouShiyokenArmPart.RIGHT, PlayerModelParts.RIGHT_ARM
        );
        RootModelElement leftRoot = ensureChouShiyokenArmRoot(
                definition, ChouShiyokenArmPart.LEFT, PlayerModelParts.LEFT_ARM
        );
        if (rightRoot == null && leftRoot == null) {
            return;
        }

        if (rightRoot != null) {
            setChouShiyokenArmPivot(rightRoot, rightPivot);
        }
        if (leftRoot != null) {
            setChouShiyokenArmPivot(leftRoot, leftPivot);
        }

        ModelRenderManager<MultiBufferSource, ?, ModelPart, Model> renderManager =
                renderManagerAccessor.dmzcpm$getRenderManager();
        if (renderManager == null) {
            return;
        }
        if (rightRoot != null) {
            renderChouShiyokenArm(
                    renderManager, playerModel, ChouShiyokenArmPart.RIGHT,
                    poseStack, vertexConsumer, packedLight, packedOverlay, cpmTransform.bodyTransform()
            );
        }
        if (leftRoot != null) {
            renderChouShiyokenArm(
                    renderManager, playerModel, ChouShiyokenArmPart.LEFT,
                    poseStack, vertexConsumer, packedLight, packedOverlay, cpmTransform.bodyTransform()
            );
        }
    }

    private static void renderChouShiyokenArm(
            ModelRenderManager<MultiBufferSource, ?, ModelPart, Model> renderManager,
            PlayerModel<?> playerModel,
            ChouShiyokenArmPart part,
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay,
            Matrix4f bodyTransform
    ) {
        ModelPart renderedPart = renderManager.getRenderAnyFor(playerModel, part.getName(), part);
        float pivotX = renderedPart.x / 16.0F;
        float pivotY = renderedPart.y / 16.0F;
        float pivotZ = renderedPart.z / 16.0F;
        poseStack.pushPose();
        try {
            poseStack.mulPoseMatrix(bodyTransform);
            float inwardOffset = part == ChouShiyokenArmPart.RIGHT
                    ? Config.getOffset(Config.CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS)
                    : -Config.getOffset(Config.CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS);
            poseStack.translate(inwardOffset / 16.0F, 0.0F, 0.0F);
            poseStack.translate(0.0F, Config.getOffset(Config.CHOU_SHIYOKEN_BONUS_ARM_DROP_PIXELS) / 16.0F, 0.0F);
            poseStack.translate(0.0F, 0.0F,
                    -Config.getOffset(Config.CHOU_SHIYOKEN_BONUS_ARM_FORWARD_PIXELS) / 16.0F);
            poseStack.translate(pivotX, pivotY, pivotZ);
            poseStack.mulPose(new Quaternionf().rotateX(CHOU_SHIYOKEN_BONUS_ARM_BACKWARD_TILT));
            poseStack.mulPose(new Quaternionf().rotateZ(CHOU_SHIYOKEN_BONUS_ARM_HALF_TURN));
            float outwardAngle = part == ChouShiyokenArmPart.RIGHT
                    ? -CHOU_SHIYOKEN_BONUS_ARM_OUTWARD_ANGLE
                    : CHOU_SHIYOKEN_BONUS_ARM_OUTWARD_ANGLE;
            poseStack.mulPose(new Quaternionf().rotateZ(outwardAngle));
            poseStack.translate(-pivotX, -pivotY, -pivotZ);
            renderedPart.render(poseStack, vertexConsumer, packedLight, packedOverlay);
        } finally {
            poseStack.popPose();
        }
    }

    private static RootModelElement ensureChouShiyokenArmRoot(
            ModelDefinition definition,
            ChouShiyokenArmPart bonusPart,
            PlayerModelParts sourcePart
    ) {
        PartRoot bonusGeometry = definition.getModelElementFor(bonusPart);
        if (bonusGeometry != null && !bonusGeometry.isEmpty()) {
            return bonusGeometry.getMainRoot();
        }

        PartRoot sourceGeometry = definition.getModelElementFor(sourcePart);
        if (sourceGeometry == null || sourceGeometry.isEmpty()) {
            return null;
        }

        List<RenderedCube> clonedElements = new ArrayList<>();
        List<RenderedCube> clonedRoots = new ArrayList<>();
        sourceGeometry.forEach(sourceRoot -> {
            if (sourceRoot.getCube() != null) {
                RenderedCube clonedRootCube = cloneStaticCPMGeometry(sourceRoot, clonedElements);
                if (clonedRootCube != null) {
                    clonedRoots.add(clonedRootCube);
                }
            }
            if (sourceRoot.children != null) {
                for (RenderedCube sourceChild : sourceRoot.children) {
                    RenderedCube clonedChild = cloneStaticCPMGeometry(sourceChild, clonedElements);
                    if (clonedChild != null) {
                        clonedRoots.add(clonedChild);
                    }
                }
            }
        });
        if (clonedRoots.isEmpty()) {
            return null;
        }

        RootModelElement bonusRoot = definition.addRoot(bonusPart.getId(null), bonusPart);
        for (RenderedCube clonedRoot : clonedRoots) {
            bonusRoot.addChild(clonedRoot);
        }
        definition.addCubes(clonedElements);
        return bonusRoot;
    }

    private static RenderedCube cloneStaticCPMGeometry(RenderedCube source, List<RenderedCube> clonedElements) {
        Cube sourceCube = source.getCube();
        if (sourceCube == null) {
            return null;
        }

        Cube cube = copyCPMCube(sourceCube);
        RenderedCube clone = new RenderedCube(cube);
        clone.renderObject = null;
        clone.updateObject = true;
        clone.display = source.display;
        clone.color = source.color;
        clone.glow = source.glow;
        clone.recolor = source.recolor;
        clone.singleTex = source.singleTex;
        clone.faceUVs = source.faceUVs;
        clone.itemRenderer = source.itemRenderer;
        clone.extrude = source.extrude;
        clonedElements.add(clone);

        if (source.children != null) {
            for (RenderedCube sourceChild : source.children) {
                RenderedCube clonedChild = cloneStaticCPMGeometry(sourceChild, clonedElements);
                if (clonedChild != null) {
                    clone.addChild(clonedChild);
                }
            }
        }
        return clone;
    }

    private static Cube copyCPMCube(Cube source) {
        Cube copy = new Cube();
        copy.offset = copyVector(source.offset);
        copy.rotation = copyVector(source.rotation);
        copy.pos = copyVector(source.pos);
        copy.size = copyVector(source.size);
        copy.scale = copyVector(source.scale);
        copy.meshScale = copyVector(source.meshScale);
        copy.parentId = source.parentId;
        copy.id = CHOU_SHIYOKEN_CUBE_IDS.getAndIncrement();
        copy.rgb = source.rgb;
        copy.u = source.u;
        copy.v = source.v;
        copy.texSize = source.texSize;
        copy.mcScale = source.mcScale;
        copy.hidden = source.hidden;
        return copy;
    }

    private static Vec3f copyVector(Vec3f value) {
        return value == null ? null : new Vec3f(value);
    }

    private static void setChouShiyokenArmPivot(RootModelElement root, Vector3f renderUnits) {
        Vec3f modelPixels = new Vec3f(renderUnits.x * 16.0F, renderUnits.y * 16.0F, renderUnits.z * 16.0F);
        root.defPos = new Vec3f(modelPixels);
        root.posN = new Vec3f(modelPixels);
        root.pos = new Vec3f();
        root.rotation = new Rotation(0.0F, 0.0F, 0.0F, false);
        root.rotN = new Rotation(0.0F, 0.0F, 0.0F, false);
        root.defRot = new Rotation(0.0F, 0.0F, 0.0F, false);
    }

    private static Vector3f getChouShiyokenArmPivot(BakedGeoModel dmzModel, String boneName) {
        GeoBone torso = dmzModel.getBone("body")
                .orElseGet(() -> dmzModel.getBone("waist").orElse(null));
        GeoBone arm = dmzModel.getBone(boneName).orElse(null);
        if (torso == null || arm == null) {
            return null;
        }

        Matrix4f torsoPose = getDMZInitialBonePose(torso);
        Matrix4f armPose = getDMZInitialBonePose(arm);
        if (torsoPose == null || armPose == null) {
            return null;
        }
        float determinant = torsoPose.determinant();
        if (!Float.isFinite(determinant) || Math.abs(determinant) < 1.0E-6F) {
            return null;
        }
        return new Matrix4f(torsoPose).invert().mul(armPose).getTranslation(new Vector3f());
    }

    private static Matrix4f getDMZInitialBonePose(GeoBone bone) {
        Deque<GeoBone> bonePath = new ArrayDeque<>();
        for (GeoBone current = bone; current != null; current = current.getParent()) {
            bonePath.push(current);
        }

        PoseStack poseStack = new PoseStack();
        Deque<GeoBoneTransform> originalTransforms = new ArrayDeque<>();
        try {
            while (!bonePath.isEmpty()) {
                GeoBone current = bonePath.pop();
                BoneSnapshot snapshot = current.getInitialSnapshot();
                if (snapshot == null) {
                    return null;
                }

                originalTransforms.push(captureGeoBone(current));
                current.setPosX(snapshot.getOffsetX());
                current.setPosY(snapshot.getOffsetY());
                current.setPosZ(snapshot.getOffsetZ());
                current.setRotX(snapshot.getRotX());
                current.setRotY(snapshot.getRotY());
                current.setRotZ(snapshot.getRotZ());
                current.setScaleX(snapshot.getScaleX());
                current.setScaleY(snapshot.getScaleY());
                current.setScaleZ(snapshot.getScaleZ());
                RenderUtils.prepMatrixForBone(poseStack, current);
            }
            return new Matrix4f(poseStack.last().pose());
        } finally {
            while (!originalTransforms.isEmpty()) {
                restoreGeoBone(originalTransforms.pop());
            }
        }
    }

    private static GeoBoneTransform captureGeoBone(GeoBone bone) {
        return new GeoBoneTransform(
                bone,
                bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                bone.getRotX(), bone.getRotY(), bone.getRotZ(),
                bone.getScaleX(), bone.getScaleY(), bone.getScaleZ(),
                bone.hasPositionChanged(), bone.hasRotationChanged(), bone.hasScaleChanged()
        );
    }

    private static void restoreGeoBone(GeoBoneTransform transform) {
        GeoBone bone = transform.bone();
        bone.setPosX(transform.posX());
        bone.setPosY(transform.posY());
        bone.setPosZ(transform.posZ());
        bone.setRotX(transform.rotX());
        bone.setRotY(transform.rotY());
        bone.setRotZ(transform.rotZ());
        bone.setScaleX(transform.scaleX());
        bone.setScaleY(transform.scaleY());
        bone.setScaleZ(transform.scaleZ());
        bone.resetStateChanges();
        if (transform.positionChanged()) {
            bone.markPositionAsChanged();
        }
        if (transform.rotationChanged()) {
            bone.markRotationAsChanged();
        }
        if (transform.scaleChanged()) {
            bone.markScaleAsChanged();
        }
    }

    private static boolean isHumanChouShiyoken(AbstractClientPlayer player) {
        return player.getCapability(StatsCapability.INSTANCE)
                .map(data -> "human".equalsIgnoreCase(data.getCharacter().getRaceName()) &&
                        "chou_shiyoken".equalsIgnoreCase(data.getCharacter().getActiveForm()))
                .orElse(false);
    }

    private static Matrix4f getDMZBonePose(GeoBone bone) {
        Deque<GeoBone> bonePath = new ArrayDeque<>();
        for (GeoBone current = bone; current != null; current = current.getParent()) {
            bonePath.push(current);
        }

        PoseStack poseStack = new PoseStack();
        while (!bonePath.isEmpty()) {
            RenderUtils.prepMatrixForBone(poseStack, bonePath.pop());
        }
        return new Matrix4f(poseStack.last().pose());
    }


    public static void applyDMZAnimationsToPlayerModel(PlayerModel<AbstractClientPlayer> playerModel) {
        BakedGeoModel dmzModel = ACTIVE_DMZ_MODEL.get();
        AbstractClientPlayer player = ACTIVE_PLAYER.get();
        if (dmzModel != null && player != null) {
            VanillaModelSync.sync(dmzModel, playerModel, player);
        }
    }

    private static boolean hasRenderableCPMModel(AbstractClientPlayer player) {
        if (player == null || !(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor clientAccessor)) {
            return false;
        }

        var manager = clientAccessor.dmzcpm$getManager();
        if (manager == null) {
            return false;
        }

        var cpmPlayer = manager.loadPlayerProfile(
                player.getGameProfile(), player, ModelDefinitionLoader.PLAYER_UNIQUE
        );
        return cpmPlayer != null
                && cpmPlayer.isModel
                && player.getUUID().equals(cpmPlayer.getUUID())
                && cpmPlayer.getModelDefinition() != null;
    }

    /**
     * Syncs DMZ's animated GeckoLib bone transforms onto the vanilla PlayerModel
     * and delegates rendering to PlayerRenderer so CPM renders its custom limbs
     * driven by DMZ's animations.
     */
    public static boolean renderAnimatedCPMBody(
            AbstractClientPlayer player,
            BakedGeoModel dmzAnimatedModel,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        boolean noDMZModel = dmzAnimatedModel == null;
        boolean noCPMClient = CustomPlayerModelsClient.INSTANCE == null;
        boolean alreadyRenderingCPM = CPM_RENDER_ACTIVE.get();
        if (noDMZModel || noCPMClient || alreadyRenderingCPM) {
            return false;
        }

        EntityRenderer<? super AbstractClientPlayer> rawRenderer =
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        if (!(rawRenderer instanceof PlayerRenderer vanillaRenderer)) {
            return false;
        }
        if (!hasRenderableCPMModel(player)) {
            return false;
        }

        CPM_HEAD_TRANSFORM.remove();
        CPM_RENDER_BASE.remove();
        CPM_RENDER_ACTIVE.set(true);
        ACTIVE_PLAYER.set(player);
        ACTIVE_DMZ_MODEL.set(dmzAnimatedModel);
        try {
            ensureCuriosLayer(vanillaRenderer);

            poseStack.pushPose();
            try {
                applyDMZRootTransform(dmzAnimatedModel, poseStack);

                CPM_RENDER_BASE.set(new Matrix4f(poseStack.last().pose()));
                vanillaRenderer.render(player, player.getYRot(), partialTick, poseStack, bufferSource, packedLight);
            } finally {
                poseStack.popPose();
                CPM_RENDER_BASE.remove();
            }

            return true;
        } finally {
            ACTIVE_DMZ_MODEL.remove();
            ACTIVE_PLAYER.remove();
            CPM_RENDER_BASE.remove();
            CPM_RENDER_ACTIVE.remove();
        }
    }

    private static void applyDMZRootTransform(BakedGeoModel dmzModel, PoseStack poseStack) {
        dmzModel.getBone("root").ifPresent(root -> RenderUtils.prepMatrixForBone(poseStack, root));
    }

    private static void ensureCuriosLayer(PlayerRenderer renderer) {
        if (!(renderer instanceof PlayerRendererLayersAccessor accessor)) {
            return;
        }
        boolean hasCuriosLayer = accessor.dmzcpm$getLayers().stream()
                .anyMatch(CuriosLayer.class::isInstance);
        if (!hasCuriosLayer) {
            renderer.addLayer(new CuriosLayer<>(renderer));
        }
    }

    public static boolean isLocalPlayerFirstPerson(AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getInstance();
        return player != null && player == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
    }

    public static boolean isActivePlayerFirstPerson() {
        return isLocalPlayerFirstPerson(ACTIVE_PLAYER.get());
    }

    private record GeoBoneTransform(
            GeoBone bone,
            float posX,
            float posY,
            float posZ,
            float rotX,
            float rotY,
            float rotZ,
            float scaleX,
            float scaleY,
            float scaleZ,
            boolean positionChanged,
            boolean rotationChanged,
            boolean scaleChanged
    ) {
    }


    private record CPMHeadTransform(
            Matrix3f orientation,
            Matrix3f normal,
            Matrix4f headPose,
            Matrix4f bodyPose,
            Matrix4f bodyTransform,
            Matrix4f rightArmPose,
            Matrix4f leftArmPose,
            Matrix4f rightLegPose,
            Matrix4f leftLegPose,
            float x,
            float y,
            float z,
            float bodyHeight,
            boolean bodyHeightMeasured,
            float headHeight,
            boolean headHeightMeasured
    ) {
    }

    private record ModelHeight(float renderUnits, boolean measured) {
    }

    private static final class DMZAccessoryAnchors {
        private Matrix4f head;
        private Matrix4f waist;
        private Matrix4f body;
        private Matrix4f rightArm;
        private Matrix4f leftArm;
        private Matrix4f rightLeg;
        private Matrix4f leftLeg;
    }

}