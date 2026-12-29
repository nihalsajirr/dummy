package com.dummy.assistant.language;

import com.dummy.assistant.language.Utterance.Type;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A small rule-based parser. It reads sentence structure (subject, relation, object),
 * so the same rules work for words it has never seen.
 *
 * Relations: "isa", "is" (property), "has", "can", "of:ATTR", "cmp:ADJ", "v:VERB[ PREP]".
 */
public final class Parser {

    /** Words of one clause: original spelling plus lower-case copy. */
    private static final class Words {
        final List<String> raw;
        final List<String> low = new ArrayList<String>();
        Words(List<String> raw) {
            this.raw = raw;
            for (String w : raw) low.add(w.toLowerCase(Locale.ROOT));
        }
        int size() { return raw.size(); }
        String at(int i) { return i >= 0 && i < low.size() ? low.get(i) : ""; }
        Words sub(int from, int to) { return new Words(new ArrayList<String>(raw.subList(from, to))); }
        Words from(int from) { return sub(Math.min(from, size()), size()); }
        int find(String word, int start) {
            for (int i = start; i < size(); i++) if (low.get(i).equals(word)) return i;
            return -1;
        }
    }

    /** Breaks a sentence into clauses at "and"/"but" when both sides are complete clauses. */
    public List<List<String>> clauses(String sentence) {
        List<String> tokens = Tokenizer.tokens(sentence);
        List<List<String>> out = new ArrayList<List<String>>();
        Words w = new Words(tokens);
        int start = 0;
        for (int i = 1; i < w.size() - 1; i++) {
            if ((w.at(i).equals("and") || w.at(i).equals("but"))
                    && hasVerb(w.sub(start, i)) && hasVerb(w.from(i + 1)) && !hasVerbAt(w, i + 1)) {
                int end = w.at(i - 1).equals(",") ? i - 1 : i;
                out.add(w.sub(start, end).raw);
                start = i + 1;
            }
        }
        out.add(w.from(start).raw);
        return out;
    }

    private boolean hasVerbAt(Words w, int i) {
        String t = w.at(i);
        return Lexicon.isVerb(t) && !Lexicon.looksPlural(t) && !t.equals("fly");
    }

    private boolean hasVerb(Words w) {
        for (int i = 0; i < w.size(); i++) {
            String t = w.at(i);
            if (Lexicon.COPULAS.contains(t) || t.equals("can") || t.equals("has") || t.equals("have")
                    || t.equals("do") || t.equals("does") || (i > 0 && Lexicon.isVerb(t))) return true;
        }
        return false;
    }

    public Utterance parse(List<String> tokens) {
        List<String> clean = new ArrayList<String>();
        boolean question = false;
        for (String t : tokens) {
            if (t.equals("?")) question = true; else clean.add(t);
        }
        Words w = new Words(clean);
        boolean correction = false;
        // Leading discourse words change how we treat what follows.
        while (w.size() > 1) {
            String t = w.at(0);
            if ((t.equals("no") && w.at(1).equals(",")) || t.equals("actually") || t.equals("correction")) {
                correction = true; w = w.from(1);
            } else if (t.equals(",") || t.equals("so") || t.equals("well") || t.equals("please")
                    || t.equals("also") || t.equals("ok") || t.equals("okay")) {
                w = w.from(1);
            } else if (t.equals("remember") || (t.equals("know") && w.at(1).equals("that"))) {
                w = w.from(w.at(1).equals("that") ? 2 : 1);
            } else break;
        }
        if (w.size() == 0) return new Utterance();

        Utterance u = social(w);
        if (u == null) u = command(w);
        if (u == null) {
            String first = w.at(0);
            boolean asks = question || Arrays.asList("what", "who", "where", "why", "how", "which",
                    "is", "are", "am", "can", "does", "do", "has", "have", "was").contains(first);
            // "do not ..." and "have a ..." are not questions
            u = asks ? question(w) : statement(w);
        }
        u.correction = correction;
        return u;
    }

