package cr7.mentality.auxiliary.render.world.module.hitmodels;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

import cr7.mentality.IMinecraft;
import cr7.mentality.auxiliary.render.VertexConsumers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class ModelRenderer implements IMinecraft {
    public static final int MAX_VERTICES = 262144;
    public static final int VERTEX_STRIDE = 24;
    public static final int BUFFER_SIZE = 6291456;
    public static final Identifier GLOW_SHADER = Identifier.fromNamespaceAndPath("mentality", "core/model_ghost_glow");
    public static final Identifier FLAT_SHADER = Identifier.fromNamespaceAndPath("mentality", "core/model_ghost_flat");
    public static final Identifier SOUL_SHADER = Identifier.fromNamespaceAndPath("mentality", "core/model_ghost_soul");
    public static final Vector4f COLOR_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    public static final Vector4f GLOW_MODULATOR = new Vector4f(1.0F, 1.0F, 1.0F, 1.0F);
    public static final Vector3f MODEL_OFFSET = new Vector3f();
    public static final Matrix4f TEXTURE_MATRIX = new Matrix4f();
    public static final RenderPipeline GHOST_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(true)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline PET_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/custom_pet_mesh"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_PIPELINE_NO_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_no_depth"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader("core/position_tex_color")
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(Optional.empty())
                    .withCull(true)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_SOUL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_soul"))
                    .withVertexShader(SOUL_SHADER)
                    .withFragmentShader(SOUL_SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(true)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_GLOW_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_glow"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader(GLOW_SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_GLOW_PIPELINE_NO_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_glow_no_depth"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader(GLOW_SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                    .withDepthStencilState(Optional.empty())
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_FLAT_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_flat"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader(FLAT_SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                    .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GHOST_FLAT_PIPELINE_NO_DEPTH = RenderPipelines.register(
            RenderPipeline.builder(new Snippet[0])
                    .withLocation(Identifier.fromNamespaceAndPath("mentality", "pipeline/model_ghost_flat_no_depth"))
                    .withVertexShader("core/position_tex_color")
                    .withFragmentShader(FLAT_SHADER)
                    .withBindGroupLayout(
                            BindGroupLayout.builder()
                                    .withSampler("Sampler0")
                                    .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                                    .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                                    .build()
                    )
                    .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
                    .withDepthStencilState(Optional.empty())
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static GpuBuffer vertexBuffer;
    public static ByteBuffer staging;
    public static BufferBuilder builder;
    public static int vertexCount;
    public static final VertexConsumer CONSUMER = new VertexConsumers();

    public static void begin() {
        if (staging == null) {
            staging = MemoryUtil.memAlloc(6291456);
        }

        staging.clear();
        vertexCount = 0;
    }
    public static void flush(Identifier texture, float glowStrength, boolean throughWalls) {
        flushInternal(texture, glowStrength, throughWalls, false, 0.0F, false);
    }

    public static void flushInternal(Identifier texture, float glowStrength, boolean throughWalls, boolean soul, float timeSeconds, boolean pet) {
        if (vertexCount != 0) {
            RenderTarget target = mc.gameRenderer.mainRenderTarget();
            if (target == null) {
                staging.clear();
                vertexCount = 0;
            } else {
                AbstractTexture skin = mc.getTextureManager().getTexture(texture);
                staging.flip();
                if (vertexBuffer == null || vertexBuffer.isClosed()) {
                    vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "model ghost vertices", 40, 6291456L);
                }

                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(vertexBuffer.slice(0L, staging.remaining()), staging);
                int indexCount = vertexCount / 4 * 6;
                AutoStorageIndexBuffer sequentialIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
                GpuBuffer indexBuffer = sequentialIndices.getBuffer(indexCount);
                if (soul) {
                    Vec3 camera = mc.gameRenderer.mainCamera().position();
                    COLOR_MODULATOR.set(timeSeconds, (float)camera.x, (float)camera.y, (float)camera.z);
                } else {
                    COLOR_MODULATOR.set(1.0F, 1.0F, 1.0F, 1.0F);
                }

                GpuBufferSlice bodyTransforms = RenderSystem.getDynamicUniforms()
                        .writeTransform(new Matrix4f(RenderSystem.getModelViewStack()), new Vector4f(COLOR_MODULATOR), MODEL_OFFSET, TEXTURE_MATRIX);
                RenderPass renderPass = RenderSystem.getDevice()
                        .createCommandEncoder()
                        .createRenderPass(
                                () -> "mentality/model_ghost", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty()
                        );

                try {
                    renderPass.setPipeline(pet ? PET_PIPELINE : (soul ? GHOST_SOUL_PIPELINE : (throughWalls ? GHOST_PIPELINE_NO_DEPTH : GHOST_PIPELINE)));
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", bodyTransforms);
                    renderPass.bindTexture("Sampler0", skin.getTextureView(), skin.getSampler());
                    renderPass.setVertexBuffer(0, vertexBuffer.slice());
                    renderPass.setIndexBuffer(indexBuffer, sequentialIndices.type());
                    renderPass.drawIndexed(indexCount, 1, 0, 0, 0);
                } catch (Throwable var21) {
                    if (renderPass != null) {
                        try {
                            renderPass.close();
                        } catch (Throwable var19) {
                            var21.addSuppressed(var19);
                        }
                    }

                    throw var21;
                }

                if (renderPass != null) {
                    renderPass.close();
                }

                if (glowStrength > 0.001F) {
                    float strength = Math.min(glowStrength, 1.5F);
                    GLOW_MODULATOR.set(strength, strength, strength, strength);
                    GpuBufferSlice glowTransforms = RenderSystem.getDynamicUniforms()
                            .writeTransform(new Matrix4f(RenderSystem.getModelViewStack()), new Vector4f(GLOW_MODULATOR), MODEL_OFFSET, TEXTURE_MATRIX);
                    RenderPass renderPassx = RenderSystem.getDevice()
                            .createCommandEncoder()
                            .createRenderPass(
                                    () -> "mentality/model_ghost_glow", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty()
                            );

                    try {
                        renderPassx.setPipeline(throughWalls ? GHOST_GLOW_PIPELINE_NO_DEPTH : GHOST_GLOW_PIPELINE);
                        RenderSystem.bindDefaultUniforms(renderPassx);
                        renderPassx.setUniform("DynamicTransforms", glowTransforms);
                        renderPassx.bindTexture("Sampler0", skin.getTextureView(), skin.getSampler());
                        renderPassx.setVertexBuffer(0, vertexBuffer.slice());
                        renderPassx.setIndexBuffer(indexBuffer, sequentialIndices.type());
                        renderPassx.drawIndexed(indexCount, 1, 0, 0, 0);
                    } catch (Throwable var20) {
                        if (renderPassx != null) {
                            try {
                                renderPassx.close();
                            } catch (Throwable var18) {
                                var20.addSuppressed(var18);
                            }
                        }

                        throw var20;
                    }

                    if (renderPassx != null) {
                        renderPassx.close();
                    }
                }

                staging.clear();
                vertexCount = 0;
            }
        }
    }

    public static void flushFlat(Identifier texture, float strength, boolean throughWalls) {
        if (vertexCount != 0) {
            RenderTarget target = mc.gameRenderer.mainRenderTarget();
            if (target == null) {
                staging.clear();
                vertexCount = 0;
            } else {
                AbstractTexture skin = mc.getTextureManager().getTexture(texture);
                staging.flip();
                if (vertexBuffer == null || vertexBuffer.isClosed()) {
                    vertexBuffer = RenderSystem.getDevice().createBuffer(() -> "model ghost vertices", 40, 6291456L);
                }

                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(vertexBuffer.slice(0L, staging.remaining()), staging);
                int indexCount = vertexCount / 4 * 6;
                AutoStorageIndexBuffer sequentialIndices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
                GpuBuffer indexBuffer = sequentialIndices.getBuffer(indexCount);
                float s = Math.min(strength, 1.5F);
                GLOW_MODULATOR.set(s, s, s, s);
                GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                        .writeTransform(new Matrix4f(RenderSystem.getModelViewStack()), new Vector4f(GLOW_MODULATOR), MODEL_OFFSET, TEXTURE_MATRIX);
                RenderPass renderPass = RenderSystem.getDevice()
                        .createCommandEncoder()
                        .createRenderPass(
                                () -> "mentality/model_ghost_flat", target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty()
                        );

                try {
                    renderPass.setPipeline(throughWalls ? GHOST_FLAT_PIPELINE_NO_DEPTH : GHOST_FLAT_PIPELINE);
                    RenderSystem.bindDefaultUniforms(renderPass);
                    renderPass.setUniform("DynamicTransforms", transforms);
                    renderPass.bindTexture("Sampler0", skin.getTextureView(), skin.getSampler());
                    renderPass.setVertexBuffer(0, vertexBuffer.slice());
                    renderPass.setIndexBuffer(indexBuffer, sequentialIndices.type());
                    renderPass.drawIndexed(indexCount, 1, 0, 0, 0);
                } catch (Throwable var15) {
                    if (renderPass != null) {
                        try {
                            renderPass.close();
                        } catch (Throwable var14) {
                            var15.addSuppressed(var14);
                        }
                    }

                    throw var15;
                }

                if (renderPass != null) {
                    renderPass.close();
                }

                staging.clear();
                vertexCount = 0;
            }
        }
    }



    public static void sealGeometry() {
        ((VertexConsumers)CONSUMER).finish();
    }
}
