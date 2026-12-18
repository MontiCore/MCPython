/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._cocos.PythonCoCos;
import de.monticore.python._prettyprint.PythonLayout;

import de.monticore.python._ast.ASTPythonScript;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Compares the AST of every sample that parses with the syntax tree of CPython. The task
 * {@code pythonAst} writes the trees of CPython first ({@code src/test/python/ast_dumps.py}) and
 * runs this test, which is excluded from the normal {@code test} task.
 * <p>
 * Different trees are expected for now, so they are only reported: for every folder of samples a
 * {@code .md} file with the differences, grouped by the first node that differs, and a {@code .tsv}
 * file with the result of every sample, to compare two versions of the grammar.
 */
@Tag("astComparison")
public class PythonAstComparisonTest {
  
  /** A node name, a value, or a bracket; commas and spaces are left out. */
  protected static final Pattern TOKEN = Pattern.compile("[^\\s,()\\[\\]]+|[()\\[\\]]");
  
  protected static final int CONTEXT = 12;
  
  enum Result {
    SAME, DIFFERENT, NOT_PARSED, REJECTED_BY_CPYTHON, NOT_RUN
  }
  
  @TestFactory
  Stream<DynamicTest> comparesWithCPython() {
    String folders = System.getProperty("pythonAst.samples");
    assertFalse(folders == null, "Run this test with the Gradle task pythonAst");
    Path expected = Path.of(System.getProperty("pythonAst.expected"));
    Path reports = Path.of(System.getProperty("pythonAst.reports"));
    return Stream.of(folders.split(File.pathSeparator)).map(Path::of).map(samples -> {
      String name = samples.getFileName().toString();
      return DynamicTest.dynamicTest(name, () -> compare(samples, expected.resolve(name), reports
          .resolve(name), printed(name)));
    });
  }
  
  /** Where the printed source of a corpus goes, for CPython to compare (ast_dumps.py printed). */
  protected Optional<Path> printed(String corpus) {
    return Optional.ofNullable(System.getProperty("pythonAst.printed")).map(p -> Path.of(p).resolve(
        corpus));
  }
  
  protected void compare(Path samples, Path expected, Path report, Optional<Path> printed)
      throws IOException, InterruptedException {
    List<String> files = PythonCoverageTest.findSampleFiles(samples);
    assertFalse(files.isEmpty(), "No sample files found in " + samples);
    Map<String, Result> results = new TreeMap<>();
    Map<String, List<String>> differences = new TreeMap<>();
    Map<String, List<String>> cocoErrors = new TreeMap<>();
    for (String file : files) {
      Path tree = expected.resolve(file + ".ast");
      if (PythonCoverageTest.leakedParser != null) {
        results.put(file, Result.NOT_RUN);
        continue;
      }
      Optional<ASTPythonScript> ast = parse(samples.resolve(file), file);
      Optional<List<String>> actual = ast.map(a -> new PythonAstDump().dump(a));
      if (ast.isPresent() && printed.isPresent()) {
        print(ast.get(), printed.get().resolve(file));
      }
      if (ast.isPresent() && Files.exists(tree)) {
        List<String> errors = cocoErrors(ast.get());
        if (!errors.isEmpty()) {
          cocoErrors.put(file, errors);
        }
      }
      if (actual.isEmpty()) {
        results.put(file, Result.NOT_PARSED);
      }
      else if (!Files.exists(tree)) {
        results.put(file, Result.REJECTED_BY_CPYTHON);
      }
      else {
        List<String> difference = difference(Files.readAllLines(tree), actual.get());
        results.put(file, difference.isEmpty() ? Result.SAME : Result.DIFFERENT);
        if (!difference.isEmpty()) {
          differences.computeIfAbsent(difference.getFirst(), k -> new ArrayList<>()).add("- `"
              + file + "`\n  - CPython: `" + difference.get(1) + "`\n  - MCPython: `" + difference
                  .get(2) + "`");
        }
      }
    }
    write(report, results, differences);
    writeCoCos(report.resolveSibling("cocos-" + report.getFileName() + ".md"), cocoErrors, count(
        results, Result.SAME) + count(results, Result.DIFFERENT));
  }
  
  /** The errors of the default CoCos: none for a sample that CPython compiles. */
  protected List<String> cocoErrors(ASTPythonScript ast) {
    int before = Log.getFindings().size();
    PythonCoCos.createDefaultChecker().checkAll(ast);
    List<String> errors = Log.getFindings().subList(before, Log.getFindings().size()).stream()
        .filter(Finding::isError).map(Finding::toString).toList();
    return errors;
  }
  
