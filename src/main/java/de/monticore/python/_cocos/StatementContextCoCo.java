/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python._cocos;

import de.monticore.ast.ASTNode;
import de.monticore.python.PythonMill;
import de.monticore.python._ast.ASTBreakStatement;
import de.monticore.python._ast.ASTClassDeclaration;
import de.monticore.python._ast.ASTClassStatementBlock;
import de.monticore.python._ast.ASTContinueStatement;
import de.monticore.python._ast.ASTExceptStatement;
import de.monticore.python._ast.ASTForStatement;
import de.monticore.python._ast.ASTImportStatement;
import de.monticore.python._ast.ASTNonLocalVariableDeclaration;
import de.monticore.python._ast.ASTPythonScript;
import de.monticore.python._ast.ASTReturnStatement;
import de.monticore.python._ast.ASTSimpleFunctionDeclaration;
import de.monticore.python._ast.ASTStatementBlock;
import de.monticore.python._ast.ASTTryExceptStatement;
import de.monticore.python._ast.ASTWhileStatement;
import de.monticore.python._ast.ASTWithStatement;
import de.monticore.python._visitor.PythonTraverser;
import de.monticore.python._visitor.PythonVisitor2;
import de.monticore.pythonbasis._ast.ASTAwaitExpression;
import de.monticore.pythonbasis._ast.ASTComprehensionFor;
import de.monticore.pythonbasis._ast.ASTFunctionParameters;
import de.monticore.pythonbasis._ast.ASTGeneratorArgument;
import de.monticore.pythonbasis._ast.ASTGeneratorExpression;
import de.monticore.pythonbasis._ast.ASTLambdaExpression;
import de.monticore.pythonbasis._ast.ASTYieldExpression;
import de.monticore.pythonbasis._visitor.PythonBasisVisitor2;
import de.se_rwth.commons.logging.Log;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Statements and expressions that CPython allows only in some places (the symbol table pass of
 * the compiler, not the grammar): return, yield and await only in functions (await in async ones),
 * break and continue only in loops, nonlocal only in functions, lazy import only on the top level
 * and outside try/except. A function or class starts a new context, the else of a loop is not in
 * the loop.
 */
public class StatementContextCoCo implements PythonASTPythonScriptCoCo {
  
  public static final String ERROR_CODE = "0xB4C08";
  
  protected enum Context {
    FUNCTION, ASYNC_FUNCTION, LAMBDA, CLASS, LOOP, TRY, GENERATOR,
    /** The parameters of a lambda: their defaults belong to the context around the lambda. */
    PARAMETERS
  }
  
  @Override
  public void check(ASTPythonScript node) {
    Walker walker = new Walker();
    PythonTraverser traverser = PythonMill.traverser();
    traverser.add4Python(walker);
    traverser.add4PythonBasis(walker);
    node.accept(traverser);
  }
  
  protected static class Walker implements PythonVisitor2, PythonBasisVisitor2 {
    
    protected final Deque<Context> contexts = new ArrayDeque<>();
    
    /**
     * The bodies of functions, classes, loops and of try and except with their context. Only the
     * body is in the context: decorators, defaults and the bases of a class belong to the context
     * around, as in CPython.
     */
    protected final Map<ASTNode, Context> bodies = new IdentityHashMap<>();
    
    protected final Deque<ASTNode> entered = new ArrayDeque<>();
    
    protected final Deque<Boolean> lambdaParameters = new ArrayDeque<>();
    
    @Override
    public void visit(ASTSimpleFunctionDeclaration node) {
      bodies.put(node.getStatementBlock(), node.isPresentAsync() ? Context.ASYNC_FUNCTION
          : Context.FUNCTION);
    }
    
    @Override
    public void visit(ASTClassDeclaration node) {
      bodies.put(node.getClassStatementBlock(), Context.CLASS);
    }
    
    @Override
    public void visit(ASTClassStatementBlock node) {
      enter(node);
    }
    
    @Override
    public void endVisit(ASTClassStatementBlock node) {
      leave(node);
    }
    
    @Override
    public void visit(ASTLambdaExpression node) {
      contexts.push(Context.LAMBDA);
    }
    
    @Override
    public void endVisit(ASTLambdaExpression node) {
      contexts.pop();
    }
    
    @Override
    public void visit(ASTFunctionParameters node) {
      boolean ofLambda = contexts.peek() == Context.LAMBDA;
      lambdaParameters.push(ofLambda);
      if (ofLambda) {
        contexts.push(Context.PARAMETERS);
      }
    }
    
    @Override
    public void endVisit(ASTFunctionParameters node) {
      if (lambdaParameters.pop()) {
        contexts.pop();
      }
    }
    
