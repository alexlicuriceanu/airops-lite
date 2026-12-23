package airops.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.InvalidPathException;

import airops.common.OperationsException;

/**
 * Entry point of pushback-lite. It runs the command given on the command line; see {@link Commands#USAGE}.
 */
public final class AirOpsApplication {

    static final String NAME = "pushback-lite";
    static final String DESCRIPTION = "airline operations simulator and disruption recovery engine";

    static final int SUCCESS = 0;
    static final int DATA_ERROR = 1;
    static final int USAGE_ERROR = 2;

    private AirOpsApplication() {
        // entry point only: not meant to be instantiated
    }

    /**
     * @param args a command with its arguments, or nothing to run everything
     */
    public static void main(String[] args) {
        int exitCode = run(System.out, System.err, args);
        if (exitCode != SUCCESS) {
            System.exit(exitCode);
        }
    }

    /**
     * Runs one command.
     *
     * @return the exit code of the program
     */
    static int run(PrintStream out, PrintStream err, String... args) {
        out.println(banner());
        try {
            CommandLine line = CommandLine.parse(args);
            Commands.find(line.command()).run(line, out);
            return SUCCESS;
        } catch (UsageException | InvalidPathException e) {
            err.println(e.getMessage());
            err.print(Commands.USAGE);
            return USAGE_ERROR;
        } catch (IOException e) {
            err.println("Cannot read or write a file: " + e);
            return DATA_ERROR;
        } catch (OperationsException e) {
            err.println("Invalid data: " + e.getMessage());
            return DATA_ERROR;
        }
    }

    static String banner() {
        return NAME + ": " + DESCRIPTION;
    }
}
