/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._symboltable;

import de.monticore.pythonbasis._ast.ASTExpressionList;
import de.monticore.pythonbasis._ast.ASTFieldAccessExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.python._ast.*;
import de.monticore.pythonbasis._symboltable.PythonBasisScopesGenitor;
import de.monticore.symbols.oosymbols._symboltable.FieldSymbol;
import de.monticore.symboltable.ISymbol;
import de.se_rwth.commons.SourcePosition;
import de.se_rwth.commons.logging.Log;

import java.util.LinkedList;
import java.util.List;

public class PythonScopesGenitor extends PythonScopesGenitorTOP {
  
  private final List<String> pythonKeywords = new LinkedList<>();
  
  public PythonScopesGenitor() {
    super();
    this.initPythonKeywords();
  }
  
  private void initPythonKeywords() {
    pythonKeywords.addAll(List.of("False", "None", "True", "and", "as", "assert", "async", "await",
        "break", "class", "continue", "def", "del", "elif", "else", "except", "finally", "for",
        "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass",
        "raise", "return", "try", "while", "with", "yield"));
  }
  
  private void checkNameIsKeyword(ISymbol symbol) {
    this.checkNameIsKeyword(symbol, symbol.getSourcePosition());
  }
  
  private void checkNameIsKeyword(ISymbol symbol, SourcePosition position) {
    if (this.pythonKeywords.contains(symbol.getName())) {
      Log.error("Symbol '" + symbol.getName() + "' must not be a keyword " + position);
    }
  }
  
  @Override
  public void visit(ASTAssignmentStatement node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> node.getTargetList().forEach(
        target -> PythonBasisScopesGenitor.addTargetSymbols(target, scope)));
  }
  
  // x += 1 binds x as well: it makes x local in a function
  @Override
  public void visit(ASTAugmentedAssignmentStatement node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> PythonBasisScopesGenitor.addTargetSymbols(node.getTarget(),
        scope));
  }
  
  @Override
  public void visit(ASTAnnotatedAssignmentStatement node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> PythonBasisScopesGenitor.addTargetSymbols(node.getTarget(),
        scope));
  }
  
  // the variables of the targets belong to the scope of the for statement, like the former ForVariable
  @Override
  public void visit(ASTForStatement node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> PythonBasisScopesGenitor.addTargetSymbols(node.getTarget(),
        scope));
  }
  
  // the targets of with belong to its scope
  @Override
  public void visit(ASTWithStatement node) {
    super.visit(node);
    getCurrentScope().ifPresent(scope -> node.getWithStatementContentsList().stream().filter(
        ASTWithStatementContents::isPresentTarget).forEach(item -> PythonBasisScopesGenitor
            .addTargetSymbols(item.getTarget(), scope)));
  }
  
  @Override
  public void endVisit(ASTSimpleFunctionDeclaration node) {
    super.endVisit(node);
    this.checkNameIsKeyword(node.getSymbol());
  }
  
  @Override
  public void endVisit(ASTClassFunctionDeclaration node) {
    super.endVisit(node);
    this.checkNameIsKeyword(node.getSymbol());
  }
  
  // create class field symbols via the __init__ method
  @Override
  public void visit(ASTClassDeclaration node) {
    super.visit(node);
    
    ASTClassStatementBlock block = node.getClassStatementBlock();
    // one-line classes (e.g. "class A: pass") have a single ClassStatement instead of a body
    List<ASTClassStatement> classStatements;
    if (block.isPresentClassStatementBlockBody()) {
      classStatements = block.getClassStatementBlockBody().getClassStatementList();
    }
    else {
      classStatements = List.of(block.getClassStatement());
    }
    for (ASTClassStatement classStatement : classStatements) {
      if (classStatement instanceof ASTClassFunctionDeclaration functionDeclaration) {
        if (functionDeclaration.getName().equals("__init__")) {
          ASTStatementBlock initBlock = functionDeclaration.getStatementBlock();
          // a one-line __init__ (e.g. "def __init__(self): self.x = 1") has a single Statement
          List<ASTStatement> initStatements;
          if (initBlock.isPresentStatementBlockBody()) {
            initStatements = initBlock.getStatementBlockBody().getStatementList();
          }
          else {
            initStatements = List.of(initBlock.getStatement());
          }
          for (ASTStatement functionStatement : initStatements) {
            for (ASTExpression target : assignedTargets(functionStatement)) {
              if (target instanceof ASTFieldAccessExpression fieldAccessExpression) {
                String name = fieldAccessExpression.getName();
                FieldSymbol symbol = new FieldSymbol(name);
                this.checkNameIsKeyword(symbol, target.get_SourcePositionStart());
                node.getSpannedScope().add(symbol);
              }
            }
          }
        }
      }
    }
  }
  
  /**
   * The targets of an assignment, with the elements of a tuple without parentheses (self.a, self.b
   * = c).
   */
  protected List<ASTExpression> assignedTargets(ASTStatement statement) {
    return switch (statement) {
      case ASTAssignmentStatement s -> s.getTargetList().stream().map(
          ASTExpressionList::getExpressionList).flatMap(List::stream).toList();
      case ASTAugmentedAssignmentStatement s -> List.of(s.getTarget());
      case ASTAnnotatedAssignmentStatement s -> List.of(s.getTarget());
      default -> List.of();
    };
  }
  
  @Override
  public void endVisit(ASTClassDeclaration node) {
    super.endVisit(node);
    this.checkNameIsKeyword(node.getSymbol());
  }
  
}
