/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.ast.ASTNode;
import de.monticore.expressions.assignmentexpressions._ast.ASTDecPrefixExpression;
import de.monticore.expressions.assignmentexpressions._ast.ASTIncPrefixExpression;
import de.monticore.expressions.commonexpressions._ast.*;
import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTNameExpression;
import de.monticore.literals.mccommonliterals._ast.ASTNatLiteral;
import de.monticore.literals.mccommonliterals._ast.ASTStringLiteral;
import de.monticore.literals.mcliteralsbasis._ast.ASTLiteral;
import de.monticore.python._ast.*;
import de.monticore.pythonbasis._ast.*;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/**
 * Writes a Python AST in the form of CPython's {@code ast} module, see
 * {@code src/test/python/ast_dumps.py}, so that the shape of both trees can be compared. The round
 * trip of the pretty printer cannot find a wrong tree, because it only reads its own output.
 * <p>
 * A node without a counterpart is written as {@code ?ClassName}, so it is never equal.
 */
public class PythonAstDump {
  
  protected static final String NONE = "-";
  
  /** One line per top-level statement. */
  public List<String> dump(ASTPythonScript script) {
    return statements(script.getStatementList());
  }
  
  // ---- helpers ----
  
  protected String node(String name, String... fields) {
    return name + "(" + String.join(", ", fields) + ")";
  }
  
  protected String list(List<String> elements) {
    return "[" + String.join(", ", elements) + "]";
  }
  
  protected <T> String list(List<T> elements, Function<T, String> dump) {
    return list(elements.stream().map(dump).toList());
  }
  
  protected String unknown(ASTNode node) {
    return "?" + node.getClass().getSimpleName().substring("AST".length());
  }
  
  protected String name(String name) {
    return switch (name) {
      case "None", "True", "False" -> name;
      default -> node("Name", name);
    };
  }
  
  protected String qualifiedName(ASTPyQualifiedName qualified) {
    String result = null;
    for (String part : qualified.getNameList()) {
      result = result == null ? name(part) : node("Attribute", result, part);
    }
    return result;
  }
  
  /** Several expressions without parentheses: a tuple, unless it is one without a comma. */
  protected String tupleOrSingle(List<String> elements, boolean trailingComma) {
    boolean single = elements.size() == 1 && !trailingComma;
    return single ? elements.getFirst() : node("Tuple", list(elements));
  }
  
  protected String expressions(List<ASTExpression> expressions, boolean trailingComma) {
    return tupleOrSingle(expressions.stream().map(this::expression).toList(), trailingComma);
  }
  
  protected String optionalExpressions(List<ASTExpression> expressions, boolean trailingComma) {
    return expressions.isEmpty() ? NONE : expressions(expressions, trailingComma);
  }
  
  // ---- statements ----
  
  protected List<String> statements(List<? extends ASTNode> statements) {
    return statements.stream().filter(s -> !(s instanceof ASTEmptyStatement)).map(this::statement)
        .toList();
  }
  
  protected String block(ASTStatementBlock block) {
    if (block.isPresentStatementBlockBody()) {
      return list(statements(block.getStatementBlockBody().getStatementList()));
    }
    return list(statements(List.of(block.getStatement())));
  }
  