    /** Greetings and politeness are speech acts, recognised from a short word list. */
    private Utterance social(Words w) {
        String s = Lexicon.join(w.low).replace(" ,", "").replaceAll("\\s+(dummy|there|boss)$", "");
        if (s.matches("h+i+|h+e+l+o+|he+y+|hai|hlo|yo|good (morning|afternoon|evening)")) return new Utterance(Type.GREETING);
        if (s.matches("thanks?( you)?( so much| a lot)?")) return new Utterance(Type.THANKS);
        if (s.matches("bye+|goodbye|good night|see (you|ya)( later)?")) return new Utterance(Type.FAREWELL);
        if (s.matches("yes|yeah|yep|confirm")) return new Utterance(Type.CONFIRM);
        return null;
    }

    private Utterance command(Words w) {
        String first = w.at(0);
        if (first.equals("forget") || first.equals("delete")) {
            Words rest = w.from(w.at(1).equals("about") ? 2 : 1);
            String s = Lexicon.join(rest.low);
            if (s.matches("everything|all|all (of )?(it|that|my (data|memory))")) return new Utterance(Type.FORGET_ALL);
            if (s.matches("that|it|the last (thing|one|fact)")) return new Utterance(Type.FORGET_LAST);
            Utterance u = new Utterance(Type.FORGET);
            attributeOrNoun(u, rest);
            return u.subject == null ? new Utterance() : u;
        }
        if (first.equals("call") && w.at(1).equals("me") && w.size() > 2) {
            Utterance u = new Utterance(Type.STATEMENT);
            u.subject = user();
            u.relation = "of:name";
            u.object = phrase(w.from(2));
            u.correction = true;
            return u;
        }
        if (first.equals("tell") && w.at(1).equals("me") && w.at(2).equals("about") && w.size() > 3) {
            Utterance u = new Utterance(Type.DESCRIBE);
            u.subject = noun(w.from(3));
            return u;
        }
        return null;
    }

    // ---------------------------------------------------------------- questions

    private Utterance question(Words w) {
        String first = w.at(0);
        String all = Lexicon.join(w.low);
        if (all.startsWith("how are you")) return new Utterance(Type.STATE);
        if (all.matches("what did i (just )?(say|tell you)( before| last)?")) return new Utterance(Type.HISTORY);
        if (all.matches("what (all )?do you (know|remember)")) return new Utterance(Type.KNOWLEDGE);
        if (all.startsWith("what do you know about ") || all.startsWith("what do you remember about ")) {
            Utterance u = new Utterance(Type.DESCRIBE);
            u.subject = noun(w.from(6));
            return u;
        }
        if ((first.equals("what") || first.equals("how")) && w.at(1).equals("about") && w.size() > 2) {
            Utterance u = new Utterance(Type.FOLLOWUP);
            u.subject = noun(w.from(2));
            return u;
        }
        if (all.startsWith("how old ") && w.size() > 3) {
            Utterance u = new Utterance(Type.ATTRIBUTE);
            u.subject = noun(w.from(3));
            u.relation = "of:age";
            return u;
        }
        if (first.equals("why")) {
            Utterance u = yesNo(w.from(1));
            u.why = true;
            return u;
        }
        if (first.equals("where")) return where(w);
        if (first.equals("what") || first.equals("who") || first.equals("which")) return wh(w);
        return yesNo(w);
    }

    private Utterance where(Words w) {
        Utterance u = new Utterance(Type.FIND_OBJECT);
        if (Lexicon.COPULAS.contains(w.at(1)) && w.size() > 2) {
            u.subject = noun(w.from(2));
            u.relation = "v:be in";
            return u;
        }
        if ((w.at(1).equals("do") || w.at(1).equals("does")) && w.size() > 3) {
            u.subject = noun(w.sub(2, w.size() - 1));
            u.relation = "v:" + Lexicon.verbBase(w.at(w.size() - 1)) + " in";
            return u;
        }
        return new Utterance();
    }

