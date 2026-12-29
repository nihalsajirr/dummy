package com.dummy.assistant.cognition;

import com.dummy.assistant.knowledge.Fact;
import com.dummy.assistant.knowledge.KnowledgeBase;
import com.dummy.assistant.language.Lexicon;
import com.dummy.assistant.language.Parser;
import com.dummy.assistant.language.Term;
import com.dummy.assistant.language.Tokenizer;
import com.dummy.assistant.language.Utterance;
import com.dummy.assistant.language.Utterance.Type;
import com.dummy.assistant.memory.MemoryStore;
import com.dummy.assistant.neural.NeuralLab;
import com.dummy.assistant.response.Realiser;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Coordinates the modules: language -> reasoning over knowledge and memory -> response.
 * New abilities (voice, vision, research, robotics) plug in as Skills.
 * Not thread safe: call respond() from one thread.
 */
public final class Brain {

    /** An extra ability. Return null to leave the message to someone else. */
    public interface Skill {
        String handle(String message);
    }

    private final Parser parser = new Parser();
    private final KnowledgeBase kb = new KnowledgeBase();
    private final Reasoner reasoner = new Reasoner(kb);
    private final Realiser say = new Realiser();
    private final MemoryStore memory;
    private final NeuralLab lab;
    private final List<Skill> skills = new ArrayList<Skill>();

    // conversation context
    private Term topic;
    private Utterance lastQuestion;
    private Fact lastTaught;
    private boolean awaitingWipe;

    public Brain(MemoryStore memory, NeuralLab lab, List<String> builtInKnowledge) {
        this.memory = memory;
        this.lab = lab;
        for (String line : builtInKnowledge) {
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            Utterance u = parser.parse(Tokenizer.tokens(line));
            if (u.type == Type.STATEMENT) {
                for (Fact f : facts(u, false)) kb.addBuiltIn(f);
            }
        }
        for (Fact f : memory.loadFacts()) kb.learn(f, false);
        skills.add(new NeuralSkill());
        skills.add(new MathSkill());
    }

    public void addSkill(Skill s) { skills.add(s); }

    public String respond(String message) {
        String text = message.trim();
        if (text.isEmpty()) return "";
        if (text.length() > 1000) return "That is longer than I can analyse. Please send shorter sentences.";
        try {
            String reply = null;
            boolean wiping = awaitingWipe;
            for (Skill s : skills) {
                reply = s.handle(text);
                if (reply != null) break;
            }
            if (reply == null) reply = converse(text, wiping);
            awaitingWipe = awaitingWipe && !wiping;
            // commands that delete memory are not themselves remembered
            if (!text.toLowerCase(Locale.ROOT).matches("(forget|delete|yes|confirm)\\b.*")) memory.addHistory(text);
            return reply;
        } catch (IOException e) {
            return "I could not save to memory: " + e.getMessage();
        }
    }

    private String converse(String text, boolean wiping) throws IOException {
        StringBuilder out = new StringBuilder();
        int handled = 0;
        String previous = null;
        for (String sentence : Tokenizer.sentences(text)) {
            for (List<String> clause : parser.clauses(sentence)) {
                if (clause.isEmpty()) continue;
                if (++handled > 6) return out.append("\nI only handle six clauses at a time.").toString();
                Utterance u = parser.parse(clause);
                String r;
                if (u.type == Type.CONFIRM && wiping) r = wipe();
                else r = answer(u, Lexicon.join(clause));
                if (r.equals(previous)) continue;
                previous = r;
                if (out.length() > 0) out.append('\n');
                out.append(r);
            }
        }
        return out.length() == 0 ? unknown(text) : out.toString();
    }

