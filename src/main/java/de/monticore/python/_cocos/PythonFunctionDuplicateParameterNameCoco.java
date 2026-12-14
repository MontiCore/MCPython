/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.python._ast.ASTClassFunctionDeclaration;
import de.monticore.python._ast.ASTFunctionDeclaration;
import de.monticore.pythonbasis._ast.ASTFunctionParameter;
import de.monticore.python._ast.ASTSimpleFunctionDeclaration;
import de.monticore.pythonbasis._ast.ASTSimpleFunctionParameter;
import de.monticore.symbols.basicsymbols._ast.ASTTypeVar;
import de.se_rwth.commons.logging.Log;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PythonFunctionDuplicateParameterNameCoco implements PythonASTFunctionDeclarationCoCo {
  
  @Override
  public void check(ASTFunctionDeclaration node) {
    Set<String> names = new HashSet<>();
    
    List<ASTFunctionParameter> parameters = new ArrayList<>();
    
    if (node instanceof ASTSimpleFunctionDeclaration simpleFunctionDeclaration) {
      parameters.addAll(simpleFunctionDeclaration.getFunctionParameters()
          .getFunctionParameterList());
    }
    else if (node instanceof ASTClassFunctionDeclaration classFunctionDeclaration) {
      parameters.addAll(classFunctionDeclaration.getClassFunctionParameters()
          .getFunctionParameterList());
    }
    
    for (ASTFunctionParameter parameter : parameters) {
      String name = null;
      if (parameter instanceof ASTTypeVar typeVar) {
        name = typeVar.getName();
      }
      else if (parameter instanceof ASTSimpleFunctionParameter simpleFunctionParam) {
        name = simpleFunctionParam.getName();
      }
      if (name != null) {
        if (names.contains(name)) {
          Log.error("Duplicate parameter name '" + name + "' in function '" + node.getName() + "' "
              + node.get_SourcePositionStart());
        }
        else {
          names.add(name);
        }
      }
    }
  }
  
}
