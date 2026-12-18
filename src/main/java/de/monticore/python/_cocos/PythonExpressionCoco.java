/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.python._ast.ASTAssignmentStatement;
import de.monticore.python._ast.ASTExpressionStatement;
import de.monticore.pythonbasis._ast.ASTArrayLiteral;
import de.monticore.pythonbasis._ast.ASTCallExpression;
import de.monticore.pythonbasis._ast.ASTExpressionList;
import de.monticore.pythonbasis._ast.ASTTupleLiteral;
import de.se_rwth.commons.logging.Log;

/**
 * Warns about an expression statement other than a call, and reports a literal as the target of an
 * assignment (1 = x). Tuples and lists are targets: (a, b) = c.
 */
public class PythonExpressionCoco implements PythonASTExpressionStatementCoCo,
    PythonASTAssignmentStatementCoCo {
  
  @Override
  public void check(ASTExpressionStatement node) {
    // a yield has an effect
    if (!(node.getExpressionOrYield() instanceof ASTExpressionList list)) {
      return;
    }
    for (ASTExpression expression : list.getExpressionList()) {
      if (!(expression instanceof ASTCallExpression)) {
        Log.warn("Statement seems to have no effect " + node.get_SourcePositionStart());
      }
    }
  }
  
  @Override
  public void check(ASTAssignmentStatement node) {
    for (ASTExpressionList targets : node.getTargetList()) {
      for (ASTExpression target : targets.getExpressionList()) {
        if (target instanceof ASTLiteralExpression literal && !(literal
            .getLiteral() instanceof ASTTupleLiteral) && !(literal
                .getLiteral() instanceof ASTArrayLiteral)) {
          Log.error("Invalid variable declaration " + node.get_SourcePositionStart());
        }
      }
    }
  }
  
}
