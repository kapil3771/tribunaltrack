package com.tribunaltrack.desktop;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Guards the compiler encoding. On Windows, javac defaults to the platform charset; if the
 * UTF-8 source is decoded as windows-1252 these literals become mojibake such as "â€"".
 */
class EncodingTest {

    @Test
    void javaSourcesAreCompiledAsUtf8() {
        assertEquals("\u2014", "—");
        assertEquals("\u2013", "–");
        assertEquals("\u2026", "…");
        assertEquals("\u20b9", "₹");
    }
}
