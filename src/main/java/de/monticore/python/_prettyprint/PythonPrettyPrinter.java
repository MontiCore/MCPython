/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._prettyprint;

import de.monticore.prettyprint.IndentPrinter;

public class PythonPrettyPrinter extends PythonPrettyPrinterTOP {
  
  public PythonPrettyPrinter(IndentPrinter printer, boolean printComments) {
    super(printer, printComments);
  }
  
  @Override
  public void handle(de.monticore.python._ast.ASTImportStatement node) {
    if (this.isPrintComments()) {
      de.monticore.prettyprint.CommentPrettyPrinter.printPreComments(node, getPrinter());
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
      de.monticore.prettyprint.CommentPrettyPrinter.printPostComments(node, getPrinter());
    }
    
  }
  
}