  protected String statement(ASTNode statement) {
    return switch (statement) {
      case ASTPassStatement s -> "Pass";
      case ASTBreakStatement s -> "Break";
      case ASTContinueStatement s -> "Continue";
      case ASTExpressionStatement s -> expressionStatement(s);
      case ASTLiteralStatement s -> node("Expr", literal(s.getLiteral()));
      case ASTClassCommentStatement s -> node("Expr", literal(s.getMultiLineStringLiteral()));
      case ASTLocalVariableDeclarationStatement s -> declaration(s.getVariableDeclaration());
      case ASTClassAttributes s -> declaration(s.getVariableDeclaration());
      case ASTMultiVariableDeclaration s -> {
        String targets = names(s.getNameList(), s.isPresentNamesTrailingComma());
        String value = expressions(s.getExpressionList(), s.isPresentTrailingComma());
        yield node("Assign", list(List.of(targets)), value);
      }
      case ASTParenMultiVariableDeclaration s -> {
        String targets = names(s.getNameList(), s.isPresentNamesTrailingComma());
        String value = expressions(s.getExpressionList(), s.isPresentTrailingComma());
        yield node("Assign", list(List.of(targets)), value);
      }
      case ASTTypeDeclarationStatement s -> {
        String target = expression(s.getExpression());
        yield node("AnnAssign", target, annotation(s.getTypeAnnotation()), NONE, simple(s
            .getExpression()));
      }
      case ASTTypeRuleStatement s -> {
        String parameters = typeParameters(s.isPresentGenericsAnnotation(), s
            .isPresentGenericsAnnotation() ? s.getGenericsAnnotation() : null);
        yield node("TypeAlias", name(s.getName()), parameters, expression(s.getExpression()));
      }
      case ASTReturnStatement s -> node("Return", optionalExpressions(s.getExpressionList(), s
          .isPresentTrailingComma()));
      case ASTYieldStatement s -> {
        String value = optionalExpressions(s.getExpressionList(), s.isPresentTrailingComma());
        yield node("Expr", node("Yield", value));
      }
      case ASTYieldFromStatement s -> {
        String value = expression(s.getExpression());
        yield node("Expr", node("YieldFrom", value));
      }
      case ASTRaiseStatement s -> {
        String exception = s.isPresentExpression() ? expression(s.getExpression()) : NONE;
        yield node("Raise", exception, s.isPresentName() ? name(s.getName()) : NONE);
      }
      case ASTDeleteStatement s -> node("Delete", list(s.getExpressionList(), this::expression));
      case ASTAssertStatement s -> {
        String message = s.isPresentErrorMessage() ? expression(s.getErrorMessage()) : NONE;
        yield node("Assert", expression(s.getCondition()), message);
      }
      case ASTGlobalVariableDeclaration s -> node("Global", list(s.getNamesList()));
      case ASTNonLocalVariableDeclaration s -> node("Nonlocal", list(s.getNamesList()));
      case ASTImportStatement s -> importStatement(s);
      case ASTIfStatement s -> ifStatement(s, 0);
      case ASTWhileStatement s -> {
        String orElse = s.isPresentElseStatementPart() ? elseBlock(s.getElseStatementPart()) : "[]";
        yield node("While", expression(s.getCondition()), block(s.getStatementBlock()), orElse);
      }
      case ASTForStatement s -> {
        String orElse = s.isPresentElseStatementPart() ? elseBlock(s.getElseStatementPart()) : "[]";
        String iterable = expression(s.getForControl().getForIterable().getExpression());
        yield node(s.isPresentAsync() ? "AsyncFor" : "For", target(s.getForControl().getForList()),
            iterable, block(s.getStatementBlock()), orElse);
      }
      case ASTWithStatement s -> {
        String items = list(s.getWithStatementContentsList(), this::withItem);
        yield node(s.isPresentAsync() ? "AsyncWith" : "With", items, block(s.getStatementBlock()));
      }
      case ASTTryExceptStatement s -> tryStatement(s);
      case ASTSimpleFunctionDeclaration s -> {
        String returns = s.isPresentReturnType() ? annotation(s.getReturnType()) : NONE;
        String typeParameters = typeParameters(s.isPresentGenericsAnnotation(), s
            .isPresentGenericsAnnotation() ? s.getGenericsAnnotation() : null);
        String parameters = parameters(s.getFunctionParameters().getFunctionParameterList());
        yield node(s.isPresentAsync() ? "AsyncFunctionDef" : "FunctionDef", s.getName(), parameters,
            block(s.getStatementBlock()), decorators(s.getPyDecoratorList()), returns,
            typeParameters);
      }
      case ASTClassFunctionDeclaration s -> {
        String returns = s.isPresentReturnType() ? annotation(s.getReturnType()) : NONE;
        String typeParameters = typeParameters(s.isPresentGenericsAnnotation(), s
            .isPresentGenericsAnnotation() ? s.getGenericsAnnotation() : null);
        String parameters = parameters(s.getClassFunctionParameters().getFunctionParameterList());
        yield node(s.isPresentAsync() ? "AsyncFunctionDef" : "FunctionDef", s.getName(), parameters,
            block(s.getStatementBlock()), decorators(s.getPyDecoratorList()), returns,
            typeParameters);
      }
      case ASTClassDeclaration s -> classDeclaration(s);
      default -> unknown(statement);
    };
  }
  
  protected String names(List<String> names, boolean trailingComma) {
    return tupleOrSingle(names.stream().map(this::name).toList(), trailingComma);
  }
  
  protected String elseBlock(ASTElseStatementPart part) {
    return block(part.getStatementBlock());
  }
  
  protected String withItem(ASTWithStatementContents item) {
    return node("withitem", expression(item.getExpression()), item.isPresentTarget() ? name(item
        .getTarget()) : NONE);
  }
  
  protected String decorators(List<ASTPyDecorator> decorators) {
    return list(decorators, d -> expression(d.getExpression()));
  }
  
