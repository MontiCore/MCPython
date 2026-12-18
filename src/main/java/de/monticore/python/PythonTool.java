/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._cocos.PythonCoCos;

public class PythonTool extends PythonToolTOP {
  
  /**
   * Runs the CoCos that never reject valid Python: they report compile errors of CPython that the
   * grammar accepts (PythonCoCos). The other CoCos also reject valid Python, see Python.md.
   */
  public void runDefaultCoCos(ASTPythonScript ast) {
    PythonCoCos.createDefaultChecker().checkAll(ast);
  }
  
}
