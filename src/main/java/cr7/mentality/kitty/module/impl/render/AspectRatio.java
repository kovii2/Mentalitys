package cr7.mentality.kitty.module.impl.render;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.ModeSetting;
import cr7.mentality.kitty.module.settings.impl.SliderSetting;

public class AspectRatio extends Module {
    public AspectRatio(){super("AspectRatio","aa", Category.RENDER);instance = this;sub("Display");}
    public static AspectRatio instance;
    public final ModeSetting mode = mode("Формат","4:3","4:3","5:4", "16:9", "16:10", "21:9", "Своё");
    public final SliderSetting ratio =slider("Кастом Соот",1,0.5f,3,0.01f).visible(()->mode.is("Своё"));


    public static float resolve(float original) {
        AspectRatio self = instance;
        if (self != null && self.isEnabled()) {
            float var10000;
            label59: {
                label58: {
                    label57: {
                        label56: {
                            label55: {
                                label54: {
                                    String var3 = self.mode.getValue();
                                    byte var4 = -1;
                                    switch (var3.hashCode()) {
                                        case 51821:
                                            if (var3.equals("4:3")) {
                                                boolean var9 = false;
                                                break label58;
                                            }
                                            break;
                                        case 52783:
                                            if (var3.equals("5:4")) {
                                                boolean var8 = true;
                                                break label57;
                                            }
                                            break;
                                        case 1513508:
                                            if (var3.equals("16:9")) {
                                                var4 = 2;
                                                break label56;
                                            }
                                            break;
                                        case 1538494:
                                            if (var3.equals("21:9")) {
                                                var4 = 4;
                                                break label54;
                                            }
                                            break;
                                        case 32555972:
                                            if (var3.equals("Своё")) {
                                                var4 = 5;
                                            }
                                            break;
                                        case 46918548:
                                            if (var3.equals("16:10")) {
                                                var4 = 3;
                                                break label55;
                                            }
                                    }

                                    switch (var4) {
                                        case 0:
                                            break label58;
                                        case 1:
                                            break label57;
                                        case 2:
                                            break label56;
                                        case 3:
                                            break label55;
                                        case 4:
                                            break;
                                        case 5:
                                            var10000 = self.ratio.getValue();
                                            break label59;
                                        default:
                                            var10000 = original;
                                            break label59;
                                    }
                                }

                                var10000 = 2.3333333F;
                                break label59;
                            }

                            var10000 = 1.6F;
                            break label59;
                        }

                        var10000 = 1.7777778F;
                        break label59;
                    }

                    var10000 = 1.25F;
                    break label59;
                }

                var10000 = 1.3333334F;
            }

            float value = var10000;
            return Float.isFinite(value) ? Math.clamp(value, 0.5F, 3.0F) : original;
        } else {
            return original;
        }
    }
}
