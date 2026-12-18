/* (c) https://github.com/MontiCore/monticore */
package de.monticore.pythonbasis._symboltable;

import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTNameExpression;
import de.monticore.pythonbasis.PythonBasisMill;
import de.monticore.pythonbasis._ast.*;
import de.monticore.symbols.basicsymbols._symboltable.VariableSymbol;

import java.util.List;

/**
 * Targets are expressions (for x in y, x = 1), so their variables are no productions of their own.
 * The symbols are created here from the names in a target.
 */
public class PythonBasisScopesGenitor extends PythonBasisScopesGenitorTOP {
  
  @Override
  public void visit(ASTComprehensionFor node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> addTargetSymbols(node.getTarget(), scope));
  }
  
  /** Adds a variable for every name the targets bind, unless the name is already bound. */
  public static void addTargetSymbols(ASTExpressionList targets, IPythonBasisScope scope) {
    targets.getExpressionList().forEach(target -> addTargetSymbols(target, scope));
  }
  
  public static void addTargetSymbols(ASTExpression target, IPythonBasisScope scope) {
    switch (target) {
      case ASTNameExpression name -> addVariable(name.getName(), scope);
      case ASTBracketExpression bracket -> addTargetSymbols(bracket.getExpression(), scope);
      case ASTSpreadListExpression starred -> addTargetSymbols(starred.getExpression(), scope);
      case ASTLiteralExpression literal -> {
        List<ASTVariableInit> elements = switch (literal.getLiteral()) {
          case ASTTupleLiteral tuple -> tuple.getVariableInitList();
          case ASTArrayLiteral list -> list.getVariableInitList();
          default -> List.of();
        };
        for (ASTVariableInit element : elements) {
          if (element instanceof ASTSimpleInit init) {
            addTargetSymbols(init.getExpression(), scope);
          }
        }
      }
      // attributes and subscripts bind no name
      default -> {
      }
    }
  }
  
  /** Adds a variable, unless the name is already bound, e.g. by the same loop variable twice. */
  public static void addVariable(String name, IPythonBasisScope scope) {
    if (scope.resolveVariableMany(name).isEmpty()) {
      VariableSymbol symbol = PythonBasisMill.variableSymbolBuilder().setName(name).build();
      symbol.setEnclosingScope(scope);
      scope.add(symbol);
    }
  }
  
}
