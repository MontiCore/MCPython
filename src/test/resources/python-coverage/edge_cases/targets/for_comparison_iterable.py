# Reference: https://docs.python.org/3.15/reference/compound_stmts.html#the-for-statement
# Grammar:   for_stmt: 'for' star_targets 'in' ~ star_expressions
# Since:     original syntax (before Python 2.0)
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-18
# the target ends before 'in': the iterable is the comparison y in z
for x in y in z:
    pass
