/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.pythonbasis._ast.ASTComparisonExpression;
import de.monticore.pythonbasis._ast.ASTComparisonOperator;
import de.monticore.pythonbasis._cocos.PythonBasisASTComparisonExpressionCoCo;
import de.se_rwth.commons.logging.Log;

/**
 * The grammar has one "not" before and one after the operator (DECISIONS D10), so it also reads
 * a not &lt; b and a is not in b. Python has only not in and is not.
 */
public class ComparisonOperatorCoCo implements PythonBasisASTComparisonExpressionCoCo {
  
  public static final String ERROR_CODE = "0xB4C02";
  
  @Override
  public void check(ASTComparisonExpression node) {
    if (node.isNotIn() && node.getOperator() != ASTComparisonOperator.IN || node.isIsNot() && node
        .getOperator() != ASTComparisonOperator.IS) {
      Log.error(ERROR_CODE + " Only 'in' and 'is' can be negated with 'not'", node
          .get_SourcePositionStart());
    }
  }
  
}
