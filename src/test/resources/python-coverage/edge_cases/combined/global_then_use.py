# Reference: https://docs.python.org/3.15/reference/simple_stmts.html#the-global-statement
# Grammar:   global_stmt
# Since:     original syntax (before Python 2.0)
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
def f():
    global a, b
    a = b = 1
