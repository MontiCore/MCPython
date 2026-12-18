<!-- (c) https://github.com/MontiCore/monticore -->
<!-- This is a MontiCore alpha explanation, with plans to become MontiCore stable. -->

# Python
The Python language covers Python 3 up to version 3.15
(see `knownToBeUnsupported.md` for what is left).
The goal is to analyze existing Python (research) software
with an abstract syntax that is easy to analyze within the MontiCore toolchain.

The abstract syntax follows the one of CPython (`python.gram` and the `ast` module):
the same nodes, the same precedence and the same grouping,
e.g. `a, b = c` has a tuple of targets
and `if x: a; b` has both statements in its block.
The Gradle task `pythonAst` compares the AST of every sample with the one of CPython.

The grammar accepts more than Python where an exact grammar would be complicated
(the pattern over-approximating grammar):
targets are expressions, `not` may stand before every comparison operator,
the arguments and parameters may come in any order.
The default CoCos report what CPython rejects, see below.

## Whitespace sensitive parsing
Since python is a whitespace sensitive language, some special adaptions to the language frontend have to be made.
The lexer emits special tokens to control the increase and decrease of indent, as well as the end of statements.
Thus, the parser can be written identically to a c-style language, using these newly introduced tokens instead of curly brackets and semicolons.
The whole process is described in detail in "Building Whitespace-Sensitive Languages Using Whitespace-Insensitive Components".

## Example
Two simple method definitions and a method call in Python:

```python
def func1():
     v1 = func2(5)
     v2 = func2(v1)
     return func2(v2)/1

def func2(x):
     return x / 2

func1()
```

## Pretty printing
`PythonMill.prettyPrint(ast, true)` prints the markers of the preprocessor
(`⁏` for the end of a statement, `⦃` and `⦄` for a block),
which MCPython parses again.
`PythonLayout.toSource` turns this output into Python source.
The Gradle task `pythonAst` checks it with CPython:
the printed source of every sample compiles to the syntax tree of the sample.

Handwritten printers replace the generated one where it does not print valid Python,
each with the reason in its Javadoc
(`PythonPrettyPrinter`, `PythonBasisPrettyPrinter`):
the operators are enum productions,
f-strings keep their text as it is,
string prefixes touch the string (`b'x'`),
`1 .real` keeps its space,
and the import, arguments, list and tuple printers print only the tokens that were in the source.

### Default CoCos
`PythonTool.runDefaultCoCos` runs `PythonCoCos.createDefaultChecker()`.
Its CoCos report compile errors of CPython that the grammar accepts,
and none reports valid Python:
`pythonAst` runs them on all samples (`cocos-*.md`),
and the negative samples in `src/test/resources/python-negative` state the code they expect.

| Code | CoCo | Reports, e.g. |
|---|---|---|
| `0xB4C01` | `AssignmentTargetCoCo` | `f() = 1`, `a + b = 1`, `*a, *b = c`, `del f()` |
| `0xB4C02` | `ComparisonOperatorCoCo` | `a not < b`, `a == not b` |
| `0xB4C03` | `ArgumentsCoCo` | `f(a, x for x in y)`, `f(a=1, b)`, `f(a=1, a=2)` |
| `0xB4C04` | `ParametersCoCo` | `def f(a=1, b)`, `def f(a, a)`, `lambda x: int: x` |
| `0xB4C05` | `ExpressionListCoCo` | `x = *a`, `x := 1` |
| `0xB4C06` | `PatternCoCo` | `case {a: 1}:`, `case [*a, *b]:` |
| `0xB4C07` | `StringPrefixCoCo` | `q'x'` |
| `0xB4C08` | `StatementContextCoCo` | `return` outside a function, `break` outside a loop, `await` outside an async function, `lazy import` in a function |

A CoCo with check methods for nodes of `Python` and of `PythonBasis`
is added to the checker once for each of the two grammars:
the checker runs all check methods of the CoCo for that grammar,
so a second registration for the same grammar would report each error twice.

### Optional CoCos
Several further requirements were implemented in the form of CoCos.  
None of them is run by default: they also reject valid Python.  
They have to be added to a `PythonCoCoChecker` explicitly.

