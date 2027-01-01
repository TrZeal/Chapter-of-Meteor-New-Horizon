package dev.simcreative.client;

import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-side visual text spoofing for the F3 debug screen and main menu (TitleScreen).
 * Strictly visual — never touches protocol handshakes, registries, commands, or gameplay HUDs.
 *
 * Replacements (case-preserving):
 *   neoforge / fabric -> forbric / Forbric / FORBRIC
 *   java              -> rust    / Rust    / RUST
 *   minecraft         -> miniworld / MiniWorld / MINIWORLD
 *   modern            -> classic / Classic / CLASSIC
 */
public final class DisplaySpoofHelper {
    private static final Pattern TARGET_PATTERN = Pattern.compile("(?i)(neoforge|fabric|java|minecraft|modern)");

    private static final class ScopeState {
        boolean debugOverlay;
        boolean titleScreen;
    }

    private static final ThreadLocal<ScopeState> SCOPE = ThreadLocal.withInitial(ScopeState::new);

    private DisplaySpoofHelper() { }

    public static void setDebugOverlayActive(boolean active) {
        SCOPE.get().debugOverlay = active;
    }

    public static void setTitleScreenActive(boolean active) {
        SCOPE.get().titleScreen = active;
    }

    public static void clearScopes() {
        ScopeState state = SCOPE.get();
        state.debugOverlay = false;
        state.titleScreen = false;
    }

    public static boolean isActive() {
        ScopeState state = SCOPE.get();
        return state.debugOverlay || state.titleScreen;
    }

    public static boolean isTitleScreenActive() {
        return SCOPE.get().titleScreen;
    }

