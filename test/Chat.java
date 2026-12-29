import com.dummy.assistant.cognition.Brain;
import com.dummy.assistant.memory.MemoryStore;
import com.dummy.assistant.neural.NeuralLab;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/** Desktop chat with the same engine the app uses. Reads one message per line. */
public class Chat {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        List<String> corpus = Files.readAllLines(Paths.get("assets/corpus.txt"), StandardCharsets.UTF_8);
        NeuralLab lab = new NeuralLab(new File(dir, "weights.bin"), new FileInputStream("assets/weights.bin"), corpus);
        Brain brain = new Brain(new MemoryStore(dir), lab,
                Files.readAllLines(Paths.get("assets/knowledge.txt"), StandardCharsets.UTF_8));
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        String line;
        while ((line = in.readLine()) != null) {
            if (line.startsWith("!wait")) {
                while (lab.isTraining()) Thread.sleep(100);
                continue;
            }
            System.out.println("> " + line);
            System.out.println("  " + brain.respond(line).replace("\n", "\n  "));
        }
    }
}