  /** 1 if the target of an annotation is a name without parentheses. */
  protected String simple(ASTExpression target) {
    return target instanceof ASTNameExpression ? "1" : "0";
  }
  
  protected String expressionStatement(ASTExpressionStatement statement) {
    List<ASTExpression> expressions = statement.getExpressionList();
    if (expressions.size() == 1) {
      if (expressions.getFirst() instanceof ASTAssignmentExpression assignment) {
        return assignment(new ArrayList<>(), assignment);
      }
      if (expressions.getFirst() instanceof ASTAnnotatedAssignmentExpression a) {
        String value = tupleOrSingle(List.of(expression(a.getRight())), a.isTrailingComma());
        return node("AnnAssign", expression(a.getLeft()), annotation(a.getAnnotated()), value,
            simple(a.getLeft()));
      }
    }
    return node("Expr", expressions(expressions, false));
  }
  
  protected String declaration(ASTVariableDeclaration declaration) {
    String name = name(declaration.getName());
    ASTExpression value = null;
    if (declaration.isPresentVariableInit()) {
      value = init(declaration.getVariableInit());
    }
    if (declaration.isPresentTypeAnnotation()) {
      return node("AnnAssign", name, annotation(declaration.getTypeAnnotation()), value == null
          ? NONE : expression(value), "1");
    }
    if (value instanceof ASTAssignmentExpression assignment) {
      return assignment(new ArrayList<>(List.of(name)), assignment);
    }
    return node("Assign", list(List.of(name)), expression(value));
  }
  
  /** a = b = c is one assignment with two targets. */
  protected String assignment(List<String> targets, ASTAssignmentExpression assignment) {
    ASTExpression right = assignment.getRight();
    if (assignment.getOperator() != ASTConstantsPythonBasis.EQUALS) {
      if (!targets.isEmpty()) {
        return unknown(assignment);
      }
      String value = tupleOrSingle(List.of(expression(right)), assignment.isTrailingComma());
      return node("AugAssign", expression(assignment.getLeft()), augmentedOperator(assignment
          .getOperator()), value);
    }
    targets.add(expression(assignment.getLeft()));
    if (right instanceof ASTAssignmentExpression next) {
      return assignment(targets, next);
    }
    String value = tupleOrSingle(List.of(expression(right)), assignment.isTrailingComma());
    return node("Assign", list(targets), value);
  }
  
  protected String augmentedOperator(int operator) {
    return switch (operator) {
      case ASTConstantsPythonBasis.PLUSEQUALS -> "Add";
      case ASTConstantsPythonBasis.MINUSEQUALS -> "Sub";
      case ASTConstantsPythonBasis.STAREQUALS -> "Mult";
      case ASTConstantsPythonBasis.ATEQUALS -> "MatMult";
      case ASTConstantsPythonBasis.SLASHEQUALS -> "Div";
      case ASTConstantsPythonBasis.SLASHSLASHEQUALS -> "FloorDiv";
      case ASTConstantsPythonBasis.PERCENTEQUALS -> "Mod";
      case ASTConstantsPythonBasis.STARSTAREQUALS -> "Pow";
      case ASTConstantsPythonBasis.LTLTEQUALS -> "LShift";
      case ASTConstantsPythonBasis.GTGTEQUALS -> "RShift";
      case ASTConstantsPythonBasis.AND_EQUALS -> "BitAnd";
      case ASTConstantsPythonBasis.PIPEEQUALS -> "BitOr";
      case ASTConstantsPythonBasis.ROOFEQUALS -> "BitXor";
      default -> "?Operator";
    };
  }
  
  protected String importStatement(ASTImportStatement s) {
    ASTModuleList modules = s.getModuleList();
    String names = modules.isPresentStar() ? "[alias(*, -)]" : list(modules
        .getModuleWithOptionalAliasList(), m -> node("alias", m.getName().joined(), m
            .isPresentAlias() ? m.getAlias() : NONE));
    if (s.isPresentModule() || !s.isEmptyLeadingDots()) {
      String module = s.isPresentModule() ? s.getModule().joined() : NONE;
      return node("ImportFrom", module, names, String.valueOf(s.sizeLeadingDots()));
    }
    return node("Import", names);
  }
  
