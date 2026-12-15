package architecture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks that the layers stay separate. Reads the source files only: needs no database.
 * Run from the project root.
 */
public class LayerRulesTest {

    private static final Path SOURCES = Path.of("src", "main", "java");

    // Package -> what its code must never mention. Sub-packages are included.
    private static final Map<String, List<String>> FORBIDDEN = new LinkedHashMap<>();

    static {
        FORBIDDEN.put("client", List.of("server.", "ocsf.server.", "il.ac.braude.ocsfplus.server.",
                "java.sql.", "framework."));
        FORBIDDEN.put("server", List.of("client.", "ocsf.client.", "il.ac.braude.ocsfplus.client.", "framework."));
        FORBIDDEN.put("common", List.of("client.", "server.", "ocsf.", "il.", "java.sql.", "javafx.", "framework."));
        FORBIDDEN.put("client.boundary", List.of("common.", "client.CrisisClient"));
        FORBIDDEN.put("client.control", List.of("client.boundary."));
        FORBIDDEN.put("server.boundary", List.of("common.", "server.dao."));
        FORBIDDEN.put("server.control", List.of("server.boundary.", "javafx."));
        FORBIDDEN.put("server.dao", List.of("server.control.", "server.boundary.", "javafx."));
    }

    // A qualified class name, such as server.dao.TaskDao or java.sql.*
    private static final Pattern NAME = Pattern.compile(
            "(?<![\\w.])(?:[a-z][a-z0-9]*\\.)+(?:[A-Z]\\w*|\\*)");

    public static void main(String[] args) throws IOException {
        List<String> violations = new ArrayList<>();
        int files = 0;
        try (Stream<Path> paths = Files.walk(SOURCES)) {
            for (Path file : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                files++;
                check(file, violations);
            }
        }
        if (files == 0) {
            throw new IllegalStateException("No source files found: run from the project root");
        }
        if (!violations.isEmpty()) {
            throw new IllegalStateException("FAIL:\n" + String.join("\n", violations));
        }
        System.out.println("ALL LAYER RULES PASSED (" + files + " files)");
    }

    private static void check(Path file, List<String> violations) throws IOException {
        String packageName = SOURCES.relativize(file.getParent()).toString().replace('\\', '.').replace('/', '.');
        String code = Files.readString(file)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("(?m)//.*$", "")
                .replaceAll("\"(?:\\\\.|[^\"\\\\\\n])*\"", "\"\"");

        FORBIDDEN.forEach((layer, forbidden) -> {
            if (!packageName.equals(layer) && !packageName.startsWith(layer + ".")) {
                return;
            }
            Matcher names = NAME.matcher(code);
            while (names.find()) {
                for (String prefix : forbidden) {
                    if (names.group().startsWith(prefix)) {
                        violations.add(file.getFileName() + " (" + layer + ") uses " + names.group());
                    }
                }
            }
        });
    }
}
