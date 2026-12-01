package cr7.mentality.auxiliary.render.renders.font;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import cr7.mentality.auxiliary.render.Render2DUtil;


public final class ServerPrefix {

    public static final Identifier RW_TEXTURE = Identifier.parse("mentality:images/ui/rw_prefix.png");

    private static final String[] RW_MAP = new String[] {
            "ꔀꔁꔂꔃ", "ꔄꔅꔆꔇ", "ꔈꔉꔐꔑ", "ꔒꔓꔔꔕ",
            "ꔖꔗꔘꔙ", "ꔠꔡꔢꔣ", "ꔤꔥꔦꔧ", "ꔨꔩꔰꔱ",
            "ꔲꔳꔴꔵ", "ꔶꔷꔸꔹ", "ꕀꕁꕂꕃ", "ꕄꕅꕆꕇ",
            "ꕈꕉꕐꕑ", "ꕒꕓꕔꕕ", "ꕖꕗꕘꕙ", "ꕠꕡꕢꕣ"
    };

    public static int[] rwFrom(char ch) {
        for (int y = 0; y < RW_MAP.length; y++) {
            String row = RW_MAP[y];
            for (int x = 0; x < row.length(); x++) {
                if (row.charAt(x) == ch) {
                    return new int[] { x, y };
                }
            }
        }
        return null;
    }


    public static int[] findRwInString(String text) {
        if (text == null || text.isEmpty()) return null;
        for (int i = 0; i < text.length(); i++) {
            int[] pos = rwFrom(text.charAt(i));
            if (pos != null) return pos;
        }
        return null;
    }


    public static String stripRw(String text) {
        if (text == null) return "";
        return text.replaceAll("[ꔀ-ꕣ]", "");
    }


    public static void drawPrefix(GuiGraphicsExtractor extractor, int gridX, int gridY, float x, float y, float width, float height) {
        if (extractor == null) return;

        Render2DUtil.flush();

        Matrix3x2fStack pose = extractor.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(width / 64.0F, height / 16.0F);

        float u = gridX * 64.0F;
        float v = gridY * 16.0F;

        extractor.blit(RenderPipelines.GUI_TEXTURED, RW_TEXTURE, 0, 0, u, v, 64, 16, 256, 256);

        pose.popMatrix();
    }

    private ServerPrefix() {}
}