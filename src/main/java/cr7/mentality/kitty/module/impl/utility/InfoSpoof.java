package cr7.mentality.kitty.module.impl.utility;

import cr7.mentality.kitty.module.Category;
import cr7.mentality.kitty.module.Module;
import cr7.mentality.kitty.module.settings.impl.*;
import cr7.mentality.kitty.sosiski.friend.FriendManager;
import lombok.Getter;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Getter
public final class InfoSpoof extends Module {

    public static InfoSpoof INSTANCE;

    public final MultiModeSetting targets = multiMode(
            "Что заменять",
            List.of("Ник", "Донат", "Сервер", "Домен"),
            "Ник", "Донат", "Сервер", "Домен"
    );

    public final HeaderSetting myHeader = header("Свой профиль");
    public final TextSetting customName = text("Свой ник", "mentality").visible(() -> isTargetEnabled("Ник"));
    public final TextSetting customRank = text("Свой донат", "Admin").visible(() -> isTargetEnabled("Донат"));
    public final ColorSetting customRankColor = color("Цвет своего доната", 0xFFFF5555).visible(() -> isTargetEnabled("Донат"));
    public final TextSetting customServer = text("Номер сервера", "902").visible(() -> isTargetEnabled("Сервер"));
    public final TextSetting customDomain = text("Домен сервера", "mentality.cc").visible(() -> isTargetEnabled("Домен"));

    public final HeaderSetting friendsHeader = header("Друзья");
    public final CheckBox friendSpoof = checkbox("Друзья", false);
    public final TextSetting friendName = text("Ник друга", "Friend").visible(() -> friendSpoof.getValue() && isTargetEnabled("Ник"));
    public final TextSetting friendRank = text("Донат друга", "TYpen").visible(() -> friendSpoof.getValue() && isTargetEnabled("Донат"));
    public final ColorSetting friendRankColor = color("Цвет доната друга", 0xFF55FF55).visible(() -> friendSpoof.getValue() && isTargetEnabled("Донат"));

    private static final String FMT = "(?:§[0-9a-fk-orA-FK-OR]|§#[0-9a-fA-F]{6})*";
    private static final String DOMAIN_PART = "(?:[a-zA-Z0-9_\\-]+" + FMT + ")+";

    private static final Pattern SERVER_DOMAIN_PATTERN = Pattern.compile(
            "(?i)(?<![a-zA-Z0-9_\\-])(?:"
                    + "(?:mc|pvp|club|www)" + FMT + "(?:\\." + FMT + DOMAIN_PART + ")+"
                    + "|"
                    + "(?:" + DOMAIN_PART + "\\." + FMT + ")+(?:ru|su|space|fun|gg|net|me)"
                    + ")(?![a-zA-Z0-9_\\-])"
    );

    private static final Pattern SERVER_PATTERN = Pattern.compile(
            "(?i)((?:Анархия|Гриф|Лайт|Альфа|Бета|Дуэли|Bedwars|SkyWars|Anarchy|Grief|MegaGrief|Survival|Сервер|Server)\\s*[-#№_:\\s]\\s*)\\d+"
    );

    private static final Pattern RANK_KEYWORD_PATTERN = Pattern.compile(
            "(?i)((?:Ранг|Донат|Привилегия|Статус|Группа|Rank|Donate)\\s*[:»=\\-–]\\s*)(?:§[0-9a-fk-orA-FK-OR]|§#[0-9a-fA-F]{6}|[\\s\\[\\(«])*([a-zA-Zа-яА-Я0-9_+\\-]+)(?:[\\]\\)»])?"
    );

    private static final String KNOWN_RANKS = "(?:Игрок|Герой|Титан|Дракон|Магистр|Император|Спонсор|Элита|Премиум|Бустер|D\\.Helper|Helper|D\\.Moder|Moder|Admin|Владелец|Player|VIP\\+?|MVP\\+?|[ꔀ-ꕣ])";

