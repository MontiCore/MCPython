/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._parser;

import java.util.List;

public class PreprocessingTokens {
  
  final int continueLineTokenType;
  final int wsTokenType;
  final int lparenTokenType;
  final int rparenTokenType;
  final int lCurlyParenTokenType;
  final int rCurlyParenTokenType;
  final int lSquareParenTokenType;
  final int rSquareParenTokenType;
  final int statementEndTokenType;
  final int blockStartTokenType;
  final int blockEndTokenType;
  
  /** The starts of f-strings and of their fields, and their ends. */
  final List<Integer> fStringOpeningTokenTypes;
  final List<Integer> fStringClosingTokenTypes;
  
  public PreprocessingTokens(int continueLineTokenType, int wsTokenType, int lparenTokenType,
      int rparenTokenType, int lCurlyParenTokenType, int rCurlyParenTokenType,
      int lSquareParenTokenType, int rSquareParenTokenType, int statementEndTokenType,
      int blockStartTokenType, int blockEndTokenType) {
    this(continueLineTokenType, wsTokenType, lparenTokenType, rparenTokenType, lCurlyParenTokenType,
        rCurlyParenTokenType, lSquareParenTokenType, rSquareParenTokenType, statementEndTokenType,
        blockStartTokenType, blockEndTokenType, List.of(), List.of());
  }
  
  public PreprocessingTokens(int continueLineTokenType, int wsTokenType, int lparenTokenType,
      int rparenTokenType, int lCurlyParenTokenType, int rCurlyParenTokenType,
      int lSquareParenTokenType, int rSquareParenTokenType, int statementEndTokenType,
      int blockStartTokenType, int blockEndTokenType, List<Integer> fStringOpeningTokenTypes,
      List<Integer> fStringClosingTokenTypes) {
    this.fStringOpeningTokenTypes = fStringOpeningTokenTypes;
    this.fStringClosingTokenTypes = fStringClosingTokenTypes;
    this.continueLineTokenType = continueLineTokenType;
    this.wsTokenType = wsTokenType;
    
    this.lparenTokenType = lparenTokenType;
    this.rparenTokenType = rparenTokenType;
    this.lCurlyParenTokenType = lCurlyParenTokenType;
    this.rCurlyParenTokenType = rCurlyParenTokenType;
    this.lSquareParenTokenType = lSquareParenTokenType;
    this.rSquareParenTokenType = rSquareParenTokenType;
    
    this.statementEndTokenType = statementEndTokenType;
    this.blockStartTokenType = blockStartTokenType;
    this.blockEndTokenType = blockEndTokenType;
  }
  
}
