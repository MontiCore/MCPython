/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class PrettyPrinterTest {
  
  @Test
  public void testPrettyPrinterDoesNotCrash() throws IOException {
    PythonMill.init();
    
    ASTPythonScript ast = PythonMill.parser().parse("src/test/resources/samples/speed_camera.py")
        .get();
    String prettyPrinted = PythonMill.prettyPrint(ast, true);
    assertNotNull(prettyPrinted);
  }
  
  @Test
  public void testPrettyPrintTryExcept() throws IOException {
    assertPrettyPrintReparses("""
        try:
            x = 1
        except (ValueError, TypeError) as e:
            pass
        except KeyError: pass
        finally:
            pass
        """);
  }
  
  @Test
  public void testPrettyPrintMatch() throws IOException {
    assertPrettyPrintReparses("""
        match x:
            case 1 | 2:
                pass
            case [1, 2] as y:
                pass
            case _: pass
        """);
  }
  
  @Test
  public void testPrettyPrintStrings() throws IOException {
    String printed = assertPrettyPrintReparses("""
        x = 'a' in y
        x = f'ab' in y
        x = f'''a {b}
        c'''
        x = f""\"a {b}
        c""\"
        """);
    assertTrue(printed.contains("f'ab' in y"), printed);
    assertTrue(printed.contains("f'''a {b}\nc'''"), printed);
  }
  
  // the comma after an assignment is only printed if it was in the source
  @Test
  public void testPrettyPrintAssignmentTrailingComma() throws IOException {
    String printed = assertPrettyPrintReparses("""
        print(a, sep='', end='x')
        x = 1
        a.y = 1,
        z: int = 1
        """);
    assertFalse(printed.contains(",,"), printed);
    assertFalse(printed.contains(",)"), printed);
    assertTrue(printed.contains("x=1 "), printed);
    // `y = 1,` would be a MultiVariableDeclaration, which has its own optional-comma printer issue
    assertTrue(printed.contains("a.y=1,"), printed);
    assertTrue(printed.contains("z:int=1 "), printed);
  }
  
  private String assertPrettyPrintReparses(String model) throws IOException {
    PythonMill.init();
    Log.init();
    Log.enableFailQuick(false);
    
    ASTPythonScript ast = PythonMill.parser().parse_String(model).get();
    String prettyPrinted = PythonMill.prettyPrint(ast, true);
    
    Optional<ASTPythonScript> reparsed = PythonMill.parser().parse_String(prettyPrinted);
    assertTrue(reparsed.isPresent(), "Pretty printed model does not parse:\n" + prettyPrinted);
    assertEquals(0, Log.getErrorCount());
    return prettyPrinted;
  }
  
}
