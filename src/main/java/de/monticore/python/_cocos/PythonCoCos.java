/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

/**
 * The CoCos of the default checker: each one reports a compile error of CPython that the grammar
 * does not exclude (pattern cocos/over-approximating-grammar), and none rejects valid Python. The
 * other CoCos of this package also reject valid Python and are only optional (see Python.md).
 */
public class PythonCoCos {
  
  public static PythonCoCoChecker createDefaultChecker() {
    PythonCoCoChecker checker = new PythonCoCoChecker();
    // The checker adds a CoCo as a visitor of one grammar, which runs every check method of it for
    // that grammar: a CoCo is added once per grammar of its interfaces, or each check would run
    // several times.
    AssignmentTargetCoCo targets = new AssignmentTargetCoCo();
    checker.addCoCo((PythonASTAssignmentStatementCoCo) targets);
    checker.addCoCo((de.monticore.pythonbasis._cocos.PythonBasisASTComprehensionForCoCo) targets);
    checker.addCoCo(new ComparisonOperatorCoCo());
    checker.addCoCo(new ArgumentsCoCo());
    checker.addCoCo(
        (de.monticore.pythonbasis._cocos.PythonBasisASTFunctionParametersCoCo) new ParametersCoCo());
    ExpressionListCoCo lists = new ExpressionListCoCo();
    checker.addCoCo((PythonASTExpressionStatementCoCo) lists);
    checker.addCoCo((de.monticore.pythonbasis._cocos.PythonBasisASTExpressionListCoCo) lists);
    checker.addCoCo((PythonASTKeyPatternEntryCoCo) new PatternCoCo());
    checker.addCoCo(
        (de.monticore.pythonbasis._cocos.PythonBasisASTStringLiteralPythonCoCo) new StringPrefixCoCo());
    checker.addCoCo(new StatementContextCoCo());
    return checker;
  }
  
}
