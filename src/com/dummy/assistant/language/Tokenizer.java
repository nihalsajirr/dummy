package com.dummy.assistant.language;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Splits raw text into sentences and word/number/symbol tokens. Case is kept. */
public final class Tokenizer {
    private static final Pattern TOKEN =
            Pattern.compile("\\d+(?:\\.\\d+)?|[\\p{L}\\p{M}]+(?:'[\\p{L}]+)?|[-+*/()^×÷=,?]");

    private Tokenizer() {}

    /** A full stop only ends a sentence when followed by space or end, so 3.5 survives. */
    public static List<String> sentences(String text) {
        List<String> out = new ArrayList<String>();
        for (String s : text.replace('’', '\'').split("(?<=[.!?;])\\s+|\\n+")) {
            String t = s.trim().replaceAll("[.!;]+$", "").trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    public static List<String> tokens(String sentence) {
        List<String> out = new ArrayList<String>();
        Matcher m = TOKEN.matcher(sentence.replace('’', '\''));
        while (m.find()) expand(m.group(), out);
        return out;
    }

    private static void expand(String word, List<String> out) {
        String w = word.toLowerCase(java.util.Locale.ROOT);
        if (w.equals("can't") || w.equals("cannot") || w.equals("cant")) { out.add("can"); out.add("not"); }
        else if (w.equals("won't")) { out.add("will"); out.add("not"); }
        else if (w.endsWith("n't")) { out.add(word.substring(0, word.length() - 3)); out.add("not"); }
        else if (w.equals("i'm") || w.equals("im")) { out.add("I"); out.add("am"); }
        else if (w.endsWith("'re")) { out.add(word.substring(0, word.length() - 3)); out.add("are"); }
        else if (w.equals("whats") || w.equals("whos") || w.equals("wheres")) { out.add(word.substring(0, word.length() - 1)); out.add("is"); }
        else if (w.matches("(it|he|she|that|what|who|where|how|there)'s")) { out.add(word.substring(0, word.length() - 2)); out.add("is"); }
        else if (w.endsWith("'s")) { out.add(word.substring(0, word.length() - 2)); out.add("'s"); }
        else out.add(word);
    }
}
