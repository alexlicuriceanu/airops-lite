package ro.upb.pushback.app;

import java.io.PrintStream;

/**
 * Entry point of pushback-lite.
 * <p>
 * For now it only prints a banner; the {@code simulate}, {@code disrupt},
 * {@code report}, {@code analyze} and {@code export} commands arrive in later milestones.
 */
public final class PushbackApplication {

    static final String NAME = "pushback-lite";
    static final String DESCRIPTION = "airline operations simulator and disruption recovery engine";

    private PushbackApplication() {
        // entry point only: not meant to be instantiated
    }

    public static void main(String[] args) {
        run(System.out);
    }

    /**
     * Writes the start-up banner to the given stream, so tests can capture it.
     */
    static void run(PrintStream out) {
        out.println(banner());
    }

    static String banner() {
        return NAME + ": " + DESCRIPTION;
    }
}
