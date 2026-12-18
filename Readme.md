# MontiCore Python Parser
A parser for the Python language, constructed using the MontiCore language workbench.
It parses Python 3 up to version 3.15 with an abstract syntax like the one of CPython,
prints it again, and reports the compile errors of CPython with CoCos.
The language is described in [Python.md](src/main/grammars/de/monticore/Python.md),
what is left in [knownToBeUnsupported.md](knownToBeUnsupported.md).

## Checks

`gradle build` runs the unit tests,
among them the negative samples in `src/test/resources/python-negative`.
The following tasks are not part of `build`
(see `gradle/python-coverage.gradle` for their options):

| Task | Checks |
|---|---|
| `pythonCoverage` | the samples in `src/test/resources/python-coverage` parse and round trip |
| `pythonPairwise` | the same for generated pairs of expressions and contexts, checked with CPython |
| `pythonStdlib` | the same for the standard library of CPython |
| `pythonAst` | the AST is the one of CPython, the printed source compiles to it, the default CoCos report no valid sample, and CPython rejects the negative samples |

The tasks with CPython need `-PpythonExecutable=<Python 3.15>`.



## Further Information

* [Project root: MontiCore @github](https://github.com/MontiCore/monticore)
* [MontiCore documentation](http://www.monticore.de/)
* [**List of languages**](https://github.com/MontiCore/monticore/blob/opendev/docs/Languages.md)
* [**MontiCore Core Grammar Library**](https://github.com/MontiCore/monticore/blob/opendev/monticore-grammar/src/main/grammars/de/monticore/Grammars.md)
* [Best Practices](https://github.com/MontiCore/monticore/blob/opendev/docs/BestPractices.md)
* [Publications about MBSE and MontiCore](https://www.se-rwth.de/publications/)
* [Licence definition](https://github.com/MontiCore/monticore/blob/master/00.org/Licenses/LICENSE-MONTICORE-3-LEVEL.md)