    private String answer(Utterance u, String original) throws IOException {
        if (u.type == Type.FOLLOWUP) {
            if (lastQuestion == null) {
                Utterance d = new Utterance(Type.DESCRIBE);
                d.subject = u.subject;
                u = d;
            } else {
                Utterance again = copy(lastQuestion);
                again.subject = u.subject;
                u = again;
            }
        }
        if (!resolvePronouns(u)) return "I don't know what \"" + original + "\" refers to yet. Please name it.";

        switch (u.type) {
            case STATEMENT: return learn(u);
            case DESCRIBE: remember(u); return describe(u.subject);
            case ATTRIBUTE: remember(u); return attribute(u);
            case YESNO: remember(u); return yesNo(u);
            case FIND_OBJECT: remember(u); return findObject(u);
            case FIND_SUBJECT: lastQuestion = null; return findSubject(u);
            case CHOICE: return choose(u);
            case SUPERLATIVE: return superlative(u);
            case KNOWLEDGE: return knowledge();
            case HISTORY: return history();
            case STATE: return "I have no feelings to report. My memory is working, with " + kb.taught().size()
                    + " facts taught by you and " + (kb.all().size() - kb.taught().size()) + " built in.";
            case FORGET: return forget(u);
            case FORGET_LAST: return forgetLast();
            case FORGET_ALL:
                awaitingWipe = true;
                return "This deletes " + kb.taught().size() + " taught facts and the conversation history. "
                        + "Reply \"yes\" to do it.";
            case GREETING: return social("Hello");
            case THANKS: return social("You're welcome");
            case FAREWELL: return social("Goodbye");
            case CONFIRM: return "There is nothing waiting for your confirmation.";
            default: return unknown(original);
        }
    }

    private String social(String word) {
        List<Fact> name = kb.about(Term.USER, "of:name");
        return word + (name.isEmpty() ? "" : ", " + name.get(0).object.display) + ".";
    }

    // ---------------------------------------------------------------- context

    private boolean resolvePronouns(Utterance u) {
        if (u.subject != null && Lexicon.PRONOUNS_CONTEXT.contains(u.subject.key)) {
            if (topic == null) return false;
            u.subject = topic;
        }
        if (u.object != null && Lexicon.PRONOUNS_CONTEXT.contains(u.object.key)) {
            if (topic == null) return false;
            u.object = topic;
        }
        if (u.subject != null && !u.subject.key.startsWith("@")) u.subject = kb.known(u.subject);
        return true;
    }

    private void remember(Utterance u) {
        lastQuestion = u;
        if (u.subject != null && !u.subject.key.startsWith("@")) topic = u.subject;
    }

    private static Utterance copy(Utterance a) {
        Utterance b = new Utterance(a.type);
        b.subject = a.subject;
        b.relation = a.relation;
        b.object = a.object;
        b.why = a.why;
        return b;
    }

    // ---------------------------------------------------------------- learning

    private List<Fact> facts(Utterance u, boolean taught) {
        List<Fact> out = new ArrayList<Fact>();
        List<Term> objects = new ArrayList<Term>();
        objects.add(u.object);
        objects.addAll(u.more);
        for (Term o : objects) {
            if (u.subject == null || o == null || u.subject.key.isEmpty() || o.key.isEmpty()) continue;
            out.add(new Fact(u.subject, u.relation, o, u.negated, taught));
        }
        return out;
    }

    private String learn(Utterance u) throws IOException {
        List<Fact> facts = facts(u, true);
        if (facts.isEmpty()) return "I couldn't find both sides of that statement.";
        for (Fact f : facts) {
            if (f.subject.key.equals(f.object.key)) return "That only says something is itself, so I learned nothing.";
            if (f.relation.startsWith("cmp:") && !f.negated
                    && reasoner.greater(f.relation, f.object.key, f.subject.key) != null && !u.correction) {
                return "That contradicts what I have: "
                        + say.chain(reasoner.greater(f.relation, f.object.key, f.subject.key))
                        + ". Forget one of them first.";
            }
        }
        List<String> learned = new ArrayList<String>();
        List<String> known = new ArrayList<String>();
        List<String> replaced = new ArrayList<String>();
        for (Fact f : facts) {
            KnowledgeBase.Change c = kb.learn(f, u.correction);
            if (c.alreadyKnown) known.add(say.clause(f));
            else {
                learned.add(say.clause(f));
                lastTaught = f;
                for (Fact old : c.replaced) replaced.add(say.clause(old));
            }
        }
        memory.saveFacts(kb.taught());
        if (!u.subject.key.startsWith("@")) topic = u.subject;
        StringBuilder out = new StringBuilder();
        if (!learned.isEmpty()) out.append("Learned: ").append(say.series(learned)).append('.');
        if (!known.isEmpty()) out.append(out.length() > 0 ? " " : "").append("I already knew that ")
                .append(say.series(known)).append('.');
        if (!replaced.isEmpty()) out.append(" This replaces: ").append(say.series(replaced)).append('.');
        return out.toString();
    }

