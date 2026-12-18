/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._parser;

import java.util.List;

public class PythonPreprocessingTokens extends PreprocessingTokens {
  
  public PythonPreprocessingTokens() {
    super(PythonAntlrLexer.CONTINUE_LINE_TOKEN, PythonAntlrLexer.WS, PythonAntlrLexer.LPAREN,
        PythonAntlrLexer.RPAREN, PythonAntlrLexer.LBrace, PythonAntlrLexer.RBrace,
        PythonAntlrLexer.LBRACK, PythonAntlrLexer.RBRACK, PythonAntlrLexer.STATEMENT_END,
        PythonAntlrLexer.BLOCK_START, PythonAntlrLexer.BLOCK_END, List.of(PythonAntlrLexer.FStartSQ,
            PythonAntlrLexer.FStartDQ, PythonAntlrLexer.FStartTSQ, PythonAntlrLexer.FStartTDQ,
            PythonAntlrLexer.FOpenSQ, PythonAntlrLexer.FOpenDQ, PythonAntlrLexer.FOpenTSQ,
            PythonAntlrLexer.FOpenTDQ, PythonAntlrLexer.FOpenSpec), List.of(PythonAntlrLexer.FEndSQ,
                PythonAntlrLexer.FEndDQ, PythonAntlrLexer.FEndTSQ, PythonAntlrLexer.FEndTDQ,
                PythonAntlrLexer.FSpecEnd));
  }
  
}
