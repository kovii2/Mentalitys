package cr7.mentality.auxiliary.client.clients;

public final class TextInput {

    private TextInput() {
    }

    public static String backspace(String text) {
        if (text == null || text.isEmpty()) return "";
        int end = text.length() - Character.charCount(text.codePointBefore(text.length()));
        return text.substring(0, Math.max(0, end));
    }

    public static String append(String text, String chunk, int maxLength) {
        String base = text == null ? "" : text;
        if (chunk == null || chunk.isEmpty()) return base;
        int room = maxLength - base.length();
        if (room <= 0) return base;
        return base + (chunk.length() <= room ? chunk : chunk.substring(0, room));
    }

    public static String appendCodePoint(String text, int codePoint, int maxLength) {
        if (!Character.isLetterOrDigit(codePoint) && codePoint != '_') {
            return text == null ? "" : text;
        }
        String base = text == null ? "" : text;
        if (base.length() >= maxLength) return base;
        return base + new String(Character.toChars(codePoint));
    }

    public static String sanitizeNickname(String raw) {
        return raw == null ? "" : raw.replaceAll("[^a-zA-Z0-9_]", "");
    }
}
