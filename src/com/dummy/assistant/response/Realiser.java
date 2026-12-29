package com.dummy.assistant.response;

import com.dummy.assistant.knowledge.Fact;
import com.dummy.assistant.language.Lexicon;
import com.dummy.assistant.language.Term;

import java.util.List;

/**
 * Turns facts back into English. No sentence about the world is stored; each one is
 * assembled here from subject, relation and object, with agreement and person.
 */
public final class Realiser {

    public String name(Term t) {
        if (t.key.equals(Term.USER)) return "you";
        if (t.key.equals(Term.SELF)) return "I";
        return t.common ? Lexicon.article(t.display) + " " + t.display : t.display;
    }

    private static boolean plainPlural(Term t) {
        return t.key.equals(Term.USER) || t.key.equals(Term.SELF);
    }

    public String be(Term t) {
        if (t.key.equals(Term.SELF)) return "am";
        return t.key.equals(Term.USER) ? "are" : "is";
    }

    private String verb(Term subject, String base, boolean negated) {
        boolean plain = plainPlural(subject);
        if (negated) return (plain ? "do not " : "does not ") + base;
        return plain ? base : Lexicon.thirdPerson(base);
    }

    private String possessive(Term owner, String attribute) {
        if (owner.key.equals(Term.USER)) return "your " + attribute;
        if (owner.key.equals(Term.SELF)) return "my " + attribute;
        return "the " + attribute + " of " + name(owner);
    }

    /** A clause without capital letter or full stop. */
    public String clause(Term s, String relation, Term o, boolean negated) {
        String not = negated ? " not" : "";
        if (relation.startsWith("of:")) {
            return possessive(s, relation.substring(3)) + " is" + not + " " + value(o);
        }
        String subject = name(s);
        if (relation.equals("isa")) {
            return subject + " " + be(s) + not + " " + Lexicon.article(o.display) + " " + o.display;
        }
        if (relation.equals("is")) return subject + " " + be(s) + not + " " + value(o);
        if (relation.equals("can")) return subject + (negated ? " cannot " : " can ") + value(o);
        if (relation.startsWith("cmp:")) {
            return subject + " " + be(s) + not + " " + relation.substring(4) + " than " + value(o);
        }
        if (relation.equals("has")) return subject + " " + verb(s, "have", negated) + " " + value(o);
        String v = relation.substring(2);
        int space = v.indexOf(' ');
        String base = space < 0 ? v : v.substring(0, space);
        String prep = space < 0 ? "" : v.substring(space);
        if (base.equals("be")) return subject + " " + be(s) + not + prep + " " + value(o);
        return subject + " " + verb(s, base, negated) + prep + " " + value(o);
    }

    private String value(Term o) {
        if (o.key.equals(Term.USER)) return "you";
        if (o.key.equals(Term.SELF)) return "me";
        return o.display;
    }

    public String clause(Fact f) { return clause(f.subject, f.relation, f.object, f.negated); }

    public String sentence(String clause) {
        if (clause.isEmpty()) return clause;
        return Character.toUpperCase(clause.charAt(0)) + clause.substring(1) + ".";
    }

    /** "a, b and c" */
    public String series(List<String> items) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) b.append(i == items.size() - 1 ? " and " : ", ");
            b.append(items.get(i));
        }
        return b.toString();
    }

    /** "because a, and b" from a proof chain. */
    public String chain(List<Fact> steps) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) b.append(i == steps.size() - 1 ? ", and " : ", ");
            b.append(clause(steps.get(i)));
        }
        return b.toString();
    }
}
