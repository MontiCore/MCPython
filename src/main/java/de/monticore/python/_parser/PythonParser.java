/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._parser;

import de.monticore.python.PythonPreprocessor;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.atn.PredictionMode;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PythonParser extends PythonParserTOP {
  
  // TMP: Used to inspect preprocessing
  public CommonTokenStream currentTokenStream;
  public PythonAntlrParser currentParser;
  public boolean debugPerformance = false;
  
  @Override
  protected PythonAntlrParser create(Reader reader) throws IOException {
    PythonAntlrLexer lexer = new PythonAntlrLexer(charStream(reader, "StringReader"));
    CommonTokenStream stream = getPreprocessedTokenStream(lexer);
    PythonAntlrParser parser = new PythonAntlrParser(stream);
    lexer.setMCParser(parser);
    lexer.removeErrorListeners();
    lexer.addErrorListener(new de.monticore.antlr4.MCErrorListener(parser));
    
    currentTokenStream = stream;
    
    parser.setFilename("StringReader");
    setError(false);
    return parser;
  }
  
  /**
   * Reads the model. A carriage return without a line feed (old Mac line ends) is a line end in
   * Python, ANTLR counts lines by line feeds only. It becomes a line feed, which keeps all offsets.
   */
  protected static org.antlr.v4.runtime.CharStream charStream(Reader reader, String sourceName)
      throws IOException {
    StringBuilder text = new StringBuilder();
    char[] buffer = new char[8192];
    try (
        reader
    ) { // closes the file, as CharStreams.fromReader did
      for (int read = reader.read(buffer); read != -1; read = reader.read(buffer)) {
        text.append(buffer, 0, read);
      }
    }
    String normalized = text.toString().replaceAll("\\r(?!\\n)", "\n");
    return org.antlr.v4.runtime.CharStreams.fromString(normalized, sourceName);
  }
  
  /** A coding declaration in one of the first two lines (PEP 263). */
  protected static final Pattern CODING = Pattern.compile(
      "^[ \\t\\f]*#.*?coding[:=][ \\t]*([-\\w.]+)");
  
  /**
   * The encoding of a source file: UTF-8, unless a comment in the first or second line declares
   * another one, as in CPython. In the second line only if the first is a comment or blank.
   */
  protected static Charset encoding(Path file) throws IOException {
    byte[] start;
    try (
        InputStream in = Files.newInputStream(file)
    ) {
      start = in.readNBytes(1024);
    }
    String[] lines = new String(start, StandardCharsets.ISO_8859_1).split("\\r\\n|\\r|\\n", 3);
    for (int i = 0; i < Math.min(2, lines.length); i++) {
      Matcher matcher = CODING.matcher(lines[i]);
      if (matcher.find()) {
        return charset(matcher.group(1));
      }
      if (!lines[i].isBlank() && !lines[i].stripLeading().startsWith("#")) {
        break;
      }
    }
    return StandardCharsets.UTF_8;
  }
  
  /** The charset of a Python encoding name, UTF-8 if Java does not know it. */
  protected static Charset charset(String name) {
    String normalized = name.toLowerCase().replace('_', '-');
    if (normalized.startsWith("utf-8")) {
      return StandardCharsets.UTF_8;
    }
    if (normalized.matches("(latin-1|iso-8859-1|iso-latin-1)(-.*)?")) {
      return StandardCharsets.ISO_8859_1;
    }
    try {
      return Charset.forName(normalized);
    }
    catch (IllegalArgumentException e) {
      return StandardCharsets.UTF_8;
    }
  }
  
  public static CommonTokenStream getPreprocessedTokenStream(PythonAntlrLexer lexer) {
    PreprocessingTokenSource tokensWithPreprocessing = new PreprocessingTokenSource(lexer,
        new CommonToken(PythonAntlrLexer.STATEMENT_END, PythonPreprocessor.STATEMENT_END),
        new CommonToken(PythonAntlrLexer.BLOCK_START, PythonPreprocessor.BLOCK_START),
        new CommonToken(PythonAntlrLexer.BLOCK_END, PythonPreprocessor.BLOCK_END),
        new PythonPreprocessingTokens());
    // Use CommonTokenStream to hide the hidden channel again
    return new CommonTokenStream(tokensWithPreprocessing);
  }
  
  @Override
  protected PythonAntlrParser create(String fileName) throws IOException {
    PythonAntlrLexer lexer = new PythonAntlrLexer(charStream(new FileReader(fileName, encoding(Path
        .of(fileName))), fileName));
    
    CommonTokenStream stream = getPreprocessedTokenStream(lexer);
    currentTokenStream = stream;
    PythonAntlrParser parser = new PythonAntlrParser(stream);
    currentParser = parser;
    lexer.setMCParser(parser);
    lexer.removeErrorListeners();
    lexer.addErrorListener(new de.monticore.antlr4.MCErrorListener(parser));
    parser.setFilename(fileName);
    
    if (debugPerformance) {
      // TODO: Tmp for performance analysis
      parser.addErrorListener(new DiagnosticErrorListener());
      parser.getInterpreter().setPredictionMode(PredictionMode.LL_EXACT_AMBIG_DETECTION);
      parser.setProfile(true);
    }
    
    setError(false);
    return parser;
  }
  
}
