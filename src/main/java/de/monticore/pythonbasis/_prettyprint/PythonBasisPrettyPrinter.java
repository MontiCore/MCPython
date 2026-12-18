/* (c) https://github.com/MontiCore/monticore */
package de.monticore.pythonbasis._prettyprint;

import de.monticore.pythonbasis._ast.ASTAdditiveExpression;
import de.monticore.pythonbasis._ast.ASTArgument;
import de.monticore.pythonbasis._ast.ASTComparisonExpression;
import de.monticore.pythonbasis._ast.ASTInfixExpression;
import de.monticore.pythonbasis._ast.ASTMultiplicativeExpression;
import de.monticore.pythonbasis._ast.ASTShiftExpression;
import de.monticore.pythonbasis._ast.ASTStringLiteralPython;
import de.monticore.pythonbasis._ast.ASTUnaryExpression;
import de.monticore.pythonbasis._ast.ASTVariableInit;
import java.util.Iterator;
import java.util.List;

// Generated code that was fixed manually, removed generated comments.
public class PythonBasisPrettyPrinter extends PythonBasisPrettyPrinterTOP {
  
  public PythonBasisPrettyPrinter(de.monticore.prettyprint.IndentPrinter printer,
      boolean printComments) {
    super(printer, printComments);
  }
  
  // The operators are enum productions, which the generated printer does not support. (With
  // terminals, operator:"+" | operator:"-", it would always print the first one.)
  
  @Override
  public void handle(ASTUnaryExpression node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    getPrinter().print(switch (node.getOperator()) {
      case PLUS -> "+";
      case MINUS -> "-";
      case TILDE -> "~";
    });
    node.getExpression().accept(getTraverser());
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  @Override
  public void handle(ASTMultiplicativeExpression node) {
    printInfix(node, switch (node.getOperator()) {
      case STAR -> "*";
      case AT -> "@";
      case SLASH -> "/";
      case SLASHSLASH -> "//";
      case PERCENT -> "%";
    });
  }
  
  @Override
  public void handle(ASTAdditiveExpression node) {
    printInfix(node, switch (node.getOperator()) {
      case PLUS -> "+";
      case MINUS -> "-";
    });
  }
  
  @Override
  public void handle(ASTShiftExpression node) {
    printInfix(node, switch (node.getOperator()) {
      case LTLT -> "<<";
      case GTGT -> ">>";
    });
  }
  
  @Override
  public void handle(ASTComparisonExpression node) {
    String operator = switch (node.getOperator()) {
      case LT -> "<";
      case LTEQUALS -> "<=";
      case GT -> ">";
      case GTEQUALS -> ">=";
      case EQUALSEQUALS -> "==";
      case EXCLAMATIONMARKEQUALS -> "!=";
      case IS -> "is ";
      case IN -> "in ";
    };
    printInfix(node, (node.isNotIn() ? "not " : "") + operator + (node.isIsNot() ? "not " : ""));
  }
  
  protected void printInfix(ASTInfixExpression node, String operator) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    node.getLeft().accept(getTraverser());
    getPrinter().print(operator);
    node.getRight().accept(getTraverser());
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  /**
   * Prints an f-string or t-string. The text is printed as it is, without the space the generated
   * printer adds after every token, which would change the string.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTFStringLiteral node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    String start = node.getStart();
    getPrinter().print(start);
    node.getFStringPartList().forEach(p -> p.accept(getTraverser()));
    // the closing quotes are the opening ones without the prefix
    getPrinter().print(start.replaceAll("^[a-zA-Z]+", "") + " ");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  /**
   * Prints a replacement field. A space follows the "{", as "{{" would be a brace in the text if
   * the field starts with a set or dict. The text of the expression is part of the value in {x = }
   * and in a t-string, so there the parser keeps the source of the expression
   * (ASTFStringField.expressionSource) and it is printed as it was. A transformation that changes
   * the expression of such a field must set its "{" token to "{" again, or the old source is
   * printed.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTFStringField node) {
    java.util.Optional<String> source = node.expressionSource();
    if (source.isPresent()) {
      getPrinter().print("{" + source.get());
      printConversionAndSpec(node);
      return;
    }
    getPrinter().print("{");
    // the text of {x=} is part of the value, so only there the space is left out where possible
    if (!node.isSelfDocumenting() || node
        .getExpressionOrYield() instanceof de.monticore.pythonbasis._ast.ASTExpressionList list
        && startsWithBrace(list.getExpression(0))) {
      getPrinter().print(" ");
    }
    node.getExpressionOrYield().accept(getTraverser());
    // without the space after the last token: the text of {x=} is part of the value
    getPrinter().stripTrailing();
    if (node.isSelfDocumenting()) {
      getPrinter().print("=");
    }
    printConversionAndSpec(node);
  }
  
  /** Prints the rest of a field. A space at the end of the spec is part of the spec. */
  protected void printConversionAndSpec(de.monticore.pythonbasis._ast.ASTFStringField node) {
    if (node.isPresentConversion()) {
      getPrinter().print("!" + node.getConversion());
    }
    if (node.isSpec()) {
      getPrinter().print(":");
      node.getFStringPartList().forEach(p -> p.accept(getTraverser()));
    }
    getPrinter().print("}");
  }
  
  /**
   * Prints x.y without spaces, but keeps the space in 1 .real: 1.real would be the float 1. and a
   * name.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTFieldAccessExpression node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    node.getExpression().accept(getTraverser());
    if (!(node
        .getExpression() instanceof de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression l
        && l.getLiteral() instanceof de.monticore.pythonbasis._ast.ASTIntegerLiteral)) {
      getPrinter().stripTrailing();
    }
    getPrinter().print("." + node.getName() + " ");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  /** Prints the prefix of a triple quoted string without a space (b"""x""", see above). */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTMultiLineStringLiteral node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    if (node.isPresentStringModifier()) {
      getPrinter().print(node.getStringModifier().getType());
    }
    getPrinter().print(node.getMultiLineStringToken() + " ");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  /** Prints the text of an f-string as it is. */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTFStringText node) {
    getPrinter().print(node.getText());
  }
  
