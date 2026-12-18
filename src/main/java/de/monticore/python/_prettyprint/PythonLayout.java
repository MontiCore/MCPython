/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._prettyprint;

import de.monticore.python._parser.PythonAntlrLexer;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.misc.Interval;

/**
 * Turns the output of the pretty printer into Python source. The printer prints the markers of the
 * preprocessor instead of the layout: a statement ends with ⁏, a block starts with ⦃ and ends
 * with ⦄. Here they become line ends and indentation; every other token is kept as it is, so
 * strings and comments with these characters stay unchanged.
 */
public class PythonLayout {
  
  protected static final String INDENT = "    ";
  
  public static String toSource(String printed) {
    CharStream input = CharStreams.fromString(printed);
    PythonAntlrLexer lexer = new PythonAntlrLexer(input);
    lexer.removeErrorListeners();
    StringBuilder source = new StringBuilder();
    int depth = 0;
    // the open f-strings and t-strings: in their fields spaces and line ends stay as they are, the
    // text of {x = } is part of the value
    int strings = 0;
    boolean lineStart = true;
    for (Token token = lexer.nextToken(); token.getType() != Token.EOF; token = lexer.nextToken()) {
      int type = token.getType();
      // the source text: the lexer removes the quotes from the text of some string tokens
      String text = input.getText(Interval.of(token.getStartIndex(), token.getStopIndex()));
      if (type == PythonAntlrLexer.FStartSQ || type == PythonAntlrLexer.FStartDQ || type
          == PythonAntlrLexer.FStartTSQ || type == PythonAntlrLexer.FStartTDQ) {
        strings++;
      }
      else if (type == PythonAntlrLexer.FEndSQ || type == PythonAntlrLexer.FEndDQ || type
          == PythonAntlrLexer.FEndTSQ || type == PythonAntlrLexer.FEndTDQ) {
        strings--;
      }
      if (type == PythonAntlrLexer.WS && strings > 0) {
        source.append(text);
      }
      else if (type == PythonAntlrLexer.STATEMENT_END && text.contains("\u204f")) {
        lineStart = newLine(source, lineStart);
      }
      else if (type == PythonAntlrLexer.BLOCK_START) {
        depth++;
        lineStart = newLine(source, lineStart);
      }
      else if (type == PythonAntlrLexer.BLOCK_END) {
        depth--;
        lineStart = newLine(source, lineStart);
      }
      else if (type == PythonAntlrLexer.WS && (lineStart || text.contains("\n"))) {
        // the indentation is printed with the next token; a line end comes after a comment
        lineStart = lineStart || newLine(source, false);
      }
      else {
        if (lineStart) {
          source.append(INDENT.repeat(Math.max(0, depth)));
          lineStart = false;
        }
        source.append(text);
      }
    }
    newLine(source, lineStart);
    return source.toString();
  }
  
  /** Ends the current line, unless it is empty. */
  protected static boolean newLine(StringBuilder source, boolean lineStart) {
    if (!lineStart) {
      while (!source.isEmpty() && source.charAt(source.length() - 1) == ' ') {
        source.setLength(source.length() - 1);
      }
      source.append('\n');
    }
    return true;
  }
  
}
