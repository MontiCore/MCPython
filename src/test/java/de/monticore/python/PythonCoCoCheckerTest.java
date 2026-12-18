/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._cocos.PythonASTAssignmentStatementCoCo;
import de.monticore.python._cocos.PythonASTExpressionStatementCoCo;
import de.monticore.python._cocos.PythonCoCoChecker;
import de.monticore.python._cocos.PythonExpressionCoco;
import de.monticore.python._cocos.PythonFunctionArgumentSizeCoco;
import de.monticore.python._cocos.PythonVariableOrFunctionOrClassExistsCoco;
import de.monticore.python._cocos.SelfParameterIsFirstCoCo;
import de.monticore.python._parser.PythonParser;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import de.se_rwth.commons.logging.LogStub;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PythonCoCoCheckerTest {
  
  // repeated signs are valid Python, also if they look like the increment of other languages
  @Test
  public void defaultCoCosAcceptRepeatedSigns() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    for (String model : List.of("y = --x\n", "y = ++x\n", "y = x++ + z\n", "y = x-- - z\n")) {
      List<Finding> findings = runCoCosOnString(model);
      assertTrue(findings.isEmpty(), model + findings);
    }
  }
  
  // PythonExpressionCoco is not part of the default CoCos, so it is run on its own
  @Test
  public void invalidVariableDeclaration() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    assertTrue(runExpressionCocoOnString("1 = x\n").stream().anyMatch(f -> f.isError() && f.getMsg()
        .startsWith("Invalid variable declaration")));
    assertTrue(runExpressionCocoOnString("x = 1\n").stream().noneMatch(Finding::isError));
    assertTrue(runExpressionCocoOnString("1 += x\n").stream().noneMatch(Finding::isError));
  }
  
  @Test
  public void namesFromAliasesAndTypeAliasesExist() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    String model = """
        type X = int
        isinstance(v, X)
        try:
            f()
        except E as e:
            print(e)
        match p:
            case Point() as y:
                print(y)
        """;
    List<String> unknown = runNameExistsCocoOnString(model).stream().filter(Finding::isError).map(
        Finding::getMsg).filter(m -> m.startsWith("Variable, Function or Class")).toList();
    // only the names that are really not defined in the model
    assertTrue(unknown.stream().noneMatch(m -> m.contains(" X ") || m.contains(" e ") || m.contains(
        " y ")), unknown.toString());
    assertTrue(unknown.stream().anyMatch(m -> m.contains(" v ")), unknown.toString());
  }
  
  @Test
  public void namesBoundSeveralTimesExist() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    // valid Python that binds the same function, class or alias name twice must not make the CoCo
    // throw
    List<String> models = List.of(
        "try:\n    f()\nexcept A as e:\n    try:\n        g()\n    except B as e:\n        print(e)\n",
        "match p:\n    case (A() as q) | (B() as q):\n        print(q)\n",
        "type X = int\ntype X = str\nprint(X)\n",
        "@overload\ndef o(a: int): ...\n@overload\ndef o(a: str): ...\no(1)\n",
        "class C:\n    @property\n    def x(self): return 1\n    @x.setter\n    def x(self, v): pass\n",
        "class K: pass\nclass K: pass\nK()\n",
        // comprehension variables have no scope of their own, so both x end up in one scope
        "a = [x for x in foo]\nb = [x for x in bar]\n",
        "a = [x for x in foo]\nb = [x for x in bar]\nx = 1\n");
    for (String model : models) {
      List<Finding> findings = assertDoesNotThrow(() -> runNameExistsCocoOnString(model), model);
      List<String> names = List.of(" e ", " q ", " X ", " o ", " x ", " K ");
      assertTrue(findings.stream().noneMatch(f -> names.stream().anyMatch(n -> f.getMsg().contains(
          n))), findings.toString());
    }
  }
  
  // the scope of a function body has no name, which made the CoCo throw
  @Test
  public void argumentSizeOfNestedFunction() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    PythonMill.reset();
    PythonMill.init();
    ASTPythonScript ast = PythonMill.parser().parse_String(
        "def f():\n    def g(a): pass\n    g(1)\n    g()\n").get();
    PythonMill.scopesGenitorDelegator().createFromAST(ast);
    Log.clearFindings();
    PythonCoCoChecker checker = new PythonCoCoChecker();
    checker.addCoCo(new PythonFunctionArgumentSizeCoco());
    checker.checkAll(ast);
    // only g() has too few arguments
    assertEquals(1, Log.getErrorCount());
  }
  
  // the target i of the comprehension is a symbol of the function scope without a node
  @Test
  public void argumentSizeWithComprehensionInDefault() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    PythonMill.reset();
    PythonMill.init();
    ASTPythonScript ast = PythonMill.parser().parse_String(
        "def f(a=[i for i in range(3)]): pass\nf()\n").get();
    PythonMill.scopesGenitorDelegator().createFromAST(ast);
    Log.clearFindings();
    PythonCoCoChecker checker = new PythonCoCoChecker();
    checker.addCoCo(new PythonFunctionArgumentSizeCoco());
    checker.checkAll(ast);
    assertEquals(0, Log.getErrorCount());
  }
  
  private List<Finding> runNameExistsCocoOnString(String model) throws IOException {
    PythonMill.reset();
    PythonMill.init();
    Log.clearFindings();
    ASTPythonScript ast = PythonMill.parser().parse_String(model).get();
    PythonMill.scopesGenitorDelegator().createFromAST(ast);
    PythonCoCoChecker checker = new PythonCoCoChecker();
    checker.addCoCo(new PythonVariableOrFunctionOrClassExistsCoco());
    checker.checkAll(ast);
    return new ArrayList<>(Log.getFindings());
  }
  
  // a method is a function directly in the body of a class
  @Test
  public void selfParameterIsFirst() throws IOException {
    LogStub.init();
    Log.enableFailQuick(false);
    assertTrue(runSelfParameterCocoOnString("class A:\n    def m(x, self): pass\n").stream()
        .anyMatch(f -> f.isError() && f.getMsg().startsWith("Parameter 'self' must be the first")));
    assertTrue(runSelfParameterCocoOnString("class A:\n    def m(self, x): pass\n").stream()
        .noneMatch(Finding::isError));
    // not a method
    assertTrue(runSelfParameterCocoOnString("def f(x, self): pass\n").stream().noneMatch(
        Finding::isError));
    assertTrue(runSelfParameterCocoOnString(
        "class A:\n    def m(self):\n        def f(x, self): pass\n").stream().noneMatch(
            Finding::isError));
  }
  
  private List<Finding> runSelfParameterCocoOnString(String model) throws IOException {
    Log.clearFindings();
    ASTPythonScript ast = new PythonParser().parse_String(model).get();
    PythonCoCoChecker checker = new PythonCoCoChecker();
    checker.addCoCo(new SelfParameterIsFirstCoCo());
    checker.checkAll(ast);
    return new ArrayList<>(Log.getFindings());
  }
  
  private List<Finding> runExpressionCocoOnString(String model) throws IOException {
    Log.clearFindings();
    ASTPythonScript ast = new PythonParser().parse_String(model).get();
    PythonCoCoChecker checker = new PythonCoCoChecker();
    PythonExpressionCoco coco = new PythonExpressionCoco();
    checker.addCoCo((PythonASTExpressionStatementCoCo) coco);
    checker.addCoCo((PythonASTAssignmentStatementCoCo) coco);
    checker.checkAll(ast);
    return new ArrayList<>(Log.getFindings());
  }
  
  public List<Finding> runCoCosOnString(String model) throws IOException {
    Log.clearFindings();
    PythonTool tool = new PythonTool();
    var parser = new PythonParser();
    ASTPythonScript ast = parser.parse_String(model).get();
    tool.runDefaultCoCos(ast);
    return new ArrayList<>(Log.getFindings());
  }
  
}
