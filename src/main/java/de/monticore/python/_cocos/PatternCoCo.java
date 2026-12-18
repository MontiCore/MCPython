/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.python._ast.ASTKeyPatternEntry;
import de.monticore.python._ast.ASTPattern;
import de.monticore.python._ast.ASTSequencePattern;
import de.monticore.python._ast.ASTSignedNumberPattern;
import de.monticore.python._ast.ASTSingletonPattern;
import de.monticore.python._ast.ASTStarPattern;
import de.monticore.python._ast.ASTStringPattern;
import de.monticore.python._ast.ASTValuePattern;
import de.se_rwth.commons.logging.Log;

/**
 * Patterns are over-approximated (DECISIONS D12): the key of a mapping pattern is only a literal
 * or a dotted name ({a: 1} is no Python), a sequence has at most one starred pattern.
 */
public class PatternCoCo implements PythonASTKeyPatternEntryCoCo, PythonASTSequencePatternCoCo {
  
  public static final String ERROR_CODE = "0xB4C06";
  
  @Override
  public void check(ASTKeyPatternEntry node) {
    ASTPattern key = node.getKey();
    if (!(key instanceof ASTSignedNumberPattern || key instanceof ASTStringPattern
        || key instanceof ASTSingletonPattern || key instanceof ASTValuePattern)) {
      Log.error(ERROR_CODE + " Mapping pattern keys may only match literals and attribute lookups",
          key.get_SourcePositionStart());
    }
  }
  
  @Override
  public void check(ASTSequencePattern node) {
    if (node.getPatternList().stream().filter(p -> p instanceof ASTStarPattern).count() > 1) {
      Log.error(ERROR_CODE + " Multiple starred names in sequence pattern", node
          .get_SourcePositionStart());
    }
  }
  
}
