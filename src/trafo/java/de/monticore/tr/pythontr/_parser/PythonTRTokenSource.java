/* (c) https://github.com/MontiCore/monticore */
package de.monticore.tr.pythontr._parser;

import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CommonToken;
import org.antlr.v4.runtime.Lexer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.TokenFactory;
import org.antlr.v4.runtime.TokenSource;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Queue;

/**
 * Prepares the tokens of a transformation rule (.mtr) for the Python transformation language, as
 * the PythonPreprocessor does for Python code. In a rule
 * <ul>
 * <li>the indentation outside of brackets opens and closes blocks (BLOCK_START, BLOCK_END),
 * and</li>
 * <li>statements end with a ';' (STATEMENT_END), which may be omitted in Python code.</li>
 * </ul>
 * The ';' becomes the statement end the PythonPreprocessor inserts at a line end ('⁏'), as
 * the patterns compare the token with the one of the model.
 * A line end does not end a statement: patterns like {@code [[ print($m); :- ]]} or
 * {@code not [[ $x = 1; ]]} decide themselves whether they end with a statement.
 * Rule parts in braces (where, assign, do, undo) are not changed.
 */
public class PythonTRTokenSource implements TokenSource {
  
  // the statement end the PythonPreprocessor inserts at a line end
  protected static final String STATEMENT_END = "⁏";
  
  protected final Lexer delegate;
  
  protected final Queue<Token> pending = new ArrayDeque<>();
  
  // the indentation (column of the first token of a line) of the open blocks
  protected final Deque<Integer> indents = new ArrayDeque<>();
  
  // the number of open round, square and curly brackets
  protected int bracketDepth = 0;
  
  // the line on which the last significant token ended, -1 before the first token
  protected int lastLine = -1;
  
  protected Token lastToken;
  
  public PythonTRTokenSource(Lexer delegate) {
    this.delegate = delegate;
  }
  
  @Override
  public Token nextToken() {
    while (pending.isEmpty()) {
      process(delegate.nextToken());
    }
    return pending.poll();
  }
  
  protected void process(Token token) {
    int type = token.getType();
    if (type == Token.EOF) {
      // close all open blocks
      while (indents.size() > 1) {
        indents.pop();
        pending.add(create(PythonTRAntlrLexer.LexTFBLOCK_END, token));
      }
      pending.add(token);
      return;
    }
    if (type == PythonTRAntlrLexer.LexTFCONTINUE_LINE_TOKEN) {
      // a backslash at the line end joins the next line with this one
      lastLine = token.getLine() + 1;
      return;
    }
    if (token.getChannel() != Token.DEFAULT_CHANNEL || type == PythonTRAntlrLexer.WS || type
        == PythonTRAntlrLexer.SL_COMMENT || type == PythonTRAntlrLexer.ML_COMMENT) {
      return;
    }
    
    if (bracketDepth == 0 && token.getLine() > lastLine) {
      // the first token of a line outside of brackets: compare its indentation
      int indent = token.getCharPositionInLine();
      if (indents.isEmpty()) {
        indents.push(indent);
      }
      else if (indent > indents.peek()) {
        indents.push(indent);
        pending.add(create(PythonTRAntlrLexer.LexTFBLOCK_START, token));
      }
      else {
        while (indents.size() > 1 && indent < indents.peek()) {
          indents.pop();
          pending.add(create(PythonTRAntlrLexer.LexTFBLOCK_END, token));
        }
      }
    }
    
    switch (type) {
      case PythonTRAntlrLexer.LPAREN:
      case PythonTRAntlrLexer.LBRACK:
      case PythonTRAntlrLexer.LCURLY:
        bracketDepth++;
        break;
      case PythonTRAntlrLexer.RPAREN:
      case PythonTRAntlrLexer.RBRACK:
      case PythonTRAntlrLexer.RCURLY:
        bracketDepth = Math.max(0, bracketDepth - 1);
        break;
      case PythonTRAntlrLexer.SEMI:
        if (bracketDepth == 0) {
          // a statement end of the Python code, with the text of the statement end at a line end
          // (cf. PythonPreprocessor.STATEMENT_END)
          CommonToken statementEnd = new CommonToken(token);
          statementEnd.setType(PythonTRAntlrLexer.LexTFSTATEMENT_END);
          statementEnd.setText(STATEMENT_END);
          token = statementEnd;
        }
        break;
      default:
        break;
    }
    
    lastLine = token.getLine() + (int) token.getText().chars().filter(c -> c == '\n').count();
    lastToken = token;
    pending.add(token);
  }
  
  protected Token create(int type, Token position) {
    CommonToken token = new CommonToken(position);
    token.setType(type);
    token.setText(type == PythonTRAntlrLexer.LexTFBLOCK_START ? "⦃" : "⦄");
    // a token without characters of its own, placed before the given one
    token.setStopIndex(position.getStartIndex() - 1);
    return token;
  }
  
  @Override
  public int getLine() { return delegate.getLine(); }
  
  @Override
  public int getCharPositionInLine() { return delegate.getCharPositionInLine(); }
  
  @Override
  public CharStream getInputStream() { return delegate.getInputStream(); }
  
  @Override
  public String getSourceName() { return delegate.getSourceName(); }
  
  @Override
  public void setTokenFactory(TokenFactory<?> factory) { delegate.setTokenFactory(factory); }
  
  @Override
  public TokenFactory<?> getTokenFactory() { return delegate.getTokenFactory(); }
  
}
