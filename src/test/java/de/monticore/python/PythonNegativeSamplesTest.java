/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._cocos.PythonCoCos;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import de.se_rwth.commons.logging.LogStub;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The negative samples are no Python: CPython rejects them (checked by the Gradle task pythonAst),
 * and MCPython must reject them too, either the parser ("# Expected: parse error") or the default
 * CoCos with the error code in the header ("# Expected: 0xB4C01").
 */
public class PythonNegativeSamplesTest {
  
  protected static final Path ROOT = Path.of("src/test/resources/python-negative");
  
  protected static final String PARSE_ERROR = "parse error";
  
  @TestFactory
  Stream<DynamicTest> negativeSamplesAreRejected() throws IOException {
    List<Path> files;
    try (
        Stream<Path> walk = Files.walk(ROOT)
    ) {
      files = walk.filter(p -> p.toString().endsWith(".py")).sorted().toList();
    }
    assertFalse(files.isEmpty(), "No negative samples in " + ROOT);
    return files.stream().map(file -> DynamicTest.dynamicTest(ROOT.relativize(file).toString()
        .replace('\\', '/'), () -> check(file)));
  }
  
  protected void check(Path file) throws IOException {
    String model = Files.readString(file, StandardCharsets.UTF_8);
    String expected = model.lines().filter(l -> l.startsWith("# Expected:")).findFirst().map(l -> l
        .substring("# Expected:".length()).trim()).orElseThrow(() -> new AssertionError(
            "No '# Expected:' header in " + file));
    LogStub.init();
    Log.enableFailQuick(false);
    PythonMill.init();
    Optional<ASTPythonScript> ast = PythonMill.parser().parse_String(model);
    boolean parsed = ast.isPresent() && Log.getErrorCount() == 0;
    if (expected.equals(PARSE_ERROR)) {
      assertFalse(parsed, file + " parses, but should not");
      return;
    }
    assertTrue(parsed, file + " does not parse: " + Log.getFindings());
    PythonCoCos.createDefaultChecker().checkAll(ast.get());
    List<String> errors = Log.getFindings().stream().filter(Finding::isError).map(Finding::getMsg)
        .toList();
    assertTrue(errors.stream().anyMatch(m -> m.startsWith(expected)), file + " expects " + expected
        + ", found " + errors);
  }
  
}
