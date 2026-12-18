/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTExceptPattern;
import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._ast.ASTStarredExpressionListing;
import de.monticore.python._ast.ASTStarredParenthesisedExpressionListing;
import de.monticore.python._ast.ASTTryExceptStatement;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PythonTest extends AbstractPythonTest {
  
  @BeforeEach
  public void init() {
    Log.init();
    Log.enableFailQuick(false);
  }
  
  //	---------------------------------------------------------------
  //	Tests for single code snippets from strings.
  //	---------------------------------------------------------------
  
  /*===========================Statements======================================*/
  
  @Test
  public void parseTemplateString() {
    parseModelFromStringAndExpectSuccess("f\"test {x}\"\n");
    // CPython: f-string: valid expression required before '}'
    parseModelFromStringAndExpectFail("f\"test {}\"\n");
  }
  
  @Test
  public void parseContinuedLine() {
    parseModelFromStringAndExpectSuccess("a = \\\n3\n");
  }
  
  @Test
  public void parseContinuedLineInsideParentheses() {
    // inside brackets the continue line token reaches the whitespace insensitive path and must be ignored there
    parseModelFromStringAndExpectSuccess("x = foo(1, \\\n    2)\n");
  }
  
  @Test
  public void parseMultiLineFStringWithSingleQuotes() {
    // f''' must be lexed as one MultiLineFStringToken, not as the empty f-string f'' followed by a string
    parseModelFromStringAndExpectSuccess("x = f'''a {b}\nc'''\n");
    parseModelFromStringAndExpectSuccess("x = F'''{d['k']}\n'''\n");
  }
  
  @Test
  public void parseFloorDiv() {
    parseModelFromStringAndExpectSuccess("a = test(1 // 3)\n");
  }
  
  @Test
  public void parseListComprehension() {
    parseModelFromStringAndExpectSuccess("rgb = [i for i in range(0, hlen, hlen // 3)]\n");
    parseModelFromStringAndExpectSuccess(
        "rgb = [i for i, *b in range(0, hlen, hlen // 3) if cond1 if cond2]\n");
    
  }
  
  @Test
  public void parseGeneratorExpressionWithSeveralFilters() {
    parseModelFromStringAndExpectSuccess("s = sum(x for x in y if a if b)\n");
  }
  
  @Test
  public void parseImaginaryNumbers() {
    parseModelFromStringAndExpectSuccess("x = 10j\n");
    parseModelFromStringAndExpectSuccess("x = 4.2j\n");
    parseModelFromStringAndExpectSuccess("x = 3.14_15_93j\n");
    parseModelFromStringAndExpectSuccess("x = 3.14e-10j\n");
    parseModelFromStringAndExpectSuccess("x = 1e3j\n");
    parseModelFromStringAndExpectSuccess("x = 3.14J\n");
    parseModelFromStringAndExpectSuccess("x = 1 + 2J\n");
    // j and J are still names
    parseModelFromStringAndExpectSuccess("j = 1\nJ = j * 2\n");
  }
  
  @Test
  public void parseStarredExceptPatterns() throws IOException {
    ASTExceptPattern pattern = parseExceptPattern("except* ValueError as eg:");
    assertInstanceOf(ASTStarredExpressionListing.class, pattern);
    assertTrue(((ASTStarredExpressionListing) pattern).isPresentAlias());
    
    assertInstanceOf(ASTStarredExpressionListing.class, parseExceptPattern("except* ValueError:"));
    
    pattern = parseExceptPattern("except* (ValueError, TypeError) as eg:");
    assertInstanceOf(ASTStarredParenthesisedExpressionListing.class, pattern);
    assertTrue(((ASTStarredParenthesisedExpressionListing) pattern).isPresentAlias());
    
    assertInstanceOf(ASTStarredExpressionListing.class, parseExceptPattern(
        "except* ValueError, TypeError:"));
    // like plain except, several types with "as" need parentheses
    parseModelFromStringAndExpectFail("try:\n    f()\nexcept* A, B as e:\n    pass\n");
  }
  
  private ASTExceptPattern parseExceptPattern(String exceptLine) throws IOException {
    String model = "try:\n    f()\n" + exceptLine + "\n    pass\n";
    ASTPythonScript ast = PythonMill.parser().parse_String(model).get();
    ASTTryExceptStatement tryStatement = (ASTTryExceptStatement) ast.getStatement(0);
    return tryStatement.getExceptStatement(0).getExceptPattern();
  }
  
  @Test
  public void parseReturnInFunction() {
    parseModelFromStringAndExpectSuccess("def a():\n\treturn foo[['bar']]\n");
  }
  
  //import valid statements
  @Test
  public void parseValidImportStatement() {
    parseModelFromStringAndExpectSuccess("from module import var\n");
    parseModelFromStringAndExpectSuccess("from module import var as alias\n");
  }
  
  @Test
  //import invalid statements
  public void parseInvalidImportStatement() {
    parseModelFromStringAndExpectFail("from import var\n");
    parseModelFromStringAndExpectFail("from module import\n");
    parseModelFromStringAndExpectFail("module import var\n");
    parseModelFromStringAndExpectFail("from module var\n");
    parseModelFromStringAndExpectFail("from import\n");
    
    parseModelFromStringAndExpectFail("from import var as\n");
    parseModelFromStringAndExpectFail("from module import as\n");
    parseModelFromStringAndExpectFail("module import var as\n");
    parseModelFromStringAndExpectFail("from module var as\n");
    parseModelFromStringAndExpectFail("from import as\n");
    
    parseModelFromStringAndExpectFail("from module import var as\n");
  }
  
  //valid if-else statements
  @Test
  public void parseValidIfStatement() {
    parseModelFromStringAndExpectSuccess("""
        if x == 1:
            print("one")
        """);
    
    parseModelFromStringAndExpectSuccess("""
        if x == 1:
            print("one")
        elif x == 0:
            print("zero")
        else:
            print("not one or zero")
        """);
  }
  
  //invalid if-else statements
  @Test
  public void parseInvalidIfStatement() {
    // We parse valid python only => don't care
    // parseModelFromStringAndExpectFail("if x == 1:\nprint(\"one\")\n");
    
    //missing ":"
    parseModelFromStringAndExpectFail("""
        if x == 1
            print("one")
        """);
    
    //missing condition
    parseModelFromStringAndExpectFail("""
        if :
            print("one")
        """);
    
    //missing if
    parseModelFromStringAndExpectFail("""
        x == 1:
            print("one")
        """);
    
    // missing condition at elif
    parseModelFromStringAndExpectFail("""
        if x == 1:
            print("one")
        elif:
            print("zero")
        else:
            print("not one or zero"
        """);
    
    // empty statement block
    //parseModelFromStringAndExpectFail(
    //		"if x == 1:\n" +
    //				"    \n"
    //);
  }
  
  //valid assert statements
  @Test
  public void parseValidAssertStatements() {
    parseModelFromStringAndExpectSuccess("assert 2 > 3, \"Two is not greater than three\"\n");
    parseModelFromStringAndExpectSuccess("""
        x = 1
        assert x > 0, "x is too low "
        """);
  }
  
  //invalid assert statements
  @Test
  public void parseInvalidAssertStatements() {
    // missing error string
    parseModelFromStringAndExpectFail("assert 2 > 3,\n");
    
    // missing condition expression
    parseModelFromStringAndExpectFail("assert , \"missing condition \"\n");
    
    // missing comma
    parseModelFromStringAndExpectFail("assert 2 > 3 \"Two is not greater than three\"\n");
  }
  
  //valid for statements
  @Test
  public void parseValidForLoopStatement() {
    parseModelFromStringAndExpectSuccess("""
        for x in [0,1,2]:
            print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x,y in [1]:
            print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in range(0, 3):
            print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in range(3):
            print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in collection_var:
            print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in collection_var:
            if (x == 1):
                break
                print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in collection_var:
            if (x == 1):
                continue
                print(x)
        """);
    
    parseModelFromStringAndExpectSuccess("""
        for x in collection_var:
            print(x)
        else:
            print(y)
        """);
  }
  
  //invalid for statements
  @Test
  public void parseInvalidForLoopStatement() {
    //missing ":"
    parseModelFromStringAndExpectFail("""
        for x in [0,1,2]
            print(x)
        """);
    //missing "in"
    parseModelFromStringAndExpectFail("""
        for x [0,1,2]:
            print(x)
        """);
    //missing "for"
    parseModelFromStringAndExpectFail("""
        x in [0,1,2]:
            print(x)
        """);
  }
  
  @Test
  public void parseValidMatchStatement() {
    parseModelFromStringAndExpectSuccess("""
        match x:
            case (a,b as var1) as var2: pass
            case (a,b,c) as var3: pass
        """);
    parseModelFromStringAndExpectSuccess("""
        match x:
            case a as var1: pass
            case (b,c) as var2: pass
        """);
  }
  
  @Test
  public void parseInvalidMatchStatement() {
    parseModelFromStringAndExpectFail("""
        match x:
            case  as var3: pass
        """);
    parseModelFromStringAndExpectFail("""
        match x:
            case: pass
        """);
  }
  
  //valid while statements
  @Test
  public void parseValidWhileLoopStatement() {
    parseModelFromStringAndExpectSuccess("""
        while i < 6:
            print(i)
            i += 1
        """);
    parseModelFromStringAndExpectSuccess("""
        while i < 6:
            break
        """);
    parseModelFromStringAndExpectSuccess("""
        while i < 6:
            print(i)
            if i == 3:
                break
            i += 1
        """);
    parseModelFromStringAndExpectSuccess("""
        while i < 6:
            i += 1
            if i == 3:
                continue
            print(i)
        """);
    
    //else statements for while loops
    parseModelFromStringAndExpectSuccess("""
        while i < 6:
            i += 1
        else:
            print(x)
        """);
  }
  
  //invalid while statements
  @Test
  public void parseInvalidWhileLoopStatement() {
    //missing "while"
    parseModelFromStringAndExpectFail("""
         i < 6:
            print(i)
            i += 1
        """);
    //missing condition
    parseModelFromStringAndExpectFail("""
        while :
            print(i)
            i += 1
        """);
    //missing ":"
    parseModelFromStringAndExpectFail("""
        while i < 6
            print(i)
            i += 1
        """);
  }
  
  //valid try-except-finally statements
  @Test
  public void parseValidTryExceptStatements() {
    parseModelFromStringAndExpectSuccess("""
        try:
            i = 1//0
        except ZeroDivisionError:
            print("Can not divide by zero")
        """);
    parseModelFromStringAndExpectSuccess("""
        try:
            i = 1//0
        except ZeroDivisionError:
            print("Can not divide by zero")
        finally:
            print("Done")
        """);
    parseModelFromStringAndExpectSuccess("""
        try:
            i = 1//0
        except ZeroDivisionError:
            print("Can not divide by zero")
        else:
            print("Success")
        """);
    parseModelFromStringAndExpectSuccess("""
        try:
            i = 1//0
        except ZeroDivisionError:
            print("Can not divide by zero")
        else:
            print("Success")
        finally:
            print("Done")
        """);
    //Additional test inspired by https://github.com/python/cpython/blob/3.9/Lib/test/test_parser.py
    parseModelFromStringAndExpectSuccess("""
        try:
            i = 1//0
        except ZeroDivisionError or CustomZeroDivisionError as exp:
            print("Can not divide by zero")
        """);
  }
  
  //invalid try-except-finally statements
  @Test
  public void parseInvalidTryExceptStatements() {
    // missing except
    parseModelFromStringAndExpectFail("""
        try:
            i = 1//0
        else:
            print("Success")
        finally:
            print("Done")
        """);
    
    // missing try
    parseModelFromStringAndExpectFail("""
        except ZeroDivisionError:
            print("Can not divide by zero")
        else:
            print("Success")
        """);
    // missing aliased expression
    parseModelFromStringAndExpectFail("""
        try:
            i = 1//0
        except as exp:
            print("Can not divide by zero")
        else:
            print("Success")
        """);
    // duplicate finally
    parseModelFromStringAndExpectFail("""
        try:
            i = 1//0
        except ZeroDivisionError:
            print("Can not divide by zero")
        else:
            print("Success")
        finally:
            print("Done")
        finally:
            print("Done")
        """);
  }
  
  //valid with open file statements
  @Test
  public void parseValidWithOpenFileStatements() {
    parseModelFromStringAndExpectSuccess("""
        with open(newfile, 'w') as outfile:
            print("Hello World")
        """);
    parseModelFromStringAndExpectSuccess("""
        with open(newfile, 'w') as outfile:
            with open(oldfile, 'r', encoding='utf-8') as infile:
                print("Hello World")
        """);
    parseModelFromStringAndExpectSuccess("""
        with open(newfile, 'w') as outfile, open(oldfile, 'r', encoding='utf-8') as infile:
          print("Hello World")
        """);
    
  }
  
  //invalid with open file statements
  @Test
  public void parseInvalidWithOpenFileStatements() {
    //missing with
    parseModelFromStringAndExpectFail("""
         open(newfile, 'w') as outfile:
            print("Hello World")
        """);
    //missing file name
    parseModelFromStringAndExpectFail("""
        with open(newfile, 'w') as :
            print("Hello World")
        """);
    //missing open function
    parseModelFromStringAndExpectFail("""
        with as outfile:
            print("Hello World")
        """);
    
  }
  
  //valid local variable declaration
  @Test
  public void parseValidLocalVariableDeclarationStatement() {
    parseModelFromStringAndExpectSuccess("var = 1\n");
    parseModelFromStringAndExpectSuccess("var = 1.5\n");
    
    parseModelFromStringAndExpectSuccess("v = \"sdsdf\"\n");
    
    parseModelFromStringAndExpectSuccess("var = []\n");
    parseModelFromStringAndExpectSuccess("var = [1]\n");
    parseModelFromStringAndExpectSuccess("var = [1,4]\n");
    parseModelFromStringAndExpectSuccess("var = [\"ab\",\"cd\"]\n");
    parseModelFromStringAndExpectSuccess("var = [\"ab\",5,5.6]\n");
    parseModelFromStringAndExpectSuccess("var = (1,4)\n");
    parseModelFromStringAndExpectSuccess("v = 'sdsdf'\n");
    parseModelFromStringAndExpectSuccess("var = 1,4\n");
  }
  
  //invalid local variable declaration
  @Test
  public void parseInvalidLocalVariableDeclarationStatement() {
    parseModelFromStringAndExpectFail("var =\n");
    parseModelFromStringAndExpectFail("var 5\n");
    parseModelFromStringAndExpectFail("= 5\n");
    parseModelFromStringAndExpectFail("var = [5\n");
    parseModelFromStringAndExpectFail("var = [5,\n");
    parseModelFromStringAndExpectFail("var = [5,5,\n");
    parseModelFromStringAndExpectFail("var = ]\n");
    parseModelFromStringAndExpectFail("var = 5,5]\n");
    // We parse valid python only => don't care
    //parseModelFromStringAndExpectFail("var = [,]\n");
  }
  
  // valid function declaration
  @Test
  public void parseValidFunctionDeclaration() {
    parseModelFromStringAndExpectSuccess("""
        def function_name(x):
            print(x)
        """);
    parseModelFromStringAndExpectSuccess("""
        def function_name(x,y,z):
            print(x,y,z)
        """);
    parseModelFromStringAndExpectSuccess("""
        def function_name(x,y,z=1):
            print(x,y,z)
        """);
    parseModelFromStringAndExpectSuccess("""
        def absolute_value(num):
            if num >= 0:
                return num
        """);
    
    parseModelFromStringAndExpectSuccess("""
        def absolute_value():
            return
        """);
  }
  
  // PEP 646: star annotations (unpacked TypeVarTuple)
  @Test
  public void parseStarAnnotations() {
    parseModelFromStringAndExpectSuccess("""
        def f(*args: *Ts):
            pass
        """);
    parseModelFromStringAndExpectSuccess("""
        def f[*Ts](*args: *Ts) -> tuple[*Ts]:
            pass
        """);
    parseModelFromStringAndExpectSuccess("type Row[*Ts] = tuple[int, *Ts]\n");
  }
  
  @Test
  public void booleanLiteralValue() throws java.io.IOException {
    PythonMill.init();
    java.util.List<Boolean> values = new java.util.ArrayList<>();
    de.monticore.python._visitor.PythonTraverser traverser = PythonMill.traverser();
    traverser.add4PythonBasis(new de.monticore.pythonbasis._visitor.PythonBasisVisitor2() {
      
      @Override
      public void visit(de.monticore.pythonbasis._ast.ASTBooleanLiteral node) {
        values.add(node.getValue());
      }
      
    });
    PythonMill.parser().parse_String("x = True\ny = False\n").get().accept(traverser);
    org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of(true, false), values);
  }
  
  // operators of other languages
  @Test
  public void parseInvalidOperators() {
    for (String model : java.util.List.of("i++\n", "i--\n", "x = a && b\n", "x = a || b\n",
        "x = !a\n", "x = a ? b : c\n", "x >>>= 1\n")) {
      parseModelFromStringAndExpectFail(model);
    }
  }
  
  // null is a keyword in Java, but not in Python
  @Test
  public void parseNullAsName() {
    parseModelFromStringAndExpectSuccess("null = a.null\n");
  }
  
  // calls as annotations
  @Test
  public void parseCallAnnotations() {
    parseModelFromStringAndExpectSuccess("""
        def f(x: make_type()):
            pass
        """);
    parseModelFromStringAndExpectSuccess("""
        def g() -> type(None):
            pass
        """);
    parseModelFromStringAndExpectSuccess("x: foo(1, b=2) = 1\n");
    parseModelFromStringAndExpectSuccess("x: mod.factory()[int] = 1\n");
  }
  
  // invalid function declaration
  @Test
  public void parseInvalidFunctionDeclaration() {
    //missing "def"
    parseModelFromStringAndExpectFail("""
         function_name(x):
            print(x)
        """);
    // missing default value
    parseModelFromStringAndExpectFail("""
         function_name(x=):
            print(x)
        """);
    //missing function name
    parseModelFromStringAndExpectFail("""
        def (x):
            print(x)
        """);
    //missing function parameters
    parseModelFromStringAndExpectFail("""
        def function_name:
            print(x)
        """);
    //missing ":"
    parseModelFromStringAndExpectFail("""
        def function_name(x)
            print(x)
        """);
  }
  
  // valid lambda statement
  @Test
  public void parseValidLambdaStatement() {
    parseModelFromStringAndExpectSuccess("lambda: 1\n");
    parseModelFromStringAndExpectSuccess("lambda x: x\n");
    parseModelFromStringAndExpectSuccess("lambda x, y: x + y\n");
    //Additional tests inspired by https://github.com/python/cpython/blob/3.9/Lib/test/test_parser.py
    parseModelFromStringAndExpectSuccess("lambda *a : 1\n");
    parseModelFromStringAndExpectSuccess("lambda **a : 1\n");
    parseModelFromStringAndExpectSuccess("lambda *a, **b : 1\n");
    parseModelFromStringAndExpectSuccess("lambda a=name : 1\n");
    parseModelFromStringAndExpectSuccess("lambda a=name, b= q+1 : 1\n");
  }
  
  //invalid lambda statement
  @Test
  public void parseInvalidLambdaStatement() {
    parseModelFromStringAndExpectFail("lambda:\n");
    parseModelFromStringAndExpectFail("lambda x: \n");
    parseModelFromStringAndExpectFail("lambda x, y z\n");
  }
  
  // valid raise statement
  @Test
  public void parseValidRaiseStatement() {
    parseModelFromStringAndExpectSuccess("raise RuntimeError('Error')\n");
    parseModelFromStringAndExpectSuccess("raise\n");
  }
  
  //invalid raise statement
  @Test
  public void parseInvalidRaiseStatement() {
    parseModelFromStringAndExpectFail("raise RuntimeError('Error'), ArithmeticError('Error')\n");
    parseModelFromStringAndExpectFail("raise RuntimeError('Error') ArithmeticError('Error')\n");
  }
  
  // tests for yield  inspired by https://github.com/python/cpython/blob/3.9/Lib/test/test_parser.py
  // valid yield statement
  @Test
  public void parseValidYieldStatement() {
    parseModelFromStringAndExpectSuccess("def function():\n  i+=1 \n  yield i\n");
    parseModelFromStringAndExpectSuccess("def function():\n  yield from anotherFunction()\n");
  }
  
  //invalid yield statement
  @Test
  public void parseInvalidYieldStatement() {
    parseModelFromStringAndExpectFail("def function():\n yield yield\n");
    parseModelFromStringAndExpectFail("def function():\n yield from\n");
  }
  /*===========================Literals======================================*/
  
  // valid string literals python
  @Test
  public void parseValidStringPython() {
    parseModelFromStringAndExpectSuccess("helloworld = \"Hello World\"\n");
    parseModelFromStringAndExpectSuccess("helloworld = 'Hello World'\n");
  }
  
  // invalid string literals python
  @Test
  public void parseInvalidStringPython() {
    parseModelFromStringAndExpectFail("helloworld = \"Hello World\n");
    parseModelFromStringAndExpectFail("helloworld = 'Hello World\n");
    parseModelFromStringAndExpectFail("helloworld = Hello World\n");
  }
  
  //Same tests as above just with the modifier f (and with a single char string)
  // valid fstring literals python
  @Test
  public void parseValidFStringPython() {
    parseModelFromStringAndExpectSuccess("helloworld =  f\" \"\n");
    parseModelFromStringAndExpectSuccess("helloworld = F'Hello World'\n");
  }
  
  // invalid fstring literals python
  @Test
  public void parseInvalidFStringPython() {
    parseModelFromStringAndExpectFail("helloworld = f\"Hello World\n");
    parseModelFromStringAndExpectFail("helloworld = F'Hello World\n");
    parseModelFromStringAndExpectFail("helloworld = Hello World\n");
  }
  
  // boolean literals for python
  @Test
  public void parseValidBooleanPython() {
    parseModelFromStringAndExpectSuccess("true = True\n");
    parseModelFromStringAndExpectSuccess("falseStatement = False\n");
    parseModelFromStringAndExpectSuccess("trueStatement = True\n");
    
  }
  
  /*======================Expressions===========================================*/
  
  // valid ternary-operator expression
  @Test
  public void parseValidTernaryOperator() {
    parseModelFromStringAndExpectSuccess(
        "print(\"Both a and b are equal\" if a == b else \"a is greater than b\" "
            + "if a > b else \"b is greater than a\")\n");
    parseModelFromStringAndExpectSuccess("min = a if a < b else b\n");
    parseModelFromStringAndExpectSuccess("min = a if a < b else b if y == c else c\n");
    parseModelFromStringAndExpectSuccess("x = \"a\" if a < b else \"b\"\n");
    parseModelFromStringAndExpectSuccess(
        "print(a,\"is greater\") if (a>b) else print(b,\"is Greater\")\n");
    parseModelFromStringAndExpectSuccess("x = 1 if True else 0\n");
  }
  
  // invalid ternary-operator expression
  @Test
  public void parseInvalidTernaryOperator() {
    //trenary operator without if condition
    parseModelFromStringAndExpectFail("x = a if else b\n");
    //trenary operator without then statement
    parseModelFromStringAndExpectFail("x = if a==b else u\n");
    //trenary operator without else condition
    parseModelFromStringAndExpectFail("x = u if a==b else\n");
  }
  
  // tests for Walrus inspired by https://github.com/python/cpython/blob/3.9/Lib/test/test_parser.py
  @Test
  public void parseValidWalrusOperator() {
    // an unparenthesized walrus is not allowed after yield
    parseModelFromStringAndExpectSuccess("def function():\n  yield (a:=2)\n");
  }
  
  @Test
  public void parseInalidWalrusOperator() {
    parseModelFromStringAndExpectFail("def function():\n  a:= Yield 2\n");
  }
  
  // valid logical expressions
  @Test
  public void parseValidLogicalExpressions() {
    parseModelFromStringAndExpectSuccess("(x == 3) and y\n");
    parseModelFromStringAndExpectSuccess("(x == 3) or y\n");
    parseModelFromStringAndExpectSuccess("not True\n");
    parseModelFromStringAndExpectSuccess("not (x==3)\n");
    parseModelFromStringAndExpectSuccess("not (x or y)\n");
    parseModelFromStringAndExpectSuccess("(x == 3) and (z or y)\n");
  }
  
  // valid mathematical expressions
  @Test
  public void parseValidMathematicalExpressions() {
    parseModelFromStringAndExpectSuccess("x**3\n");
    parseModelFromStringAndExpectSuccess("x ** (8-9)\n");
    parseModelFromStringAndExpectSuccess("3 // 4\n");
    parseModelFromStringAndExpectSuccess("3 // (3+4)\n");
  }
  
  // valid in and not in expressions
  @Test
  public void parseValidInExpression() {
    parseModelFromStringAndExpectSuccess("1 in x\n");
    parseModelFromStringAndExpectSuccess("1 not in x\n");
  }
  
  // invalid in and not in expressions
  @Test
  public void parseInValidInExpression() {
    parseModelFromStringAndExpectFail("1 in\n");
    parseModelFromStringAndExpectFail("in x\n");
  }
  
  /*===========================Classes======================================*/
  
  // valid class statements
  @Test
  public void parseValidClassFunction() {
    parseModelFromStringAndExpectSuccess("""
        class class_name:
            def function_name(x,y):
                print(x,y)
        """);
    parseModelFromStringAndExpectSuccess("""
        class class_name:
            def __init__(self,i=0):
                self.id = i
        """);
    parseModelFromStringAndExpectSuccess("""
        class myClass(MySuperClass):
            id=""
            def function_name(x,y):
                print(x,y)
                self.id=id
            def function_name1(x,y):
                print(x,y)
        """);
    
  }
  
  // invalid class statements
  @Test
  public void parseInvalidClassDeclaration() {
    //missing class name
    parseModelFromStringAndExpectFail("""
        class:
            count = 0
            list_x = []
            def__init__(self, i):
                self.id=i
                 e.count+=1
                 self.list_x.append(i)
        """);
  }
  
  /*===========================Other======================================*/
  @Test
  public void parseValidSingleLineComments() {
    parseModelFromStringAndExpectSuccess("#hello world\n");
    parseModelFromStringAndExpectSuccess("""
        #hello world
        #this is another comment
        """);
  }
  
  @Test
  public void parseValidMultiLineStringLiterals() {
    parseModelFromStringAndExpectSuccess("'''Hello world'''\n");
    parseModelFromStringAndExpectSuccess("""
        '''This is another comment
        This is the second line of the comment'''
        """);
    parseModelFromStringAndExpectSuccess("\"\"\"Double quote multi line \n comment \"\"\"\n");
  }
  
  @Test
  public void parseInvalidMultiLineStringLiterals() {
    //parseModelFromStringAndExpectFail("\"\"\"Hello world\n");
    //parseModelFromStringAndExpectFail("'''Hello world\n");
    //parseModelFromStringAndExpectFail("'''Hello world\n\"\"\"\n");
    //parseModelFromStringAndExpectFail("\" \"\"Double quote multi line \n comment \"\"\"\n");
    //parseModelFromStringAndExpectFail("\"\"\"Double quote multi line \n comment \" \"\"\n");
    //parseModelFromStringAndExpectFail("\"\"\"This is another comment\n" +
    //		"This is the second line of the comment\n");
    // parseModelFromStringAndExpectFail("\"\n\"");
    // TODO: uses string as defined in MCCommonLiterals, but still parsers newline in string.
    // Is this a general MontiCore problem, or only important because of other tokens?
  }
  
  //	---------------------------------------------------------------
  //	Tests for whole scripts from files.
  //	---------------------------------------------------------------
  
  @Test
  public void parseSimplePython() {
    String model = "tests/simple_python.py";
    parseModelFromFileAndExpectSuccess(model);
  }
  
  /**
   * In some cases the parser only recognises one indentation error at once (although the file
   * contains multiple).
   * However, if the recognised error is fixed, the next error is detected.
   * Thus, the test cases at least for indentation errors must include only one error.
   */
  @Test
  @Disabled("We assume that we parse valid python")
  public void parsePythonWithIndentError() {
    String model = "tests/python_IndentError.sipy";
    parseModelFromFileAndExpectFail(model);
  }
  
  @Test
  public void parseLiteralsAsLine() {
    // Python allows the only element of a line to be a literal like "Test" or 5
    parseModelFromStringAndExpectSuccess("5\n");
    parseModelFromStringAndExpectSuccess("'string'\n");
    parseModelFromStringAndExpectSuccess("\"string\"\n");
    parseModelFromStringAndExpectSuccess("\"\"\"multiline\nstring\"\"\"\n");
  }
  
}
