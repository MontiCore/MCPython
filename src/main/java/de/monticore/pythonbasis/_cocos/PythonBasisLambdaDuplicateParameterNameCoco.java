/* (c) https://github.com/MontiCore/monticore */
package de.monticore.pythonbasis._cocos;

import de.monticore.pythonbasis._ast.ASTFunctionParameter;
import de.monticore.pythonbasis._ast.ASTLambdaExpression;
import de.monticore.symbols.basicsymbols._ast.ASTVariable;
import de.se_rwth.commons.logging.Log;

import java.util.HashSet;
import java.util.Set;

public class PythonBasisLambdaDuplicateParameterNameCoco implements
    PythonBasisASTLambdaExpressionCoCo {
  
  @Override
  public void check(ASTLambdaExpression node) {
    Set<String> names = new HashSet<>();
    
    for (ASTFunctionParameter parameter : node.getFunctionParameters().getFunctionParameterList()) {
      if (parameter instanceof ASTVariable variable) {
        String name = variable.getName();
        if (names.contains(name)) {
          Log.error("Duplicate parameter name '" + name + "' in lambda function " + node
              .get_SourcePositionStart());
        }
        else {
          names.add(name);
        }
      }
    }
    
  }
  
}
