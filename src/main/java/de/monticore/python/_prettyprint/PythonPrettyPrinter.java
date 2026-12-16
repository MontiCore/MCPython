/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._prettyprint;

import de.monticore.prettyprint.CommentPrettyPrinter;
import de.monticore.prettyprint.IndentPrinter;
import de.monticore.python._ast.ASTImportStatement;

public class PythonPrettyPrinter extends PythonPrettyPrinterTOP {
  
  public PythonPrettyPrinter(IndentPrinter printer, boolean printComments) {
    super(printer, printComments);
  }
  
  /**
   * Prints "from" only for an import from a module (or with leading dots). The generated printer
   * printed "from" for every import, as the AST does not keep whether there was one ("import
   * logging" was printed as "from import logging", which is not valid Python).
   */
  @Override
  public void handle(ASTImportStatement node) {
    if (this.isPrintComments()) {
      CommentPrettyPrinter.printPreComments(node, getPrinter());
    }
    if ((node.isPresentModuleList())) {
      if (!node.isEmptyLeadingDots() || node.isPresentModule()) {
        getPrinter().print("from ");
        
        node.getLeadingDotsList().forEach(n -> {
          getPrinter().print(n + " ");
        });
        
        if (node.isPresentModule()) {
          node.getModule().accept(getTraverser());
        }
      }
      
      getPrinter().print("import ");
      
      if ((node.isPresentParen() && node.isPresentModuleList())) {
        getPrinter().stripTrailing();
        getPrinter().print("(");
        
        node.getModuleList().accept(getTraverser());
        
        getPrinter().stripTrailing();
        getPrinter().print(")");
        
      }
      else if (node.isPresentModuleList()) {
        node.getModuleList().accept(getTraverser());
      }
      
      getPrinter().print(node.getSTATEMENT_END() + " ");
    }
    
    if (this.isPrintComments()) {
      CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
    
  }
  
}
