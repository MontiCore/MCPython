# Currently known to be unsupported

MCPython parses every sample of `src/test/resources/python-coverage`,
the pairwise samples (`gradle pythonPairwise`)
and the standard library of CPython 3.15 (`gradle pythonStdlib`),
with the syntax tree of CPython (`gradle pythonAst`).
What remains is listed here.

## Lexing

- Names with characters outside the Basic Multilingual Plane,
  e.g. `𝑥 = 1` or `𠀀 = 1`, do not parse.
  Names inside it are over-approximated:
  every character from U+00AA is a letter,
  not only `XID_Start` and `XID_Continue` as in CPython.
- Names are not normalized with NFKC:
  for the symbol table `ﬁ` and `fi` are two names,
  for CPython they are one.
- In a raw f-string `rf"\N{{x}}"` the doubled braces after `\N` are not text.

## Checks

The grammar accepts more than Python,
and the default CoCos (`PythonCoCos`, see `Python.md`) report the rest.
These compile errors of CPython are not reported yet:

- a starred pattern outside a sequence, e.g. `case *a:`
- `yield` in a comprehension
- `return` with a value in an asynchronous generator
- `nonlocal x` without a binding of `x` in an enclosing function
- `await` in a generator expression outside an asynchronous function
- checks for a target version:
  the grammar is the union of all Python 3 versions,
  e.g. `match` is accepted for Python 3.8 as well

## Pretty printer

- The pretty printer prints the markers of the preprocessor
  (`⁏` for the end of a statement, `⦃` and `⦄` for a block).
  `PythonLayout.toSource` turns its output into Python source.
- Comments are kept, but the layout is not:
  blank lines, the spaces in `{x = }` of an f-string,
  and line breaks inside brackets are lost,
  as are comments inside the field of an f-string.
- Type comments (`# type: int`) are comments only.
- In `{x = }` and in a t-string the text of the expression is part of the value,
  so the pretty printer prints the source of such an expression as it was parsed.
  A transformation that changes such an expression must reset the `{` token of the field.

## Python 2

Python 2 is not supported.
