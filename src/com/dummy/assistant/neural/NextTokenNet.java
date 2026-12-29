package com.dummy.assistant.neural;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * A next-word predictor written from scratch:
 * embeddings of the previous CONTEXT words -> tanh hidden layer -> softmax over the vocabulary.
 * Trained with backpropagation and Adam. It is tiny: it learns patterns in our small
 * corpus and does not understand anything.
 */
public final class NextTokenNet {
    public static final int CONTEXT = 3;
    private static final String START = "<s>", END = "</s>", UNKNOWN = "<unk>";
    private static final int MAGIC = 0x444d4e31;

    private final List<String> vocab;
    private final Map<String, Integer> ids = new HashMap<String, Integer>();
    final int embed, hidden;
    // parameters: E embeddings, W input->hidden, b, U hidden->output, c
    final double[] e, w, b, u, c;
    private final double[][] params, grads, m, v;
    private long adamStep;
    public int epochsTrained;

    public NextTokenNet(List<String> vocabulary, int embed, int hidden, long seed) {
        this.vocab = vocabulary;
        this.embed = embed;
        this.hidden = hidden;
        for (int i = 0; i < vocab.size(); i++) ids.put(vocab.get(i), i);
        int n = vocab.size();
        e = new double[n * embed];
        w = new double[CONTEXT * embed * hidden];
        b = new double[hidden];
        u = new double[hidden * n];
        c = new double[n];
        Random r = new Random(seed);
        fill(e, 0.1, r);
        fill(w, 1.0 / Math.sqrt(CONTEXT * embed), r);
        fill(u, 1.0 / Math.sqrt(hidden), r);
        params = new double[][]{e, w, b, u, c};
        grads = zerosLike(params);
        m = zerosLike(params);
        v = zerosLike(params);
    }

    private static void fill(double[] a, double scale, Random r) {
        for (int i = 0; i < a.length; i++) a[i] = r.nextGaussian() * scale;
    }

    private static double[][] zerosLike(double[][] p) {
        double[][] out = new double[p.length][];
        for (int i = 0; i < p.length; i++) out[i] = new double[p[i].length];
        return out;
    }

