/* (c) https://github.com/MontiCore/monticore */
package de.monticore.pythonbasis._ast;

/** The literals True and False. */
public class ASTBooleanLiteral extends ASTBooleanLiteralTOP {
  
  public boolean getValue() { return getSource() == ASTConstantsPythonBasis.TRUE; }
  
}