  /** An elif is an if statement in the else part, as in CPython. */
  protected String ifStatement(ASTIfStatement s, int branch) {
    ASTExpression condition = branch == 0 ? s.getCondition() : s.getElifConditionList().get(branch
        - 1);
    ASTStatementBlock body = branch == 0 ? s.getThenStatement() : s.getElifStatementList().get(
        branch - 1);
    String orElse = "[]";
    if (branch < s.getElifConditionList().size()) {
      orElse = list(List.of(ifStatement(s, branch + 1)));
    }
    else if (s.isPresentElseStatementPart()) {
      orElse = elseBlock(s.getElseStatementPart());
    }
    return node("If", expression(condition), block(body), orElse);
  }
  
  protected String tryStatement(ASTTryExceptStatement s) {
    boolean star = s.getExceptStatementList().stream().filter(
        ASTExceptStatement::isPresentExceptPattern).map(ASTExceptStatement::getExceptPattern)
        .anyMatch(p -> p instanceof ASTStarredExpressionListing
            || p instanceof ASTStarredParenthesisedExpressionListing);
    String handlers = list(s.getExceptStatementList(), this::exceptHandler);
    String orElse = s.isPresentElseStatementPart() ? elseBlock(s.getElseStatementPart()) : "[]";
    String finalBody = s.isPresentFinallyStatement() ? block(s.getFinallyStatement()
        .getFinallyStatement()) : "[]";
    return node(star ? "TryStar" : "Try", block(s.getTryStatement()), handlers, orElse, finalBody);
  }
  
  protected String exceptHandler(ASTExceptStatement s) {
    String type = NONE;
    String alias = NONE;
    if (s.isPresentExceptPattern()) {
      switch (s.getExceptPattern()) {
        case ASTAliasedSingleExpressionPattern p -> {
          type = expression(p.getExpression());
          alias = p.isPresentAlias() ? p.getAlias().getName() : NONE;
        }
        case ASTParenthesisedExpressionListing p -> {
          type = expressions(p.getExpressionList(), false);
          alias = p.isPresentAlias() ? p.getAlias().getName() : NONE;
        }
        case ASTStarredExpressionListing p -> {
          type = expressions(p.getExpressionList(), false);
          alias = p.isPresentAlias() ? p.getAlias().getName() : NONE;
        }
        case ASTStarredParenthesisedExpressionListing p -> {
          type = expressions(p.getExpressionList(), false);
          alias = p.isPresentAlias() ? p.getAlias().getName() : NONE;
        }
        case ASTExpressionListing p -> type = expressions(p.getExpressionList(), false);
        default -> type = unknown(s.getExceptPattern());
      }
    }
    return node("ExceptHandler", type, alias, block(s.getStatementBlock()));
  }
  
  protected String classDeclaration(ASTClassDeclaration s) {
    // the bases and their annotations ("Base[int]") are two lists, so it is not known which
    // annotation belongs to which base
    if (!s.getTypeAnnotationList().isEmpty()) {
      return unknown(s);
    }
    ASTClassStatementBlock block = s.getClassStatementBlock();
    List<ASTClassStatement> body;
    if (block.isPresentClassStatementBlockBody()) {
      body = block.getClassStatementBlockBody().getClassStatementList();
    }
    else {
      body = List.of(block.getClassStatement());
    }
    String bases = list(s.getSuperClassesList(), this::qualifiedName);
    String keywords = list(s.getArgumentsList(), this::keyword);
    String typeParameters = typeParameters(s.isPresentGenericsAnnotation(), s
        .isPresentGenericsAnnotation() ? s.getGenericsAnnotation() : null);
    return node("ClassDef", s.getName(), bases, keywords, list(statements(body)), decorators(s
        .getPyDecoratorList()), typeParameters);
  }
  
  // ---- parameters, targets, annotations ----
  
  protected String parameters(List<ASTFunctionParameter> parameters) {
    List<String> positionalOnly = new ArrayList<>();
    List<String> positional = new ArrayList<>();
    List<String> keywordOnly = new ArrayList<>();
    List<String> keywordDefaults = new ArrayList<>();
    List<String> defaults = new ArrayList<>();
    String varArg = NONE;
    String kwArg = NONE;
    boolean afterStar = false;
    for (ASTFunctionParameter parameter : parameters) {
      switch (parameter) {
        case ASTSimpleFunctionParameter p -> {
          String dumped = parameter(p.getName(), p.isPresentTypeAnnotation() ? p.getTypeAnnotation()
              : null);
          (afterStar ? keywordOnly : positional).add(dumped);
          if (afterStar) {
            keywordDefaults.add(NONE);
          }
        }
        case ASTOptionalFunctionParameter p -> {
          String dumped = parameter(p.getName(), p.isPresentTypeAnnotation() ? p.getTypeAnnotation()
              : null);
          (afterStar ? keywordOnly : positional).add(dumped);
          (afterStar ? keywordDefaults : defaults).add(expression(p.getExpression()));
        }
        case ASTVarArgFunctionParameter p -> {
          varArg = parameter(p.getName(), p.isPresentTypeAnnotation() ? p.getTypeAnnotation()
              : null);
          afterStar = true;
        }
        case ASTKWArgFunctionParameter p -> kwArg = parameter(p.getName(), p
            .isPresentTypeAnnotation() ? p.getTypeAnnotation() : null);
        case ASTStarFunctionParameter p -> afterStar = true;
        case ASTSlashFunctionParameter p -> {
          positionalOnly.addAll(positional);
          positional.clear();
        }
        default -> positional.add(unknown(parameter));
      }
    }
    return node("arguments", list(positionalOnly), list(positional), varArg, list(keywordOnly),
        list(keywordDefaults), kwArg, list(defaults));
  }
  