    /** Zero-allocation fast-path scan before running regex or rebuilding text structures. */
    public static boolean containsTargetKeyword(CharSequence cs) {
        if (cs == null) return false;
        int len = cs.length();
        if (len < 4) return false;
        for (int i = 0; i <= len - 4; i++) {
            char c = cs.charAt(i);
            if ((c == 'j' || c == 'J') && matchesIgnoreCase(cs, i, "java")) {
                return true;
            }
            if ((c == 'f' || c == 'F') && i <= len - 6 && matchesIgnoreCase(cs, i, "fabric")) {
                return true;
            }
            if ((c == 'n' || c == 'N') && i <= len - 8 && matchesIgnoreCase(cs, i, "neoforge")) {
                return true;
            }
            if (c == 'm' || c == 'M') {
                if (i <= len - 6 && matchesIgnoreCase(cs, i, "modern")) {
                    return true;
                }
                if (i <= len - 9 && matchesIgnoreCase(cs, i, "minecraft")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesIgnoreCase(CharSequence cs, int offset, String lowerNeedle) {
        int n = lowerNeedle.length();
        for (int j = 1; j < n; j++) {
            char c = cs.charAt(offset + j);
            char target = lowerNeedle.charAt(j);
            if (c != target && (c < 'A' || c > 'Z' || (c + 32) != target)) {
                return false;
            }
        }
        return true;
    }

    private static String replacementFor(String matched) {
        String lower = matched.toLowerCase(Locale.ROOT);
        boolean allUpper = isAllAsciiUpper(matched);
        boolean startsUpper = !matched.isEmpty() && Character.isUpperCase(matched.charAt(0));
        return switch (lower) {
            case "neoforge", "fabric" -> allUpper ? "FORBRIC" : (startsUpper ? "Forbric" : "forbric");
            case "java" -> allUpper ? "RUST" : (startsUpper ? "Rust" : "rust");
            case "minecraft" -> allUpper ? "MINIWORLD" : (startsUpper ? "MiniWorld" : "miniworld");
            case "modern" -> allUpper ? "CLASSIC" : (startsUpper ? "Classic" : "classic");
            default -> matched;
        };
    }

    private static boolean isAllAsciiUpper(String s) {
        boolean hasLetter = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 'a' && c <= 'z') return false;
            if (c >= 'A' && c <= 'Z') hasLetter = true;
        }
        return hasLetter;
    }

    public static String spoofString(String text) {
        if (text == null || !containsTargetKeyword(text)) {
            return text;
        }
        Matcher matcher = TARGET_PATTERN.matcher(text);
        if (!matcher.find()) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        int last = 0;
        do {
            out.append(text, last, matcher.start());
            out.append(replacementFor(matcher.group()));
            last = matcher.end();
        } while (matcher.find());
        out.append(text, last, text.length());
        return out.toString();
    }

    public static void spoofList(List<String> lines) {
        if (lines == null || lines.isEmpty()) return;
        for (int i = 0; i < lines.size(); i++) {
            String orig = lines.get(i);
            if (orig != null && containsTargetKeyword(orig)) {
                String replaced = spoofString(orig);
                if (!replaced.equals(orig)) {
                    lines.set(i, replaced);
                }
            }
        }
    }

    public static FormattedCharSequence spoofSequence(FormattedCharSequence sequence) {
        if (sequence == null) return null;
        StringBuilder sb = new StringBuilder();
        List<Style> charStyles = new ArrayList<>();
        sequence.accept((index, style, codePoint) -> {
            Style safeStyle = style != null ? style : Style.EMPTY;
            if (Character.isBmpCodePoint(codePoint)) {
                sb.append((char) codePoint);
                charStyles.add(safeStyle);
            } else {
                sb.append(Character.highSurrogate(codePoint));
                sb.append(Character.lowSurrogate(codePoint));
                charStyles.add(safeStyle);
                charStyles.add(safeStyle);
            }
            return true;
        });
        if (!containsTargetKeyword(sb)) {
            return sequence;
        }
        Matcher matcher = TARGET_PATTERN.matcher(sb);
        if (!matcher.find()) {
            return sequence;
        }

        int cap = sb.length() + 16;
        int[] outCps = new int[cap];
        Style[] outStyles = new Style[cap];
        int count = 0;
        int pos = 0;

        do {
            int start = matcher.start();
            int end = matcher.end();
            while (pos < start) {
                int cp = sb.codePointAt(pos);
                Style st = charStyles.get(pos);
                if (count >= outCps.length) {
                    int nextCap = outCps.length * 2;
                    outCps = java.util.Arrays.copyOf(outCps, nextCap);
                    outStyles = java.util.Arrays.copyOf(outStyles, nextCap);
                }
                outCps[count] = cp;
                outStyles[count] = st;
                count++;
                pos += Character.charCount(cp);
            }
            String repl = replacementFor(matcher.group());
            Style matchStyle = start < charStyles.size() ? charStyles.get(start) : Style.EMPTY;
            for (int r = 0; r < repl.length(); r++) {
                if (count >= outCps.length) {
                    int nextCap = outCps.length * 2;
                    outCps = java.util.Arrays.copyOf(outCps, nextCap);
                    outStyles = java.util.Arrays.copyOf(outStyles, nextCap);
                }
                outCps[count] = repl.charAt(r);
                outStyles[count] = matchStyle;
                count++;
            }
            pos = end;
        } while (matcher.find());

        while (pos < sb.length()) {
            int cp = sb.codePointAt(pos);
            Style st = charStyles.get(pos);
            if (count >= outCps.length) {
                int nextCap = outCps.length * 2;
                outCps = java.util.Arrays.copyOf(outCps, nextCap);
                outStyles = java.util.Arrays.copyOf(outStyles, nextCap);
            }
            outCps[count] = cp;
            outStyles[count] = st;
            count++;
            pos += Character.charCount(cp);
        }

        final int total = count;
        final int[] finalCps = outCps;
        final Style[] finalStyles = outStyles;
        return sink -> {
            int charPos = 0;
            for (int i = 0; i < total; i++) {
                int cp = finalCps[i];
                if (!sink.accept(charPos, finalStyles[i], cp)) {
                    return false;
                }
                charPos += Character.charCount(cp);
            }
            return true;
        };
    }

    private record StyledRun(Style style, String text) { }

    public static FormattedText spoofFormattedText(FormattedText text) {
        if (text == null) return null;
        StringBuilder full = new StringBuilder();
        List<StyledRun> rawRuns = new ArrayList<>();
        text.visit((style, content) -> {
            if (content != null && !content.isEmpty()) {
                rawRuns.add(new StyledRun(style != null ? style : Style.EMPTY, content));
                full.append(content);
            }
            return Optional.empty();
        }, Style.EMPTY);

        if (!containsTargetKeyword(full)) {
            return text;
        }
        Matcher matcher = TARGET_PATTERN.matcher(full);
        if (!matcher.find()) {
            return text;
        }

        Style[] charStyles = new Style[full.length()];
        int idx = 0;
        for (StyledRun run : rawRuns) {
            int rlen = run.text().length();
            for (int k = 0; k < rlen; k++) {
                charStyles[idx++] = run.style();
            }
        }

        List<StyledRun> outRuns = new ArrayList<>(rawRuns.size() + 4);
        int pos = 0;
        do {
            int start = matcher.start();
            int end = matcher.end();
            appendStyledSlice(outRuns, full, charStyles, pos, start);
            Style matchStyle = start < charStyles.length ? charStyles[start] : Style.EMPTY;
            appendRun(outRuns, matchStyle, replacementFor(matcher.group()));
            pos = end;
        } while (matcher.find());
        appendStyledSlice(outRuns, full, charStyles, pos, full.length());

        final List<StyledRun> finalRuns = List.copyOf(outRuns);
        return new FormattedText() {
            @Override
            public <T> Optional<T> visit(ContentConsumer<T> consumer) {
                for (StyledRun run : finalRuns) {
                    Optional<T> res = consumer.accept(run.text());
                    if (res.isPresent()) return res;
                }
                return Optional.empty();
            }

            @Override
            public <T> Optional<T> visit(StyledContentConsumer<T> consumer, Style baseStyle) {
                for (StyledRun run : finalRuns) {
                    Style merged = baseStyle == Style.EMPTY ? run.style() : run.style().applyTo(baseStyle);
                    Optional<T> res = consumer.accept(merged, run.text());
                    if (res.isPresent()) return res;
                }
                return Optional.empty();
            }
        };
    }

    private static void appendStyledSlice(List<StyledRun> out, StringBuilder full, Style[] styles, int from, int to) {
        if (from >= to) return;
        int segStart = from;
        Style cur = styles[from];
        for (int i = from + 1; i < to; i++) {
            if (!cur.equals(styles[i])) {
                appendRun(out, cur, full.substring(segStart, i));
                segStart = i;
                cur = styles[i];
            }
        }
        appendRun(out, cur, full.substring(segStart, to));
    }

    private static void appendRun(List<StyledRun> out, Style style, String segment) {
        if (segment.isEmpty()) return;
        if (!out.isEmpty()) {
            StyledRun last = out.get(out.size() - 1);
            if (last.style().equals(style)) {
                out.set(out.size() - 1, new StyledRun(style, last.text() + segment));
                return;
            }
        }
        out.add(new StyledRun(style, segment));
    }
}
