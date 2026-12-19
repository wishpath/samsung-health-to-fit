package org.sa;

public class Mat {
    public static int minBytes(int value) {
        if (value < 0) throw new IllegalArgumentException("Value cannot be negative");
        if (value <= 255) return 1;
        if (value <= 65535) return 2;
        if (value <= 16777215) return 3;
        return 4;
    }
}
