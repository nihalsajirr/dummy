package com.dummy.assistant.neural;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The experimental network, kept apart from the answering engine so that its guesses
 * are never presented as knowledge. Training runs on a low-priority background thread.
 */
public final class NeuralLab {
    private static final int EPOCHS = 40;

    private final File weights;
    private final List<String> corpus;
    private volatile NextTokenNet net;
    private volatile boolean training;
    private volatile boolean stop;
    private volatile String progress = "";

    public NeuralLab(File weights, InputStream shippedWeights, List<String> corpus) {
        this.weights = weights;
        this.corpus = corpus;
        try {
            InputStream in = weights.exists() ? new FileInputStream(weights) : shippedWeights;
            if (in != null) {
                try { net = NextTokenNet.load(in); } finally { in.close(); }
            }
        } catch (IOException e) {
            net = null; // reported as untrained
        }
    }

    public String status() {
        NextTokenNet n = net;
        if (training) return "Training is running: " + progress + ". Say \"stop training\" to cancel.";
        if (n == null) return "My neural network is not trained, so it can predict nothing useful. Say \"train\".";
        return "My neural network has " + n.parameterCount() + " weights, a vocabulary of "
                + n.vocabularySize() + " words and " + n.epochsTrained + " training epochs. "
                + (progress.isEmpty() ? "" : "Last run: " + progress + ". ")
                + "It only predicts likely next words; it does not understand them.";
    }

    public String predict(String prompt) {
        NextTokenNet n = net;
        if (n == null) return status();
        List<String> out = n.predict(prompt, 3);
        return "Network guess after \"" + prompt + "\": " + join(out) + unseen(n, prompt);
    }

    public String generate(String prompt) {
        NextTokenNet n = net;
        if (n == null) return status();
        return "Network output (pattern completion, not a fact): " + n.generate(prompt, 12) + unseen(n, prompt);
    }

    private static String unseen(NextTokenNet n, String prompt) {
        for (String s : NextTokenNet.words(prompt)) {
            if (!n.knows(s)) return "\nSome words are new to the network; train it to include what you have taught me.";
        }
        return "";
    }

    private static String join(List<String> items) {
        StringBuilder b = new StringBuilder();
        for (String s : items) b.append(b.length() > 0 ? ", " : "").append(s);
        return b.toString();
    }

    /** Retrains from scratch on the built-in corpus plus sentences the user taught. */
    public synchronized String train(List<String> taught) {
        if (training) return status();
        final List<String> lines = new ArrayList<String>(corpus);
        // repeat taught sentences so a few of them are not drowned out
        for (int i = 0; i < 4; i++) lines.addAll(taught);
        if (lines.size() > 4000) return "That is more text than I should train on a phone.";
        training = true;
        stop = false;
        progress = "starting";
        Thread t = new Thread(new Runnable() {
            @Override public void run() { runTraining(lines); }
        }, "dummy-training");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
        return "Training started on " + lines.size() + " sentences for " + EPOCHS
                + " epochs. You can keep chatting. Ask \"network status\" for progress.";
    }

    private void runTraining(List<String> lines) {
        try {
            NextTokenNet fresh = create(lines);
            List<int[]> data = fresh.examples(lines);
            Random r = new Random(7);
            double loss = 0;
            for (int epoch = 1; epoch <= EPOCHS && !stop; epoch++) {
                loss = fresh.trainEpoch(data, 0.01, r);
                progress = "epoch " + epoch + " of " + EPOCHS + ", loss " + String.format(Locale.ROOT, "%.2f", loss);
            }
            if (stop) {
                progress = "cancelled, old weights kept";
            } else {
                save(fresh);
                net = fresh;
                progress = "finished with training loss " + String.format(Locale.ROOT, "%.2f", loss);
            }
        } catch (Exception e) {
            progress = "failed: " + e.getMessage();
        } finally {
            training = false;
        }
    }

    public static NextTokenNet create(List<String> lines) {
        return new NextTokenNet(NextTokenNet.buildVocabulary(lines), 16, 48, 42);
    }

    public String cancel() {
        if (!training) return "No training is running.";
        stop = true;
        return "Stopping training after the current epoch.";
    }

    public boolean isTraining() { return training; }

    private void save(NextTokenNet n) throws IOException {
        File tmp = new File(weights.getPath() + ".tmp");
        FileOutputStream out = new FileOutputStream(tmp);
        try { n.save(out); } finally { out.close(); }
        if (!tmp.renameTo(weights)) throw new IOException("could not save weights");
    }
}