  protected String parameter(String name, ASTTypeAnnotation annotation) {
    return node("arg", name, annotation == null ? NONE : annotation(annotation));
  }
  
  protected String target(ASTForList targets) {
    List<String> elements = targets.getForDecompositionList().stream().map(this::target).toList();
    return tupleOrSingle(elements, targets.isPresentTrailingComma());
  }
  
  protected String target(ASTForDecomposition target) {
    return switch (target) {
      case ASTForVariable t -> name(t.getName());
      case ASTForPyQualifiedName t -> qualifiedName(t.getPyQualifiedName());
      case ASTForStarredVariable t -> node("Starred", target(t.getForDecomposition()));
      case ASTForDecompositionParenthesis t -> t.isPresentForList() ? target(t.getForList())
          : "Tuple([])";
      case ASTForDecompositionBrackets t -> node("List", t.isPresentForList() ? list(t.getForList()
          .getForDecompositionList(), this::target) : "[]");
      default -> unknown(target);
    };
  }
  
  protected String annotation(ASTTypeAnnotation annotation) {
    return switch (annotation) {
      case ASTQualifiedTypeAnnotation a -> qualifiedName(a.getType());
      case ASTStringTypeAnnotation a -> literal(a.getStringLiteralPython());
      case ASTEllipsisTypeAnnotation a -> "Ellipsis";
      case ASTStarredTypeAnnotation a -> node("Starred", annotation(a.getTypeAnnotation()));
      case ASTAlternativeTypeAnnotation a -> node("BinOp", annotation(a.getLhs()), "BitOr",
          annotation(a.getRhs()));
      case ASTTupleTypeAnnotation a -> {
        List<String> elements = a.getTypeAnnotationList().stream().map(this::annotation).toList();
        yield tupleOrSingle(elements, a.isPresentTrailingComma());
      }
      case ASTCommaTypeAnnotation a -> node("Tuple", list(commaAnnotations(a)));
      case ASTListTypeAnnotation a -> node("List", a.isPresentTypeAnnotation() ? list(
          commaAnnotations(a.getTypeAnnotation())) : "[]");
      case ASTCallTypeAnnotation a -> call(annotation(a.getTypeAnnotation()), a.getArguments());
      case ASTParameterizedGenericTypeAnnotation a -> {
        String index = expressions(a.getExpressionList(), a.isPresentTrailingComma());
        yield node("Subscript", annotation(a.getTypeAnnotation()), index);
      }
      case ASTGenericTypeAnnotation a -> {
        ASTGenericsAnnotation generics = a.getGenericsAnnotation();
        if (!generics.isPresentGenerics()) {
          yield unknown(a);
        }
        List<String> elements = generics.getGenerics().getGenericList().stream().map(g -> g
            .isPresentTypeAnnotation() ? unknown(g) : annotation(g.getType())).toList();
        yield node("Subscript", annotation(a.getTypeAnnotation()), tupleOrSingle(elements, generics
            .isPresentTrailingComma()));
      }
      default -> unknown(annotation);
    };
  }
  
  protected List<String> commaAnnotations(ASTTypeAnnotation annotation) {
    List<String> result = new ArrayList<>();
    ASTTypeAnnotation rest = annotation;
    while (rest instanceof ASTCommaTypeAnnotation comma) {
      result.add(annotation(comma.getLhs()));
      rest = comma.getRhs();
    }
    result.add(annotation(rest));
    return result;
  }
  
  protected String typeParameters(boolean present, ASTGenericsAnnotation generics) {
    if (!present || !generics.isPresentGenerics()) {
      return "[]";
    }
    return list(generics.getGenerics().getGenericList(), this::typeParameter);
  }
  
