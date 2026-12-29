import com.dummy.assistant.neural.NeuralLab;
import com.dummy.assistant.neural.NextTokenNet;

import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Training pipeline: measure on held-out sentences, then train on everything and save. */
public class Train {
    public static void main(String[] args) throws Exception {
        List<String> lines = Files.readAllLines(Paths.get("assets/corpus.txt"), StandardCharsets.UTF_8);
        List<String> train = new ArrayList<String>(), held = new ArrayList<String>();
        for (int i = 0; i < lines.size(); i++) (i % 8 == 0 ? held : train).add(lines.get(i));

        NextTokenNet probe = NeuralLab.create(lines);
        List<int[]> a = probe.examples(train), b = probe.examples(held);
        System.out.printf("untrained: held-out loss %.2f accuracy %.0f%%%n", probe.evaluate(b)[0], 100 * probe.evaluate(b)[1]);
        Random r = new Random(7);
        for (int e = 1; e <= 40; e++) {
            probe.trainEpoch(a, 0.01, r);
            if (e % 10 == 0) {
                System.out.printf("epoch %d: train loss %.2f, held-out loss %.2f accuracy %.0f%%%n",
                        e, probe.evaluate(a)[0], probe.evaluate(b)[0], 100 * probe.evaluate(b)[1]);
            }
        }

        NextTokenNet net = NeuralLab.create(lines);
        List<int[]> all = net.examples(lines);
        r = new Random(7);
        long t = System.currentTimeMillis();
        for (int e = 0; e < 40; e++) net.trainEpoch(all, 0.01, r);
        System.out.println("trained on all " + lines.size() + " sentences in " + (System.currentTimeMillis() - t)
                + " ms, " + net.parameterCount() + " weights");
        OutputStream out = new FileOutputStream("assets/weights.bin");
        net.save(out);
        out.close();
    }
}
