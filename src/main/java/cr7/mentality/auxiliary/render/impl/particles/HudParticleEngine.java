package cr7.mentality.auxiliary.render.impl.particles;

import cr7.mentality.auxiliary.client.clients.ColorUtil;
import cr7.mentality.kitty.render.sys2d.Render2D;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;


public final class HudParticleEngine {

    private static final Identifier GLOW_TEXTURE = Identifier.fromNamespaceAndPath("mentality", "images/bloom/bloom.png");

    private final List<Particle> particles = new ArrayList<>();


    public void spawn(float x, float y, int color, int count) {
        spawn(x, y, color, count, 4.5F, 8.0F, 0.15F, 0.65F, 40.0F, 65.0F);
    }


    public void spawn(float x, float y, int color, int count,
                      float minSize, float maxSize,
                      float minSpeed, float maxSpeed,
                      float minLife, float maxLife) {
        for (int i = 0; i < count; i++) {
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            double speed = ThreadLocalRandom.current().nextDouble(minSpeed, maxSpeed);

            float vx = (float) (Math.cos(angle) * speed);
            float vy = (float) (Math.sin(angle) * speed - 0.15D);

            float size = (float) ThreadLocalRandom.current().nextDouble(minSize, maxSize);
            float life = (float) ThreadLocalRandom.current().nextDouble(minLife, maxLife);
            float rot = (float) ThreadLocalRandom.current().nextDouble(0, 360);
            float rotSpd = (float) ThreadLocalRandom.current().nextDouble(-8, 8);

            particles.add(new Particle(x, y, vx, vy, size, life, color, rot, rotSpd));
        }
    }


    public void render() {
        if (particles.isEmpty()) return;

        Iterator<Particle> it = particles.iterator();
        while (it.hasNext()) {
            Particle p = it.next();
            p.life += 1.0F;

            if (p.life >= p.maxLife) {
                it.remove();
                continue;
            }

            p.x += p.vx;
            p.y += p.vy;
            p.vx *= 0.915F;
            p.vy *= 0.915F;
            p.vy -= 0.015F;

            p.rotation += p.rotSpeed;

            float progress = p.life / p.maxLife;
            float alphaCurve = (float) Math.sin(progress * Math.PI);
            float auraSize = p.size * 1.8F;
            int auraColor = ColorUtil.multiplyAlpha(p.color, alphaCurve * 0.35F);
            Render2D.drawTexture(GLOW_TEXTURE, p.x - auraSize * 0.5F, p.y - auraSize * 0.5F, auraSize, auraSize, p.rotation, auraColor);
            float midSize = p.size * 1.1F;
            int midColor = ColorUtil.multiplyAlpha(p.color, alphaCurve * 0.65F);
            Render2D.drawTexture(GLOW_TEXTURE, p.x - midSize * 0.5F, p.y - midSize * 0.5F, midSize, midSize, p.rotation, midColor);
            float coreSize = p.size * 0.5F;
            int coreColor = ColorUtil.multiplyAlpha(p.color, alphaCurve * 0.95F);
            Render2D.drawTexture(GLOW_TEXTURE, p.x - coreSize * 0.5F, p.y - coreSize * 0.5F, coreSize, coreSize, p.rotation, coreColor);
        }
    }

    public void clear() {
        particles.clear();
    }

    public boolean isEmpty() {
        return particles.isEmpty();
    }

    private static final class Particle {
        float x, y;
        float vx, vy;
        final float size;
        final float maxLife;
        float life = 0.0F;
        final int color;
        float rotation;
        final float rotSpeed;

        Particle(float x, float y, float vx, float vy, float size, float maxLife, int color, float rotation, float rotSpeed) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.maxLife = maxLife;
            this.color = color;
            this.rotation = rotation;
            this.rotSpeed = rotSpeed;
        }
    }
}