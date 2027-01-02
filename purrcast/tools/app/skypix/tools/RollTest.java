package app.skypix.tools;

import app.skypix.core.Roll;

/** The sky card's rolling temperature: places line up from the right, and the digits roll up when it warms, down when it cools. */
public final class RollTest {
    private static int fail;

    private static void check(String name, boolean ok) {
        if (!ok) { System.out.println("FAIL " + name); fail++; }
    }

    public static void main(String[] args) {
        check("same length, place by place", Roll.at("28", 2, 0).equals("2") && Roll.at("28", 2, 1).equals("8"));
        check("a shorter number starts later", Roll.at("9", 2, 0).equals("") && Roll.at("9", 2, 1).equals("9"));
        check("warmer rolls up", Roll.direction("28", "31") == 1);
        check("cooler rolls down", Roll.direction("31", "28") == -1);
        check("the minus sign counts", Roll.direction("\u22122", "1") == 1 && Roll.direction("3", "\u22121") == -1);
        check("no number rolls up", Roll.direction("--", "28") == 1 && Roll.direction("", "28") == 1);
        if (fail > 0) System.exit(1);
        System.out.println("RollTest: all passed");
    }
}
