package com.dummy.assistant.knowledge;

import com.dummy.assistant.language.Term;

/** One stored relationship: subject - relation - object. */
public final class Fact {
    public final Term subject;
    public final String relation;
    public final Term object;
    public final boolean negated;
    /** True when the user taught it, false for built-in starting knowledge. */
    public final boolean taught;

    public Fact(Term subject, String relation, Term object, boolean negated, boolean taught) {
        this.subject = subject;
        this.relation = relation;
        this.object = object;
        this.negated = negated;
        this.taught = taught;
    }

    public boolean sameContent(Fact f) {
        return subject.key.equals(f.subject.key) && relation.equals(f.relation)
                && object.key.equals(f.object.key);
    }
}
