package cr7.mentality.auxiliary.render.pipline;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.platform.PolygonMode;
import com.mojang.blaze3d.shaders.UniformType;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

public final class PipelineBuilder {
    public static final com.mojang.blaze3d.vertex.VertexFormat field1 = com.mojang.blaze3d.vertex.VertexFormat.builder(0).build();
    public static final Snippet field2 = RenderPipeline.builder(new Snippet[0]).withBindGroupLayout(BindGroupLayouts.MATRICES_PROJECTION).buildSnippet();
    public final Builder field3;
    public final com.mojang.blaze3d.pipeline.BindGroupLayout.Builder field4 = BindGroupLayout.builder();
    public final Set<String> field5 = new HashSet<>();
    public boolean field6;
    public CompareOp field7 = CompareOp.GREATER_THAN_OR_EQUAL;
    public boolean field8 = true;
    public boolean field9;
    public float field10;
    public float field11;
    public Optional<BlendFunction> field12 = Optional.empty();
    public int field13 = 15;
    public boolean field14;
    public GpuFormat field15 = GpuFormat.RGBA8_UNORM;

    public PipelineBuilder method1(GpuFormat gpuFormat) {
        this.field15 = gpuFormat;
        this.field14 = true;
        return this;
    }

    public PipelineBuilder method2(PolygonMode polygonMode) {
        this.field3.withPolygonMode(polygonMode);
        return this;
    }

    public PipelineBuilder(Snippet... snippets) {
        this.field3 = RenderPipeline.builder(snippets);

        for (Snippet snippet : snippets) {
            snippet.bindGroupLayouts().ifPresent(list -> list.forEach(bindGroupLayout -> {
                this.field5.addAll(bindGroupLayout.getSamplers());
                bindGroupLayout.getUniforms().forEach(uniformDescription -> this.field5.add(uniformDescription.name()));
            }));
            snippet.depthStencilState().ifPresent(depthStencilState -> {
                this.field7 = depthStencilState.depthTest();
                this.field8 = depthStencilState.writeDepth();
                this.field10 = depthStencilState.depthBiasScaleFactor();
                this.field11 = depthStencilState.depthBiasConstant();
            });
            if (snippet.colorTargetStates() != null && snippet.activeColorTargetStateCount() > 0 && snippet.colorTargetStates()[0] != null) {
                this.field15 = snippet.colorTargetStates()[0].format();
                this.field12 = snippet.colorTargetStates()[0].blendFunction();
                this.field13 = snippet.colorTargetStates()[0].writeMask();
            }
        }
    }

    public static PipelineBuilder method5(Snippet... snippets) {
        return new PipelineBuilder(snippets);
    }

    public PipelineBuilder method6(CompareOp compareOp) {
        this.field7 = compareOp;
        this.field9 = true;
        return this;
    }

    public PipelineBuilder method7(boolean flag2, boolean flag) {
        this.field13 = (flag2 ? 7 : 0) | (flag ? 8 : 0);
        this.field14 = true;
        return this;
    }

    public PipelineBuilder method8(float floatValue2, float floatValue) {
        this.field10 = floatValue2;
        this.field11 = floatValue;
        this.field9 = true;
        return this;
    }

    public RenderPipeline method9() {
        this.method11();
        return this.field3.build();
    }

    public PipelineBuilder method10(String text, float floatValue) {
        this.field3.withShaderDefine(text, floatValue);
        return this;
    }

    public void method11() {
        if (this.field6) {
            this.field3.withBindGroupLayout(this.field4.build());
            this.field6 = false;
        }

        if (this.field9) {
            this.field3
                    .withDepthStencilState(
                            this.field7 == CompareOp.ALWAYS_PASS
                                    ? Optional.empty()
                                    : Optional.of(new DepthStencilState(this.field7, this.field8, this.field10, this.field11))
                    );
        }

        if (this.field14) {
            this.field3.withColorTargetState(new ColorTargetState(this.field12, this.field15, this.field13));
        }
    }

    public PipelineBuilder method12(boolean flag) {
        this.field3.withCull(flag);
        return this;
    }

    public PipelineBuilder method13(String text) {
        this.field3.withLocation(text);
        return this;
    }

    public PipelineBuilder method14() {
        this.field12 = Optional.empty();
        this.field14 = true;
        return this;
    }

    public Snippet method15() {
        this.method11();
        return this.field3.buildSnippet();
    }

    public PipelineBuilder method16(String text, UniformType uniformType) {
        if (this.field5.add(text)) {
            this.field4.withUniform(text, uniformType);
            this.field6 = true;
        }

        return this;
    }

    public PipelineBuilder method17(String text) {
        this.field3.withFragmentShader(text);
        return this;
    }

    public PipelineBuilder method19(BlendFunction blendFunction) {
        this.field12 = Optional.of(blendFunction);
        this.field14 = true;
        return this;
    }

    public PipelineBuilder method20(String text, int value) {
        this.field3.withShaderDefine(text, value);
        return this;
    }

    public PipelineBuilder method21(Identifier identifier) {
        this.field3.withVertexShader(identifier);
        return this;
    }

    public PipelineBuilder method23(String text) {
        this.field3.withShaderDefine(text);
        return this;
    }

    public PipelineBuilder method24(boolean flag) {
        this.field8 = flag;
        this.field9 = true;
        return this;
    }

    public PipelineBuilder method25(String text) {
        this.field3.withVertexShader(text);
        return this;
    }

    public PipelineBuilder method26(com.mojang.blaze3d.vertex.VertexFormat vertexFormat, PrimitiveTopology primitiveTopology) {
        if (vertexFormat.getVertexSize() != 0) {
            this.field3.withVertexBinding(0, vertexFormat);
        }

        this.field3.withPrimitiveTopology(primitiveTopology);
        return this;
    }

    public PipelineBuilder method27(Identifier identifier) {
        this.field3.withFragmentShader(identifier);
        return this;
    }

    public PipelineBuilder method28(String text) {
        if (this.field5.add(text)) {
            this.field4.withSampler(text);
            this.field6 = true;
        }

        return this;
    }

    public PipelineBuilder method29(Identifier identifier) {
        this.field3.withLocation(identifier);
        return this;
    }
}