  protected void writeCoCos(Path report, Map<String, List<String>> errors, long checked)
      throws IOException {
    List<String> lines = new ArrayList<>();
    lines.add("## " + report.getFileName() + ": the default CoCos report " + errors.size() + " of "
        + checked + " valid samples");
    lines.add("");
    errors.forEach((file, messages) -> {
      lines.add("- `" + file + "`");
      messages.forEach(m -> lines.add("  - " + m));
    });
    Files.write(report, lines);
  }
  
  /** The dump of the AST, or empty if the file does not parse. */
  protected Optional<List<String>> dump(Path path, String file) throws InterruptedException {
    return parse(path, file).map(a -> new PythonAstDump().dump(a));
  }
  
  /**
   * Writes the pretty printed source in UTF-8, the printer keeps no coding declaration; a failure
   * of the printer is left for CPython to report.
   */
  protected void print(ASTPythonScript ast, Path target) throws IOException {
    String source;
    try {
      source = PythonLayout.toSource(PythonMill.prettyPrint(ast, true));
    }
    catch (RuntimeException e) {
      source = "# the pretty printer failed: " + e + "\n(\n";
    }
    Files.createDirectories(target.getParent());
    Files.writeString(target, source);
  }
  
  /** The AST, or empty if the file does not parse. */
  protected Optional<ASTPythonScript> parse(Path path, String file) throws InterruptedException {
    PythonCoverageTest.initLanguage();
    Optional<ASTPythonScript> ast;
    try {
      ast = PythonCoverageTest.runWithTimeout(file, PythonCoverageTest.TIMEOUT, file, "parsing",
          () -> PythonMill.parser().parse(path.toAbsolutePath().toString()));
    }
    catch (AssertionError e) { // a timeout or an exception of the parser
      return Optional.empty();
    }
    return Log.getErrorCount() > 0 ? Optional.empty() : ast;
  }
  
  /**
   * The first difference as [kind, part of the expected tree, part of the actual tree], or an empty
   * list if the trees are the same.
   */
  protected List<String> difference(List<String> expected, List<String> actual) {
    List<String> expectedTokens = tokens(expected);
    List<String> actualTokens = tokens(actual);
    if (expectedTokens.equals(actualTokens)) {
      return List.of();
    }
    int i = 0;
    while (i < expectedTokens.size() && i < actualTokens.size() && expectedTokens.get(i).equals(
        actualTokens.get(i))) {
      i++;
    }
    return List.of("`" + at(expectedTokens, i) + "` is `" + at(actualTokens, i) + "`", part(
        expectedTokens, i), part(actualTokens, i));
  }
  
  protected List<String> tokens(List<String> lines) {
    List<String> result = new ArrayList<>();
    for (String line : lines) {
      Matcher matcher = TOKEN.matcher(line);
      while (matcher.find()) {
        result.add(matcher.group());
      }
    }
    return result;
  }
  
  protected String at(List<String> tokens, int i) {
    return i < tokens.size() ? tokens.get(i) : "(end)";
  }
  
  protected String part(List<String> tokens, int i) {
    return String.join(" ", tokens.subList(Math.max(0, i - CONTEXT), Math.min(tokens.size(), i
        + CONTEXT)));
  }
  
  protected void write(Path report, Map<String, Result> results,
      Map<String, List<String>> differences) throws IOException {
    long same = count(results, Result.SAME);
    long different = count(results, Result.DIFFERENT);
    List<String> lines = new ArrayList<>();
    lines.add("## " + report.getFileName() + ": " + same + " of " + (same + different)
        + " syntax trees are the same as in CPython");
    lines.add("");
    lines.add("Not compared: " + count(results, Result.NOT_PARSED) + " do not parse, " + count(
        results, Result.REJECTED_BY_CPYTHON) + " are rejected by CPython, " + count(results,
            Result.NOT_RUN) + " were not run.");
    List<String> kinds = new ArrayList<>(differences.keySet());
    kinds.sort(Comparator.comparing((String kind) -> -differences.get(kind).size()));
    for (String kind : kinds) {
      lines.add("");
      lines.add("### " + kind + " (" + differences.get(kind).size() + ")");
      lines.add("");
      lines.addAll(differences.get(kind));
    }
    Files.createDirectories(report.getParent());
    Files.write(report.resolveSibling(report.getFileName() + ".md"), lines);
    Files.write(report.resolveSibling(report.getFileName() + ".tsv"), results.entrySet().stream()
        .map(e -> e.getKey() + "\t" + e.getValue()).toList());
  }
  
  protected long count(Map<String, Result> results, Result result) {
    return results.values().stream().filter(r -> r == result).count();
  }
  
}
