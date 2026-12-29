package com.dummy.assistant.language;

/** A concept mentioned in a sentence. key is used for matching, display for speaking. */
public final class Term {
    public static final String USER = "@user";
    public static final String SELF = "@dummy";

    public final String key;
    public final String display;
    /** True for a kind of thing ("a cat"), false for a name or mass noun ("Tom", "water"). */
    public final boolean common;

    public Term(String key, String display, boolean common) {
        this.key = key;
        this.display = display;
        this.common = common;
    }

    @Override public String toString() { return key; }
}
