package airops.app;

import java.io.IOException;
import java.io.PrintStream;

import airops.common.OperationsException;

/**
 * Something the application can do.
 */
@FunctionalInterface
interface Command {

    void run(CommandLine line, PrintStream out) throws IOException, OperationsException, UsageException;
}
