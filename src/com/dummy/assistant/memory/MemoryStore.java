package com.dummy.assistant.memory;

import com.dummy.assistant.knowledge.Fact;
import com.dummy.assistant.language.Term;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

/** Taught facts and conversation history, kept as text files in app-private storage. */
public final class MemoryStore {
    private static final int HISTORY_LIMIT = 500;

    private final File factsFile;
    private final File historyFile;
    private final List<String> history = new ArrayList<String>();

    public MemoryStore(File dir) {
        dir.mkdirs();
        factsFile = new File(dir, "facts.tsv");
        historyFile = new File(dir, "history.txt");
        history.addAll(readLines(historyFile));
    }

    public List<Fact> loadFacts() {
        List<Fact> out = new ArrayList<Fact>();
        for (String line : readLines(factsFile)) {
            String[] p = line.split("\t", -1);
            if (p.length != 8) continue; // skip a damaged line rather than crash
            out.add(new Fact(new Term(p[0], p[1], p[2].equals("1")), p[3],
                    new Term(p[4], p[5], p[6].equals("1")), p[7].equals("1"), true));
        }
        return out;
    }

    public void saveFacts(List<Fact> facts) throws IOException {
        List<String> lines = new ArrayList<String>();
        for (Fact f : facts) {
            lines.add(f.subject.key + "\t" + f.subject.display + "\t" + flag(f.subject.common) + "\t"
                    + f.relation + "\t" + f.object.key + "\t" + f.object.display + "\t"
                    + flag(f.object.common) + "\t" + flag(f.negated));
        }
        writeLines(factsFile, lines);
    }

    public void addHistory(String userText) throws IOException {
        history.add(userText.replace('\n', ' ').replace('\t', ' '));
        while (history.size() > HISTORY_LIMIT) history.remove(0);
        writeLines(historyFile, history);
    }

    public List<String> history() { return history; }

    /** Removes remembered messages that mention a forgotten word. */
    public void scrubHistory(String word) throws IOException {
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).toLowerCase(java.util.Locale.ROOT).contains(word)) history.remove(i);
        }
        writeLines(historyFile, history);
    }

    public void clearHistory() throws IOException {
        history.clear();
        writeLines(historyFile, history);
    }

    private static String flag(boolean b) { return b ? "1" : "0"; }

    private static List<String> readLines(File f) {
        List<String> out = new ArrayList<String>();
        if (!f.exists()) return out;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            try {
                String line;
                while ((line = r.readLine()) != null) out.add(line);
            } finally {
                r.close();
            }
        } catch (IOException ignored) {
            // unreadable memory is treated as empty
        }
        return out;
    }

    /** Write to a temporary file first so a crash cannot leave half a memory file. */
    private static void writeLines(File f, List<String> lines) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        Writer w = new OutputStreamWriter(new FileOutputStream(tmp), "UTF-8");
        try {
            for (String line : lines) { w.write(line); w.write('\n'); }
        } finally {
            w.close();
        }
        if (!tmp.renameTo(f)) throw new IOException("could not save " + f.getName());
    }
}
