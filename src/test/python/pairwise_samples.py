# (c) https://github.com/MontiCore/monticore
"""Writes the pairwise combination samples: every expression kind in every context.

Usage: python pairwise_samples.py <target folder>

Every combination becomes one file, <context group>/<context>/<expression>.py. Combinations that
the running Python rejects are left out, so the samples are always valid for that version.
An expression is inserted without parentheses (the context decides how it is parsed), and once
more with parentheses if it is only valid that way.
"""
import sys
import textwrap
import warnings
from pathlib import Path

EXPRESSIONS = {
    "name": "a",
    "integer": "1",
    "float": "1.5",
    "imaginary": "2j",
    "string": "'s'",
    "bytes": "b's'",
    "fstring": "f'{a}'",
    "none": "None",
    "true": "True",
    "ellipsis": "...",
    "tuple": "(a, b)",
    "bare_tuple": "a, b",
    "bare_tuple_single": "a,",
    "empty_tuple": "()",
    "list": "[a, b]",
    "set": "{a, b}",
    "dict": "{a: b}",
    "empty_dict": "{}",
    "list_comprehension": "[a for a in b]",
    "set_comprehension": "{a for a in b}",
    "dict_comprehension": "{a: b for a in c}",
    "generator": "(a for a in b)",
    "async_comprehension": "[a async for a in b]",
    "attribute": "a.b",
    "subscript": "a[b]",
    "slice": "a[b:c]",
    "call": "f(a)",
    "call_keyword": "f(a, b=c)",
    "await": "await a",
    "power": "a ** b",
    "negative": "-a",
    "invert": "~a",
    "product": "a * b",
    "floor_division": "a // b",
    "sum": "a + b",
    "difference": "a - b",
    "shift": "a << b",
    "bit_and": "a & b",
    "bit_xor": "a ^ b",
    "bit_or": "a | b",
    "less": "a < b",
    "chain": "a < b < c",
    "in": "a in b",
    "not_in": "a not in b",
    "is_not": "a is not b",
    "not": "not a",
    "and": "a and b",
    "or": "a or b",
    "conditional": "a if b else c",
    "lambda": "lambda: a",
    "lambda_parameters": "lambda a, *b, c=d: a",
    "walrus": "a := b",
    "starred": "*a",
    "yield": "yield a",
    "yield_empty": "yield",
    "yield_from": "yield from a",
}