    public static List<String> words(String line) {
        List<String> out = new ArrayList<String>();
        for (String s : line.toLowerCase(java.util.Locale.ROOT).split("[^a-z0-9']+")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    public static List<String> buildVocabulary(List<String> lines) {
        Set<String> set = new LinkedHashSet<String>();
        set.add(START);
        set.add(END);
        set.add(UNKNOWN);
        for (String line : lines) set.addAll(words(line));
        return new ArrayList<String>(set);
    }

    public int vocabularySize() { return vocab.size(); }

    public int parameterCount() { return e.length + w.length + b.length + u.length + c.length; }

    private int id(String word) {
        Integer i = ids.get(word);
        return i == null ? ids.get(UNKNOWN) : i;
    }

    public boolean knows(String word) { return ids.containsKey(word); }

    /** Training examples: each row is CONTEXT word ids followed by the target id. */
    public List<int[]> examples(List<String> lines) {
        List<int[]> out = new ArrayList<int[]>();
        for (String line : lines) {
            List<String> ws = words(line);
            if (ws.isEmpty()) continue;
            ws.add(END);
            int[] context = new int[CONTEXT]; // all START (id 0)
            for (String word : ws) {
                int target = id(word);
                int[] row = new int[CONTEXT + 1];
                System.arraycopy(context, 0, row, 0, CONTEXT);
                row[CONTEXT] = target;
                out.add(row);
                System.arraycopy(context, 1, context, 0, CONTEXT - 1);
                context[CONTEXT - 1] = target;
            }
        }
        return out;
    }

    /** Forward pass. Fills x and h, returns word probabilities. */
    private double[] forward(int[] row, double[] x, double[] h) {
        int in = CONTEXT * embed, n = vocab.size();
        for (int k = 0; k < CONTEXT; k++) System.arraycopy(e, row[k] * embed, x, k * embed, embed);
        for (int j = 0; j < hidden; j++) {
            double s = b[j];
            for (int i = 0; i < in; i++) s += x[i] * w[i * hidden + j];
            h[j] = Math.tanh(s);
        }
        double[] y = new double[n];
        System.arraycopy(c, 0, y, 0, n);
        for (int j = 0; j < hidden; j++) {
            double hj = h[j];
            for (int k = 0, base = j * n; k < n; k++) y[k] += hj * u[base + k];
        }
        double max = y[0];
        for (double value : y) max = Math.max(max, value);
        double sum = 0;
        for (int k = 0; k < n; k++) { y[k] = Math.exp(y[k] - max); sum += y[k]; }
        for (int k = 0; k < n; k++) y[k] /= sum;
        return y;
    }

    /** Backpropagation: adds this example's gradient and returns its cross-entropy loss. */
    double backward(int[] row) {
        int in = CONTEXT * embed, n = vocab.size(), target = row[CONTEXT];
        double[] x = new double[in], h = new double[hidden];
        double[] y = forward(row, x, h);
        double loss = -Math.log(Math.max(y[target], 1e-12));
        y[target] -= 1; // y is now d(loss)/d(logits)
        double[] dh = new double[hidden];
        for (int j = 0; j < hidden; j++) {
            for (int k = 0, base = j * n; k < n; k++) {
                grads[3][base + k] += h[j] * y[k];
                dh[j] += u[base + k] * y[k];
            }
            dh[j] *= 1 - h[j] * h[j];
            grads[2][j] += dh[j];
        }
        for (int k = 0; k < n; k++) grads[4][k] += y[k];
        for (int i = 0; i < in; i++) {
            double dx = 0;
            for (int j = 0; j < hidden; j++) {
                grads[1][i * hidden + j] += x[i] * dh[j];
                dx += w[i * hidden + j] * dh[j];
            }
            grads[0][row[i / embed] * embed + i % embed] += dx;
        }
        return loss;
    }

    double[][] gradients() { return grads; }

    double[][] parameters() { return params; }

    private void adam(double rate, int batch) {
        adamStep++;
        double b1 = 0.9, b2 = 0.999;
        double c1 = 1 - Math.pow(b1, adamStep), c2 = 1 - Math.pow(b2, adamStep);
        for (int p = 0; p < params.length; p++) {
            for (int i = 0; i < params[p].length; i++) {
                double g = grads[p][i] / batch;
                grads[p][i] = 0;
                m[p][i] = b1 * m[p][i] + (1 - b1) * g;
                v[p][i] = b2 * v[p][i] + (1 - b2) * g * g;
                params[p][i] -= rate * (m[p][i] / c1) / (Math.sqrt(v[p][i] / c2) + 1e-8);
            }
        }
    }

    /** One pass over the data. Returns the mean loss. */
    public double trainEpoch(List<int[]> data, double rate, Random r) {
        List<int[]> order = new ArrayList<int[]>(data);
        Collections.shuffle(order, r);
        double total = 0;
        int batch = 0;
        for (int i = 0; i < order.size(); i++) {
            total += backward(order.get(i));
            if (++batch == 16 || i == order.size() - 1) {
                adam(rate, batch);
                batch = 0;
            }
        }
        epochsTrained++;
        return total / order.size();
    }

    /** {mean loss, fraction of next words guessed correctly} without changing weights. */
    public double[] evaluate(List<int[]> data) {
        double loss = 0;
        int right = 0;
        double[] x = new double[CONTEXT * embed], h = new double[hidden];
        for (int[] row : data) {
            double[] y = forward(row, x, h);
            loss -= Math.log(Math.max(y[row[CONTEXT]], 1e-12));
            int best = 0;
            for (int k = 1; k < y.length; k++) if (y[k] > y[best]) best = k;
            if (best == row[CONTEXT]) right++;
        }
        return new double[]{loss / data.size(), (double) right / data.size()};
    }

    private double[] next(List<String> soFar) {
        int[] row = new int[CONTEXT + 1];
        for (int k = 0; k < CONTEXT; k++) {
            int i = soFar.size() - CONTEXT + k;
            row[k] = i < 0 ? 0 : id(soFar.get(i));
        }
        return forward(row, new double[CONTEXT * embed], new double[hidden]);
    }

    /** The most probable next words, as "word (NN%)". */
    public List<String> predict(String prompt, int count) {
        double[] y = next(words(prompt));
        List<String> out = new ArrayList<String>();
        for (int n = 0; n < count; n++) {
            int best = -1;
            for (int k = 1; k < y.length; k++) {
                if (k != ids.get(UNKNOWN) && (best < 0 || y[k] > y[best])) best = k;
            }
            if (best < 0 || y[best] < 0) break;
            out.add((vocab.get(best).equals(END) ? "(end of sentence)" : vocab.get(best))
                    + " " + Math.round(y[best] * 100) + "%");
            y[best] = -1;
        }
        return out;
    }

    /** Continues the prompt greedily until the model predicts the end. */
    public String generate(String prompt, int maxWords) {
        List<String> ws = words(prompt);
        for (int n = 0; n < maxWords; n++) {
            double[] y = next(ws);
            int best = 1;
            for (int k = 2; k < y.length; k++) if (k != ids.get(UNKNOWN) && y[k] > y[best]) best = k;
            if (best == 1) break;
            ws.add(vocab.get(best));
        }
        StringBuilder out = new StringBuilder();
        for (String s : ws) out.append(out.length() > 0 ? " " : "").append(s);
        return out.toString();
    }

    public void save(OutputStream stream) throws IOException {
        DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(stream));
        out.writeInt(MAGIC);
        out.writeInt(CONTEXT);
        out.writeInt(embed);
        out.writeInt(hidden);
        out.writeInt(epochsTrained);
        out.writeInt(vocab.size());
        for (String s : vocab) out.writeUTF(s);
        for (double[] p : params) for (double x : p) out.writeFloat((float) x);
        out.flush();
    }

    public static NextTokenNet load(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(stream));
        if (in.readInt() != MAGIC || in.readInt() != CONTEXT) throw new IOException("not a Dummy weight file");
        int embed = in.readInt(), hidden = in.readInt(), epochs = in.readInt(), n = in.readInt();
        if (embed < 1 || embed > 256 || hidden < 1 || hidden > 1024 || n < 3 || n > 20000) {
            throw new IOException("damaged weight file");
        }
        List<String> vocab = new ArrayList<String>(n);
        for (int i = 0; i < n; i++) vocab.add(in.readUTF());
        NextTokenNet net = new NextTokenNet(vocab, embed, hidden, 0);
        net.epochsTrained = epochs;
        for (double[] p : net.params) for (int i = 0; i < p.length; i++) p[i] = in.readFloat();
        return net;
    }
}
