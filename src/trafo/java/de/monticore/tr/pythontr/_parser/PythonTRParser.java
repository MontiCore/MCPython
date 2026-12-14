/* (c) https://github.com/MontiCore/monticore */
package de.monticore.tr.pythontr._parser;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

/**
 * Parses transformation rules for Python: the tokens are prepared by the
 * {@link PythonTRTokenSource}, which derives the blocks from the indentation.
 */
public class PythonTRParser extends PythonTRParserTOP {
  
  @Override
  protected PythonTRAntlrParser create(Reader reader) throws IOException {
    return create(new PythonTRAntlrLexer(CharStreams.fromReader(reader)), "StringReader");
  }
  
  @Override
  protected PythonTRAntlrParser create(String fileName) throws IOException {
    try (
        Reader reader = new FileReader(fileName, StandardCharsets.UTF_8)
    ) {
      return create(new PythonTRAntlrLexer(CharStreams.fromReader(reader, fileName)), fileName);
    }
  }
  
  protected PythonTRAntlrParser create(PythonTRAntlrLexer lexer, String fileName) {
    CommonTokenStream stream = new CommonTokenStream(new PythonTRTokenSource(lexer));
    PythonTRAntlrParser parser = new PythonTRAntlrParser(stream);
    lexer.setMCParser(parser);
    lexer.removeErrorListeners();
    lexer.addErrorListener(new de.monticore.antlr4.MCErrorListener(parser));
    parser.setFilename(fileName);
    setError(false);
    return parser;
  }
  
}
