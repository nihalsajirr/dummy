package com.dummy.assistant.language;

import java.util.ArrayList;
import java.util.List;

/** The structured meaning of one clause. */
public final class Utterance {
    public enum Type {
        STATEMENT, DESCRIBE, ATTRIBUTE, YESNO, FIND_OBJECT, FIND_SUBJECT, CHOICE, SUPERLATIVE,
        KNOWLEDGE, HISTORY, STATE, FOLLOWUP, FORGET, FORGET_ALL, FORGET_LAST,
        GREETING, THANKS, FAREWELL, CONFIRM, UNKNOWN
    }

    public Type type = Type.UNKNOWN;
    public Term subject;
    public String relation;
    public Term object;
    public boolean negated;
    public boolean correction;
    public boolean why;
    /** Extra objects, for "I like mango and banana". */
    public final List<Term> more = new ArrayList<Term>();
    /** Second candidate, for "who is taller, A or B". */
    public Term other;

    public Utterance() {}

    public Utterance(Type type) { this.type = type; }
}
