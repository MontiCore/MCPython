/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._parser.PythonParser;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicContainer;
import org.junit.jupiter.api.DynamicNode;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static de.monticore.runtime.junit.PrettyPrinterTester.testPrettyPrinter;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Grammar coverage: parses every sample file under {@code src/test/resources/python-coverage/}.
 * <p>
 * Not all of Python is supported yet, so failures here are expected. These tests are excluded from
 * the normal {@code test} task and run with {@code gradlew pythonCoverage} (failures are recorded,
 * not fatal). {@code gradlew compareCoverage} runs the samples of all branches against the grammar
 * of every branch and compares the results (the samples are then read from
 * {@code pythonCoverage.root}).
 * <p>
 * The tests are grouped as chapter -> section -> file. The name of each file test is always the
 * full relative path (e.g. {@code compound_statements/try/except_star.py}), because the branch
 * comparison matches results by that name.
 * <p>
 * Every file that parses also gets a pretty printer round trip (as in {@link PrettyPrinterTest}), a
 * test of its own named after the file plus {@link #ROUND_TRIP}. It is skipped if the file does not
 * parse, so the parse results
 * stay comparable across branches.
 */
@Tag("coverage")
public class PythonCoverageTest {
  
  /**
   * Root folder of the samples; can be overridden with the system property
   * {@code pythonCoverage.root}.
   */
  static final Path ROOT = Paths.get(System.getProperty("pythonCoverage.root",
      "src/test/resources/python-coverage"));
  
  /**
   * The time for parsing one file; can be overridden (in seconds) with the system property
   * {@code pythonCoverage.timeout}.
   */
  static final Duration TIMEOUT = Duration.ofSeconds(Long.getLong("pythonCoverage.timeout", 10));
  
  /** The round trip parses twice and pretty prints, so it gets twice the time of parsing. */
  static final Duration ROUND_TRIP_TIMEOUT = TIMEOUT.multipliedBy(2);
  
  /** How long a timed-out parser may take to stop before the following tests are skipped. */
  static final Duration STOP_TIMEOUT = Duration.ofSeconds(10);
  
  /** Suffix of the name of a round-trip test; gradle/python-coverage.gradle relies on it. */
  static final String ROUND_TRIP = " [round trip]";
  
  /** The files whose parse test passed, so their round-trip test runs. */
  static final Set<String> parsedFiles = ConcurrentHashMap.newKeySet();
  
  @TestFactory
  List<DynamicNode> pythonCoverage() throws IOException {
    List<String> files = findSampleFiles(ROOT);
    assertFalse(files.isEmpty(), "No sample files found in " + ROOT.toAbsolutePath());
    
    // chapter -> section -> files (sorted, so the order is stable)
    Map<String, Map<String, List<String>>> tree = new TreeMap<>();
    for (String file : files) {
      String[] parts = file.split("/");
      String chapter = parts.length > 1 ? parts[0] : "(root)";
      String section = parts.length > 2 ? parts[1] : "(chapter root)";
      Map<String, List<String>> sections = tree.computeIfAbsent(chapter, k -> new TreeMap<>());
      sections.computeIfAbsent(section, k -> new ArrayList<>()).add(file);
    }
    
    List<DynamicNode> chapters = new ArrayList<>();
    for (Map.Entry<String, Map<String, List<String>>> chapter : tree.entrySet()) {
      List<DynamicNode> sections = new ArrayList<>();
      for (Map.Entry<String, List<String>> section : chapter.getValue().entrySet()) {
        List<DynamicNode> tests = new ArrayList<>();
        for (String file : section.getValue()) {
          URI source = ROOT.resolve(file).toUri(); // lets the IDE open the sample from the test
          tests.add(DynamicTest.dynamicTest(file, source, () -> assertParses(file)));
          tests.add(DynamicTest.dynamicTest(file + ROUND_TRIP, source, () -> assertRoundTrip(
              file)));
        }
        sections.add(DynamicContainer.dynamicContainer(section.getKey(), tests));
      }
      chapters.add(DynamicContainer.dynamicContainer(chapter.getKey(), sections));
    }
    return chapters;
  }
  
  /** Returns all {@code .py} files below {@code root} as sorted, '/'-separated relative paths. */
  static List<String> findSampleFiles(Path root) throws IOException {
    try (
        Stream<Path> s = Files.walk(root)
    ) {
      return s.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().endsWith(".py"))
          .map(p -> root.relativize(p).toString().replace('\\', '/')).sorted().toList();
    }
  }
  
  /**
   * The file whose parser thread was still running after its timeout, or null. The parser ignores
   * interrupts, so such a thread keeps running and shares the static {@code Log} and
   * {@code PythonMill} with the following tests, which would make their results random. Those tests
   * are therefore skipped (the comparison counts them as "not run", neither parsed nor lost).
   */
  static volatile String leakedParser = null;
  
  // Failures are plain AssertionErrors and not JUnit's fail() or assertTimeoutPreemptively:
  // Gradle 8.5 (used in CI) cannot map an AssertionFailedError without expected/actual values and
  // logs every error message twice.
  static void assertParses(String file) throws InterruptedException {
    abortIfParserLeaked();
    Path path = ROOT.resolve(file);
    initLanguage();
    Optional<ASTPythonScript> ast = runWithTimeout(file, TIMEOUT, file + " does not parse",
        "parsing", () -> PythonMill.parser().parse(path.toAbsolutePath().toString()));
    
    String errors = errors();
    if (Log.getErrorCount() > 0) {
      throw new AssertionError(file + " does not parse:\n" + errors);
    }
    if (ast.isEmpty()) {
      throw new AssertionError(file + " does not parse: no AST was returned");
    }
    parsedFiles.add(file);
  }
  
  /**
   * The pretty printer round trip of {@code PrettyPrinterTest}: parses the file, pretty prints it,
   * parses the printed model and compares the ASTs (PrettyPrinterTester).
   */
  static void assertRoundTrip(String file) throws InterruptedException, IOException {
    abortIfParserLeaked();
    if (!parsedFiles.contains(file)) {
      Assumptions.abort("Not run: " + file + " does not parse");
    }
    // decoded like the parser reads a file: invalid UTF-8 (e.g. a Latin-1 sample) is replaced
    String model = new String(Files.readAllBytes(ROOT.resolve(file)), StandardCharsets.UTF_8);
    String failure = file + " fails the pretty printer round trip";
    initLanguage();
    runWithTimeout(file, ROUND_TRIP_TIMEOUT, failure, "the round trip", () -> {
      PythonParser parser = PythonMill.parser();
      String[] printed = { null };
      try {
        testPrettyPrinter(model, parser, m -> parser.parse_String(m).map(
            PrettyPrinterTest::withoutTrailingEmptyStatements), ast -> printed[0] = PythonMill
                .prettyPrint(ast, true), m -> true);
      }
      catch (AssertionError e) {
        // a plain AssertionError with the findings and the printed model, see assertParses
        String details = errors().isEmpty() ? "" : "\n" + errors();
        if (printed[0] != null) {
          details += "\n--- pretty printed ---\n" + printed[0];
        }
        throw new AssertionError(failure + ": " + e.getMessage() + details);
      }
      return null;
    });
  }
  
  static void abortIfParserLeaked() {
    if (leakedParser != null) {
      Assumptions.abort("Not run: the parser of " + leakedParser
          + " did not stop after its timeout");
    }
  }
  
  static void initLanguage() {
    PythonMill.init();
    Log.init();
    Log.enableFailQuick(false);
  }
  
  static String errors() {
    return Log.getFindings().stream().filter(Finding::isError).map(Finding::toString).collect(
        Collectors.joining("\n"));
  }
  
  /**
   * Runs the task in a daemon thread, so a parser that never stops does not keep the test JVM
   * alive, and fails with {@code failure} if it takes longer than {@code timeout} or throws. An
   * {@link AssertionError} of the task is passed on unchanged.
   */
  static <T> T runWithTimeout(String file, Duration timeout, String failure, String what,
      Callable<T> task) throws InterruptedException {
    // no ExecutorService: its close() would wait for a parser that never stops
    FutureTask<T> future = new FutureTask<>(task);
    Thread thread = new Thread(future, "coverage-parser");
    thread.setDaemon(true);
    thread.start();
    try {
      return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
    }
    catch (TimeoutException e) {
      future.cancel(true);
      thread.join(STOP_TIMEOUT.toMillis());
      if (thread.isAlive()) {
        leakedParser = file;
      }
      throw new AssertionError(failure + ": " + what + " took longer than " + timeout.toSeconds()
          + "s");
    }
    catch (ExecutionException e) {
      if (e.getCause() instanceof AssertionError assertionError) {
        throw assertionError;
      }
      throw new AssertionError(failure + ": " + what + " threw " + e.getCause(), e.getCause());
    }
  }
  
}
