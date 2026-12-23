package airops.app;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What the user typed: the name of a command, its arguments and the data folder.
 */
record CommandLine(String command, List<String> arguments, Path dataFolder) {

    /** What to do when no command is given. */
    static final String DEFAULT_COMMAND = "all";

    private static final String DATA_OPTION = "--data";
    private static final Path DEFAULT_DATA_FOLDER = Path.of("data");

    CommandLine {
        arguments = List.copyOf(arguments);
    }

    /**
     * @throws UsageException if there is an unknown option, or {@code --data} has no folder
     */
    static CommandLine parse(String... args) throws UsageException {
        Path dataFolder = DEFAULT_DATA_FOLDER;
        List<String> words = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals(DATA_OPTION)) {
                i++;
                if (i == args.length) {
                    throw new UsageException(DATA_OPTION + " needs a folder");
                }
                dataFolder = Path.of(args[i]);
            } else if (args[i].startsWith("--")) {
                throw new UsageException("Unknown option: " + args[i]);
            } else {
                words.add(args[i]);
            }
        }
        return words.isEmpty()
                ? new CommandLine(DEFAULT_COMMAND, List.of(), dataFolder)
                : new CommandLine(words.get(0), words.subList(1, words.size()), dataFolder);
    }

    /**
     * @throws UsageException if there are too few or too many arguments
     */
    void requireArguments(int minimum, int maximum) throws UsageException {
        if (arguments.size() < minimum || arguments.size() > maximum) {
            throw new UsageException("Wrong number of arguments for " + command);
        }
    }

    Optional<String> argument(int index) {
        return index < arguments.size() ? Optional.of(arguments.get(index)) : Optional.empty();
    }
}
