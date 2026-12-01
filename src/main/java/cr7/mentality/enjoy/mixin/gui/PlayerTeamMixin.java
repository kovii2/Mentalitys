package cr7.mentality.enjoy.mixin.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cr7.mentality.kitty.module.impl.utility.InfoSpoof;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


@Mixin(PlayerTeam.class)
public abstract class PlayerTeamMixin {

    @Unique
    private static final Pattern RANK_CUT_PATTERN = Pattern.compile(
            "(?iu)^.*?(?:ранг|донат|привилегия|статус|группа|rank|donate)\\s*[:»=\\-–—]\\s*"
    );

    @Inject(method = "formatNameForTeam", at = @At("HEAD"), cancellable = true)
    private static void onFormatNameForTeam(Team team, Component playerName, CallbackInfoReturnable<MutableComponent> cir) {
        if (!(team instanceof PlayerTeam playerTeam)) {
            return;
        }

        InfoSpoof spoof = InfoSpoof.INSTANCE;
        if (spoof == null || !spoof.isEnabled() || !spoof.isTargetEnabled("Донат")) {
            return;
        }

        Component prefix = playerTeam.getPlayerPrefix();
        String prefixStr = prefix.getString();

        if (isRankLine(prefixStr)) {
            Matcher matcher = RANK_CUT_PATTERN.matcher(prefixStr);
            MutableComponent cutPrefix;

            if (matcher.find()) {
                int cutLength = matcher.end();
                cutPrefix = cutComponent(prefix, cutLength);
            } else {
                cutPrefix = prefix.copy();
            }

            String rankName = spoof.customRank.getValue();
            int rankColor = spoof.customRankColor.getValue() & 0xFFFFFF;
            TextColor exactColor = TextColor.fromRgb(rankColor);

            String space = cutPrefix.getString().endsWith(" ") ? "" : " ";

            MutableComponent customRankComp = Component.literal("§r" + space + rankName)
                    .setStyle(Style.EMPTY.withColor(exactColor).withBold(false).withItalic(false));
            MutableComponent result = Component.empty()
                    .append(cutPrefix)
                    .append(customRankComp);

            cir.setReturnValue(result);
        }
    }

    @Unique
    private static MutableComponent cutComponent(Component component, int length) {
        if (length <= 0) {
            return Component.empty();
        }

        AtomicInteger remaining = new AtomicInteger(length);
        MutableComponent result = Component.empty();

        component.visit((style, text) -> {
            int rem = remaining.get();
            if (rem <= 0) {
                return Optional.of(Boolean.TRUE);
            }

            if (text.length() <= rem) {
                result.append(Component.literal(text).setStyle(style));
                remaining.addAndGet(-text.length());
            } else {
                result.append(Component.literal(text.substring(0, rem)).setStyle(style));
                remaining.set(0);
                return Optional.of(Boolean.TRUE);
            }

            return Optional.empty();
        }, Style.EMPTY);

        return result;
    }

    @Unique
    private static boolean isRankLine(String text) {
        if (text == null) return false;
        String lower = text.toLowerCase();
        boolean hasKeyword = lower.contains("ранг") || lower.contains("донат") || lower.contains("привилегия")
                || lower.contains("статус") || lower.contains("группа") || lower.contains("rank") || lower.contains("donate");
        boolean hasSeparator = lower.contains(":") || lower.contains("»") || lower.contains("=") || lower.contains("-");
        return hasKeyword && hasSeparator;
    }
}