# (c) https://github.com/MontiCore/monticore
"""Writes the syntax tree of CPython for every sample, in the form of PythonAstDump (Java).

Usage: python ast_dumps.py <target folder> <sample folder>...

The trees of a sample folder are written to <target folder>/<name of the sample folder>. One line
per top-level statement: ClassName(field, ...), [...] for lists, - for a missing value.
Left out: the context (Load/Store), the content of strings and the text of f-strings, and type
comments.
"""
import ast
import struct
import sys
import warnings
from pathlib import Path

SKIPPED_FIELDS = {"ctx", "type_comment", "kind", "type_ignores", "is_lazy"}


def bits(number):
    return struct.pack(">d", number).hex()


def constant(value):
    if value is None or value is True or value is False:
        return str(value)
    if value is Ellipsis:
        return "Ellipsis"
    if isinstance(value, str):
        return "Str"
    if isinstance(value, bytes):
        return "Bytes"
    if isinstance(value, int):
        return f"Int({value:x})"
    if isinstance(value, float):
        return f"Float({bits(value)})"
    return f"Imaginary({bits(value.imag)})"


def dump(node):
    if node is None:
        return "-"
    if isinstance(node, list):
        return "[" + ", ".join(dump(item) for item in node) + "]"
    if not isinstance(node, ast.AST):
        return str(node)
    if isinstance(node, ast.Constant):
        return constant(node.value)
    name = type(node).__name__
    # only the fields of f-strings and t-strings: CPython merges adjacent texts
    if name in ("JoinedStr", "TemplateStr"):
        fields = [value for value in node.values if not isinstance(value, ast.Constant)]
        return ("FStr" if name == "JoinedStr" else "TStr") + "(" + dump(fields) + ")"
    if name == "Interpolation":  # without the source text of the expression
        return f"Interpolation({dump(node.value)}, {node.conversion}, {dump(node.format_spec)})"
    if name == "MatchSingleton":
        return f"MatchSingleton({node.value})"
    fields = [dump(getattr(node, field, None)) for field in node._fields
              if field not in SKIPPED_FIELDS]
    if getattr(node, "is_lazy", 0):
        name = "Lazy" + name
    return f"{name}({', '.join(fields)})" if fields else name


def write_trees(samples, target):
    count = 0
    for source in sorted(samples.rglob("*.py")):
        try:
            tree = ast.parse(source.read_bytes())
        except (SyntaxError, ValueError):
            continue
        path = target / (source.relative_to(samples).as_posix() + ".ast")
        path.parent.mkdir(parents=True, exist_ok=True)
        text = "".join(dump(statement) + "\n" for statement in tree.body)
        path.write_text(text, encoding="utf-8", newline="\n")
        count += 1
    print(f"{samples.name}: {count} syntax trees of Python {sys.version.split()[0]}")


if __name__ == "__main__":
    warnings.simplefilter("ignore")
    sys.setrecursionlimit(10000)
    for folder in sys.argv[2:]:
        write_trees(Path(folder), Path(sys.argv[1]) / Path(folder).name)
