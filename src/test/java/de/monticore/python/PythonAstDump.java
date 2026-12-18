/* (c) https://github.com/MontiCore/monticore */
package de.monticore.python;

import de.monticore.ast.ASTNode;
import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTNameExpression;
import de.monticore.literals.mcliteralsbasis._ast.ASTLiteral;
import de.monticore.python._ast.*;
import de.monticore.pythonbasis._ast.*;
import de.monticore.python._symboltable.PythonScopesGenitor;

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
  
  /** CPython normalizes names with NFKC (ﬁ is fi). */
  protected String name(String name) {
    return node("Name", java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFKC));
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
    return list(statements(block.getStatementList()));
  }
  
  protected String statement(ASTNode statement) {
    return switch (statement) {
      case ASTPassStatement s -> "Pass";
      case ASTBreakStatement s -> "Break";
      case ASTContinueStatement s -> "Continue";
      case ASTExpressionStatement s -> expressionStatement(s);
      case ASTAssignmentStatement s -> node("Assign", list(s.getTargetList(), this::expressionList),
          value(s.getValue()));
      case ASTAugmentedAssignmentStatement s -> node("AugAssign", expression(s.getTarget()),
          augmentedOperator(s.getOperator()), value(s.getValue()));
      case ASTAnnotatedAssignmentStatement s -> node("AnnAssign", expression(s.getTarget()),
          expression(s.getAnnotation()), s.isPresentValue() ? value(s.getValue()) : NONE, simple(s
              .getTarget()));
      case ASTTypeRuleStatement s -> {
        String parameters = typeParameters(s.isPresentTypeParameters(), s.isPresentTypeParameters()
            ? s.getTypeParameters() : null);
        yield node("TypeAlias", name(s.getName()), parameters, expression(s.getExpression()));
      }
      case ASTReturnStatement s -> node("Return", optionalExpressions(s.getExpressionList(), s
          .isPresentTrailingComma()));
      case ASTRaiseStatement s -> {
        String exception = s.isPresentExpression() ? expression(s.getExpression()) : NONE;
        yield node("Raise", exception, s.isPresentCause() ? expression(s.getCause()) : NONE);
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
        String iterable = expressionList(s.getIterable());
        yield node(s.isPresentAsync() ? "AsyncFor" : "For", expressionList(s.getTarget()), iterable,
            block(s.getStatementBlock()), orElse);
      }
      case ASTWithStatement s -> {
        String items = list(s.getWithStatementContentsList(), this::withItem);
        yield node(s.isPresentAsync() ? "AsyncWith" : "With", items, block(s.getStatementBlock()));
      }
      case ASTTryExceptStatement s -> tryStatement(s);
      case ASTSimpleFunctionDeclaration s -> {
        String returns = s.isPresentReturnType() ? expression(s.getReturnType()) : NONE;
        String typeParameters = typeParameters(s.isPresentTypeParameters(), s
            .isPresentTypeParameters() ? s.getTypeParameters() : null);
        String parameters = parameters(s.getFunctionParameters().getFunctionParameterList());
        yield node(s.isPresentAsync() ? "AsyncFunctionDef" : "FunctionDef", s.getName(), parameters,
            block(s.getStatementBlock()), decorators(s.getPyDecoratorList()), returns,
            typeParameters);
      }
      case ASTClassDeclaration s -> classDeclaration(s);
      case ASTMatchStatement s -> node("Match", expressionList(s.getSubject()), list(s
          .getMatchBlock().getCaseStatementList(), this::matchCase));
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
    return node("withitem", expression(item.getExpression()), item.isPresentTarget() ? expression(
        item.getTarget()) : NONE);
  }
  
  protected String decorators(List<ASTPyDecorator> decorators) {
    return list(decorators, d -> expression(d.getExpression()));
  }
  
  /** 1 if the target of an annotation is a name without parentheses. */
  protected String simple(ASTExpression target) {
    return target instanceof ASTNameExpression ? "1" : "0";
  }
  
  protected String expressionStatement(ASTExpressionStatement statement) {
    return node("Expr", value(statement.getExpressionOrYield()));
  }
  
  /** The value of an assignment or statement: a tuple, one expression or a yield. */
  protected String value(ASTExpressionOrYield value) {
    return switch (value) {
      case ASTExpressionList l -> expressionList(l);
      case ASTYieldExpression y -> yieldExpression(y);
      default -> throw new IllegalArgumentException(value.getClass().getName());
    };
  }
  
  protected String yieldExpression(ASTYieldExpression y) {
    if (y.isYieldFrom()) {
      return node("YieldFrom", expression(y.getExpression()));
    }
    return node("Yield", y.isPresentExpressionList() ? expressionList(y.getExpressionList())
        : NONE);
  }
  
  protected String augmentedOperator(ASTAugmentedOperator operator) {
    return switch (operator) {
      case PLUSEQUALS -> "Add";
      case MINUSEQUALS -> "Sub";
      case STAREQUALS -> "Mult";
      case ATEQUALS -> "MatMult";
      case SLASHEQUALS -> "Div";
      case SLASHSLASHEQUALS -> "FloorDiv";
      case PERCENTEQUALS -> "Mod";
      case STARSTAREQUALS -> "Pow";
      case LTLTEQUALS -> "LShift";
      case GTGTEQUALS -> "RShift";
      case AND_EQUALS -> "BitAnd";
      case PIPEEQUALS -> "BitOr";
      case ROOFEQUALS -> "BitXor";
      default -> "?Operator";
    };
  }
  
  protected String importStatement(ASTImportStatement s) {
    ASTModuleList modules = s.getModuleList();
    String names = modules.isPresentStar() ? "[alias(*, -)]" : list(modules
        .getModuleWithOptionalAliasList(), m -> node("alias", m.getName().joined(), m
            .isPresentAlias() ? m.getAlias() : NONE));
    String lazy = s.isPresentLazy() ? "Lazy" : "";
    if (s.isPresentModule() || !s.isEmptyLeadingDots()) {
      String module = s.isPresentModule() ? s.getModule().joined() : NONE;
      return node(lazy + "ImportFrom", module, names, String.valueOf(s.sizeLeadingDots()));
    }
    return node(lazy + "Import", names);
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
        case ASTExpressionListing p -> type = expressions(p.getExpressionList(), p
            .isPresentTrailingComma());
        default -> type = unknown(s.getExceptPattern());
      }
    }
    return node("ExceptHandler", type, alias, block(s.getStatementBlock()));
  }
  
  protected String classDeclaration(ASTClassDeclaration s) {
    List<ASTStatement> body = PythonScopesGenitor.classBody(s.getClassStatementBlock());
    // the bases and keywords as in a call: Call(function, bases, keywords)
    List<String> bases = new ArrayList<>();
    List<String> keywords = new ArrayList<>();
    if (s.isPresentArguments()) {
      arguments(s.getArguments(), bases, keywords);
    }
    String typeParameters = typeParameters(s.isPresentTypeParameters(), s.isPresentTypeParameters()
        ? s.getTypeParameters() : null);
    return node("ClassDef", s.getName(), list(bases), list(keywords), list(statements(body)),
        decorators(s.getPyDecoratorList()), typeParameters);
  }
  
  // ---- patterns ----
  
  protected String matchCase(ASTCaseStatement c) {
    List<String> patterns = c.getPatternList().stream().map(this::pattern).toList();
    boolean single = patterns.size() == 1 && !c.isPresentTrailingComma();
    String pattern = single ? patterns.getFirst() : node("MatchSequence", list(patterns));
    String guard = c.isPresentCondition() ? expression(c.getCondition()) : NONE;
    return node("match_case", pattern, guard, block(c.getStatementBlock()));
  }
  
  protected String pattern(ASTPattern pattern) {
    return switch (pattern) {
      case ASTAsPattern p -> node("MatchAs", pattern(p.getPattern()), p.getTarget());
      case ASTOrPattern p -> node("MatchOr", list(alternatives(p)));
      case ASTSignedNumberPattern p -> node("MatchValue", signedNumber(p));
      case ASTStringPattern p -> node("MatchValue", literal(p.getStringsLiteralPython()));
      case ASTSingletonPattern p -> node("MatchSingleton", p.isPresentNoneLiteral() ? "None"
          : literal(p.getBooleanLiteral()));
      case ASTCapturePattern p -> node("MatchAs", NONE, p.getName().equals("_") ? NONE : p
          .getName());
      case ASTValuePattern p -> node("MatchValue", attributes(p.getNameList()));
      case ASTClassPattern p -> classPattern(p);
      case ASTStarPattern p -> node("MatchStar", p.getName().equals("_") ? NONE : p.getName());
      case ASTGroupPattern p -> pattern(p.getPattern());
      case ASTSequencePattern p -> node("MatchSequence", list(p.getPatternList(), this::pattern));
      case ASTMappingPattern p -> mappingPattern(p);
      default -> unknown(pattern);
    };
  }
  
  /** a | b | c is OrPattern(OrPattern(a, b), c), CPython has one MatchOr with three patterns. */
  protected List<String> alternatives(ASTPattern pattern) {
    if (pattern instanceof ASTOrPattern or) {
      List<String> result = new ArrayList<>(alternatives(or.getLeft()));
      result.addAll(alternatives(or.getRight()));
      return result;
    }
    return List.of(pattern(pattern));
  }
  
  protected String attributes(List<String> names) {
    String result = name(names.getFirst());
    for (String name : names.subList(1, names.size())) {
      result = node("Attribute", result, name);
    }
    return result;
  }
  
  protected String signedNumber(ASTSignedNumberPattern p) {
    String number = literal(p.getNumericLiteral());
    if (p.isNegative()) {
      number = node("UnaryOp", "USub", number);
    }
    if (!p.isPresentOperator()) {
      return number;
    }
    String operator = p.getOperator() == ASTAdditiveOperator.PLUS ? "Add" : "Sub";
    return node("BinOp", number, operator, literal(p.getImaginary()));
  }
  
  protected String classPattern(ASTClassPattern p) {
    List<String> positional = new ArrayList<>();
    List<String> keywordNames = new ArrayList<>();
    List<String> keywordPatterns = new ArrayList<>();
    for (ASTClassPatternArgument argument : p.getClassPatternArgumentList()) {
      switch (argument) {
        case ASTKeywordPatternArgument a -> {
          keywordNames.add(a.getName());
          keywordPatterns.add(pattern(a.getPattern()));
        }
        case ASTPositionalPatternArgument a -> positional.add(pattern(a.getPattern()));
        default -> positional.add(unknown(argument));
      }
    }
    return node("MatchClass", qualifiedName(p.getCls()), list(positional), list(keywordNames), list(
        keywordPatterns));
  }
  
  /** The keys are values in CPython: a literal or a dotted name. */
  protected String mappingPattern(ASTMappingPattern p) {
    List<String> keys = new ArrayList<>();
    List<String> values = new ArrayList<>();
    String rest = NONE;
    for (ASTMappingPatternEntry entry : p.getMappingPatternEntryList()) {
      switch (entry) {
        case ASTKeyPatternEntry e -> {
          keys.add(patternValue(e.getKey()));
          values.add(pattern(e.getValue()));
        }
        case ASTDoubleStarPatternEntry e -> rest = e.getName();
        default -> keys.add(unknown(entry));
      }
    }
    return node("MatchMapping", list(keys), list(values), rest);
  }
  
  protected String patternValue(ASTPattern key) {
    return switch (key) {
      case ASTSignedNumberPattern p -> signedNumber(p);
      case ASTStringPattern p -> literal(p.getStringsLiteralPython());
      case ASTSingletonPattern p -> p.isPresentNoneLiteral() ? "None" : literal(p
          .getBooleanLiteral());
      case ASTValuePattern p -> attributes(p.getNameList());
      default -> unknown(key);
    };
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
          String dumped = parameter(p.getName(), p.isPresentAnnotation() ? p.getAnnotation()
              : null);
          (afterStar ? keywordOnly : positional).add(dumped);
          if (afterStar) {
            keywordDefaults.add(NONE);
          }
        }
        case ASTOptionalFunctionParameter p -> {
          String dumped = parameter(p.getName(), p.isPresentAnnotation() ? p.getAnnotation()
              : null);
          (afterStar ? keywordOnly : positional).add(dumped);
          (afterStar ? keywordDefaults : defaults).add(expression(p.getExpression()));
        }
        case ASTVarArgFunctionParameter p -> {
          varArg = parameter(p.getName(), p.isPresentAnnotation() ? p.getAnnotation() : null);
          afterStar = true;
        }
        case ASTKWArgFunctionParameter p -> kwArg = parameter(p.getName(), p.isPresentAnnotation()
            ? p.getAnnotation() : null);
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
  
  protected String parameter(String name, ASTExpression annotation) {
    return node("arg", name, annotation == null ? NONE : expression(annotation));
  }
  
  protected String expressionList(ASTExpressionList expressions) {
    return expressions(expressions.getExpressionList(), expressions.isPresentTrailingComma());
  }
  
  protected String typeParameters(boolean present, ASTTypeParameters parameters) {
    return present ? list(parameters.getTypeParameterList(), this::typeParameter) : "[]";
  }
  
  protected String typeParameter(ASTTypeParameter parameter) {
    return switch (parameter) {
      case ASTTypeVariable p -> node("TypeVar", p.getName(), p.isPresentBound() ? expression(p
          .getBound()) : NONE, p.isPresentDefaultValue() ? expression(p.getDefaultValue()) : NONE);
      case ASTTypeVariableTuple p -> node("TypeVarTuple", p.getName(), p.isPresentDefaultValue()
          ? expression(p.getDefaultValue()) : NONE);
      case ASTParameterSpecification p -> node("ParamSpec", p.getName(), p.isPresentDefaultValue()
          ? expression(p.getDefaultValue()) : NONE);
      default -> unknown(parameter);
    };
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
    if (binaryOperator(expression) != null) {
      return binary(binaryOperator(expression), (ASTInfixExpression) expression);
    }
    return switch (expression) {
      case ASTNameExpression e -> name(e.getName());
      case ASTLiteralExpression e -> literal(e.getLiteral());
      case ASTBracketExpression e -> expression(e.getExpression());
      case ASTYieldGroupExpression e -> yieldExpression(e.getYieldExpression());
      case ASTFieldAccessExpression e -> node("Attribute", expression(e.getExpression()), e
          .getName());
      case ASTCallExpression e -> call(expression(e.getExpression()), e.getArguments());
      case ASTIndexExpression e -> {
        List<String> indices = e.getIndexExpressionInnerList().stream().map(this::index).toList();
        // a[*b] is a[(*b,)] in CPython: a starred index is always a tuple
        boolean starred = e.getIndexExpressionInnerList().stream().anyMatch(
            i -> i instanceof ASTSimpleIndex s && s
                .getExpression() instanceof ASTSpreadListExpression);
        yield node("Subscript", expression(e.getExpression()), tupleOrSingle(indices, e
            .isPresentTuple() || starred));
      }
      case ASTUnaryExpression e -> {
        String operator = switch (e.getOperator()) {
          case MINUS -> "USub";
          case PLUS -> "UAdd";
          case TILDE -> "Invert";
        };
        yield unary(operator, e.getExpression());
      }
      case ASTComparisonExpression e -> comparison(e);
      case ASTNotExpression e -> unary("Not", e.getExpression());
      case ASTAndExpression e -> node("BoolOp", "And", list(operands(e)));
      case ASTOrExpression e -> node("BoolOp", "Or", list(operands(e)));
      case ASTConditionalExpression e -> node("IfExp", expression(e.getCondition()), expression(e
          .getThenExpression()), expression(e.getElseExpression()));
      case ASTLambdaExpression e -> node("Lambda", parameters(e.getFunctionParameters()
          .getFunctionParameterList()), expression(e.getExpression()));
      case ASTPyAssignmentExpression e -> node("NamedExpr", name(e.getVariable()), expression(e
          .getRight()));
      case ASTAwaitExpression e -> node("Await", expression(e.getExpression()));
      case ASTSpreadListExpression e -> node("Starred", expression(e.getExpression()));
      case ASTGeneratorExpression e -> node("GeneratorExp", expression(e.getExpression()),
          comprehension(e.getComprehensionForList()));
      case ASTListComprehensionExpression e -> node("ListComp", expression(e.getExpression()),
          comprehension(e.getComprehensionForList()));
      case ASTSetComprehensionExpression e -> node("SetComp", expression(e.getExpression()),
          comprehension(e.getComprehensionForList()));
      case ASTDictComprehensionExpression e -> {
        ASTDictEntry entry = e.getDictEntry();
        String generators = comprehension(e.getComprehensionForList());
        yield entry.isPresentSpreadMappingExpression() ? node("DictComp", expression(entry
            .getSpreadMappingExpression().getExpression()), NONE, generators) : node("DictComp",
                expression(init(entry.getKey())), expression(init(entry.getValue())), generators);
      }
      default -> unknown(expression);
    };
  }
  
  protected String binaryOperator(ASTExpression expression) {
    return switch (expression) {
      case ASTMultiplicativeExpression e -> switch (e.getOperator()) {
        case STAR -> "Mult";
        case AT -> "MatMult";
        case SLASH -> "Div";
        case SLASHSLASH -> "FloorDiv";
        case PERCENT -> "Mod";
      };
      case ASTAdditiveExpression e -> e.getOperator() == ASTAdditiveOperator.PLUS ? "Add" : "Sub";
      case ASTShiftExpression e -> e.getOperator() == ASTShiftOperator.LTLT ? "LShift" : "RShift";
      case ASTPowerExpression e -> "Pow";
      case ASTBitwiseAndExpression e -> "BitAnd";
      case ASTBitwiseOrExpression e -> "BitOr";
      case ASTBitwiseXOrExpression e -> "BitXor";
      default -> null;
    };
  }
  
  protected String comparisonOperator(ASTComparisonExpression e) {
    // the grammar also accepts "a not < b" and "a in not b"
    if (e.isNotIn() && e.getOperator() != ASTComparisonOperator.IN || e.isIsNot() && e.getOperator()
        != ASTComparisonOperator.IS) {
      return "?Operator";
    }
    return switch (e.getOperator()) {
      case EQUALSEQUALS -> "Eq";
      case EXCLAMATIONMARKEQUALS -> "NotEq";
      case LT -> "Lt";
      case LTEQUALS -> "LtE";
      case GT -> "Gt";
      case GTEQUALS -> "GtE";
      case IS -> e.isNegated() ? "IsNot" : "Is";
      case IN -> e.isNegated() ? "NotIn" : "In";
    };
  }
  
  /** a < b < c is one node with two operators. */
  protected String comparison(ASTComparisonExpression expression) {
    List<String> operators = new ArrayList<>();
    List<String> comparators = new ArrayList<>();
    ASTExpression left = expression;
    while (left instanceof ASTComparisonExpression comparison) {
      operators.add(comparisonOperator(comparison));
      comparators.add(expression(comparison.getRight()));
      left = comparison.getLeft();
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
    arguments((ASTArguments) arguments, positional, keywords);
    return node("Call", function, list(positional), list(keywords));
  }
  
  /** Adds the positional arguments and the keywords, as CPython splits them. */
  protected void arguments(ASTArguments arguments, List<String> positional, List<String> keywords) {
    for (ASTArgument argument : arguments.getArgumentList()) {
      switch (argument) {
        case ASTNamedArgument a -> keywords.add(keyword(a));
        case ASTSpreadMappingExpression a -> keywords.add(node("keyword", NONE, expression(a
            .getExpression())));
        case ASTGeneratorArgument a -> positional.add(node("GeneratorExp", expression(a
            .getExpression()), comprehension(a.getComprehensionForList())));
        case ASTNormalArgument a -> positional.add(expression(a.getExpression()));
        default -> positional.add(unknown(argument));
      }
    }
  }
  
  /** The "for" parts of a comprehension. */
  protected String comprehension(List<ASTComprehensionFor> parts) {
    return list(parts, part -> {
      String target = expressionList(part.getTarget());
      String iterable = expression(part.getIterable());
      String conditions = list(part.getGeneratorFilterList(), f -> expression(f.getCondition()));
      return node("comprehension", target, iterable, conditions, part.isAsync() ? "1" : "0");
    });
  }
  
  // ---- literals ----
  
  protected String literal(ASTLiteral literal) {
    return switch (literal) {
      case ASTIntegerLiteral l -> integer(l.getDigits(), 10);
      case ASTPrefixedIntegerLiteral l -> integer(l.getPrefixedInteger().substring(2), switch (l
          .getPrefixedInteger().charAt(1)) {
        case 'x', 'X' -> 16;
        case 'o', 'O' -> 8;
        default -> 2;
      });
      case ASTPyFloatLiteral l -> number("Float", l.getPyFloat());
      case ASTFloatWithExponentLiteral l -> number("Float", l.getFloatWithExponent());
      case ASTImaginaryNumberLiteral l -> number("Imaginary", imaginaryDigits(l));
      case ASTBooleanLiteral l -> l.getValue() ? "True" : "False";
      case ASTNoneLiteral l -> "None";
      case ASTEllipsisLiteral l -> "Ellipsis";
      case ASTMultiLineStringLiteral l -> string(l.isPresentStringModifier() ? l.getStringModifier()
          : null);
      case ASTStringLiteralPython l -> string(l.isPresentStringModifier() ? l.getStringModifier()
          : null);
      case ASTStringsLiteralPython l -> strings(l);
      case ASTTupleLiteral l -> node("Tuple", list(l.getVariableInitList(), i -> expression(init(
          i))));
      case ASTArrayLiteral l -> node("List", list(l.getVariableInitList(), i -> expression(init(
          i))));
      case ASTSetLiteral l -> node("Set", list(l.getExpressionList(), this::expression));
      case ASTDictLiteral l -> dictionary(l);
      default -> unknown(literal);
    };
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
        keys.add(expression(init(entry.getKey())));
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
  
  /**
   * Adjacent strings are one string, and an f-string (t-string) if one of them is. Of an f-string
   * only the fields are compared, CPython merges adjacent texts.
   */
  protected String strings(ASTStringsLiteralPython strings) {
    List<String> kinds = new ArrayList<>();
    strings.getStringLiteralPythonList().forEach(s -> kinds.add(literal(s)));
    strings.getMultiLineStringLiteralList().forEach(s -> kinds.add(literal(s)));
    List<String> fields = new ArrayList<>();
    for (ASTFStringLiteral f : strings.getFStringLiteralList()) {
      boolean template = f.getStart().toLowerCase().replace("r", "").startsWith("t");
      kinds.add(template ? "TStr" : "FStr");
      fields.addAll(fields(f.getFStringPartList(), template));
    }
    if (kinds.contains("TStr")) {
      return node("TStr", list(fields));
    }
    if (kinds.contains("FStr")) {
      return node("FStr", list(fields));
    }
    return kinds.contains("Bytes") ? "Bytes" : "Str";
  }
  
  protected List<String> fields(List<ASTFStringPart> parts, boolean template) {
    List<String> result = new ArrayList<>();
    for (ASTFStringPart part : parts) {
      if (part instanceof ASTFStringField field) {
        result.add(field(field, template));
      }
    }
    return result;
  }
  
  /** {x!r:>10} is FormattedValue(x, 114, FStr([])), with the code point of the conversion. */
  protected String field(ASTFStringField field, boolean template) {
    String value = value(field.getExpressionOrYield());
    int conversion = -1;
    if (field.isPresentConversion()) {
      conversion = field.getConversion().charAt(0);
    }
    else if (field.isSelfDocumenting() && !field.isSpec()) {
      conversion = 'r'; // {x=} is repr(x), unless there is a format spec
    }
    String spec = field.isSpec() ? node("FStr", list(fields(field.getFStringPartList(), template)))
        : NONE;
    return node(template ? "Interpolation" : "FormattedValue", value, String.valueOf(conversion),
        spec);
  }
  
}
