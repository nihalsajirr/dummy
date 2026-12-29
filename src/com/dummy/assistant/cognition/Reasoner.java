package com.dummy.assistant.cognition;

import com.dummy.assistant.knowledge.Fact;
import com.dummy.assistant.knowledge.KnowledgeBase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/** Logical inference over the knowledge base: inheritance, exceptions and ordering. */
public final class Reasoner {
    private final KnowledgeBase kb;

    public Reasoner(KnowledgeBase kb) { this.kb = kb; }

    /** An answer with the chain of facts that proves it. truth == null means unknown. */
    public static final class Proof {
        public Boolean truth;
        public final List<Fact> steps = new ArrayList<Fact>();
        public Fact conclusion;
    }

    /**
     * Every kind the subject belongs to, nearest first (breadth-first over "isa"),
     * mapped to the chain of facts that leads there.
     */
    public Map<String, List<Fact>> kinds(String subject) {
        Map<String, List<Fact>> seen = new LinkedHashMap<String, List<Fact>>();
        seen.put(subject, new ArrayList<Fact>());
        LinkedList<String> queue = new LinkedList<String>();
        queue.add(subject);
        while (!queue.isEmpty()) {
            String now = queue.removeFirst();
            for (Fact f : kb.about(now, "isa")) {
                if (f.negated || seen.containsKey(f.object.key)) continue;
                List<Fact> chain = new ArrayList<Fact>(seen.get(now));
                chain.add(f);
                seen.put(f.object.key, chain);
                queue.add(f.object.key);
            }
        }
        return seen;
    }

    public Proof isA(String subject, String kind) {
        Proof p = new Proof();
        Map<String, List<Fact>> kinds = kinds(subject);
        for (Map.Entry<String, List<Fact>> e : kinds.entrySet()) {
            for (Fact f : kb.about(e.getKey(), "isa")) {
                if (f.negated && f.object.key.equals(kind)) {
                    p.truth = false;
                    p.steps.addAll(e.getValue());
                    p.conclusion = f;
                    p.steps.add(f);
                    return p;
                }
            }
        }
        if (kinds.containsKey(kind) && !kind.equals(subject)) {
            p.truth = true;
            p.steps.addAll(kinds.get(kind));
            p.conclusion = p.steps.get(p.steps.size() - 1);
        }
        return p;
    }

    /**
     * Does subject have relation-object, directly or inherited? The most specific
     * level decides, so "penguins cannot fly" beats "birds can fly".
     */
    public Proof holds(String subject, String relation, String object) {
        Proof p = new Proof();
        for (Map.Entry<String, List<Fact>> e : kinds(subject).entrySet()) {
            for (Fact f : kb.about(e.getKey(), relation)) {
                if (matches(f.object.key, object)) {
                    p.truth = !f.negated;
                    p.steps.addAll(e.getValue());
                    p.steps.add(f);
                    p.conclusion = f;
                    return p;
                }
            }
        }
        return p;
    }

    /** All objects for a relation, own and inherited, with exceptions applied. */
    public List<Fact> objects(String subject, String relation) {
        Map<String, Fact> found = new LinkedHashMap<String, Fact>();
        for (String kind : kinds(subject).keySet()) {
            for (Fact f : kb.about(kind, relation)) {
                if (!found.containsKey(f.object.key)) found.put(f.object.key, f);
            }
        }
        return new ArrayList<Fact>(found.values());
    }

    /** Is a greater than b on this scale? Follows chains: a&gt;b and b&gt;c means a&gt;c. */
    public List<Fact> greater(String relation, String a, String b) {
        Map<String, List<Fact>> seen = new LinkedHashMap<String, List<Fact>>();
        seen.put(a, new ArrayList<Fact>());
        LinkedList<String> queue = new LinkedList<String>();
        queue.add(a);
        while (!queue.isEmpty()) {
            String now = queue.removeFirst();
            for (Fact f : kb.about(now, relation)) {
                if (f.negated || seen.containsKey(f.object.key)) continue;
                List<Fact> chain = new ArrayList<Fact>(seen.get(now));
                chain.add(f);
                if (f.object.key.equals(b)) return chain;
                seen.put(f.object.key, chain);
                queue.add(f.object.key);
            }
        }
        return null;
    }

    private static boolean matches(String stored, String asked) {
        // "climb trees" answers "can it climb"
        return stored.equals(asked) || stored.startsWith(asked + " ");
    }
}