  protected String typeParameter(ASTGeneric generic) {
    if (generic.getType() instanceof ASTQualifiedTypeAnnotation type) {
      String bound = generic.isPresentTypeAnnotation() ? annotation(generic.getTypeAnnotation())
          : NONE;
      return node("TypeVar", type.getType().joined(), bound, NONE);
    }
    if (generic.getType() instanceof ASTStarredTypeAnnotation starred) {
      if (starred.getTypeAnnotation() instanceof ASTQualifiedTypeAnnotation type) {
        return node("TypeVarTuple", type.getType().joined(), NONE);
      }
      // "**P" is read as two stars
      if (starred.getTypeAnnotation() instanceof ASTStarredTypeAnnotation inner && inner
          .getTypeAnnotation() instanceof ASTQualifiedTypeAnnotation type) {
        return node("ParamSpec", type.getType().joined(), NONE);
      }
    }
    return unknown(generic);
  }
  
  // ---- expressions ----
  
  protected ASTExpression init(ASTVariableInit init) {
    return ((ASTSimpleInit) init).getExpression();
  }
  
  protected String binary(String operator, ASTInfixExpression e) {
    return node("BinOp", expression(e.getLeft()), operator, expression(e.getRight()));
  }
  
  protected String unary(String operator, ASTExpression operand) {
    return node("UnaryOp", operator, expression(operand));
  }
  
  protected String expression(ASTExpression expression) {
    if (comparisonOperator(expression) != null) {
      return comparison(expression);
    }
    if (binaryOperator(expression) != null) {
      return binary(binaryOperator(expression), (ASTInfixExpression) expression);
    }
    return switch (expression) {
      case ASTNameExpression e -> name(e.getName());
      case ASTLiteralExpression e -> literal(e.getLiteral());
      case ASTBracketExpression e -> expression(e.getExpression());
      case ASTFieldAccessExpression e -> node("Attribute", expression(e.getExpression()), e
          .getName());
      case ASTCallExpression e -> call(expression(e.getExpression()), e.getArguments());
      case ASTArrayAccessExpression e -> node("Subscript", expression(e.getExpression()),
          expression(e.getIndexExpression()));
      case ASTIndexExpression e -> {
        List<String> indices = e.getIndexExpressionInnerList().stream().map(this::index).toList();
        yield node("Subscript", expression(e.getExpression()), tupleOrSingle(indices, e
            .isPresentTuple()));
      }
      case ASTMinusPrefixExpression e -> unary("USub", e.getExpression());
      case ASTPlusPrefixExpression e -> unary("UAdd", e.getExpression());
      case ASTDecPrefixExpression e -> node("UnaryOp", "USub", unary("USub", e.getExpression()));
      case ASTIncPrefixExpression e -> node("UnaryOp", "UAdd", unary("UAdd", e.getExpression()));
      case ASTBooleanNotExpression e -> unary("Invert", e.getExpression());
      case ASTBitwiseOnesComplimentExpression e -> unary("Invert", e.getExpression());
      case ASTNotExpression e -> unary("Not", e.getExpression());
      case ASTAndExpression e -> node("BoolOp", "And", list(operands(e)));
      case ASTOrExpression e -> node("BoolOp", "Or", list(operands(e)));
      case ASTTernaryOperatorExpression e -> conditional(e);
      case ASTLambdaExpression e -> node("Lambda", parameters(e.getFunctionParameters()
          .getFunctionParameterList()), expression(e.getExpression()));
      case ASTPyAssignmentExpression e -> node("NamedExpr", name(e.getVariable()), expression(e
          .getRight()));
      case ASTAwaitExpression e -> node("Await", expression(e.getExpression()));
      case ASTSpreadListExpression e -> node("Starred", expression(e.getExpression()));
      case ASTGeneratorExpression e -> node("GeneratorExp", comprehension(e));
      default -> unknown(expression);
    };
  }
  
  protected String binaryOperator(ASTExpression expression) {
    return switch (expression) {
      case ASTPlusExpression e -> "Add";
      case ASTMinusExpression e -> "Sub";
      case ASTMultExpression e -> "Mult";
      case ASTDivideExpression e -> "Div";
      case ASTModuloExpression e -> "Mod";
      case ASTIntegerDivisionExpression e -> "FloorDiv";
      case ASTMatrixMultiplicationExpression e -> "MatMult";
      case ASTIntegerPowExpression e -> "Pow";
      case ASTBitwiseAndExpression e -> "BitAnd";
      case ASTBitwiseOrExpression e -> "BitOr";
      case ASTBitwiseXOrExpression e -> "BitXor";
      case ASTBitwiseLeftShiftExpression e -> "LShift";
      case ASTBitwiseRightShiftExpression e -> "RShift";
      default -> null;
    };
  }
  
