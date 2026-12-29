import com.dummy.assistant.ui.Themes;

public class ThemeTest {
    public static void main(String[] args) {
        if (Themes.count() != 7) throw new AssertionError("seven themes");
        for (int old = 0; old < 5; old++) {
            int t = Themes.fromOldScene(old);
            if (t < 0 || t >= Themes.count()) throw new AssertionError("old scene " + old);
        }
        System.out.println("theme tests PASS");
    }
}
