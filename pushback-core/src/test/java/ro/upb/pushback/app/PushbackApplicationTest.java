package ro.upb.pushback.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class PushbackApplicationTest {

    @Test
    void bannerNamesTheApplication() {
        assertEquals("pushback-lite: airline operations simulator and disruption recovery engine",
                PushbackApplication.banner());
    }

    @Test
    void runPrintsTheBanner() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PushbackApplication.run(new PrintStream(buffer, true, StandardCharsets.UTF_8));

        assertEquals(PushbackApplication.banner(), buffer.toString(StandardCharsets.UTF_8).strip());
    }

    @Test
    void mainPrintsTheBannerToStandardOutput() {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        System.setOut(new PrintStream(buffer, true, StandardCharsets.UTF_8));
        try {
            PushbackApplication.main(new String[0]);
        } finally {
            System.setOut(originalOut);
        }

        assertTrue(buffer.toString(StandardCharsets.UTF_8).contains(PushbackApplication.NAME));
    }
}
