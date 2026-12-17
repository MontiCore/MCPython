/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._cocos.PythonCoCoChecker;

public class PythonTool extends PythonToolTOP {
  
  /**
   * Runs the CoCos that never reject valid Python. There are none yet: NoInvalidExpressionUsedCoCo
   * was removed, because "--x", "++x" and "x++ + y" are valid Python (repeated signs). Most other
   * CoCos of this language also reject valid Python, see Python.md.
   */
  public void runDefaultCoCos(ASTPythonScript ast) {
    PythonCoCoChecker checker = new PythonCoCoChecker();
    checker.checkAll(ast);
  }
  
}
