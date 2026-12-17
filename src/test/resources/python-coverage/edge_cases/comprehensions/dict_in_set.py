# Reference: https://docs.python.org/3.15/reference/expressions.html#set-displays
# Grammar:   setcomp
# Since:     Python 2.7
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
x = {frozenset({a: b for a in c}) for b in d}