  protected String comparisonOperator(ASTExpression expression) {
    return switch (expression) {
      case ASTEqualsExpression e -> "Eq";
      case ASTNotEqualsExpression e -> "NotEq";
      case ASTLessThanExpression e -> "Lt";
      case ASTLessEqualExpression e -> "LtE";
      case ASTGreaterThanExpression e -> "Gt";
      case ASTGreaterEqualExpression e -> "GtE";
      case ASTIsExpression e -> "Is";
      case ASTInExpression e -> "In";
      case ASTNotInExpression e -> "NotIn";
      default -> null;
    };
  }
  
  /** a < b < c is one node with two operators. */
  protected String comparison(ASTExpression expression) {
    List<String> operators = new ArrayList<>();
    List<String> comparators = new ArrayList<>();
    ASTExpression left = expression;
    while (comparisonOperator(left) != null) {
      operators.add(comparisonOperator(left));
      comparators.add(expression(((ASTInfixExpression) left).getRight()));
      left = ((ASTInfixExpression) left).getLeft();
    }
    Collections.reverse(operators);
    Collections.reverse(comparators);
    return node("Compare", expression(left), list(operators), list(comparators));
  }
  
  /** a and b and c is one node with three operands. */
  protected List<String> operands(ASTInfixExpression expression) {
    ASTExpression left = expression.getLeft();
    List<String> result = new ArrayList<>();
    if (left.getClass() == expression.getClass()) {
      result.addAll(operands((ASTInfixExpression) left));
    }
    else {
      result.add(expression(left));
    }
    result.add(expression(expression.getRight()));
    return result;
  }
  
  /** a if b else c if d else e: every further part belongs to the last else. */
  protected String conditional(ASTTernaryOperatorExpression e) {
    List<ASTExpression> conditions = e.getConditionList();
    List<ASTExpression> orElse = e.getElseExpressionList();
    String result = expression(orElse.getLast());
    for (int i = conditions.size() - 1; i >= 0; i--) {
      ASTExpression then = i == 0 ? e.getThenExpression() : orElse.get(i - 1);
      result = node("IfExp", expression(conditions.get(i)), expression(then), result);
    }
    return result;
  }
  
  protected String index(ASTIndexExpressionInner index) {
    return switch (index) {
      case ASTSimpleIndex i -> expression(i.getExpression());
      case ASTProperSlice s -> {
        String lower = s.isPresentLower() ? expression(s.getLower()) : NONE;
        String upper = s.isPresentUpper() ? expression(s.getUpper()) : NONE;
        yield node("Slice", lower, upper, s.isPresentStride() ? expression(s.getStride()) : NONE);
      }
      default -> unknown(index);
    };
  }
  
  protected String keyword(ASTNamedArgument argument) {
    return node("keyword", argument.getParamName(), expression(argument.getExpression()));
  }
  
  protected String call(String function, ASTNode arguments) {
    List<String> positional = new ArrayList<>();
    List<String> keywords = new ArrayList<>();
    for (ASTArgument argument : ((ASTArguments) arguments).getArgumentList()) {
      if (argument instanceof ASTNamedArgument named) {
        keywords.add(keyword(named));
      }
      else {
        ASTExpression value = ((ASTNormalArgument) argument).getExpression();
        // name=value is read as an assignment
        if (value instanceof ASTAssignmentExpression keyword && keyword
            .getLeft() instanceof ASTNameExpression name && keyword.getOperator()
                == ASTConstantsPythonBasis.EQUALS) {
          keywords.add(node("keyword", name.getName(), expression(keyword.getRight())));
        }
        // "**k" is read as two stars
        else if (value instanceof ASTSpreadListExpression star && star
            .getExpression() instanceof ASTSpreadListExpression inner) {
          keywords.add(node("keyword", NONE, expression(inner.getExpression())));
        }
        else {
          positional.add(expression(value));
        }
      }
    }
    return node("Call", function, list(positional), list(keywords));
  }
  
  /** The element and the "for" part of a comprehension. */
  protected String comprehension(ASTGeneratorExpression e) {
    String target = target(e.getForControl().getForList());
    String iterable = expression(e.getForControl().getForIterable().getExpression());
    String conditions = list(e.getGeneratorFilterList(), f -> expression(f.getCondition()));
    String part = node("comprehension", target, iterable, conditions, "0");
    return expression(e.getExpression()) + ", " + list(List.of(part));
  }
  
  // ---- literals ----
  
