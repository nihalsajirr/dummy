package com.dummy.assistant.knowledge;

import com.dummy.assistant.language.Term;

import java.util.ArrayList;
import java.util.List;

/** Stores facts and answers lookups. It never guesses: absent means unknown. */
public final class KnowledgeBase {
    private final List<Fact> facts = new ArrayList<Fact>();

    /** What changed when a fact was learned. */
    public static final class Change {
        public boolean alreadyKnown;
        public final List<Fact> replaced = new ArrayList<Fact>();
    }

    public void addBuiltIn(Fact f) { facts.add(f); }

    /**
     * Adds a taught fact. A newer statement wins over one it contradicts.
     * Attributes ("my name") hold one value; a correction also replaces properties and kinds.
     */
    public Change learn(Fact f, boolean correction) {
        Change change = new Change();
        for (int i = facts.size() - 1; i >= 0; i--) {
            Fact old = facts.get(i);
            if (!old.taught || !old.subject.key.equals(f.subject.key) || !old.relation.equals(f.relation)) continue;
            boolean same = old.object.key.equals(f.object.key);
            if (same && old.negated == f.negated) {
                change.alreadyKnown = true;
                return change;
            }
            boolean singleValue = f.relation.startsWith("of:") && !f.negated;
            if (same || singleValue || (correction && !f.negated && !old.negated)) {
                change.replaced.add(old);
                facts.remove(i);
            }
        }
        facts.add(f);
        return change;
    }

    /** Facts about a subject with a relation. Taught facts override built-in ones. */
    public List<Fact> about(String subject, String relation) {
        List<Fact> taught = new ArrayList<Fact>();
        List<Fact> builtIn = new ArrayList<Fact>();
        for (Fact f : facts) {
            if (f.subject.key.equals(subject) && (relation == null || f.relation.equals(relation))) {
                (f.taught ? taught : builtIn).add(f);
            }
        }
        for (Fact b : builtIn) {
            boolean overridden = false;
            for (Fact t : taught) {
                if (t.sameContent(b) || (b.relation.startsWith("of:") && t.relation.equals(b.relation))) overridden = true;
            }
            if (!overridden) taught.add(b);
        }
        return taught;
    }

    public List<Fact> all() { return facts; }

    public List<Fact> taught() {
        List<Fact> out = new ArrayList<Fact>();
        for (Fact f : facts) if (f.taught) out.add(f);
        return out;
    }

    public boolean mentions(String key) {
        for (Fact f : facts) if (f.subject.key.equals(key) || f.object.key.equals(key)) return true;
        return false;
    }

    /** The stored form of a term, so "tom" is spoken back as "Tom". */
    public Term known(Term t) {
        for (Fact f : facts) if (f.subject.key.equals(t.key)) return f.subject;
        for (Fact f : facts) if (f.object.key.equals(t.key)) return f.object;
        return t;
    }

    public List<Fact> forget(String subject, String relation) {
        List<Fact> removed = new ArrayList<Fact>();
        for (int i = facts.size() - 1; i >= 0; i--) {
            Fact f = facts.get(i);
            boolean hit = relation == null
                    ? f.subject.key.equals(subject) || f.object.key.equals(subject)
                    : f.subject.key.equals(subject) && f.relation.equals(relation);
            if (f.taught && hit) { removed.add(f); facts.remove(i); }
        }
        return removed;
    }

    public boolean remove(Fact f) { return facts.remove(f); }
}
