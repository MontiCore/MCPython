# Reference: https://docs.python.org/3.15/reference/compound_stmts.html#type-parameter-lists
# Grammar:   type_params
# PEP:       695
# Since:     Python 3.12
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
class A[T: (int, str)]:
    def f[*Ts, **P](self, *a: *Ts) -> T: ...
