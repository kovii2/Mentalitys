package cr7.mentality.auxiliary.client.clients;

import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.level.GameType;

import java.util.*;

public final class StaffUtils {

    private static final Set<String> CUSTOM_STAFF = new HashSet<>();
    private static final List<String> STAFF_PATTERNS = Arrays.asList(
            "admin", "moder", "helper", "staff", "owner", "dev", "curator",
            "админ", "модер", "хелпер", "стажер", "куратор", "гл.", "ст.", "разраб",
            "support", "саппорт", "тех", "tech",
            "ᴀᴅᴍɪɴ", "ʜᴇʟᴘᴇʀ", "ᴍᴏᴅᴇʀ", "ᴏᴡɴᴇʀ", "ᴅᴇᴠ"
    );

    public static boolean addCustomStaff(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        return CUSTOM_STAFF.add(name.toLowerCase(Locale.ROOT));
    }

    public static boolean removeCustomStaff(String name) {
        if (name == null) return false;
        return CUSTOM_STAFF.remove(name.toLowerCase(Locale.ROOT));
    }

    public static Set<String> getCustomStaff() {
        return CUSTOM_STAFF;
    }

    public static boolean isStaff(PlayerInfo entry) {
        if (entry == null || entry.getProfile() == null) return false;

        String realName = entry.getProfile().name();
        if (realName == null || realName.isEmpty()) return false;

        if (CUSTOM_STAFF.contains(realName.toLowerCase(Locale.ROOT))) {
            return true;
        }

        if (entry.getGameMode() == GameType.SPECTATOR) {
            return true;
        }

        String teamPrefix = "";
        if (entry.getTeam() != null && entry.getTeam().getPlayerPrefix() != null) {
            teamPrefix = ChatFormatting.stripFormatting(entry.getTeam().getPlayerPrefix().getString());
            if (teamPrefix == null) teamPrefix = "";
        }

        String displayName = "";
        if (entry.getTabListDisplayName() != null) {
            displayName = ChatFormatting.stripFormatting(entry.getTabListDisplayName().getString());
            if (displayName == null) displayName = "";
        }

        String cleanedDisplayName = displayName.replace(realName, "").trim();
        String combinedPrefix = (teamPrefix + " " + cleanedDisplayName).toLowerCase(Locale.ROOT);

        if (combinedPrefix.trim().isEmpty()) {
            return false;
        }

        for (String pattern : STAFF_PATTERNS) {
            if (combinedPrefix.contains(pattern.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }

        return false;
    }

    public static String getStaffPrefix(PlayerInfo entry) {
        if (entry == null) return "";
        if (entry.getTeam() != null && entry.getTeam().getPlayerPrefix() != null) {
            String p = ChatFormatting.stripFormatting(entry.getTeam().getPlayerPrefix().getString());
            if (p != null && !p.trim().isEmpty()) return p.trim();
        }
        if (entry.getTabListDisplayName() != null) {
            String d = ChatFormatting.stripFormatting(entry.getTabListDisplayName().getString());
            String real = entry.getProfile().name();
            if (d != null && real != null) {
                String p = d.replace(real, "").trim();
                if (!p.isEmpty()) return p;
            }
        }
        return entry.getGameMode() == GameType.SPECTATOR ? "SPEC" : "STAFF";
    }
}