    // await and async for in a generator expression make it an asynchronous generator
    @Override
    public void visit(ASTGeneratorExpression node) {
      contexts.push(Context.GENERATOR);
    }
    
    @Override
    public void endVisit(ASTGeneratorExpression node) {
      contexts.pop();
    }
    
    @Override
    public void visit(ASTGeneratorArgument node) {
      contexts.push(Context.GENERATOR);
    }
    
    @Override
    public void endVisit(ASTGeneratorArgument node) {
      contexts.pop();
    }
    
    @Override
    public void visit(ASTWhileStatement node) {
      bodies.put(node.getStatementBlock(), Context.LOOP);
    }
    
    @Override
    public void visit(ASTForStatement node) {
      bodies.put(node.getStatementBlock(), Context.LOOP);
      if (node.isPresentAsync() && !inAsyncFunction()) {
        error("'async for' outside async function", node);
      }
    }
    
    @Override
    public void visit(ASTWithStatement node) {
      if (node.isPresentAsync() && !inAsyncFunction()) {
        error("'async with' outside async function", node);
      }
    }
    
    @Override
    public void visit(ASTTryExceptStatement node) {
      bodies.put(node.getTryStatement(), Context.TRY);
    }
    
    @Override
    public void visit(ASTExceptStatement node) {
      bodies.put(node.getStatementBlock(), Context.TRY);
    }
    
    @Override
    public void visit(ASTStatementBlock node) {
      enter(node);
    }
    
    @Override
    public void endVisit(ASTStatementBlock node) {
      leave(node);
    }
    
    protected void enter(ASTNode body) {
      Context context = bodies.get(body);
      if (context != null) {
        contexts.push(context);
        entered.push(body);
      }
    }
    
    protected void leave(ASTNode body) {
      if (!entered.isEmpty() && entered.peek() == body) {
        entered.pop();
        contexts.pop();
      }
    }
    
    @Override
    public void visit(ASTReturnStatement node) {
      if (!isFunction(innermost())) {
        error("'return' outside function", node);
      }
    }
    
    @Override
    public void visit(ASTYieldExpression node) {
      Context context = innermost();
      if (!isFunction(context) && context != Context.LAMBDA) {
        error("'yield' outside function", node);
      }
    }
    
    @Override
    public void visit(ASTAwaitExpression node) {
      if (!inAsyncFunction() && !contexts.contains(Context.GENERATOR)) {
        error("'await' outside async function", node);
      }
    }
    
    @Override
    public void visit(ASTComprehensionFor node) {
      if (node.isAsync() && !inAsyncFunction() && !contexts.contains(Context.GENERATOR)) {
        error("Asynchronous comprehension outside of an asynchronous function", node);
      }
    }
    
    @Override
    public void visit(ASTBreakStatement node) {
      if (!inLoop()) {
        error("'break' outside loop", node);
      }
    }
    
    @Override
    public void visit(ASTContinueStatement node) {
      if (!inLoop()) {
        error("'continue' not properly in loop", node);
      }
    }
    
    @Override
    public void visit(ASTNonLocalVariableDeclaration node) {
      if (!contexts.contains(Context.FUNCTION) && !contexts.contains(Context.ASYNC_FUNCTION)) {
        error("Nonlocal declaration not allowed at module level", node);
      }
    }
    
    @Override
    public void visit(ASTImportStatement node) {
      if (!node.isPresentLazy()) {
        return;
      }
      if (node.getModuleList().isPresentStar()) {
        error("Lazy from ... import * is not allowed", node);
      }
      for (Context context : contexts) {
        if (context != Context.LOOP) {
          error("Lazy import only on the top level, not inside functions, classes or try/except",
              node);
          return;
        }
      }
    }
    
    /** The innermost function, lambda or class, which ends a loop. */
    protected Context innermost() {
      boolean skipLambda = false;
      for (Context context : contexts) {
        if (context == Context.PARAMETERS) {
          skipLambda = true;
        }
        else if (context == Context.LAMBDA && skipLambda) {
          skipLambda = false;
        }
        else if (context != Context.LOOP && context != Context.TRY && context
            != Context.GENERATOR) {
          return context;
        }
      }
      return null;
    }
    
    protected boolean isFunction(Context context) {
      return context == Context.FUNCTION || context == Context.ASYNC_FUNCTION;
    }
    
    protected boolean inAsyncFunction() {
      return innermost() == Context.ASYNC_FUNCTION;
    }
    
    protected boolean inLoop() {
      for (Context context : contexts) {
        if (context == Context.LOOP) {
          return true;
        }
        if (context != Context.TRY) {
          return false;
        }
      }
      return false;
    }
    
    protected void error(String message, ASTNode node) {
      Log.error(ERROR_CODE + " " + message, node.get_SourcePositionStart());
    }
    
  }
  
}