# group -> name -> code with the placeholder @
CONTEXTS = {
    "operand": {
        "power_left": "x = @ ** z",
        "power_right": "x = z ** @",
        "negative": "x = -@",
        "negative_no_space_before": "x = z -@",
        "invert": "x = ~@",
        "product_left": "x = @ * z",
        "product_right": "x = z * @",
        "sum_left": "x = @ + z",
        "sum_right": "x = z + @",
        "difference_right": "x = z - @",
        "shift_left": "x = @ << z",
        "shift_right": "x = z << @",
        "bit_and_left": "x = @ & z",
        "bit_and_right": "x = z & @",
        "bit_xor_right": "x = z ^ @",
        "bit_or_left": "x = @ | z",
        "bit_or_right": "x = z | @",
        "less_left": "x = @ < z",
        "less_right": "x = z < @",
        "equal_right": "x = z == @",
        "in_left": "x = @ in z",
        "in_right": "x = z in @",
        "is_not_right": "x = z is not @",
        "not": "x = not @",
        "and_left": "x = @ and z",
        "and_right": "x = z and @",
        "or_left": "x = @ or z",
        "or_right": "x = z or @",
        "conditional_then": "x = @ if y else z",
        "conditional_condition": "x = y if @ else z",
        "conditional_else": "x = y if z else @",
        "lambda_body": "x = lambda: @",
        "lambda_default": "x = lambda y=@: z",
        "walrus_value": "(y := @)",
        "await": "await @",
        "attribute": "x = @.z",
        "subscript_base": "x = @[z]",
        "call_base": "x = @(z)",
    },
    "enclosed": {
        "parentheses": "x = (@)",
        "tuple_element": "x = (@, z)",
        "list_element": "x = [@, z]",
        "list_trailing_comma": "x = [@,]",
        "set_element": "x = {@, z}",
        "dict_key": "x = {@: z}",
        "dict_value": "x = {z: @}",
        "dict_spread": "x = {**@}",
        "argument": "f(@)",
        "argument_first": "f(@, z)",
        "argument_keyword": "f(z=@)",
        "argument_star": "f(*@)",
        "argument_double_star": "f(**@)",
        "subscript": "x = z[@]",
        "subscript_second": "x = z[y, @]",
        "slice_lower": "x = z[@:]",
        "slice_upper": "x = z[:@]",
        "slice_step": "x = z[::@]",
        "comprehension_element": "x = [@ for y in z]",
        "comprehension_iterable": "x = [y for y in @]",
        "comprehension_condition": "x = [y for y in z if @]",
        "dict_comprehension_value": "x = {y: @ for y in z}",
        "fstring": 'x = f"{@}"',
        "fstring_format": 'x = f"{@:>10}"',
    },
    "statement": {
        "expression": "@",
        "assignment": "x = @",
        "chained_assignment": "x = y = @",
        "augmented_assignment": "x += @",
        "annotated_assignment": "x: y = @",
        "annotation": "x: @",
        "assignment_target": "@ = x",
        "augmented_target": "@ += x",
        "delete": "del @",
        "return": "def g():\n    return @",
        "raise": "raise @",
        "raise_from": "raise x from @",
        "assert": "assert @",
        "assert_message": "assert x, @",
        "if": "if @:\n    pass",
        "elif": "if x:\n    pass\nelif @:\n    pass",
        "while": "while @:\n    pass",
        "for_target": "for @ in x:\n    pass",
        "for_iterable": "for x in @:\n    pass",
        "with_item": "with @:\n    pass",
        "with_item_as": "with @ as x:\n    pass",
        "with_target": "with x as @:\n    pass",
        "except": "try:\n    pass\nexcept @:\n    pass",
        "match_subject": "match @:\n    case _:\n        pass",
        "match_guard": "match x:\n    case _ if @:\n        pass",
        "decorator": "@@\ndef g():\n    pass",
        "parameter_default": "def g(x=@):\n    pass",
        "parameter_annotation": "def g(x: @):\n    pass",
        "return_annotation": "def g() -> @:\n    pass",
        "class_base": "class C(@):\n    pass",
        "class_keyword": "class C(metaclass=@):\n    pass",
        "type_alias": "type X = @",
    },
}


def valid(code):
    try:
        compile(code, "<sample>", "exec")
    except (SyntaxError, ValueError):
        return False
    return True


def valid_sample(context, expression):
    """The combination as valid Python, or None.

    Tried at module level first, then in a function (yield) and in a coroutine (await).
    """
    # only the last @ is the placeholder: the first one of "@@" starts a decorator
    before, after = context.rsplit("@", 1)
    for text in (expression, f"({expression})"):
        code = before + text + after + "\n"
        for header in ("", "def w():\n", "async def w():\n"):
            candidate = header + textwrap.indent(code, "    ") if header else code
            if valid(candidate):
                return candidate
    return None


def main(target):
    warnings.simplefilter("ignore")  # e.g. "'int' object is not callable" for 1(z)
    written = 0
    combinations = 0
    for group, contexts in CONTEXTS.items():
        for context_name, context in contexts.items():
            folder = target / group / context_name
            folder.mkdir(parents=True, exist_ok=True)
            for expression_name, expression in EXPRESSIONS.items():
                combinations += 1
                sample = valid_sample(context, expression)
                if sample is not None:
                    written += 1
                    path = folder / f"{expression_name}.py"
                    path.write_text(sample, encoding="utf-8", newline="\n")
    print(f"{written} of {combinations} combinations are valid Python "
          f"{sys.version.split()[0]}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
