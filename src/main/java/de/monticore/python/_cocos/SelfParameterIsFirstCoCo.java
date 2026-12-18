/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.python._ast.ASTClassDeclaration;
import de.monticore.python._ast.ASTSimpleFunctionDeclaration;
import de.monticore.python._ast.ASTStatement;
import de.monticore.python._symboltable.PythonScopesGenitor;
import de.monticore.pythonbasis._ast.ASTFunctionParameter;
import de.monticore.symbols.basicsymbols._ast.ASTVariable;
import de.se_rwth.commons.logging.Log;

import java.util.List;

/** Checks the methods of a class: the functions directly in its body. */
public class SelfParameterIsFirstCoCo implements PythonASTClassDeclarationCoCo {
  
  @Override
  public void check(ASTClassDeclaration node) {
    for (ASTStatement statement : PythonScopesGenitor.classBody(node.getClassStatementBlock())) {
      if (statement instanceof ASTSimpleFunctionDeclaration method) {
        check(method.getFunctionParameters().getFunctionParameterList());
      }
    }
  }
  
  protected void check(List<ASTFunctionParameter> parameters) {
    for (int i = 0; i < parameters.size(); i++) {
      var c = parameters.get(i);
      if (c instanceof ASTVariable variable && variable.getName().equals("self") && i != 0) {
        Log.error("Parameter 'self' must be the first parameter", c.get_SourcePositionStart(), c
            .get_SourcePositionEnd());
      }
    }
  }
  
}
