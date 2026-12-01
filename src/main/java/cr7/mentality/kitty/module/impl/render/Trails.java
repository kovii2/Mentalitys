package cr7.mentality.kitty.module.impl.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.auxiliary.client.clients.Theme;
import cr7.mentality.enjoy.event.Event;
import cr7.mentality.enjoy.event.EventTarget;
import cr7.mentality.enjoy.event.list.LevelRenderEvent;
import cr7.mentality.enjoy.event.list.LevelRenderPostEvent;
import cr7.mentality.enjoy.event.list.Render2DEvent;
import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.impl.render.trails.Sandevistan;
import cr7.mentality.kitty.module.impl.render.trails.TrailsDashs;
import cr7.mentality.kitty.module.impl.render.trails.TrailsDefault;
import cr7.mentality.kitty.module.settings.impl.CheckBox;
import cr7.mentality.kitty.module.settings.impl.ColorSetting;
import cr7.mentality.kitty.module.settings.impl.choice.ChoiceSetting;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalDouble;

public final class Trails extends Module {

    public static Trails INSTANCE;

    public static final RenderPipeline TRAILS_PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("mentality:pipeline/world/trails"))
            .withVertexShader(Identifier.parse("mentality:core/lines"))
            .withFragmentShader(Identifier.parse("mentality:core/lines"))
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .build();

    public final CheckBox onlyThirdPerson = checkbox("Только от 3-го лица", false);
    public final CheckBox themeColor = checkbox("Цвет из темы", true);
    public final ColorSetting color = color("Цвет", ColorUtil.rgba(140, 200, 255, 255))
            .visible(() -> !themeColor.getValue());

    public final ChoiceSetting mode = choiceSetting("Режим",
            new TrailsDefault(),
            new TrailsDashs(),
            new Sandevistan()
    );

    private GpuBuffer vertexBuffer;

    public Trails() {
        super("Trails", "След за игроком при передвижении", Category.RENDER);
        sub("Cosmetic");
        INSTANCE = this;
    }

    public static int getColor() {
        if (INSTANCE == null) return Theme.getAccentColor();
        return INSTANCE.themeColor.getValue() ? Theme.getAccentColor() : INSTANCE.color.getValue();
    }

    @Override
    protected void onEnable() {
        this.mode.onEnabled();
    }

    @Override
    protected void onDisable() {
        this.mode.onDisabled();
        if (this.vertexBuffer != null) {
            this.vertexBuffer.close();
            this.vertexBuffer = null;
        }
    }

    @EventTarget
    public void onRender3D(LevelRenderEvent event) {
        if (!isEnabled()) return;
        if (mc.player == null || mc.gameRenderer == null || mc.level == null) return;

        if (this.onlyThirdPerson.getValue() && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        this.mode.onEvent(event);
    }

    @EventTarget
    public void onRenderPost(LevelRenderPostEvent event) {
        if (!isEnabled()) return;
        if (mc.player == null || mc.gameRenderer == null || mc.level == null) return;

        if (this.onlyThirdPerson.getValue() && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        this.mode.onEvent(event);
    }

    @EventTarget
    public void onRender2D(Render2DEvent event) {
        if (!isEnabled()) return;
        if (mc.player == null || mc.gameRenderer == null || mc.level == null) return;

        if (this.onlyThirdPerson.getValue() && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        this.mode.onEvent(event);
    }

    @Override
    public void onEvent(Event event) {
        if (event instanceof LevelRenderEvent renderEvent) {
            onRender3D(renderEvent);
        } else if (event instanceof LevelRenderPostEvent postEvent) {
            onRenderPost(postEvent);
        } else if (event instanceof Render2DEvent render2DEvent) {
            onRender2D(render2DEvent);
        }
    }

    public static void drawMesh(BufferBuilder builder, int vertexCount) {
        if (vertexCount <= 0 || INSTANCE == null) return;

        var target = mc.gameRenderer.mainRenderTarget();
        if (target == null || target.getColorTextureView() == null || target.getDepthTextureView() == null) return;

        MeshData meshData = builder.buildOrThrow();
        var device = RenderSystem.getDevice();
        try {
            ByteBuffer vertexData = meshData.vertexBuffer();
            int remainingBytes = vertexData.remaining();
            INSTANCE.ensureVertexCapacity(remainingBytes);
            device.createCommandEncoder().writeToBuffer(INSTANCE.vertexBuffer.slice(0, remainingBytes), vertexData);

            try (RenderPass pass = device.createCommandEncoder().createRenderPass(
                    () -> "mentality Trails Pipeline",
                    target.getColorTextureView(),
                    Optional.empty(),
                    target.getDepthTextureView(),
                    OptionalDouble.empty()
            )) {
                pass.setPipeline(TRAILS_PIPELINE);
                pass.setUniform("Projection", RenderSystem.getProjectionMatrixBuffer());
                pass.setVertexBuffer(0, INSTANCE.vertexBuffer.slice(0, remainingBytes));
                pass.draw(vertexCount, 1, 0, 0);
            }
        } finally {
            meshData.close();
        }
    }

    public static int applyShade(int color, float shade, float alpha) {
        int r = Math.min(255, (int) (ColorUtil.red(color) * shade));
        int g = Math.min(255, (int) (ColorUtil.green(color) * shade));
        int b = Math.min(255, (int) (ColorUtil.blue(color) * shade));
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void ensureVertexCapacity(int byteSize) {
        if (this.vertexBuffer != null && this.vertexBuffer.size() >= byteSize) return;
        if (this.vertexBuffer != null) this.vertexBuffer.close();
        int capacity = Math.max(byteSize + byteSize / 2, 32 * 1024);
        this.vertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "Trails Vertex Buffer",
                GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                capacity
        );
    }
}