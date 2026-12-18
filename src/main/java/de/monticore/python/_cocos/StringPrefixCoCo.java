/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.pythonbasis._ast.ASTMultiLineStringLiteral;
import de.monticore.pythonbasis._ast.ASTStringLiteralPython;
import de.monticore.pythonbasis._ast.ASTStringModifier;
import de.monticore.pythonbasis._cocos.PythonBasisASTMultiLineStringLiteralCoCo;
import de.monticore.pythonbasis._cocos.PythonBasisASTStringLiteralPythonCoCo;
import de.se_rwth.commons.logging.Log;

/**
 * The prefix of a string is a Name in the grammar (FINDINGS M-L8): only r, u, b and rb in any case
 * and order are string prefixes (f and t are tokens of their own).
 */
public class StringPrefixCoCo implements PythonBasisASTStringLiteralPythonCoCo,
    PythonBasisASTMultiLineStringLiteralCoCo {
  
  public static final String ERROR_CODE = "0xB4C07";
  
  @Override
  public void check(ASTStringLiteralPython node) {
    if (node.isPresentStringModifier()) {
      check(node.getStringModifier());
    }
  }
  
  @Override
  public void check(ASTMultiLineStringLiteral node) {
    if (node.isPresentStringModifier()) {
      check(node.getStringModifier());
    }
  }
  
  protected void check(ASTStringModifier modifier) {
    if (!modifier.getType().toLowerCase().matches("r|u|b|rb|br")) {
      Log.error(ERROR_CODE + " Invalid string prefix: " + modifier.getType(), modifier
          .get_SourcePositionStart());
    }
  }
  
}
