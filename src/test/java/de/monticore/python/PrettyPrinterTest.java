/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTEmptyStatement;
import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._ast.ASTStatement;
import de.monticore.runtime.junit.TestWithMCLanguage;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@TestWithMCLanguage(PythonMill.class)
public class PrettyPrinterTest {
  
  @Test
  public void testPrettyPrinterDoesNotCrash() throws IOException {
    ASTPythonScript ast = PythonMill.parser().parse("src/test/resources/samples/speed_camera.py")
        .get();
    String prettyPrinted = PythonMill.prettyPrint(ast, true);
    assertNotNull(prettyPrinted);
  }
  
  @Test
  public void testPrettyPrintTryExcept() throws IOException {
    assertPrettyPrintReparses("try:\n" + "    x = 1\n" + "except (ValueError, TypeError) as e:\n"
        + "    pass\n" + "except KeyError: pass\n" + "finally:\n" + "    pass\n");
  }
  
  @Test
  public void testPrettyPrintMatch() throws IOException {
    assertPrettyPrintReparses("match x:\n" + "    case 1 | 2:\n" + "        pass\n"
        + "    case [1, 2] as y:\n" + "        pass\n" + "    case _: pass\n");
  }
  
  @Test
  public void testPrettyPrintStrings() throws IOException {
    String printed = assertPrettyPrintReparses("x = 'a' in y\n" + "x = f'ab' in y\n"
        + "x = f'''a {b}\nc'''\n" + "x = f\"\"\"a {b}\nc\"\"\"\n");
    assertTrue(printed.contains("f'ab' in y"), printed);
    assertTrue(printed.contains("f'''a {b}\nc'''"), printed);
  }
  
  // the comma after an assignment is only printed if it was in the source
  @Test
  public void testPrettyPrintAssignmentTrailingComma() throws IOException {
    String printed = assertPrettyPrintReparses("print(a, sep='', end='x')\n" + "x = 1\n"
        + "a.y = 1,\n" + "z: int = 1\n");
    assertFalse(printed.contains(",,"), printed);
    assertFalse(printed.contains(",)"), printed);
    assertTrue(printed.contains("x=1 "), printed);
    // `y = 1,` would be a MultiVariableDeclaration, which has its own optional-comma printer issue
    assertTrue(printed.contains("a.y=1,"), printed);
    assertTrue(printed.contains("z:int=1 "), printed);
  }
  
  // The following statements were pretty printed as invalid Python or with a different meaning
  // (found with the transformation language). The AST does not keep the optional commas, so only
  // the printed code shows the difference.
  
  // was printed as "from import logging,"
  @Test
  public void testPrettyPrintImport() throws IOException {
    String printed = assertPrettyPrintReparses("import logging\n");
    assertFalse(printed.contains("from"), printed);
  }
  
  // was printed as "(1+z,)", a tuple: an expression in parentheses is parsed as a TupleLiteral
  @Test
  public void testPrettyPrintParenthesizedExpression() throws IOException {
    String printed = assertPrettyPrintReparses("x = y * (1 + z)\n");
    assertFalse(printed.contains("1+z,"), printed);
  }
  
  // was printed as "return x*2,", which returns a tuple
  @Test
  public void testPrettyPrintReturn() throws IOException {
    String printed = assertPrettyPrintReparses("def f(x):\n" + "    return x * 2\n");
    assertFalse(printed.contains("x*2,"), printed);
  }
  
  // was printed as "[,]"
  @Test
  public void testPrettyPrintEmptyList() throws IOException {
    String printed = assertPrettyPrintReparses("items = []\n");
    assertFalse(printed.contains("[,]"), printed);
  }
  
  // was printed as "for p,in prices:", which unpacks one-element tuples
  @Test
  public void testPrettyPrintForLoop() throws IOException {
    String printed = assertPrettyPrintReparses("for p in prices:\n" + "    total = total + p\n");
    assertFalse(printed.contains("p,in"), printed);
  }
  
  // was printed as "[p for _,p,in items,]", which iterates over a tuple containing the items
  @Test
  public void testPrettyPrintComprehension() throws IOException {
    String printed = assertPrettyPrintReparses("x = [p for _, p in items]\n");
    assertFalse(printed.contains("p,in"), printed);
    assertFalse(printed.contains("items,"), printed);
  }
  
  // pretty prints the model and checks that the printed code parses to the same AST
  private String assertPrettyPrintReparses(String model) throws IOException {
    ASTPythonScript ast = PythonMill.parser().parse_String(model).get();
    String prettyPrinted = PythonMill.prettyPrint(ast, true);
    
    Optional<ASTPythonScript> reparsed = PythonMill.parser().parse_String(prettyPrinted);
    assertTrue(reparsed.isPresent(), "Pretty printed model does not parse:\n" + prettyPrinted);
    // a script ends with an empty statement (from the last line end), the pretty printed one with
    // another one (the pretty printer adds a statement end)
    removeTrailingEmptyStatements(ast);
    removeTrailingEmptyStatements(reparsed.get());
    assertTrue(ast.deepEquals(reparsed.get()),
        "Pretty printed model has a different AST:\n" + model + "was printed as\n" + prettyPrinted);
    return prettyPrinted;
  }
  
  private void removeTrailingEmptyStatements(ASTPythonScript script) {
    List<ASTStatement> statements = script.getStatementList();
    while (!statements.isEmpty() && statements.getLast() instanceof ASTEmptyStatement) {
      statements.removeLast();
    }
  }
  
}
