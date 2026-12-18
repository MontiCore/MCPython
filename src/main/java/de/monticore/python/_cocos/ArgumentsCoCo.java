/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.pythonbasis._ast.ASTArgument;
import de.monticore.pythonbasis._ast.ASTArguments;
import de.monticore.pythonbasis._ast.ASTGeneratorArgument;
import de.monticore.pythonbasis._ast.ASTNamedArgument;
import de.monticore.pythonbasis._ast.ASTNormalArgument;
import de.monticore.pythonbasis._ast.ASTSpreadListExpression;
import de.monticore.pythonbasis._ast.ASTSpreadMappingExpression;
import de.monticore.pythonbasis._cocos.PythonBasisASTArgumentsCoCo;
import de.se_rwth.commons.logging.Log;

import java.util.HashSet;
import java.util.Set;

/**
 * The order of the arguments of a call, which the grammar does not fix (args in python.gram):
 * f(x for x in y) only alone (DECISIONS D11), no positional argument after a keyword argument or
 * after **k, no *a after **k, every keyword only once.
 */
public class ArgumentsCoCo implements PythonBasisASTArgumentsCoCo {
  
  public static final String ERROR_CODE = "0xB4C03";
  
  @Override
  public void check(ASTArguments node) {
    boolean keyword = false;
    boolean mapping = false;
    Set<String> names = new HashSet<>();
    for (ASTArgument argument : node.getArgumentList()) {
      if (argument instanceof ASTGeneratorArgument && node.sizeArguments() > 1) {
        error("Generator expression must be parenthesized", argument);
      }
      else if (argument instanceof ASTNamedArgument named) {
        keyword = true;
        if (!names.add(named.getParamName())) {
          error("Keyword argument repeated: " + named.getParamName(), argument);
        }
      }
      else if (argument instanceof ASTSpreadMappingExpression) {
        mapping = true;
      }
      else if (argument instanceof ASTNormalArgument normal && normal
          .getExpression() instanceof ASTSpreadListExpression) {
        if (mapping) {
          error("Iterable argument unpacking follows keyword argument unpacking", argument);
        }
      }
      else if (keyword || mapping) {
        error("Positional argument follows keyword argument", argument);
      }
    }
  }
  
  protected void error(String message, ASTArgument argument) {
    Log.error(ERROR_CODE + " " + message, argument.get_SourcePositionStart());
  }
  
}
