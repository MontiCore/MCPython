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
      case ASTNameExpression name -> {
        // the name may be bound already, e.g. the same loop variable in two comprehensions
        List<VariableSymbol> bound = scope.resolveVariableMany(name.getName());
        if (bound.isEmpty()) {
          VariableSymbol symbol = PythonBasisMill.variableSymbolBuilder().setName(name.getName())
              .build();
          symbol.setEnclosingScope(scope);
          scope.add(symbol);
        }
      }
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
  
}
