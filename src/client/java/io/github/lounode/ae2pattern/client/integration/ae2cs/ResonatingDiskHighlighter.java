package io.github.lounode.ae2pattern.client.integration.ae2cs;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import org.joml.Matrix4f;

import io.github.lounode.ae2cs.common.init.client.AECSRenderTypes;
import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns;
import io.github.lounode.ae2pattern.integration.ae2cs.ResonatingPatterns.DisplayTarget;

/**
 * 手持谐振样板磁盘时，画出盘内谐振配方已绑定的目标面。
 *
 * <p>视觉口径与 AECS 的 {@code ResonatingPatternTargetHighlighter} 一致：整面半透明填充，选中输入的目标面用亮绿，
 * 其余绑定目标面用暗蓝。AECS 的高亮器只认单张谐振样板，磁盘需要在客户端补上这一层显示。</p>
 */
public final class ResonatingDiskHighlighter {

    private static final int SELECTED_RED = 0;
    private static final int SELECTED_GREEN = 255;
    private static final int SELECTED_BLUE = 0;
    private static final int UNSELECTED_RED = 0;
    private static final int UNSELECTED_GREEN = 80;
    private static final int UNSELECTED_BLUE = 255;
    private static final float EPSILON = 0.002f;

    private ResonatingDiskHighlighter() {
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        List<DisplayTarget> targets = heldTargets(player);
        if (targets.isEmpty()) {
            return;
        }
        var renderType = AECSRenderTypes.RESONATING_MARK_FACE;
        if (renderType == null) {
            return;
        }
        Level level = player.level();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        for (var display : targets) {
            var target = display.target();
            if (!level.dimension().equals(target.pos().dimension())) {
                continue;
            }
            BlockPos pos = target.pos().pos();
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            if (display.selected()) {
                drawFaceQuad(poseStack, consumer, target.face(), SELECTED_RED, SELECTED_GREEN, SELECTED_BLUE);
            } else {
                drawFaceQuad(poseStack, consumer, target.face(), UNSELECTED_RED, UNSELECTED_GREEN, UNSELECTED_BLUE);
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(renderType);
    }

    private static List<DisplayTarget> heldTargets(LocalPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        var targets = ResonatingPatterns.boundTargets(mainHand);
        if (!targets.isEmpty()) {
            return targets;
        }
        return ResonatingPatterns.boundTargets(player.getOffhandItem());
    }

    private static void drawFaceQuad(PoseStack poseStack, VertexConsumer consumer, Direction face,
            int red, int green, int blue) {
        float x0 = 0;
        float x1 = 1;
        float y0 = 0;
        float y1 = 1;
        float z0 = 0;
        float z1 = 1;
        Matrix4f pose = poseStack.last().pose();
        switch (face) {
            case NORTH -> addQuad(consumer, pose,
                    x0, y0, z0 - EPSILON,
                    x1, y0, z0 - EPSILON,
                    x1, y1, z0 - EPSILON,
                    x0, y1, z0 - EPSILON,
                    red, green, blue);
            case SOUTH -> addQuad(consumer, pose,
                    x1, y0, z1 + EPSILON,
                    x0, y0, z1 + EPSILON,
                    x0, y1, z1 + EPSILON,
                    x1, y1, z1 + EPSILON,
                    red, green, blue);
            case WEST -> addQuad(consumer, pose,
                    x0 - EPSILON, y0, z1,
                    x0 - EPSILON, y0, z0,
                    x0 - EPSILON, y1, z0,
                    x0 - EPSILON, y1, z1,
                    red, green, blue);
            case EAST -> addQuad(consumer, pose,
                    x1 + EPSILON, y0, z0,
                    x1 + EPSILON, y0, z1,
                    x1 + EPSILON, y1, z1,
                    x1 + EPSILON, y1, z0,
                    red, green, blue);
            case DOWN -> addQuad(consumer, pose,
                    x0, y0 - EPSILON, z0,
                    x1, y0 - EPSILON, z0,
                    x1, y0 - EPSILON, z1,
                    x0, y0 - EPSILON, z1,
                    red, green, blue);
            case UP -> addQuad(consumer, pose,
                    x0, y1 + EPSILON, z1,
                    x1, y1 + EPSILON, z1,
                    x1, y1 + EPSILON, z0,
                    x0, y1 + EPSILON, z0,
                    red, green, blue);
            default -> {
            }
        }
    }

    private static void addQuad(VertexConsumer consumer, Matrix4f pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int red, int green, int blue) {
        int color = FastColor.ARGB32.color(90, red, green, blue);
        consumer.addVertex(pose, x0, y0, z0).setColor(color);
        consumer.addVertex(pose, x1, y1, z1).setColor(color);
        consumer.addVertex(pose, x2, y2, z2).setColor(color);
        consumer.addVertex(pose, x3, y3, z3).setColor(color);
    }
}
