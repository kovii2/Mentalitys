package cr7.mentality.auxiliary.render.world.module;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import cr7.mentality.auxiliary.render.VertexConsumers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.render.Render3DUtil;
import cr7.mentality.auxiliary.render.pipline.PiplinePost;
import cr7.mentality.auxiliary.render.pipline.Post;
import cr7.mentality.kitty.module.impl.render.Chams;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

import static cr7.mentality.IMinecraft.mc;


public final class ChamsRenderer {
    private static final int TRANSFORM_SIZE = new Std140SizeCalculator().putMat4f().get();
    private static final int STYLE_SIZE = new Std140SizeCalculator().putVec4().putVec4().get();

    private GpuBuffer transformUniforms;
    private GpuBuffer styleUniforms;

    private ByteBufferBuilder byteBufferBuilder;
    private BufferBuilder bufferBuilder;
    private VertexConsumers consumer;
    private boolean hasEntitiesThisFrame = false;

    private GpuBuffer getTransformUniforms() {
        if (this.transformUniforms == null) {
            this.transformUniforms = RenderSystem.getDevice().createBuffer(
                    () -> "Chams Transform UBO",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    TRANSFORM_SIZE
            );
        }
        return this.transformUniforms;
    }

    private GpuBuffer getStyleUniforms() {
        if (this.styleUniforms == null) {
            this.styleUniforms = RenderSystem.getDevice().createBuffer(
                    () -> "Chams Style UBO",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    STYLE_SIZE
            );
        }
        return this.styleUniforms;
    }

    public void captureModel(EntityModel<?> model, PoseStack poseStack) {
        if (model == null || poseStack == null) return;
        if (this.byteBufferBuilder == null) {
            this.byteBufferBuilder = new ByteBufferBuilder(16384);
            this.bufferBuilder = new BufferBuilder(
                    this.byteBufferBuilder,
                    PrimitiveTopology.TRIANGLES,
                    DefaultVertexFormat.POSITION
            );
            this.consumer = new VertexConsumers(this.bufferBuilder);
        }
        model.renderToBuffer(poseStack, this.consumer, 0x00F000F0, OverlayTexture.NO_OVERLAY, -1);
        this.hasEntitiesThisFrame = true;
    }

    public boolean hasEntities() {
        return this.hasEntitiesThisFrame;
    }

    public void render(Chams module, CameraRenderState cameraState) {
        if (this.bufferBuilder == null || cameraState == null || !this.hasEntitiesThisFrame) {
            clearRecording();
            return;
        }

        MeshData meshData = this.bufferBuilder.build();
        if (meshData == null) {
            clearRecording();
            return;
        }

        int vertexCount = meshData.drawState().vertexCount();
        if (vertexCount <= 0) {
            meshData.close();
            clearRecording();
            return;
        }

        RenderTarget target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) {
            meshData.close();
            clearRecording();
            return;
        }

        Matrix4f projection = Render3DUtil.levelProjectionCopy();
        if (projection == null) {
            meshData.close();
            clearRecording();
            return;
        }

        Matrix4f mvp = new Matrix4f(projection).mul(cameraState.viewRotationMatrix);

        writeUniforms(module, mvp, target.width, target.height);

        RenderPipeline pipeline = resolvePipeline(module);

        GpuBuffer vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Chams Vertices",
                GpuBuffer.USAGE_VERTEX,
                meshData.vertexBuffer()
        );
        meshData.close();
        clearRecording();

        RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Entity Chams Pass",
                target.getColorTextureView(),
                Optional.empty(),
                target.getDepthTextureView(),
                OptionalDouble.empty()
        );

        try {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("BlockHighLightTransform", getTransformUniforms());
            pass.setUniform("BlockHighLightStyle", getStyleUniforms());
            pass.setVertexBuffer(0, vertexBuffer.slice());
            pass.draw(vertexCount, 1, 0, 0);
        } finally {
            pass.close();
            vertexBuffer.close();
        }
    }

    private void clearRecording() {
        this.bufferBuilder = null;
        this.consumer = null;
        this.hasEntitiesThisFrame = false;
        if (this.byteBufferBuilder != null) {
            this.byteBufferBuilder.close();
            this.byteBufferBuilder = null;
        }
    }

    private RenderPipeline resolvePipeline(Chams module) {
        boolean through = module.throughWalls.getValue();
        boolean isNebula = module.mode.getValue().equalsIgnoreCase(Chams.MODE_NEBULA);

        if (isNebula) {
            return through ? PiplinePost.CHAMS_NEBULA_THROUGH : PiplinePost.CHAMS_NEBULA;
        } else {
            return through ? PiplinePost.CHAMS_PLASMA_THROUGH : PiplinePost.CHAMS_PLASMA;
        }
    }

    private void writeUniforms(Chams module, Matrix4f mvp, int width, int height) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer transform = Std140Builder.onStack(stack, TRANSFORM_SIZE).putMat4f(mvp).get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(getTransformUniforms().slice(), transform);

            int tint = module.getColor();
            float time = Post.shaderTime() * module.speed.getValue();
            float intensity = module.intensity.getValue();
            float cubeSize = module.cubes.getValue() ? module.cubeSize.getValue() : 0.0F;
            float cubeGap = module.cubeGap.getValue();

            ByteBuffer style = Std140Builder.onStack(stack, STYLE_SIZE)
                    .putVec4(ColorUtil.red(tint) / 255.0F, ColorUtil.green(tint) / 255.0F, ColorUtil.blue(tint) / 255.0F, module.alpha.getValue())
                    .putVec4(cubeSize, cubeGap, time, intensity)
                    .get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(getStyleUniforms().slice(), style);
        }
    }

    public void clear() {
        clearRecording();
    }

    public void release() {
        clearRecording();
        if (this.transformUniforms != null) {
            this.transformUniforms.close();
            this.transformUniforms = null;
        }
        if (this.styleUniforms != null) {
            this.styleUniforms.close();
            this.styleUniforms = null;
        }
    }
}