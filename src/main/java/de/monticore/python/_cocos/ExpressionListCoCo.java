/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.python._ast.ASTAnnotatedAssignmentStatement;
import de.monticore.python._ast.ASTAssignmentStatement;
import de.monticore.python._ast.ASTAugmentedAssignmentStatement;
import de.monticore.python._ast.ASTExpressionStatement;
import de.monticore.pythonbasis._ast.ASTExpressionList;
import de.monticore.pythonbasis._ast.ASTExpressionOrYield;
import de.monticore.pythonbasis._ast.ASTPyAssignmentExpression;
import de.monticore.pythonbasis._ast.ASTSpreadListExpression;
import de.monticore.pythonbasis._cocos.PythonBasisASTExpressionListCoCo;
import de.se_rwth.commons.logging.Log;

/**
 * Where python.gram has star_expressions, a starred expression is only valid in a tuple: x = *a
 * and *a are no Python, x = *a, is. An unparenthesized := is not valid as a statement or as the
 * value of an assignment: x := 1, y = x := 1.
 */
public class ExpressionListCoCo implements PythonBasisASTExpressionListCoCo,
    PythonASTExpressionStatementCoCo, PythonASTAssignmentStatementCoCo,
    PythonASTAugmentedAssignmentStatementCoCo, PythonASTAnnotatedAssignmentStatementCoCo {
  
  public static final String ERROR_CODE = "0xB4C05";
  
  @Override
  public void check(ASTExpressionList node) {
    if (!node.isTuple() && node.getExpression(0) instanceof ASTSpreadListExpression) {
      Log.error(ERROR_CODE + " Can't use starred expression here", node.get_SourcePositionStart());
    }
  }
  
  @Override
  public void check(ASTExpressionStatement node) {
    checkNamed(node.getExpressionOrYield());
  }
  
  @Override
  public void check(ASTAssignmentStatement node) {
    checkNamed(node.getValue());
  }
  
  @Override
  public void check(ASTAugmentedAssignmentStatement node) {
    checkNamed(node.getValue());
  }
  
  @Override
  public void check(ASTAnnotatedAssignmentStatement node) {
    if (node.isPresentValue()) {
      checkNamed(node.getValue());
    }
  }
  
  protected void checkNamed(ASTExpressionOrYield value) {
    if (value instanceof ASTExpressionList list) {
      for (ASTExpression expression : list.getExpressionList()) {
        if (expression instanceof ASTPyAssignmentExpression) {
          Log.error(ERROR_CODE + " Unparenthesized named expression (:=) is not allowed here",
              expression.get_SourcePositionStart());
        }
      }
    }
  }
  
}
