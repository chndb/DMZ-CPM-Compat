package com.dmzcpmcompat.dmzcpm;

import com.tom.cpl.math.MatrixStack;
import com.tom.cpl.math.Vec4f;
import com.tom.cpl.render.VertexBuffer;
import com.tom.cpl.render.VBuffers;
import com.tom.cpm.shared.model.RenderedCube;
import com.tom.cpm.shared.model.render.Mesh;
import com.tom.cpm.shared.model.render.ModelRenderManager;
import com.tom.cpm.shared.model.render.RenderMode;
import com.tom.cpm.shared.model.render.VanillaModelPart;
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;
import java.util.List;

public final class CPMInspectorCubeTintRenderer implements ModelRenderManager.RedirectRenderer<ModelPart> {
    private final ModelRenderManager.RedirectRenderer<ModelPart> delegate;

    private record CubeMeshState(RenderedCube cube, Mesh mesh) {
    }

    public CPMInspectorCubeTintRenderer(ModelRenderManager.RedirectRenderer<ModelPart> delegate) {
        this.delegate = delegate;
    }

    @Override
    public ModelPart swapIn() {
        return delegate.swapIn();
    }

    @Override
    public ModelPart swapOut() {
        return delegate.swapOut();
    }

    @Override
    public ModelRenderManager.RedirectHolder<?, ?, ?, ModelPart> getHolder() {
        return delegate.getHolder();
    }

    @Override
    public ModelPart getParent() {
        return delegate.getParent();
    }

    @Override
    public VanillaModelPart getPart() {
        return delegate.getPart();
    }

    @Override
    public void renderParent() {
        delegate.renderParent();
    }

    @Override
    public VBuffers getVBuffers() {
        return delegate.getVBuffers();
    }

    @Override
    public Vec4f getColor() {
        return delegate.getColor();
    }

    @Override
    public void render(RenderedCube cube, MatrixStack matrices, VBuffers buffers,
                       float red, float green, float blue, float alpha,
                       boolean renderAll, boolean renderCustom) {
        List<CubeMeshState> meshStates = new ArrayList<>();
        try {
            if (Client.isCPMRenderActive()) {
                wrapCubeMeshes(cube, meshStates);
            }
            ModelRenderManager.RedirectRenderer.super.render(cube, matrices, buffers,
                    red, green, blue, alpha, renderAll, renderCustom);
        } finally {
            for (int i = meshStates.size() - 1; i >= 0; i--) {
                CubeMeshState state = meshStates.get(i);
                state.cube().renderObject = state.mesh();
            }
        }
    }

    private static void wrapCubeMeshes(RenderedCube cube, List<CubeMeshState> meshStates) {
        Mesh mesh = cube.renderObject;
        if (!cube.updateObject && mesh != null) {
            meshStates.add(new CubeMeshState(cube, mesh));
            cube.renderObject = new InspectorCubeMesh(cube, mesh);
        }
        if (cube.children != null) {
            for (RenderedCube child : cube.children) {
                wrapCubeMeshes(child, meshStates);
            }
        }
    }

    private static final class InspectorCubeMesh implements Mesh {
        private final RenderedCube cube;
        private final Mesh delegate;

        private InspectorCubeMesh(RenderedCube cube, Mesh delegate) {
            this.cube = cube;
            this.delegate = delegate;
        }

        @Override
        public void draw(MatrixStack matrices, VertexBuffer buffer, float red, float green, float blue, float alpha) {
            if (Client.shouldHideCPMCube(cube)) {
                return;
            }
            if (Client.shouldHideCPMInspectorGroupCube(cube)) {
                return;
            }
            if (Client.isCPMInspectorPickPass()) {
                delegate.draw(matrices, buffer, 1.0F, 1.0F, 1.0F,
                        Client.getCPMInspectorPickAlpha(cube));
            } else if (Client.isCPMInspectorCubeHighlighted(cube)) {
                delegate.draw(matrices, buffer,
                        red * 0.35F + 0.65F,
                        green * 0.35F + 0.4F,
                        blue * 0.25F + 0.05F,
                        alpha);
            } else if (Client.isCPMInspectorCubeInCurrentGroup(cube)) {
                delegate.draw(matrices, buffer,
                        red * 0.25F + 0.1F,
                        green * 0.35F + 0.45F,
                        blue * 0.35F + 0.55F,
                        alpha);
            } else {
                delegate.draw(matrices, buffer, red, green, blue, alpha);
            }
        }

        @Override
        public RenderMode getLayer() {
            return delegate.getLayer();
        }

        @Override
        public void free() {
            delegate.free();
        }
    }
}