    private static final Map<String, String> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > 1000;
        }
    });

    public InfoSpoof() {
        super("InfoSpoof", "ТУпа номер домера меняет ", Category.UTILITY);
        sub("Misc");
        INSTANCE = this;
    }

    @Override
    public void onDisable() {
        clearCache();
        super.onDisable();
    }

    public static void clearCache() {
        CACHE.clear();
    }

    public boolean isTargetEnabled(String name) {
        if (targets == null) return false;
        try {
            return targets.isEnabled(name);
        } catch (Throwable ignored) {
            return targets.getValue() != null && targets.getValue().contains(name);
        }
    }

    public static String filter(String text) {
        if (text == null || text.length() <= 1) return text;
        if (INSTANCE == null || !INSTANCE.isEnabled()) return text;

        String cached = CACHE.get(text);
        if (cached != null) {
            return cached;
        }

        String originalText = text;

        boolean spoofNick = INSTANCE.isTargetEnabled("Ник");
        boolean spoofRank = INSTANCE.isTargetEnabled("Донат");
        boolean spoofServer = INSTANCE.isTargetEnabled("Сервер");
        boolean spoofDomain = INSTANCE.isTargetEnabled("Домен");

        if (!spoofNick && !spoofRank && !spoofServer && !spoofDomain) return text;

        if (spoofDomain) {
            String targetDomain = INSTANCE.customDomain.getValue();
            if (targetDomain != null && !targetDomain.isEmpty()) {
                text = SERVER_DOMAIN_PATTERN.matcher(text).replaceAll(Matcher.quoteReplacement(targetDomain));
            }
        }

        if (spoofServer) {
            String targetNum = INSTANCE.customServer.getValue();
            if (targetNum != null && !targetNum.isEmpty()) {
                text = SERVER_PATTERN.matcher(text).replaceAll("$1" + Matcher.quoteReplacement(targetNum));
            }
        }

        String myName = null;
        if (mc.player != null && mc.player.getGameProfile() != null) {
            myName = mc.player.getGameProfile().name();
        } else if (mc.getUser() != null) {
            myName = mc.getUser().getName();
        }

        if (spoofRank) {
            String myRankFormatted = formatWithExactHex(INSTANCE.customRank.getValue(), INSTANCE.customRankColor.getValue());

            text = replaceRankKeyword(text, myRankFormatted);

            if (myName != null && !myName.isEmpty() && containsIgnoreCase(text, myName)) {
                text = replaceChatRank(text, myName, myRankFormatted);
            }

            if (INSTANCE.friendSpoof.getValue()) {
                String friendRankFormatted = formatWithExactHex(INSTANCE.friendRank.getValue(), INSTANCE.friendRankColor.getValue());
                for (String friend : FriendManager.getInstance().getFriends()) {
                    if (friend != null && !friend.isEmpty() && containsIgnoreCase(text, friend)) {
                        text = replaceChatRank(text, friend, friendRankFormatted);
                    }
                }
            }
        }

        if (spoofNick && myName != null && !myName.isEmpty()) {
            String replacement = INSTANCE.customName.getValue();
            if (replacement != null && !replacement.isEmpty() && containsIgnoreCase(text, myName)) {
                text = replaceIgnoreCase(text, myName, replacement);
            }
        }

        if (spoofNick && INSTANCE.friendSpoof.getValue()) {
            String fReplacement = INSTANCE.friendName.getValue();
            if (fReplacement != null && !fReplacement.isEmpty()) {
                for (String friend : FriendManager.getInstance().getFriends()) {
                    if (friend != null && !friend.isEmpty() && containsIgnoreCase(text, friend)) {
                        text = replaceIgnoreCase(text, friend, fReplacement);
                    }
                }
            }
        }

        CACHE.put(originalText, text);
        return text;
    }

    private static String replaceRankKeyword(String text, String rankFormatted) {
        Matcher matcher = RANK_KEYWORD_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.replaceAll("$1" + Matcher.quoteReplacement(rankFormatted));
        }
        return text;
    }

    private static String replaceChatRank(String text, String playerName, String rankFormatted) {
        String quotedName = Pattern.quote(playerName);
        String regexWithBrackets = "(?i)(\\[)[^\\]\\n\\r]+(\\](?:§[0-9a-fk-orA-FK-OR]|§#[0-9a-fA-F]{6}|\\s)*" + quotedName + ")";
        text = text.replaceAll(regexWithBrackets, "$1" + Matcher.quoteReplacement(rankFormatted) + "$2");

        String regexNoBrackets = "(?i)" + KNOWN_RANKS + "(\\s*(?:§[0-9a-fk-orA-FK-OR]|§#[0-9a-fA-F]{6})*" + quotedName + ")";
        text = text.replaceAll(regexNoBrackets, Matcher.quoteReplacement(rankFormatted) + "$1");

        return text;
    }

    private static String replaceIgnoreCase(String text, String target, String replacement) {
        return text.replaceAll("(?i)" + Pattern.quote(target), Matcher.quoteReplacement(replacement));
    }

    private static boolean containsIgnoreCase(String src, String what) {
        final int length = what.length();
        if (length == 0) return true;
        final char firstLo = Character.toLowerCase(what.charAt(0));
        final char firstUp = Character.toUpperCase(what.charAt(0));

        for (int i = src.length() - length; i >= 0; i--) {
            final char ch = src.charAt(i);
            if (ch != firstLo && ch != firstUp) continue;
            if (src.regionMatches(true, i, what, 0, length)) return true;
        }
        return false;
    }

    public static String formatWithExactHex(String text, int rgb) {
        if (text == null || text.isEmpty()) return "";
        int color = rgb & 0xFFFFFF;
        String hex = String.format("%06x", color);
        StringBuilder sb = new StringBuilder("§r§x");
        for (char c : hex.toCharArray()) {
            sb.append('§').append(c);
        }
        sb.append(text).append("§r");
        return sb.toString();
    }
}