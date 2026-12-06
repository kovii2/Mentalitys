package cr7.mentality.auxiliary.render.impl;

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.resources.Identifier;

import java.util.Optional;


public class PiplinePost {
    private static final BindGroupLayout PUDDLES_LAYOUT = BindGroupLayout.builder().withSampler("SceneSampler").withSampler("DepthSampler").withUniform("WorldPuddlesUniforms", UniformType.UNIFORM_BUFFER).build();
    public static final RenderPipeline WORLD_PUDDLES = worldPostPipeline("puddles", "mentality:post/world_puddles", PUDDLES_LAYOUT);
    private static final BindGroupLayout HAND_MASK_LAYOUT = BindGroupLayout.builder().withSampler("BeforeTexture").withSampler("AfterTexture").withSampler("BeforeDepth").withSampler("AfterDepth").withUniform("HandMaskUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout SHADER_HANDS_LAYOUT = BindGroupLayout.builder().withSampler("BlurredSampler").withSampler("MaskSampler").withUniform("HandCompositeUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_FILL_LAYOUT = BindGroupLayout.builder().withSampler("MaskSampler").withUniform("HandFillUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_GLASS_LAYOUT = BindGroupLayout.builder().withSampler("SceneSampler").withSampler("MaskSampler").withUniform("HandGlassUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_OUTLINE_LAYOUT = BindGroupLayout.builder().withSampler("MaskSampler").withUniform("HandOutlineUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_HALO_LAYOUT = BindGroupLayout.builder().withSampler("BlurredSampler").withSampler("MaskSampler").withUniform("HandHaloUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_OUTER_GLOW_LAYOUT = BindGroupLayout.builder().withSampler("BloomSampler").withSampler("MaskSampler").withUniform("HandGlowOutline", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_GLOW_OUTLINE_LAYOUT = BindGroupLayout.builder().withSampler("BloomSampler").withSampler("MaskSampler").withSampler("HandSampler").withUniform("HandGlowOutline", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HIT_EFFECT_LAYOUT = BindGroupLayout.builder().withSampler("SceneSampler").withSampler("DepthSampler").withUniform("HitEffectUniforms", UniformType.UNIFORM_BUFFER).build();
    public static final RenderPipeline WORLD_HIT_EFFECT = worldPostPipeline("hit_effect", "mentality:post/hit_effect", HIT_EFFECT_LAYOUT);
    private static final BindGroupLayout HAND_TRAIL_LAYOUT = BindGroupLayout.builder().withSampler("PrevSampler").withSampler("InjectSampler").withUniform("HandTrailUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_TRAIL_DISPLACE_LAYOUT = BindGroupLayout.builder().withSampler("TrailSampler").withUniform("TrailDisplace", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_TRAIL_ENERGY_LAYOUT = BindGroupLayout.builder().withSampler("BloomSampler").withUniform("TrailEnergy", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_TRAIL_RIBBON_LAYOUT = BindGroupLayout.builder().withSampler("BloomSampler").withUniform("TrailRibbon", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_TRAIL_BLIT_LAYOUT = BindGroupLayout.builder().withSampler("TrailSampler").withSampler("MaskSampler").build();
    private static final BindGroupLayout HAND_ITEM_COLOR_LAYOUT = BindGroupLayout.builder().withSampler("MaskSampler").build();
    private static final BindGroupLayout HAND_BLUR_LAYOUT = BindGroupLayout.builder().withSampler("CurrentInput").withUniform("HandBlurUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout BLOCK_HIGHLIGHT_LAYOUT = BindGroupLayout.builder().withUniform("BlockHighLightTransform", UniformType.UNIFORM_BUFFER).withUniform("BlockHighLightStyle", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout WORLD_SKY_CLOUDS_LAYOUT = BindGroupLayout.builder().withSampler("DepthSampler").withUniform("WorldSkyUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout WORLD_SKY_LAYOUT = BindGroupLayout.builder().withSampler("DepthSampler").withSampler("CloudSampler").withUniform("WorldSkyUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout HAND_MASK_SMOOTH_LAYOUT = BindGroupLayout.builder().withSampler("RawMask").withUniform("HandMaskUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout SATURATION_LAYOUT = BindGroupLayout.builder().withSampler("SceneSampler").withUniform("SaturationUniforms", UniformType.UNIFORM_BUFFER).build();
    private static final BindGroupLayout MOTION_BLUR_LAYOUT = BindGroupLayout.builder().withSampler("SceneSampler").withSampler("PrevSampler").withUniform("MotionBlurUniforms", UniformType.UNIFORM_BUFFER).build();
    public static final RenderPipeline WORLD_MOTION_BLUR = worldPostPipeline("motion_blur", "mentality:post/world_motion_blur", MOTION_BLUR_LAYOUT);
    private static final BindGroupLayout GLOW_OUTLINE_LAYOUT = BindGroupLayout.builder()
            .withSampler("MaskSampler")
            .withUniform("GlowUniforms", com.mojang.blaze3d.shaders.UniformType.UNIFORM_BUFFER)
            .build();
    public static final RenderPipeline BLOCK_HIGHLIGHT_CORNERS = blockOutlinePipeline("corners", "corners", CompareOp.GREATER_THAN_OR_EQUAL);
    public static final RenderPipeline BLOCK_HIGHLIGHT_CORNERS_THROUGH = blockOutlinePipeline("corners_through", "corners", CompareOp.ALWAYS_PASS);
    public static final RenderPipeline WORLD_GLOW_OUTLINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/glow_outline"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/glow_outline"))
            .withBindGroupLayout(GLOW_OUTLINE_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withDepthStencilState(java.util.Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    private static final BindGroupLayout JUMP_CIRCLES_LAYOUT = BindGroupLayout.builder()
            .withSampler("SceneSampler")
            .withSampler("DepthSampler")
            .withUniform("WorldJumpCircleUniforms", UniformType.UNIFORM_BUFFER)
            .build();
    public static final RenderPipeline WORLD_JUMP_CIRCLES = worldPostPipeline("jump_circles", "mentality:post/jump_circle", JUMP_CIRCLES_LAYOUT);
    public static final GpuFormat MASK_RAW_FORMAT = GpuFormat.RGBA16_FLOAT;
    public static final RenderPipeline CHAMS_PLASMA = chamsPipeline("plasma", "chams/plasma", CompareOp.GREATER_THAN_OR_EQUAL, true);
    public static final RenderPipeline CHAMS_PLASMA_THROUGH = chamsPipeline("plasma_through", "chams/plasma", CompareOp.ALWAYS_PASS, true);
    public static final RenderPipeline CHAMS_PLASMA_BEHIND = chamsPipeline("plasma_behind", "chams/plasma", CompareOp.LESS_THAN, true);

    public static final RenderPipeline CHAMS_NEBULA = chamsPipeline("nebula", "chams/nebula", CompareOp.GREATER_THAN_OR_EQUAL, true);
    public static final RenderPipeline CHAMS_NEBULA_THROUGH = chamsPipeline("nebula_through", "chams/nebula", CompareOp.ALWAYS_PASS, true);
    public static final RenderPipeline CHAMS_NEBULA_BEHIND = chamsPipeline("nebula_behind", "chams/nebula", CompareOp.LESS_THAN, true);

    private static RenderPipeline chamsPipeline(String name, String fragment, CompareOp depthCompare, boolean cull) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/" + name))
                .withVertexShader(Identifier.parse("mentality:world/blocks"))
                .withFragmentShader(Identifier.parse("mentality:world/" + fragment))
                .withBindGroupLayout(BLOCK_HIGHLIGHT_LAYOUT)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(depthCompare, false))
                .withVertexBinding(0, DefaultVertexFormat.POSITION)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(cull)
                .build();
    }
    public static final RenderPipeline HAND_MASK = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_mask"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_mask"))
            .withBindGroupLayout(HAND_MASK_LAYOUT)
            .withColorTargetState(new ColorTargetState(Optional.empty(), MASK_RAW_FORMAT, ColorTargetState.WRITE_ALL))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_MASK_SMOOTH = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_mask_smooth"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_mask_smooth"))
            .withBindGroupLayout(HAND_MASK_SMOOTH_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline HAND_NOISE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_noise"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_noise"))
            .withBindGroupLayout(HAND_FILL_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_HOLOGRAM = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_hologram"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_hologram"))
            .withBindGroupLayout(HAND_FILL_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline SHADER_HANDS = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/shader_hands"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/shader_hands"))
            .withBindGroupLayout(SHADER_HANDS_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_FILL = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_fill"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_fill"))
            .withBindGroupLayout(HAND_FILL_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_PLASMA = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_plasma"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_plasma"))
            .withBindGroupLayout(HAND_FILL_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_GLASS = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_glass"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_glass"))
            .withBindGroupLayout(HAND_GLASS_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_OUTLINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_outline"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_outline"))
            .withBindGroupLayout(HAND_OUTLINE_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_HALO = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_halo"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_halo"))
            .withBindGroupLayout(HAND_HALO_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_OUTER_GLOW = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_outer_glow"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_glow_outer"))
            .withBindGroupLayout(HAND_OUTER_GLOW_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_GLOW_OUTLINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_glow_outline"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_glow_outline"))
            .withBindGroupLayout(HAND_GLOW_OUTLINE_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_ITEM_COLOR = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_item_color"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_item_color"))
            .withBindGroupLayout(HAND_ITEM_COLOR_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_BLUR_DOWN = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_blur_down"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_blur_down"))
            .withBindGroupLayout(HAND_BLUR_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_BLUR_UP = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_blur_up"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_blur_up"))
            .withBindGroupLayout(HAND_BLUR_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail"))
            .withBindGroupLayout(HAND_TRAIL_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL_DISPLACE_ENERGY = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail_displace_energy"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail_displace_energy"))
            .withBindGroupLayout(HAND_TRAIL_DISPLACE_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL_DISPLACE_RIBBON = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail_displace_ribbon"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail_displace_ribbon"))
            .withBindGroupLayout(HAND_TRAIL_DISPLACE_LAYOUT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL_ENERGY = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail_energy"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail_energy"))
            .withBindGroupLayout(HAND_TRAIL_ENERGY_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL_RIBBON = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail_ribbon"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail_ribbon"))
            .withBindGroupLayout(HAND_TRAIL_RIBBON_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final RenderPipeline HAND_TRAIL_BLIT = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/post/hand_trail_blit"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/hands/hand_trail_blit"))
            .withBindGroupLayout(HAND_TRAIL_BLIT_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withDepthStencilState(Optional.<DepthStencilState>empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final GpuFormat SKY_CLOUDS_FORMAT = GpuFormat.RGBA16_FLOAT;
    public static final RenderPipeline WORLD_SKY_STARRY_SKY_SPACE = skyCloudsPipeline("sky_clouds_starry_sky", "mentality:world/sky/clouds_starry_sky");
    public static final RenderPipeline WORLD_SKY_CLOUDS_NEBULA = skyCloudsPipeline("sky_clouds_nebula", "mentality:world/sky/clouds_nebula");
    public static final RenderPipeline WORLD_SKY_CLOUDS_PLASMA = skyCloudsPipeline("sky_clouds_plasma", "mentality:world/sky/clouds_plasma");
    public static final RenderPipeline WORLD_SKY_CLOUDS_CAUSTIC = skyCloudsPipeline("sky_clouds_caustic", "mentality:world/sky/clouds_caustic");
    public static final RenderPipeline WORLD_SKY_CLOUDS_AURORA = skyCloudsPipeline("sky_clouds_aurora", "mentality:world/sky/clouds_aurora");
    public static final RenderPipeline WORLD_SKY_CAUSTIC = worldPostPipeline("sky_caustic", "mentality:world/sky/caustic", WORLD_SKY_LAYOUT);
    public static final RenderPipeline WORLD_SKY_STARRY_SKY = worldPostPipeline("sky_starry_sky", "mentality:world/sky/starry_sky", WORLD_SKY_LAYOUT);
    public static final RenderPipeline WORLD_SKY_NEBULA = worldPostPipeline("sky_nebula", "mentality:world/sky/nebula", WORLD_SKY_LAYOUT);
    public static final RenderPipeline WORLD_SKY_PLASMA = worldPostPipeline("sky_plasma", "mentality:world/sky/plasma", WORLD_SKY_LAYOUT);
    public static final RenderPipeline WORLD_SKY_AURORA = worldPostPipeline("sky_aurora", "mentality:world/sky/aurora", WORLD_SKY_LAYOUT);

    public static final RenderPipeline BLOCK_HIGHLIGHT_DEEP_SPACE = blockOutlinePipeline("deep_space", "deep_space", CompareOp.GREATER_THAN_OR_EQUAL);
    public static final RenderPipeline BLOCK_HIGHLIGHT_DEEP_SPACE_THROUGH = blockOutlinePipeline("deep_space_through", "deep_space", CompareOp.ALWAYS_PASS);

    public static final RenderPipeline WORLD_SATURATION = worldPostPipeline("saturation", "mentality:post/world_saturation", SATURATION_LAYOUT);
    private static final BindGroupLayout VOLUMETRIC_FOG_LAYOUT = BindGroupLayout.builder()
            .withSampler("DepthSampler")
            .withUniform("VolumetricFogUniforms", UniformType.UNIFORM_BUFFER)
            .build();
    private static final BindGroupLayout LIGHTNING_LAYOUT = BindGroupLayout.builder()
            .withSampler("DepthSampler")
            .withUniform("LightningUniforms", UniformType.UNIFORM_BUFFER)
            .build();
    public static final RenderPipeline WORLD_LIGHTNING = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/lightning"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/world_lightning"))
            .withBindGroupLayout(LIGHTNING_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline WORLD_VOLUMETRIC_FOG = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/volumetric_fog"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/world_volumetric_fog"))
            .withBindGroupLayout(VOLUMETRIC_FOG_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    private static final BindGroupLayout WINTER_LAYOUT = BindGroupLayout.builder()
            .withSampler("DepthSampler")
            .withUniform("WinterFogUniforms", UniformType.UNIFORM_BUFFER)
            .build();
    private static final BindGroupLayout SNOW_LAYOUT = BindGroupLayout.builder()
            .withUniform("SnowUniforms", UniformType.UNIFORM_BUFFER)
            .build();
    public static final RenderPipeline WORLD_SNOW = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/snow"))
            .withVertexShader(Identifier.parse("mentality:world/snow_world"))
            .withFragmentShader(Identifier.parse("mentality:world/snow_world"))
            .withBindGroupLayout(SNOW_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline WORLD_SNOW_FLAKE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/snow_flake"))
            .withVertexShader(Identifier.parse("mentality:world/snow_flake"))
            .withFragmentShader(Identifier.parse("mentality:world/snow_flake"))
            .withBindGroupLayout(SNOW_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();
    public static final RenderPipeline WORLD_WINTER = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/winter"))
            .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
            .withFragmentShader(Identifier.parse("mentality:post/world_winter"))
            .withBindGroupLayout(WINTER_LAYOUT)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA))
            .withDepthStencilState(Optional.empty())
            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public static final GpuFormat EFFECT_FORMAT = GpuFormat.RGBA8_UNORM;

    private static RenderPipeline blockOutlinePipeline(String name, String fragment, CompareOp depthCompare) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/blocks/" + name))
                .withVertexShader(Identifier.parse("mentality:world/blocks"))
                .withFragmentShader(Identifier.parse("mentality:world/blocks/" + fragment))
                .withBindGroupLayout(BLOCK_HIGHLIGHT_LAYOUT)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(depthCompare, false))
                .withVertexBinding(0, DefaultVertexFormat.POSITION)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(false)
                .build();
    }

    private static RenderPipeline worldPostPipeline(String name,
                                                    String fragment,
                                                    BindGroupLayout layout) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/" + name))
                .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
                .withFragmentShader(Identifier.parse(fragment))
                .withBindGroupLayout(layout)
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withDepthStencilState(Optional.<DepthStencilState>empty())
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(false)
                .build();
    }

    private static RenderPipeline skyCloudsPipeline(String name, String fragment) {
        return RenderPipeline.builder()
                .withLocation(Identifier.parse("mentality:pipeline/world/" + name))
                .withVertexShader(Identifier.parse("mentality:post/blurs/kawase_common"))
                .withFragmentShader(Identifier.parse(fragment))
                .withBindGroupLayout(WORLD_SKY_CLOUDS_LAYOUT)
                .withColorTargetState(new ColorTargetState(Optional.empty(), SKY_CLOUDS_FORMAT, ColorTargetState.WRITE_ALL))
                .withDepthStencilState(Optional.<DepthStencilState>empty())
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
                .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
                .withCull(false)
                .build();
    }




    private PiplinePost() {
    }
}
