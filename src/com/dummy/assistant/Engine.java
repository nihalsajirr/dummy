package com.dummy.assistant;

import android.content.Context;

import com.dummy.assistant.cognition.Brain;
import com.dummy.assistant.memory.MemoryStore;
import com.dummy.assistant.neural.NeuralLab;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** The only Android-specific part of the engine: loads assets and picks storage. */
final class Engine {
    private static Brain brain;

    private Engine() {}

    static synchronized Brain brain(Context context) throws IOException {
        if (brain == null) {
            File dir = context.getFilesDir();
            InputStream weights = context.getAssets().open("weights.bin");
            NeuralLab lab = new NeuralLab(new File(dir, "weights.bin"), weights,
                    lines(context, "corpus.txt"));
            brain = new Brain(new MemoryStore(dir), lab, lines(context, "knowledge.txt"));
        }
        return brain;
    }

    private static List<String> lines(Context context, String asset) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(context.getAssets().open(asset), "UTF-8"));
        try {
            List<String> out = new ArrayList<String>();
            String line;
            while ((line = r.readLine()) != null) out.add(line);
            return out;
        } finally {
            r.close();
        }
    }
}