  protected boolean startsWithBrace(
      de.monticore.expressions.expressionsbasis._ast.ASTExpression e) {
    if (e instanceof de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression l) {
      return l.getLiteral() instanceof de.monticore.pythonbasis._ast.ASTDictLiteral || l
          .getLiteral() instanceof de.monticore.pythonbasis._ast.ASTSetLiteral;
    }
    if (e instanceof de.monticore.pythonbasis._ast.ASTInfixExpression infix) {
      return startsWithBrace(infix.getLeft());
    }
    if (e instanceof de.monticore.pythonbasis._ast.ASTIndexExpression index) {
      return startsWithBrace(index.getExpression());
    }
    if (e instanceof de.monticore.pythonbasis._ast.ASTCallExpression call) {
      return startsWithBrace(call.getExpression());
    }
    if (e instanceof de.monticore.pythonbasis._ast.ASTFieldAccessExpression access) {
      return startsWithBrace(access.getExpression());
    }
    if (e instanceof de.monticore.pythonbasis._ast.ASTConditionalExpression conditional) {
      return startsWithBrace(conditional.getThenExpression());
    }
    return e instanceof de.monticore.pythonbasis._ast.ASTDictComprehensionExpression
        || e instanceof de.monticore.pythonbasis._ast.ASTSetComprehensionExpression;
  }
  
  /**
   * Prints a string in single quotes with its quotes. The generated printer printed only the text
   * of the token, from which the lexer removes the quotes ('a' was printed as a).
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTStringLiteralPython node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    boolean hasSource = hasSource(node);
    if (hasSource) {
      
      if (node.isPresentStringModifier()) {
        // b'x', not b 'x', which is a name and a string in Python
        getPrinter().print(node.getStringModifier().getType());
      }
      if (node.isPresentSourceStrPy()) {
        getPrinter().print("\'" + node.getSourceStrPy() + "\'" + " ");
        
      }
      else if (node.isPresentSourceStr()) {
        getPrinter().print("\"" + node.getSourceStr() + "\"" + " ");
        
      }
    }
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
    
  }
  
  private boolean hasSource(ASTStringLiteralPython node) {
    return node.isPresentSourceStrPy() || node.isPresentSourceStr();
  }
  
  /**
   * Prints the arguments of a call separated by commas. The generated printer printed a comma
   * after the last argument (f(x) was printed as f(x,)), as the AST does not keep whether there
   * was one.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTArguments node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    Iterator<ASTArgument> iter_argument = node.getArgumentList().iterator();
    getPrinter().stripTrailing();
    getPrinter().print("(");
    
    if (iter_argument.hasNext()) {
      iter_argument.next().accept(getTraverser());
      while (iter_argument.hasNext()) {
        getPrinter().stripTrailing();
        getPrinter().print(",");
        iter_argument.next().accept(getTraverser());
      }
    }
    getPrinter().stripTrailing();
    getPrinter().print(")");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
    
  }
  
  /**
   * Prints the elements of a list separated by commas. The generated printer printed a comma after
   * the last element, also in an empty list ([] was printed as [,], which is not valid Python). A
   * list needs no trailing comma.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTArrayLiteral node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    getPrinter().stripTrailing();
    getPrinter().print("[");
    List<ASTVariableInit> elements = node.getVariableInitList();
    for (int i = 0; i < elements.size(); i++) {
      if (i > 0) {
        getPrinter().stripTrailing();
        getPrinter().print(",");
      }
      elements.get(i).accept(getTraverser());
    }
    getPrinter().stripTrailing();
    getPrinter().print("]");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
  /**
   * Prints all elements of a tuple separated by commas, and a comma after a single element. With
   * the alternatives of the TupleLiteral (empty, one element with a comma, several elements), the
   * generated printer printed only the first element ((1, 2) was printed as (1,)). A tuple with
   * one element needs the comma, (x) is an expression in parentheses.
   */
  @Override
  public void handle(de.monticore.pythonbasis._ast.ASTTupleLiteral node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    getPrinter().stripTrailing();
    getPrinter().print("(");
    List<ASTVariableInit> elements = node.getVariableInitList();
    for (int i = 0; i < elements.size(); i++) {
      if (i > 0) {
        getPrinter().stripTrailing();
        getPrinter().print(",");
      }
      elements.get(i).accept(getTraverser());
    }
    // a tuple with one element needs a comma, (x) is an expression in parentheses
    if (elements.size() == 1) {
      getPrinter().stripTrailing();
      getPrinter().print(",");
    }
    getPrinter().stripTrailing();
    getPrinter().print(")");
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
  }
  
}