    // ---------------------------------------------------------------- answering

    private String describe(Term t) {
        List<String> clauses = new ArrayList<String>();
        for (Fact f : kb.about(t.key, null)) clauses.add(say.sentence(say.clause(f)));
        // what it inherits from the kinds it belongs to
        Set<String> kinds = reasoner.kinds(t.key).keySet();
        List<String> wider = new ArrayList<String>();
        boolean first = true;
        for (String kind : kinds) {
            if (first) { first = false; continue; }
            for (Fact f : kb.about(kind, null)) {
                if (f.relation.startsWith("of:") || f.relation.startsWith("cmp:")) continue;
                if (kb.about(t.key, f.relation).size() > 0 && kb.about(t.key, f.relation).get(0).object.key.equals(f.object.key)) continue;
                wider.add(say.sentence("so " + say.clause(t, f.relation, f.object, f.negated)));
            }
        }
        if (clauses.isEmpty()) {
            List<String> mentions = new ArrayList<String>();
            for (Fact f : kb.all()) if (f.object.key.equals(t.key)) mentions.add(say.sentence(say.clause(f)));
            if (mentions.isEmpty()) return notKnown(t);
            clauses = mentions;
        }
        // inherited statements only when not already overridden by an own fact
        for (String s : wider) if (clauses.size() < 10) clauses.add(s);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < clauses.size() && i < 10; i++) out.append(i > 0 ? " " : "").append(clauses.get(i));
        return out.toString();
    }

    private String notKnown(Term t) {
        if (t.key.equals(Term.USER)) return "I don't know anything about you yet. Tell me, for example \"my name is ...\".";
        return "I don't know anything about " + say.name(t) + " yet. You can teach me.";
    }

    private String attribute(Utterance u) {
        List<Fact> found = reasoner.objects(u.subject.key, u.relation);
        for (Fact f : found) if (!f.negated) {
            return say.sentence(say.clause(u.subject, u.relation, f.object, false));
        }
        // "your favourite colour" may also have been taught as a kind, so say what is missing
        String what = u.relation.substring(3);
        String owner = u.subject.key.equals(Term.USER) ? "your " + what
                : u.subject.key.equals(Term.SELF) ? "my " + what : "the " + what + " of " + say.name(u.subject);
        return "I don't know " + owner + " yet. You can tell me.";
    }

    private String yesNo(Utterance u) {
        if (u.relation == null || u.object == null || Lexicon.COPULAS.contains(u.subject.key)) {
            return unknown("that question");
        }
        if (u.relation.startsWith("cmp:")) return compare(u);
        Term object = u.object;
        if (u.relation.startsWith("of:")) {
            List<Fact> f = reasoner.objects(u.subject.key, u.relation);
            if (f.isEmpty()) return attribute(u);
            boolean yes = f.get(0).object.key.equals(object.key);
            return (yes ? "Yes, " : "No, ") + say.clause(f.get(0)) + ".";
        }
        Reasoner.Proof p = u.relation.equals("isa")
                ? reasoner.isA(u.subject.key, object.key)
                : reasoner.holds(u.subject.key, u.relation, object.key);
        // "is Tom an animal" may arrive as a property question
        if (p.truth == null && u.relation.equals("is")) p = reasoner.isA(u.subject.key, object.key);
        String asked = say.clause(u.subject, u.relation, object, false);
        if (p.truth == null) {
            List<String> have = new ArrayList<String>();
            if (u.relation.equals("is")) {
                for (Fact f : reasoner.objects(u.subject.key, "is")) have.add(say.clause(f));
            }
            return "I don't know whether " + asked + ". "
                    + (have.isEmpty() ? "Nothing I know settles it." : "What I do have: " + say.series(have) + ".");
        }
        String conclusion = say.clause(u.subject, u.relation, object, !p.truth);
        StringBuilder out = new StringBuilder(p.truth ? "Yes, " : "No, ").append(conclusion);
        boolean inferred = p.steps.size() > 1 || !p.conclusion.subject.key.equals(u.subject.key);
        if (inferred) out.append(", because ").append(say.chain(p.steps));
        else if (u.why) out.append(p.conclusion.taught ? ", because you told me so" : ", because it is in my built-in knowledge");
        return out.append('.').toString();
    }

    private String compare(Utterance u) {
        String word = u.relation.substring(4);
        String relation = "cmp:" + Lexicon.canonicalComparative(word);
        String a = u.subject.key, b = u.object.key;
        if (Lexicon.isReversed(word)) { String t = a; a = b; b = t; }
        List<Fact> yes = reasoner.greater(relation, a, b);
        if (yes != null) return "Yes, because " + say.chain(yes) + ".";
        List<Fact> no = reasoner.greater(relation, b, a);
        if (no != null) return "No, because " + say.chain(no) + ".";
        return "I don't know. I have nothing that connects " + say.name(u.subject) + " and "
                + say.name(kb.known(u.object)) + " on that scale.";
    }

    private String choose(Utterance u) {
        Term a = u.subject, b = kb.known(u.other);
        String word = u.relation.substring(4);
        String relation = "cmp:" + Lexicon.canonicalComparative(word);
        boolean reversed = Lexicon.isReversed(word);
        List<Fact> ab = reasoner.greater(relation, a.key, b.key);
        List<Fact> ba = reasoner.greater(relation, b.key, a.key);
        if (ab == null && ba == null) {
            return "I don't know which of " + say.name(a) + " and " + say.name(b) + " is " + word + ".";
        }
        boolean aWins = (ab != null) != reversed;
        Term winner = aWins ? a : b, loser = aWins ? b : a;
        return say.sentence(say.name(winner) + " " + say.be(winner) + " " + word + " than " + say.name(loser)
                + ", because " + say.chain(ab != null ? ab : ba));
    }

    private String superlative(Utterance u) {
        String word = u.relation.substring(4);
        String relation = "cmp:" + Lexicon.canonicalComparative(word);
        boolean reversed = Lexicon.isReversed(word);
        Set<Term> all = new LinkedHashSet<Term>();
        Set<String> beaten = new LinkedHashSet<String>();
        Set<String> seen = new LinkedHashSet<String>();
        for (Fact f : kb.all()) {
            if (!f.relation.equals(relation) || f.negated) continue;
            Term more = f.subject, less = f.object;
            Term high = reversed ? less : more, low = reversed ? more : less;
            if (seen.add(high.key)) all.add(high);
            if (seen.add(low.key)) all.add(low);
            beaten.add(low.key);
        }
        List<String> top = new ArrayList<String>();
        for (Term t : all) if (!beaten.contains(t.key)) top.add(say.name(t));
        String superl = word.substring(0, word.length() - 1) + "st";
        if (top.isEmpty()) return "I have no comparisons that tell me who is " + superl + ".";
        if (top.size() == 1) return say.sentence(top.get(0) + " is the " + superl + " of those I have compared");
        return say.sentence("I can't tell between " + say.series(top) + "; nothing compares them");
    }

    private String findObject(Utterance u) {
        List<Fact> found = reasoner.objects(u.subject.key, u.relation);
        // "where do I live" also matches "live at"
        if (found.isEmpty() && u.relation.endsWith(" in")) {
            String stem = u.relation.substring(0, u.relation.length() - 3);
            for (String prep : new String[]{" at", " on", " near", " from"}) {
                if (found.isEmpty()) found = reasoner.objects(u.subject.key, stem + prep);
            }
        }
        if (found.isEmpty() && u.relation.equals("v:be in")) return describe(u.subject);
        List<String> out = new ArrayList<String>();
        for (Fact f : found) out.add(say.clause(u.subject, f.relation, f.object, f.negated));
        if (out.isEmpty()) return "I don't know that about " + (u.subject.key.equals(Term.SELF) ? "myself" : say.name(u.subject)) + " yet.";
        return say.sentence(say.series(out));
    }

    private String findSubject(Utterance u) {
        Set<String> seen = new LinkedHashSet<String>();
        List<String> yes = new ArrayList<String>();
        for (Fact f : kb.all()) {
            if (!seen.add(f.subject.key)) continue;
            if (Boolean.TRUE.equals(reasoner.holds(f.subject.key, u.relation, u.object.key).truth)) {
                yes.add(say.clause(f.subject, u.relation, u.object, false));
            }
        }
        if (yes.isEmpty()) return "I don't know of anyone or anything that fits.";
        return say.sentence(say.series(yes.subList(0, Math.min(8, yes.size()))));
    }

    private String knowledge() {
        List<Fact> taught = kb.taught();
        if (taught.isEmpty()) {
            return "You haven't taught me anything yet. I have " + kb.all().size() + " built-in facts.";
        }
        StringBuilder out = new StringBuilder("You have taught me " + taught.size() + " facts:");
        for (int i = Math.max(0, taught.size() - 15); i < taught.size(); i++) {
            out.append("\n• ").append(say.sentence(say.clause(taught.get(i))));
        }
        return out.toString();
    }

    private String history() {
        List<String> h = memory.history();
        if (h.isEmpty()) return "This is the first message I have stored.";
        return "Your last message was: " + h.get(h.size() - 1);
    }

    // ---------------------------------------------------------------- forgetting

    private String forget(Utterance u) throws IOException {
        List<Fact> removed = kb.forget(u.subject.key, u.relation);
        if (removed.isEmpty()) return "I have nothing you taught me about that.";
        memory.saveFacts(kb.taught());
        for (Fact f : removed) {
            memory.scrubHistory(f.object.key);
            if (u.relation == null && !u.subject.key.startsWith("@")) memory.scrubHistory(u.subject.key);
        }
        lastTaught = null;
        topic = null;
        return "Forgotten " + removed.size() + (removed.size() == 1 ? " fact." : " facts.");
    }

    private String forgetLast() throws IOException {
        if (lastTaught == null || !kb.remove(lastTaught)) return "There is no recent fact to forget.";
        String clause = say.clause(lastTaught);
        memory.saveFacts(kb.taught());
        memory.scrubHistory(lastTaught.object.key);
        lastTaught = null;
        return "Forgotten: " + clause + ".";
    }

    private String wipe() throws IOException {
        for (Fact f : kb.taught()) kb.remove(f);
        memory.saveFacts(kb.taught());
        memory.clearHistory();
        topic = null;
        lastTaught = null;
        lastQuestion = null;
        return "Done. Taught facts and history are deleted.";
    }

    private String unknown(String text) {
        List<String> seen = new ArrayList<String>();
        for (String t : Tokenizer.tokens(text)) {
            String key = Lexicon.singular(t.toLowerCase(Locale.ROOT));
            if (key.length() > 2 && kb.mentions(key) && !seen.contains(key)) seen.add(key);
        }
        String known = seen.isEmpty() ? "" : " I do know something about " + say.series(seen) + ".";
        return "I couldn't work out the meaning of that." + known
                + " I understand statements like \"X is a Y\" and questions like \"can X fly?\".";
    }

    // ---------------------------------------------------------------- skills

    private final class MathSkill implements Skill {
        @Override public String handle(String message) {
            Calculator.Result r = Calculator.tryCalculate(message);
            if (r == null) return null;
            if (r.error != null) return "I can't calculate that: " + r.error + ".";
            if (r.steps.size() <= 1) return r.steps.isEmpty() ? r.value : r.steps.get(0);
            return "Step by step:\n" + join(r.steps, "\n") + "\nAnswer: " + r.value;
        }
    }

    private final class NeuralSkill implements Skill {
        @Override public String handle(String message) {
            String m = message.toLowerCase(Locale.ROOT).replaceAll("[.!?]+$", "").trim();
            if (m.equals("train") || m.equals("train network") || m.equals("train yourself")) {
                List<String> taught = new ArrayList<String>();
                for (Fact f : kb.taught()) taught.add(say.clause(f.subject, f.relation, f.object, f.negated));
                return lab.train(taught);
            }
            if (m.equals("stop training")) return lab.cancel();
            if (m.equals("network status") || m.equals("neural status")) return lab.status();
            if (m.startsWith("predict ")) return lab.predict(m.substring(8));
            if (m.startsWith("generate ")) return lab.generate(m.substring(9));
            return null;
        }
    }

    private static String join(List<String> items, String by) {
        StringBuilder b = new StringBuilder();
        for (String s : items) b.append(b.length() > 0 ? by : "").append(s);
        return b.toString();
    }
}
