/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._parser.PythonParser;
import de.se_rwth.commons.logging.Log;

import java.io.StringReader;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class AbstractPythonTest {
  
  private static final PythonTool pythonTool = new PythonTool();
  
  private static void runCocos(ASTPythonScript astPythonScript) {
    pythonTool.runDefaultCoCos(astPythonScript);
  }
  
  public Optional<ASTPythonScript> parseModelFromFileAndReturnASTPythonScript(
      String modelFileName) {
    Log.getFindings().clear();
    PythonParser parser = new PythonParser();
    Optional<ASTPythonScript> astPythonScriptOptional = Optional.empty();
    assertDoesNotThrow(() -> parser.parsePythonScript("src/test/resources/" + modelFileName));
    
    return astPythonScriptOptional;
  }
  
  public int parseModelFromFileAndReturnErrorCount(String modelFileName) {
    parseModelFromFileAndReturnASTPythonScript(modelFileName);
    return (int) Log.getErrorCount();
  }
  
  public void parseModelFromFileAndExpectErrors(String modelFileName, int expectedErrorCount) {
    assertEquals(expectedErrorCount, parseModelFromFileAndReturnErrorCount(modelFileName));
  }
  
  public void parseModelFromFileAndExpectSuccess(String modelFileName) {
    parseModelFromFileAndExpectErrors(modelFileName, 0);
  }
  
  public Optional<ASTPythonScript> parseModelFromStringAndReturnASTPythonScript(String codeString) {
    Log.getFindings().clear();
    PythonParser pythonParser = new PythonParser();
    Optional<ASTPythonScript> astPythonScriptOptional = Optional.empty();
    assertDoesNotThrow(() -> pythonParser.parse(new StringReader(codeString)));
    
    //astPythonScriptOptional.ifPresent(AbstractTest::runCocos);
    return astPythonScriptOptional;
  }
  
  public int parseModelFromStringAndReturnErrorCount(String codeString) {
    parseModelFromStringAndReturnASTPythonScript(codeString);
    
    return (int) Log.getErrorCount();
  }
  
  public void parseModelFromStringAndExpectErrorCount(String codeString, int expectedErrorCount) {
    assertEquals(expectedErrorCount, parseModelFromStringAndReturnErrorCount(codeString));
  }
  
  public void parseModelFromStringAndExpectSuccess(String codeString) {
    parseModelFromStringAndExpectErrorCount(codeString, 0);
  }
  
  public void parseModelFromFileAndExpectFail(String codeString) {
    try {
      var errorCount = parseModelFromFileAndReturnErrorCount(codeString);
      assertTrue(errorCount > 0, "Expected some errors here, but no occurred!");
    }
    catch (Exception e) {
      assertNotNull(e);
    }
  }
  
  public void parseModelFromStringAndExpectFail(String codeString) {
    try {
      var errorCount = parseModelFromStringAndReturnErrorCount(codeString);
      assertTrue(errorCount > 0, "Expected some errors here, but no occurred!");
    }
    catch (Exception e) {
      assertNotNull(e);
    }
  }
  
}