| CoCo | Valid Python that it reports |
|---|---|
| `CallExpressionAfterFunctionDeclarationCoco` | `def f(): return g()` before `def g(): ...` |
| `UseClassAfterClassDeclarationCoco` | `def f(): return A()` before `class A: ...` |
| `PythonDuplicateFunctionAndClassCoco` | `@property` with `@x.setter`, a class defined twice |
| `PythonExpressionCoco` | `await g()`, docstrings (only warnings) |
| `PythonFunctionArgumentSizeCoco` | `f(1, 2, 3)` for `def f(*args)`, `f(**d)` |
| `PythonFunctionOrClassDeclarationInStatementBlockCoco` | `if x:` with a `def` in its block |
| `PythonVariableOrFunctionOrClassExistsCoco` | `print(1)`, `x = None` |
| `SelfParameterIsFirstCoCo` | `@staticmethod` with `def m(x, self)` |
| `PythonFunctionDuplicateParameterNameCoco` | none known |
| `PythonBasisLambdaDuplicateParameterNameCoco` | none known |

#### 1. CallExpressionAfterFunctionDeclarationCoco
This Coco checks whether a function is called after being declared. It compares the positions of the call and the declaration.  
Functions imported from other files are excluded from this check, as their position is no longer relevant.

#### 2. PythonDuplicateFunctionCoco
This Coco detects whether functions are defined more than once in a Python file.  
If duplicate function names are found, it returns an error. Function overloading is not supported in this project, as explained in the Evaluation Section.

#### 3. PythonExpressionCoco
This Coco checks all expressions that stand alone on a line to determine whether they are calls.  
If an expression is not, it returns a warning for having no effect. If a literal other than a tuple or list is the target of an assignment (e.g., `1 = x`), it returns an error.  
This prevents unnecessary statements with no purpose.

#### 4. PythonFunctionArgumentSizeCoco
This Coco verifies that a function is called with the correct number of arguments.  
It ensures that the number of arguments provided matches the minimum and maximum defined in the function declaration, including optional parameters.

#### 5. PythonFunctionOrClassDeclarationInStatementBlockCoco
This Coco prohibits declaring functions or classes inside control structures such as `if`, `for`, or `while` blocks.  
An error is returned if this rule is violated.

#### 6. PythonFunctionDuplicateParameterNameCoco
This Coco checks for duplicate parameter names in a function definition.  
If two parameters share the same name, an error is returned, indicating a duplicate parameter name and its position.

#### 7. PythonBasisLambdaDuplicateParameterNameCoco
This Coco performs the same check as the previous one but for lambda expressions.
It is defined in the PythonBasis grammar (`de.monticore.pythonbasis._cocos`).  
If duplicate parameter names are found, an error is returned along with the position of the issue.

#### 8. PythonVariableOrFunctionOrClassExistsCoco
This Coco verifies that any variable, function, or class being used actually exists.  
It checks the symbol table to confirm whether the referenced symbol has already been defined.

### Symbol Table
The Symbol Table stores all used symbols, such as variables, classes, and functions.  
When a symbol is reused, its reference is linked to the already created symbol for consistent usage.  
The table is also used to verify that symbol names do not match Python keywords, thereby preventing invalid identifiers.  
Additionally, function symbols are stored to enable validation of correct symbol usage.

## Further Information

* [Project root: MontiCore @github](https://github.com/MontiCore/monticore)
* [MontiCore documentation](http://www.monticore.de/)
* [**List of languages**](https://github.com/MontiCore/monticore/blob/opendev/docs/Languages.md)
* [**MontiCore Core Grammar Library**](https://github.com/MontiCore/monticore/blob/opendev/monticore-grammar/src/main/grammars/de/monticore/Grammars.md)
* [Best Practices](https://github.com/MontiCore/monticore/blob/opendev/docs/BestPractices.md)
* [Publications about MBSE and MontiCore](https://www.se-rwth.de/publications/)
* [Licence definition](https://github.com/MontiCore/monticore/blob/master/00.org/Licenses/LICENSE-MONTICORE-3-LEVEL.md)
