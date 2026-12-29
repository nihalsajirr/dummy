package com.dummy.assistant.neural;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Checks backpropagation against numerical derivatives. */
public class GradientCheck {
    public static void main(String[] args) {
        List<String> lines = Arrays.asList("a cat is a mammal", "a dog can bark");
        NextTokenNet net = new NextTokenNet(NextTokenNet.buildVocabulary(lines), 4, 6, 3);
        int[] row = net.examples(lines).get(3);
        net.backward(row);
        double[][] analytic = new double[5][];
        for (int p = 0; p < 5; p++) {
            analytic[p] = net.gradients()[p].clone();
            Arrays.fill(net.gradients()[p], 0);
        }
        Random r = new Random(1);
        double worst = 0, h = 1e-5;
        for (int p = 0; p < 5; p++) {
            double[] w = net.parameters()[p];
            for (int n = 0; n < 40; n++) {
                int i = r.nextInt(w.length);
                double keep = w[i];
                w[i] = keep + h;
                double up = net.backward(row);
                w[i] = keep - h;
                double down = net.backward(row);
                w[i] = keep;
                worst = Math.max(worst, Math.abs((up - down) / (2 * h) - analytic[p][i]));
            }
        }
        System.out.println("gradient check, largest error " + worst + (worst < 1e-6 ? "  PASS" : "  FAIL"));
        if (worst >= 1e-6) System.exit(1);
    }
}
