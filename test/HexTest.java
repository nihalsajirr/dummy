import com.dummy.assistant.ui.HexColour;

public class HexTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    public static void main(String[] args) {
        check(HexColour.parse("#4A4D52") == HexColour.GREY, "full code");
        check(HexColour.parse("4a4d52") == HexColour.GREY, "no hash, lower case");
        check(HexColour.parse("#fff") == 0xffffffff, "short code");
        for (String bad : new String[]{"", "#", "12345", "#GG0000", "red", "#1234567"}) {
            check(HexColour.parse(bad) == null, "rejects " + bad);
        }
        check(HexColour.format(0xff00a1ff).equals("#00A1FF"), "format");
        check(HexColour.readable(HexColour.GREY) == HexColour.GREY, "grey unchanged");
        check(HexColour.readable(0xffffffff) == 0xff727272, "white darkened");
        System.out.println("HEX tests PASS");
    }
}
