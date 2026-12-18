/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.pythonbasis._ast.ASTFunctionParameter;
import de.monticore.pythonbasis._ast.ASTFunctionParameters;
import de.monticore.pythonbasis._ast.ASTKWArgFunctionParameter;
import de.monticore.pythonbasis._ast.ASTLambdaExpression;
import de.monticore.pythonbasis._ast.ASTOptionalFunctionParameter;
import de.monticore.pythonbasis._ast.ASTSimpleFunctionParameter;
import de.monticore.pythonbasis._ast.ASTSlashFunctionParameter;
import de.monticore.pythonbasis._ast.ASTStarFunctionParameter;
import de.monticore.pythonbasis._ast.ASTVarArgFunctionParameter;
import de.monticore.pythonbasis._cocos.PythonBasisASTFunctionParametersCoCo;
import de.monticore.pythonbasis._cocos.PythonBasisASTLambdaExpressionCoCo;
import de.se_rwth.commons.logging.Log;

import java.util.HashSet;
import java.util.Set;

/**
 * The order of the parameters, which the grammar does not fix (parameters in python.gram): no
 * parameter without default after one with a default (before * or *args), / and * at most once and
 * / before *, **kwargs last, every name once. A lambda has no annotations (DECISIONS D2: lambda
 * and def share FunctionParameters).
 */
public class ParametersCoCo implements PythonBasisASTFunctionParametersCoCo,
    PythonBasisASTLambdaExpressionCoCo {
  
  public static final String ERROR_CODE = "0xB4C04";
  
  @Override
  public void check(ASTFunctionParameters node) {
    boolean defaults = false;
    boolean star = false;
    boolean slash = false;
    Set<String> names = new HashSet<>();
    int i = 0;
    for (ASTFunctionParameter parameter : node.getFunctionParameterList()) {
      boolean last = ++i == node.sizeFunctionParameters();
      String name = name(parameter);
      if (name != null && !names.add(name)) {
        error("Duplicate argument '" + name + "' in function definition", parameter);
      }
      if (parameter instanceof ASTOptionalFunctionParameter) {
        defaults = true;
      }
      else if (parameter instanceof ASTSimpleFunctionParameter && defaults && !star) {
        error("Parameter without a default follows parameter with a default", parameter);
      }
      else if (parameter instanceof ASTSlashFunctionParameter) {
        if (slash || star || i == 1) {
          error("Invalid position of /", parameter);
        }
        slash = true;
      }
      else if (parameter instanceof ASTStarFunctionParameter
          || parameter instanceof ASTVarArgFunctionParameter) {
        if (star) {
          error("* may appear only once", parameter);
        }
        star = true;
      }
      else if (parameter instanceof ASTKWArgFunctionParameter && !last) {
        error("Arguments cannot follow var-keyword argument", parameter);
      }
    }
  }
  
  @Override
  public void check(ASTLambdaExpression node) {
    for (ASTFunctionParameter parameter : node.getFunctionParameters().getFunctionParameterList()) {
      if (annotated(parameter)) {
        error("A lambda parameter cannot be annotated", parameter);
      }
    }
  }
  
  protected String name(ASTFunctionParameter parameter) {
    return switch (parameter) {
      case ASTSimpleFunctionParameter p -> p.getName();
      case ASTOptionalFunctionParameter p -> p.getName();
      case ASTVarArgFunctionParameter p -> p.getName();
      case ASTKWArgFunctionParameter p -> p.getName();
      default -> null;
    };
  }
  
  protected boolean annotated(ASTFunctionParameter parameter) {
    return switch (parameter) {
      case ASTSimpleFunctionParameter p -> p.isPresentAnnotation();
      case ASTOptionalFunctionParameter p -> p.isPresentAnnotation();
      case ASTVarArgFunctionParameter p -> p.isPresentAnnotation();
      case ASTKWArgFunctionParameter p -> p.isPresentAnnotation();
      default -> false;
    };
  }
  
  protected void error(String message, ASTFunctionParameter parameter) {
    Log.error(ERROR_CODE + " " + message, parameter.get_SourcePositionStart());
  }
  
}