    private Utterance wh(Words w) {
        Utterance u = new Utterance();
        if (w.size() < 2) return u;
        String second = w.at(1);
        if (Lexicon.COPULAS.contains(second) && w.size() > 2) {
            String third = w.at(2);
            int or = w.find("or", 3);
            if (or > 0 && isComparative(third)) {
                int a = w.at(3).equals(",") ? 4 : 3;
                if (or > a) {
                    u.type = Type.CHOICE;
                    u.relation = "cmp:" + third;
                    u.subject = noun(w.sub(a, or));
                    u.other = noun(w.from(or + 1));
                    return u;
                }
            }
            if (third.equals("the") && w.size() == 4 && w.at(3).endsWith("est")) {
                u.type = Type.SUPERLATIVE;
                u.relation = "cmp:" + w.at(3).substring(0, w.at(3).length() - 2) + "r";
                return u;
            }
            attributeOrNoun(u, w.from(2));
            u.type = u.relation == null ? Type.DESCRIBE : Type.ATTRIBUTE;
            return u;
        }
        if (second.equals("can")) {
            if (w.size() > 3 && w.at(w.size() - 1).equals("do")) {
                u.type = Type.FIND_OBJECT;
                u.subject = noun(w.sub(2, w.size() - 1));
                u.relation = "can";
            } else if (w.size() > 2) {
                u.type = Type.FIND_SUBJECT;
                u.relation = "can";
                u.object = action(w.from(2));
            }
            return u;
        }
        if ((second.equals("do") || second.equals("does")) && w.size() > 3) {
            int v = verbIndex(w, 3);
            if (v < 0) v = w.size() - 1;
            u.type = Type.FIND_OBJECT;
            u.subject = noun(w.sub(2, v));
            u.relation = relationFor(Lexicon.join(w.from(v).low));
            return u;
        }
        if (w.size() > 2 && (second.equals("has") || second.equals("have") || Lexicon.isVerb(second))) {
            u.type = Type.FIND_SUBJECT;
            int o = 2;
            String rel = relationFor(second);
            if (rel.startsWith("v:") && Lexicon.PREPOSITIONS.contains(w.at(2)) && w.size() > 3) {
                rel = rel + " " + w.at(2);
                o = 3;
            }
            u.relation = rel;
            u.object = noun(w.from(o));
        }
        return u;
    }

    private Utterance yesNo(Words w) {
        Utterance u = new Utterance();
        if (w.size() < 3) return u;
        u.type = Type.YESNO;
        String first = w.at(0);
        if (Lexicon.COPULAS.contains(first)) {
            Words rest = w.from(1);
            int not = rest.find("not", 0);
            if (not >= 0) { List<String> r = new ArrayList<String>(rest.raw); r.remove(not); rest = new Words(r); }
            int than = rest.find("than", 0);
            if (than > 1) {
                u.subject = noun(rest.sub(0, than - 1));
                u.relation = "cmp:" + rest.at(than - 1);
                u.object = noun(rest.from(than + 1));
                return u;
            }
            int split = predicateStart(rest);
            if (split <= 0 || split >= rest.size()) return new Utterance();
            complement(u, rest.sub(0, split), rest.from(split));
            return u;
        }
        if (first.equals("can")) {
            int v = verbIndex(w, 2);
            if (v < 0) v = w.size() - 1;
            u.subject = noun(w.sub(1, v));
            u.relation = "can";
            u.object = action(w.from(v));
            return u;
        }
        int v = verbIndex(w, 2);
        if (v < 0 || v == w.size() - 1) return new Utterance();
        u.subject = noun(w.sub(1, v));
        u.relation = relationFor(w.at(v));
        int o = v + 1;
        if (u.relation.startsWith("v:") && Lexicon.PREPOSITIONS.contains(w.at(o)) && o + 1 < w.size()) {
            u.relation += " " + w.at(o);
            o++;
        }
        u.object = object(w.from(o), u.relation);
        return u;
    }

    /** Where the predicate begins in "[the sky] [blue]" or "[Tom] [a cat]". */
    private int predicateStart(Words w) {
        for (int i = w.size() - 1; i > 0; i--) {
            String t = w.at(i);
            if ((t.equals("a") || t.equals("an") || t.equals("the") || Lexicon.PREPOSITIONS.contains(t))
                    && !w.at(i - 1).equals("of")) return i;
        }
        return w.size() - 1;
    }

    // ---------------------------------------------------------------- statements

