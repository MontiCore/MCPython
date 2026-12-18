/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTNameExpression;
import de.monticore.python._ast.ASTAnnotatedAssignmentStatement;
import de.monticore.python._ast.ASTAssignmentStatement;
import de.monticore.python._ast.ASTAugmentedAssignmentStatement;
import de.monticore.python._ast.ASTDeleteStatement;
import de.monticore.python._ast.ASTForStatement;
import de.monticore.python._ast.ASTWithStatementContents;
import de.monticore.pythonbasis._ast.ASTArrayLiteral;
import de.monticore.pythonbasis._ast.ASTBracketExpression;
import de.monticore.pythonbasis._ast.ASTComprehensionFor;
import de.monticore.pythonbasis._ast.ASTExpressionList;
import de.monticore.pythonbasis._ast.ASTFieldAccessExpression;
import de.monticore.pythonbasis._ast.ASTIndexExpression;
import de.monticore.pythonbasis._ast.ASTSimpleInit;
import de.monticore.pythonbasis._ast.ASTSpreadListExpression;
import de.monticore.pythonbasis._ast.ASTTupleLiteral;
import de.monticore.pythonbasis._ast.ASTVariableInit;
import de.monticore.pythonbasis._cocos.PythonBasisASTComprehensionForCoCo;
import de.se_rwth.commons.logging.Log;

import java.util.List;

/**
 * Targets are expressions in the grammar (DECISIONS D3), CPython allows only names, attributes,
 * subscripts and, where a tuple may be assigned, tuples and lists of targets with at most one
 * starred target (star_targets in python.gram): f() = 1, a + b = 1 and *a, *b = c are no Python.
 */
public class AssignmentTargetCoCo implements PythonASTAssignmentStatementCoCo,
    PythonASTAugmentedAssignmentStatementCoCo, PythonASTAnnotatedAssignmentStatementCoCo,
    PythonASTForStatementCoCo, PythonASTWithStatementContentsCoCo, PythonASTDeleteStatementCoCo,
    PythonBasisASTComprehensionForCoCo {
  
  public static final String ERROR_CODE = "0xB4C01";
  
  @Override
  public void check(ASTAssignmentStatement node) {
    node.getTargetList().forEach(t -> checkList(t, true));
  }
  
  @Override
  public void check(ASTForStatement node) {
    checkList(node.getTarget(), true);
  }
  
  @Override
  public void check(ASTComprehensionFor node) {
    checkList(node.getTarget(), true);
  }
  
  @Override
  public void check(ASTWithStatementContents node) {
    if (node.isPresentTarget()) {
      check(node.getTarget(), true, false);
    }
  }
  
  @Override
  public void check(ASTDeleteStatement node) {
    node.getExpressionList().forEach(e -> check(e, false, false));
  }
  
  /** a += 1: a single target, no tuple. */
  @Override
  public void check(ASTAugmentedAssignmentStatement node) {
    checkSingle(node.getTarget());
  }
  
  /** a: int = 1: a single target, no tuple. */
  @Override
  public void check(ASTAnnotatedAssignmentStatement node) {
    checkSingle(node.getTarget());
  }
  
  protected void checkList(ASTExpressionList targets, boolean stars) {
    if (targets.isTuple()) {
      checkElements(targets.getExpressionList(), stars);
    }
    else {
      check(targets.getExpression(0), stars, false);
    }
  }
  
  protected void checkSingle(ASTExpression target) {
    ASTExpression inner = target;
    while (inner instanceof ASTBracketExpression bracket) {
      inner = bracket.getExpression();
    }
    if (!isSimple(inner)) {
      error(target);
    }
  }
  
  /**
   * @param stars whether tuples and lists in the target may contain a starred target (not in del)
   * @param starHere whether the target itself may be starred (only as an element of a sequence)
   */
  protected void check(ASTExpression target, boolean stars, boolean starHere) {
    if (isSimple(target)) {
      return;
    }
    if (target instanceof ASTBracketExpression bracket) {
      check(bracket.getExpression(), stars, false);
    }
    else if (target instanceof ASTSpreadListExpression spread && starHere) {
      check(spread.getExpression(), stars, false);
    }
    else if (target instanceof ASTLiteralExpression literal && literal
        .getLiteral() instanceof ASTTupleLiteral tuple) {
      checkElements(expressions(tuple.getVariableInitList()), stars);
    }
    else if (target instanceof ASTLiteralExpression literal && literal
        .getLiteral() instanceof ASTArrayLiteral array) {
      checkElements(expressions(array.getVariableInitList()), stars);
    }
    else {
      error(target);
    }
  }
  
  protected void checkElements(List<ASTExpression> elements, boolean stars) {
    long starred = elements.stream().filter(e -> e instanceof ASTSpreadListExpression).count();
    if (starred > 1) {
      Log.error(ERROR_CODE + " Multiple starred expressions in assignment", elements.get(0)
          .get_SourcePositionStart());
    }
    elements.forEach(e -> check(e, stars, stars));
  }
  
  protected boolean isSimple(ASTExpression target) {
    return target instanceof ASTNameExpression || target instanceof ASTFieldAccessExpression
        || target instanceof ASTIndexExpression;
  }
  
  protected List<ASTExpression> expressions(List<ASTVariableInit> inits) {
    return inits.stream().filter(i -> i instanceof ASTSimpleInit).map(i -> ((ASTSimpleInit) i)
        .getExpression()).toList();
  }
  
  protected void error(ASTExpression target) {
    Log.error(ERROR_CODE + " Cannot assign to this expression", target.get_SourcePositionStart());
  }
  
}