  protected String literal(ASTLiteral literal) {
    return switch (literal) {
      case ASTNatLiteral l -> integer(l.getDigits(), 10);
      case ASTHexNumberLiteral l -> integer(l.getHexNumberToken().substring(2), 16);
      case ASTPyFloatLiteral l -> number("Float", l.getPyFloat());
      case ASTFloatWithExponentLiteral l -> number("Float", l.getFloatWithExponent());
      case ASTImaginaryNumberLiteral l -> number("Imaginary", imaginaryDigits(l));
      case ASTBooleanLiteral l -> l.getValue() ? "True" : "False";
      case ASTEllipsisLiteral l -> "Ellipsis";
      case ASTStringLiteral l -> "Str";
      case ASTMultiLineStringLiteral l -> string(l.isPresentStringModifier() ? l.getStringModifier()
          : null);
      case ASTMultiLineFStringLiteral l -> "FStr";
      case ASTStringLiteralPython l -> l.isPresentFsource() ? "FStr" : string(l
          .isPresentStringModifier() ? l.getStringModifier() : null);
      case ASTStringsLiteralPython l -> strings(l);
      case ASTTupleLiteral l -> node("Tuple", list(l.getVariableInitList(), i -> expression(init(
          i))));
      case ASTArrayLiteral l -> {
        List<ASTExpression> elements = l.getVariableInitList().stream().map(this::init).toList();
        yield listOrComprehension("List", "ListComp", elements);
      }
      case ASTSetLiteral l -> listOrComprehension("Set", "SetComp", l.getExpressionList());
      case ASTDictLiteral l -> dictionary(l);
      default -> unknown(literal);
    };
  }
  
  /** A comprehension is read as a list with one generator expression. */
  protected String listOrComprehension(String kind, String comprehensionKind,
      List<ASTExpression> elements) {
    if (elements.size() == 1 && elements.getFirst() instanceof ASTGeneratorExpression e) {
      return node(comprehensionKind, comprehension(e));
    }
    return node(kind, list(elements, this::expression));
  }
  
  protected String dictionary(ASTDictLiteral dictionary) {
    List<String> keys = new ArrayList<>();
    List<String> values = new ArrayList<>();
    for (ASTDictEntry entry : dictionary.getDictEntryList()) {
      if (entry.isPresentSpreadMappingExpression()) {
        keys.add(NONE);
        values.add(expression(entry.getSpreadMappingExpression().getExpression()));
      }
      else {
        String key = expression(init(entry.getKey()));
        // the "for" of a comprehension is read as a part of the value
        if (init(entry.getValue()) instanceof ASTGeneratorExpression e) {
          return node("DictComp", key, comprehension(e));
        }
        keys.add(key);
        values.add(expression(init(entry.getValue())));
      }
    }
    return node("Dict", list(keys), list(values));
  }
  
  protected String integer(String digits, int radix) {
    return node("Int", new BigInteger(digits.replace("_", ""), radix).toString(16));
  }
  
  protected String number(String kind, String digits) {
    double value = Double.parseDouble(digits.replace("_", ""));
    return node(kind, String.format("%016x", Double.doubleToLongBits(value)));
  }
  
  protected String imaginaryDigits(ASTImaginaryNumberLiteral l) {
    if (l.isPresentDigitsPart()) {
      return l.getDigitsPart();
    }
    if (l.isPresentDigits()) {
      return l.getDigits();
    }
    return l.isPresentPyFloat() ? l.getPyFloat() : l.getFloatWithExponent();
  }
  
  protected String string(ASTStringModifier modifier) {
    String prefix = modifier == null ? "" : modifier.getType().toLowerCase();
    if (prefix.contains("f")) {
      return "FStr";
    }
    if (prefix.contains("t")) {
      return "TStr";
    }
    return prefix.contains("b") ? "Bytes" : "Str";
  }
  
  /** Adjacent strings are one string, and an f-string if one of them is. */
  protected String strings(ASTStringsLiteralPython strings) {
    List<String> kinds = new ArrayList<>();
    strings.getStringLiteralPythonList().forEach(s -> kinds.add(literal(s)));
    strings.getStringLiteralList().forEach(s -> kinds.add(literal(s)));
    strings.getMultiLineStringLiteralList().forEach(s -> kinds.add(literal(s)));
    strings.getMultiLineFStringLiteralList().forEach(s -> kinds.add(literal(s)));
    strings.getFStringPythonList().forEach(s -> kinds.add("FStr"));
    return List.of("FStr", "TStr", "Bytes").stream().filter(kinds::contains).findFirst().orElse(
        "Str");
  }
  
}