    private Utterance statement(Words w) {
        Utterance u = new Utterance();
        boolean negated = false;
        if (w.at(0).equals("no")) { negated = true; w = w.from(1); }
        int v = -1;
        for (int i = 1; i < w.size(); i++) {
            String t = w.at(i);
            if (Lexicon.COPULAS.contains(t) || t.equals("can") || t.equals("has") || t.equals("have")
                    || t.equals("do") || t.equals("does") || t.equals("never") || Lexicon.isVerb(t)) { v = i; break; }
        }
        // After I/you/we, the next word is a verb even if it is new to us: "I juggle pins".
        if (v < 0 && w.size() > 2 && (w.at(0).equals("i") || w.at(0).equals("you"))) v = 1;
        if (v < 1 || v >= w.size() - 1) return u;

        Words subject = w.sub(0, v);
        String verb = w.at(v);
        int i = v + 1;
        if (verb.equals("never")) { negated = true; verb = w.at(i); i++; }
        if (verb.equals("do") || verb.equals("does")) {
            if (!w.at(i).equals("not") || i + 1 >= w.size()) return u;
            negated = true;
            verb = w.at(i + 1);
            i += 2;
        }
        while (w.at(i).equals("not") || w.at(i).equals("never")) { negated = !negated; i++; }
        if (i >= w.size()) return u;

        u.type = Type.STATEMENT;
        u.negated = negated;
        Words rest = w.from(i);

        if (Lexicon.COPULAS.contains(verb)) {
            int than = rest.find("than", 0);
            if (than > 0) {
                u.subject = noun(subject);
                String adj = rest.at(than - 1);
                Term left = u.subject, right = noun(rest.from(than + 1));
                if (Lexicon.isReversed(adj)) { Term t = left; left = right; right = t; }
                u.subject = left;
                u.object = right;
                u.relation = "cmp:" + Lexicon.canonicalComparative(adj);
                return u;
            }
            complement(u, subject, rest);
            return u;
        }
        u.subject = noun(subject);
        if (verb.equals("can")) {
            u.relation = "can";
            u.object = action(rest);
            return u;
        }
        u.relation = relationFor(verb);
        if (u.relation.startsWith("v:") && Lexicon.PREPOSITIONS.contains(rest.at(0)) && rest.size() > 1) {
            u.relation += " " + rest.at(0);
            rest = rest.from(1);
        }
        List<Words> parts = list(rest);
        u.object = object(parts.get(0), u.relation);
        for (int p = 1; p < parts.size(); p++) u.more.add(object(parts.get(p), u.relation));
        return u;
    }

    /** Fills relation and object from what follows "is"/"are". */
    private void complement(Utterance u, Words subject, Words rest) {
        Words s = subject;
        // "the capital of France is Paris" / "my name is Sam" / "Tom's age is 4"
        Utterance head = new Utterance();
        attributeOrNoun(head, s);
        if (head.relation != null) {
            u.subject = head.subject;
            u.relation = head.relation;
            u.object = phrase(rest);
            return;
        }
        u.subject = head.subject;
        // "Paris is the capital of France"
        int of = rest.find("of", 1);
        if (rest.at(0).equals("the") && of > 1 && of < rest.size() - 1) {
            u.object = phrase(subject);
            u.relation = "of:" + Lexicon.join(rest.sub(1, of).low);
            u.subject = noun(rest.from(of + 1));
            return;
        }
        if ((u.subject.key.equals(Term.USER) || u.subject.key.equals(Term.SELF))
                && rest.size() >= 2 && rest.at(1).startsWith("year")) {
            u.relation = "of:age";
            u.object = phrase(rest);
            return;
        }
        String first = rest.at(0);
        if (Lexicon.PREPOSITIONS.contains(first) && rest.size() > 1) {
            u.relation = "v:be " + first;
            u.object = object(rest.from(1), u.relation);
            return;
        }
        if ((first.equals("a") || first.equals("an")) && rest.size() > 1) {
            u.relation = "isa";
            u.object = noun(rest.from(1));
            return;
        }
        List<Words> parts = list(rest);
        Words head1 = parts.get(0);
        boolean plural = Lexicon.looksPlural(head1.at(head1.size() - 1))
                && !u.subject.key.equals(Term.USER) && !u.subject.key.equals(Term.SELF);
        u.relation = plural ? "isa" : "is";
        u.object = plural ? noun(head1) : phrase(head1);
        for (int p = 1; p < parts.size(); p++) u.more.add(plural ? noun(parts.get(p)) : phrase(parts.get(p)));
    }

    // ---------------------------------------------------------------- phrases

