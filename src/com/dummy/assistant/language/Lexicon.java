package com.dummy.assistant.language;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The hand-written grammar knowledge: closed-class words, common verbs and morphology.
 * This is programmed by us, not learned.
 */
public final class Lexicon {
    public static final Set<String> DETERMINERS = set("a an the this these those some any all every each");
    public static final Set<String> PREPOSITIONS = set("in on at from near inside to with for");
    public static final Set<String> PRONOUNS_CONTEXT = set("it they them he she him her");
    public static final Set<String> COPULAS = set("is are am was were");
    public static final Set<String> VERBS = set(
            "like love hate enjoy prefer want need eat drink live work study play own drive ride speak make "
            + "read write watch chase fear know use build sell buy teach learn grow produce contain cause orbit "
            + "lay fly swim run walk jump climb bark purr sing talk think sleep breathe see hear help give go come "
            + "visit cook draw paint code program dance belong reason remember calculate hunt protect");

    private static final Map<String, String> IRREGULAR = new HashMap<String, String>();
    private static final Map<String, String> OPPOSITE = new HashMap<String, String>();
    static {
        String[] plural = {"people", "person", "children", "child", "men", "man", "women", "woman",
                "mice", "mouse", "feet", "foot", "teeth", "tooth", "geese", "goose", "leaves", "leaf",
                "wolves", "wolf", "knives", "knife", "lives", "life", "movies", "movie", "cookies", "cookie"};
        for (int i = 0; i < plural.length; i += 2) IRREGULAR.put(plural[i], plural[i + 1]);
        String[] cmp = {"taller", "shorter", "bigger", "smaller", "larger", "tinier", "older", "younger",
                "faster", "slower", "heavier", "lighter", "hotter", "colder", "stronger", "weaker",
                "longer", "briefer", "higher", "lower", "richer", "poorer"};
        // key = the reverse form, value = the form we store
        for (int i = 0; i < cmp.length; i += 2) OPPOSITE.put(cmp[i + 1], cmp[i]);
    }

    private Lexicon() {}

    private static Set<String> set(String words) {
        return new HashSet<String>(Arrays.asList(words.split(" ")));
    }

    public static String singular(String w) {
        String irregular = IRREGULAR.get(w);
        if (irregular != null) return irregular;
        if (w.length() < 4 || w.endsWith("ss") || w.endsWith("us") || w.endsWith("is")) return w;
        if (w.endsWith("ies")) return w.substring(0, w.length() - 3) + "y";
        if (w.matches(".*(ch|sh|ss|x|o)es")) return w.substring(0, w.length() - 2);
        if (w.endsWith("s")) return w.substring(0, w.length() - 1);
        return w;
    }

    public static boolean looksPlural(String w) {
        return !singular(w).equals(w);
    }

    /** Base form of a verb, e.g. studies -> study, likes -> like. */
    public static String verbBase(String w) {
        if (VERBS.contains(w)) return w;
        if (w.equals("has")) return "have";
        if (w.endsWith("ies") && VERBS.contains(w.substring(0, w.length() - 3) + "y")) return w.substring(0, w.length() - 3) + "y";
        if (w.endsWith("es") && VERBS.contains(w.substring(0, w.length() - 2))) return w.substring(0, w.length() - 2);
        if (w.endsWith("s") && VERBS.contains(w.substring(0, w.length() - 1))) return w.substring(0, w.length() - 1);
        return w;
    }

    public static boolean isVerb(String w) {
        return VERBS.contains(verbBase(w));
    }

    /** he/she/it form of a base verb. */
    public static String thirdPerson(String base) {
        if (base.equals("have")) return "has";
        if (base.matches(".*[^aeiou]y")) return base.substring(0, base.length() - 1) + "ies";
        if (base.matches(".*(ch|sh|ss|x|o)")) return base + "es";
        return base + "s";
    }

    /** The stored form of a comparative, and whether the two sides must be swapped. */
    public static String canonicalComparative(String w) {
        String c = OPPOSITE.get(w);
        return c == null ? w : c;
    }

    public static boolean isReversed(String w) {
        return OPPOSITE.containsKey(w);
    }

    public static String article(String noun) {
        String n = noun.toLowerCase(java.util.Locale.ROOT);
        if (n.startsWith("hour") || n.startsWith("honest")) return "an";
        if (n.startsWith("uni") || n.startsWith("use") || n.startsWith("one")) return "a";
        return !n.isEmpty() && "aeiou".indexOf(n.charAt(0)) >= 0 ? "an" : "a";
    }

    public static String join(List<String> words) {
        StringBuilder b = new StringBuilder();
        for (String w : words) {
            if (w.equals("'s")) b.append(w);
            else { if (b.length() > 0) b.append(' '); b.append(w); }
        }
        return b.toString();
    }
}
