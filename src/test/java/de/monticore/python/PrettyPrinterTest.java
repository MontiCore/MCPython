/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTEmptyStatement;
import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._ast.ASTStatement;
import de.monticore.python._parser.PythonParser;
import de.monticore.runtime.junit.TestWithMCLanguage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static de.monticore.runtime.junit.PrettyPrinterTester.testPrettyPrinter;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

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
  public void testPrettyPrintTryExcept() {
    assertPrettyPrint("""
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
  public void testPrettyPrintMatch() {
    assertPrettyPrint("""
        match x:
            case 1 | 2:
                pass
            case [1, 2] as y:
                pass
            case _: pass
        """);
  }
  
  @Test
  public void testPrettyPrintStrings() {
    assertPrettyPrint("""
        x = 'a' in y
        x = f'ab' in y
        x = f'''a {b}
        c'''
        x = f\"""a {b}
        c\"""
        """, printed -> {
      assertTrue(printed.contains("f'ab' in y"), printed);
      // the text stays as it is; a field starts with a space, as "{{" would be a brace in the text
      assertTrue(printed.contains("f'''a { b}\nc'''"), printed);
      return true;
    });
  }
  
  // the comma after an assignment is only printed if it was in the source
  @Test
  public void testPrettyPrintAssignmentTrailingComma() {
    assertPrettyPrint("""
        print(a, sep='', end='x')
        x = 1
        a.y = 1,
        b = 1,
        z: int = 1
        """, printed -> {
      assertFalse(printed.contains(",,"), printed);
      assertFalse(printed.contains(",)"), printed);
      assertTrue(printed.contains("x=1 "), printed);
      // the value of an assignment is a list of expressions, which keeps the trailing comma
      assertTrue(withoutWhitespace(printed).contains("a.y=1,"), printed);
      assertTrue(withoutWhitespace(printed).contains("b=1,"), printed);
      assertTrue(printed.contains("z:int=1 "), printed);
      return true;
    });
  }
  
  // the operator is an enum, which the generated printer cannot print
  @Test
  public void testPrettyPrintAugmentedAssignment() {
    List<String> operators = List.of("+=", "-=", "*=", "@=", "/=", "//=", "%=", "**=", ">>=", "<<=",
        "&=", "^=", "|=");
    String source = operators.stream().map(o -> "x " + o + " 1\n").collect(Collectors.joining());
    assertPrettyPrint(source, printed -> {
      operators.forEach(o -> assertTrue(withoutWhitespace(printed).contains("x" + o + "1"),
          printed));
      return true;
    });
  }
  
  /**
   * Statements that were pretty printed as invalid Python or with a different meaning (found with
   * the transformation language), mostly because of a comma: a trailing comma makes a tuple, e.g.,
   * "return x," returns a tuple. The AST does not keep most of the optional commas, so the printed
   * code is checked as well: whether it contains the code (without whitespace) or not.
   */
  static Stream<Arguments> printedCode() {
    // @formatter:off (one case per line, the formatter would join them)
    return Stream.of(
        // was printed as "from import logging,", then as "import logging,", which is not valid Python
        arguments(named("import: without from", "import logging\n"), "from", false),
        arguments(named("import: no trailing comma", "import logging\n"), "logging,", false),
        arguments(named("import: no trailing comma of several modules", "import os, sys\n"),
            "sys,", false),
        // was printed as "(1+z,)": an expression in parentheses is parsed as a TupleLiteral
        arguments(named("parentheses: no tuple", "x = y * (1 + z)\n"), "1+z,", false),
        arguments(named("tuple: keeps the comma of one element", "x = y * (1 + z,)\n"), "1+z,",
            true),
        arguments(named("tuple: no comma in an empty one", "x = ()\n"), "(,)", false),
        arguments(named("tuple: two elements", "x = (1, 2)\n"), "(1,2", true),
        // was printed as "return x*2,"
        arguments(named("return: no tuple", """
            def f(x):
                return x * 2
            """), "x*2,", false),
        arguments(named("return: keeps the tuple", """
            def f(x):
                return x * 2,
            """), "x*2,", true),
        // was printed as "yield x*2,"
        arguments(named("yield: no tuple", """
            def f(x):
                yield x * 2
            """), "x*2,", false),
        arguments(named("yield: keeps the tuple", """
            def f(x):
                yield x * 2,
            """), "x*2,", true),
        // was printed as "[,]"
        arguments(named("list: no comma in an empty one", "items = []\n"), "[,]", false),
        // was printed as "for p,in prices:", which unpacks one-element tuples
        arguments(named("for: no tuple of the variables", """
            for p in prices:
                total = total + p
            """), "p,in", false),
        // a trailing comma unpacks one-element tuples, it must be kept
        arguments(named("for: keeps the tuple of the variables", """
            for p, in pairs:
                total = total + p
            """), "p,in", true),
        arguments(named("for: no trailing comma of several variables", """
            for a, b in pairs:
                total = total + b
            """), "b,in", false),
        // was printed as "[p for _,p,in items,]", which is not valid Python
        arguments(named("comprehension: no tuple of the variables", "x = [p for _, p in items]\n"),
            "p,in", false),
        arguments(named("comprehension: no tuple of the items", "x = [p for _, p in items]\n"),
            "items,", false),
        // the other optional commas (and the optional star of a sequence pattern), checked with the
        // Python interpreter: printed as invalid Python or with a different meaning
        // was printed as "{,}"
        arguments(named("dict: no comma in an empty one", "x = {}\n"), "{,}", false),
        // was printed as "def f(,)"
        arguments(named("function: no comma without parameters", """
            def f():
                pass
            """), "(,)", false),
        // was printed as "lambda,:0"
        arguments(named("lambda: no comma without parameters", "y = lambda: 0\n"), "lambda,", false),
        // was printed as "def m(,)"
        arguments(named("method: no comma without parameters", """
            class C:
                @staticmethod
                def m():
                    pass
            """), "(,)", false),
        // was printed as "(int,str,,)"
        arguments(named("tuple type: one comma", "x: (int, str) = c\n"), ",,", false),
        // was printed as "dict[str,int,,]"
        arguments(named("generic type: one comma", "x: dict[str, int] = c\n"), ",,", false),
        // was printed as "list[int,]", a subscript with a tuple
        arguments(named("generic type: no tuple", "x: list[int] = c\n"), "int,]", false),
        // was printed as "(a,b,)=c,", which unpacks the tuple (c,)
        arguments(named("unpacking: no tuple of the value", "(a, b) = c\n"), "=c,", false),
        // a trailing comma of the names unpacks a one-element tuple, it must be kept
        arguments(named("unpacking: keeps the tuple of one name", "(a,) = c\n"), "(a,)", true),
        arguments(named("unpacking: no tuple of one name", "(a) = c\n"), "(a,)", false),
        arguments(named("unpacking: no comma after targets that are not names", "(x.y, z) = c\n"),
            "z,)", false),
        // was printed as "x,=1,2,", which unpacks the tuple
        arguments(named("assignment: no unpacking of a tuple", "x = 1, 2\n"), "x,=", false),
        // was printed as "x,=1,", which assigns 1 instead of the tuple (1,)
        arguments(named("assignment: keeps the tuple", "x = 1,\n"), "x,=", false),
        arguments(named("assignment: keeps the comma of the tuple", "x = 1,\n"), "=1,", true),
        // was printed as "a,=c,", which assigns c instead of unpacking it
        arguments(named("assignment: keeps the unpacking", "a, = c\n"), "=c,", false),
        arguments(named("assignment: keeps the comma of the unpacking", "a, = c\n"), "a,=", true),
        // was printed as "case*a,:", a sequence pattern
        arguments(named("case: no sequence pattern", """
            match x:
                case a:
                    pass
            """), "*a", false),
        // was printed as "case*a,:", which captures the rest of the sequence
        arguments(named("case: no star in a sequence pattern", """
            match x:
                case a,:
                    pass
            """), "*a", false),
        // the comma and the star of a sequence pattern must be kept
        arguments(named("case: keeps the sequence pattern of one pattern", """
            match x:
                case a,:
                    pass
            """), "casea,:", true),
        arguments(named("case: keeps the star", """
            match x:
                case *a,:
                    pass
            """), "*a,:", true),
        arguments(named("case: keeps the star in brackets", """
            match x:
                case [a, *rest]:
                    pass
            """), "[a,*rest]", true),
        // was printed as "case[a,]:", with brackets instead of parentheses
        arguments(named("case: keeps the parentheses of a sequence pattern", """
            match x:
                case (a,):
                    pass
            """), "(a,)", true));
    // @formatter:on
  }
  
  @ParameterizedTest(name = "{0}")
  @MethodSource("printedCode")
  public void testPrettyPrintCode(String model, String code, boolean contained) {
    assertPrettyPrint(model, printed -> {
      assertEquals(contained, withoutWhitespace(printed).contains(code), printed);
      return true;
    });
  }
  
  protected void assertPrettyPrint(String model) {
    assertPrettyPrint(model, printed -> true);
  }
  
  /**
   * Parses the model, pretty prints it, parses the printed model and compares the ASTs
   * (PrettyPrinterTester), and checks the printed model. The empty statements at the end of a
   * script are not compared: a script ends with one (from the last line end), the pretty printed
   * one with another one (the pretty printer adds a statement end).
   */
  protected void assertPrettyPrint(String model, Predicate<String> check) {
    PythonParser parser = PythonMill.parser();
    testPrettyPrinter(model, parser, m -> parser.parse_String(m).map(
        PrettyPrinterTest::withoutTrailingEmptyStatements), ast -> PythonMill.prettyPrint(ast,
            true), check);
  }
  
  protected static ASTPythonScript withoutTrailingEmptyStatements(ASTPythonScript script) {
    List<ASTStatement> statements = script.getStatementList();
    while (!statements.isEmpty() && statements.getLast() instanceof ASTEmptyStatement) {
      statements.removeLast();
    }
    return script;
  }
  
  protected static String withoutWhitespace(String printed) {
    return printed.replaceAll("\\s", "");
  }
  
}
