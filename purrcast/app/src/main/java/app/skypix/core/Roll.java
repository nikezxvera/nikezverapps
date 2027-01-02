package app.skypix.core;

/** Numbers that roll (the sky card's temperature): which characters change, lined up from the right, and which way they move. */
public final class Roll {
    private Roll() {}

    /** The character at each place of {@code s} when it is lined up from the right in {@code n} places ("" before it starts). */
    public static String at(String s, int n, int i) {
        int k = s.length() - n + i;
        return k >= 0 && k < s.length() ? String.valueOf(s.charAt(k)) : "";
    }

    /** -1 when the number went down (the digits roll downwards), 1 otherwise, also when either text has no number. */
    public static int direction(String from, String to) {
        double a = number(from), b = number(to);
        return !Double.isNaN(a) && !Double.isNaN(b) && b < a ? -1 : 1;
    }

    /** The number in a text such as "31" or "\u22122", or NaN. */
    public static double number(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u2212') c = '-';
            if (Character.isDigit(c) || c == '-' || c == '.') b.append(c);
        }
        try {
            return b.length() == 0 ? Double.NaN : Double.parseDouble(b.toString());
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
