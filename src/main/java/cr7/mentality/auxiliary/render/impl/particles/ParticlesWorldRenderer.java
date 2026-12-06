package cr7.mentality.auxiliary.render.impl.particles;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.BlendFactor;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import cr7.mentality.auxiliary.render.util.Render3DUtil;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

import static cr7.mentality.IMinecraft.mc;

public final class ParticlesWorldRenderer {
    public static final Identifier BLOOM_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/bloom/bloom.png");
    private static final int UNIFORM_SIZE = new Std140SizeCalculator().putVec4().get();

    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
            .withSampler("BloomSampler")
            .withUniform("WorldParticleUniforms", UniformType.UNIFORM_BUFFER)
            .build();

    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/world/particles_world"))
            .withVertexShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(LAYOUT)
            .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE)))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline THROUGH_WALLS_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/world/particles_world_through_walls"))
            .withVertexShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(LAYOUT)
            .withColorTargetState(new ColorTargetState(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE)))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline ALPHA_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/world/particles_world_alpha"))
            .withVertexShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final RenderPipeline ALPHA_THROUGH_WALLS_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/world/particles_world_alpha_through_walls"))
            .withVertexShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("mentality", "core/particles_world"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public record Sprite(Vec3 position, float halfSize, int color) {
    }

    private GpuBuffer uniformBuffer;

    public void render(List<Sprite> sprites, float brightness) {
        render(sprites, brightness, false, true);
    }

    public void render(List<Sprite> sprites, float brightness, boolean throughWalls) {
        render(sprites, brightness, throughWalls, true);
    }

    public void render(List<Sprite> sprites, float brightness, boolean throughWalls, boolean additive) {
        if (sprites.isEmpty() || mc.level == null || mc.gameRenderer == null) {
            return;
        }

        var target = mc.gameRenderer.mainRenderTarget();
        GpuTextureView colorView = target != null ? target.getColorTextureView() : null;
        if (colorView == null) {
            return;
        }

        AbstractTexture bloom = mc.getTextureManager().getTexture(BLOOM_TEXTURE);
        GpuTextureView bloomView = bloom != null ? bloom.getTextureView() : null;
        if (bloomView == null) {
            return;
        }

        MeshData meshData = buildMesh(mc, sprites);
        if (meshData == null) {
            return;
        }

        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int byteSize = vertexData.remaining();
            GpuBuffer vertexBuffer = device.createBuffer(
                    () -> "mentality World Particles Vertices",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    byteSize
            );
            device.createCommandEncoder().writeToBuffer(vertexBuffer.slice(), vertexData);
            GpuBuffer uniformBuffer = uploadUniform(brightness);

            GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            GpuTextureView depthView = target.getDepthTextureView();
            if (depthView == null) {
                vertexBuffer.close();
                return;
            }
            RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality World Particles Pass", colorView, Optional.empty(), depthView, OptionalDouble.empty());
            try {
                RenderPipeline pipeline = additive
                        ? (throughWalls ? THROUGH_WALLS_PIPELINE : PIPELINE)
                        : (throughWalls ? ALPHA_THROUGH_WALLS_PIPELINE : ALPHA_PIPELINE);
                pass.setPipeline(pipeline);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setUniform("WorldParticleUniforms", uniformBuffer);
                pass.bindTexture("BloomSampler", bloomView, sampler);
                pass.setVertexBuffer(0, vertexBuffer.slice(0, byteSize));
                pass.draw(sprites.size() * 6, 1, 0, 0);
            } finally {
                pass.close();
            }
            vertexBuffer.close();
        } finally {
            meshData.close();
        }
    }

    private GpuBuffer uploadUniform(float brightness) {
        var device = RenderSystem.getDevice();
        if (this.uniformBuffer == null) {
            this.uniformBuffer = device.createBuffer(
                    () -> "mentality World Particles UBO",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                    UNIFORM_SIZE
            );
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var data = Std140Builder.onStack(stack, UNIFORM_SIZE)
                    .putVec4(brightness, 0.0F, 0.0F, 0.0F)
                    .get();
            device.createCommandEncoder().writeToBuffer(this.uniformBuffer.slice(), data);
        }
        return this.uniformBuffer;
    }

    public void release() {
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
            this.uniformBuffer = null;
        }
    }

    private MeshData buildMesh(Minecraft mc, List<Sprite> sprites) {
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cameraPos = camera.position();
        Matrix4f pose = Render3DUtil.cameraViewPose(camera);

        BufferBuilder builder = new BufferBuilder(
                ByteBufferBuilder.exactlySized(sprites.size() * 6 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize()),
                PrimitiveTopology.TRIANGLES,
                DefaultVertexFormat.POSITION_TEX_COLOR
        );
        for (Sprite sprite : sprites) {
            Vector4f center = Render3DUtil.toViewSpace(sprite.position(), cameraPos, pose);
            float half = sprite.halfSize();
            int color = sprite.color();

            addVertex(builder, center, -half, -half, 0.0F, 0.0F, color);
            addVertex(builder, center, -half, half, 0.0F, 1.0F, color);
            addVertex(builder, center, half, half, 1.0F, 1.0F, color);
            addVertex(builder, center, -half, -half, 0.0F, 0.0F, color);
            addVertex(builder, center, half, half, 1.0F, 1.0F, color);
            addVertex(builder, center, half, -half, 1.0F, 0.0F, color);
        }
        return builder.build();
    }

    private void addVertex(BufferBuilder builder, Vector4f center, float dx, float dy, float u, float v, int color) {
        builder.addVertex(center.x + dx, center.y + dy, center.z)
                .setUv(u, v)
                .setColor(color);
    }
}