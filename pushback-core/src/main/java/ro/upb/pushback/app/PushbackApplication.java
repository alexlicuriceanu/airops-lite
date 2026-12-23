package ro.upb.pushback.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;

import ro.upb.pushback.airline.Airline;
import ro.upb.pushback.common.OperationsException;
import ro.upb.pushback.io.AirlineLoader;
import ro.upb.pushback.network.Rotation;

/**
 * Entry point of pushback-lite.
 * <p>
 * For now it loads the airline from a data folder and prints its schedule; the {@code simulate},
 * {@code disrupt}, {@code report}, {@code analyze} and {@code export} commands arrive in later milestones.
 */
public final class PushbackApplication {

    static final String NAME = "pushback-lite";
    static final String DESCRIPTION = "airline operations simulator and disruption recovery engine";

    private static final String AIRLINE_NAME = "Fictional Airline";
    private static final String DEFAULT_DATA_FOLDER = "data";

    private PushbackApplication() {
        // entry point only: not meant to be instantiated
    }

    /**
     * @param args the data folder, or nothing to use {@code data} in the current folder
     */
    public static void main(String[] args) {
        Path dataFolder = Path.of(args.length > 0 ? args[0] : DEFAULT_DATA_FOLDER);
        if (!run(dataFolder, System.out, System.err)) {
            System.exit(1);
        }
    }

    /**
     * Loads the airline and prints a summary of it.
     *
     * @return whether the airline could be loaded
     */
    static boolean run(Path dataFolder, PrintStream out, PrintStream err) {
        out.println(banner());
        try {
            printSummary(new AirlineLoader().load(AIRLINE_NAME, dataFolder), out);
            return true;
        } catch (IOException e) {
            err.println("Cannot read the data files: " + e);
        } catch (OperationsException e) {
            err.println("Invalid data: " + e.getMessage());
        }
        return false;
    }

    static String banner() {
        return NAME + ": " + DESCRIPTION;
    }

    private static void printSummary(Airline airline, PrintStream out) {
        out.printf("%s: %d airports, %d aircraft, %d flights%n", airline.name(),
                airline.airports().size(), airline.fleet().size(), airline.schedule().flights().size());
        for (Rotation rotation : airline.schedule().rotations()) {
            out.println("  " + rotation);
        }
    }
}