    /** Sets subject, and relation when the phrase names an attribute such as "my age". */
    private void attributeOrNoun(Utterance u, Words w) {
        if (w.size() >= 2 && (w.at(0).equals("my") || w.at(0).equals("your"))) {
            u.subject = w.at(0).equals("my") ? user() : self();
            u.relation = "of:" + Lexicon.join(w.from(1).low);
            return;
        }
        int poss = w.find("'s", 1);
        if (poss > 0 && poss < w.size() - 1) {
            u.subject = noun(w.sub(0, poss));
            u.relation = "of:" + Lexicon.join(w.from(poss + 1).low);
            return;
        }
        int of = w.find("of", 1);
        if (w.at(0).equals("the") && of > 1 && of < w.size() - 1) {
            u.subject = noun(w.from(of + 1));
            u.relation = "of:" + Lexicon.join(w.sub(1, of).low);
            return;
        }
        u.subject = noun(w);
    }

    /** A thing: determiners removed, head noun made singular. */
    private Term noun(Words w) {
        if (w.size() == 1) {
            String t = w.at(0);
            if (t.equals("i") || t.equals("me")) return user();
            if (t.equals("you") || t.equals("yourself")) return self();
            if (t.equals("myself")) return user();
        }
        boolean determined = false;
        boolean definite = false;
        int i = 0;
        while (i < w.size() - 1 && Lexicon.DETERMINERS.contains(w.at(i))) {
            if (w.at(i).equals("the")) definite = true; else determined = true;
            i++;
        }
        Words core = w.from(i);
        if (core.size() == 0) return new Term("", "", false);
        List<String> key = new ArrayList<String>(core.low);
        List<String> show = new ArrayList<String>(core.raw);
        int last = key.size() - 1;
        String single = Lexicon.singular(key.get(last));
        boolean plural = !single.equals(key.get(last));
        if (plural) { key.set(last, single); show.set(last, single); }
        String shown = Lexicon.join(show);
        // A capitalised word with no "a" is treated as a name.
        boolean name = !determined && Character.isUpperCase(shown.charAt(0))
                && (!plural || w.size() == 1 && i > 0);
        if (!name) shown = shown.toLowerCase(Locale.ROOT);
        boolean kind = !name && (determined || plural);
        if (definite && !kind && !name) shown = "the " + shown;
        return new Term(Lexicon.join(key), shown, kind);
    }

    /** A value or description, kept as written. */
    private Term phrase(Words w) {
        String s = Lexicon.join(w.raw).replace(" ,", ",");
        return new Term(s.toLowerCase(Locale.ROOT), s, false);
    }

    /** An ability such as "fly" or "climb trees". */
    private Term action(Words w) {
        String s = Lexicon.join(w.low);
        return new Term(s, s, false);
    }

    /** The object of a verb: matched without determiners, spoken as written. */
    private Term object(Words w, String relation) {
        if (w.size() == 1 && (w.at(0).equals("me") || w.at(0).equals("i"))) return user();
        if (w.size() == 1 && w.at(0).equals("you")) return self();
        Term n = noun(w);
        String shown = Lexicon.join(w.raw);
        if (w.size() > 0 && Lexicon.DETERMINERS.contains(w.at(0))) shown = Lexicon.join(w.low);
        return new Term(n.key, shown, n.common);
    }

    /** Splits "mango, banana and apple" into items. */
    private List<Words> list(Words w) {
        List<Words> out = new ArrayList<Words>();
        int start = 0;
        for (int i = 0; i < w.size(); i++) {
            if (w.at(i).equals("and") || w.at(i).equals(",")) {
                if (i > start) out.add(w.sub(start, i));
                start = i + 1;
            }
        }
        if (start < w.size()) out.add(w.from(start));
        if (out.isEmpty()) out.add(w);
        return out;
    }

    private int verbIndex(Words w, int from) {
        for (int i = from; i < w.size(); i++) {
            if (w.at(i).equals("have") || w.at(i).equals("has") || Lexicon.isVerb(w.at(i))) return i;
        }
        return -1;
    }

    private String relationFor(String verb) {
        if (verb.equals("has") || verb.equals("have")) return "has";
        int space = verb.indexOf(' ');
        if (space < 0) return "v:" + Lexicon.verbBase(verb);
        return "v:" + Lexicon.verbBase(verb.substring(0, space)) + verb.substring(space);
    }

    private static boolean isComparative(String w) {
        return w.length() > 3 && w.endsWith("er");
    }

    private static Term user() { return new Term(Term.USER, "you", false); }

    private static Term self() { return new Term(Term.SELF, "I", false); }
}
