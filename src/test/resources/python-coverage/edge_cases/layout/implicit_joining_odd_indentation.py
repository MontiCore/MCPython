# Reference: https://docs.python.org/3.15/reference/lexical_analysis.html#implicit-line-joining
# Grammar:   group
# Since:     original syntax (before Python 2.0)
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
def f():
    x = (
a,
            b,
  )
    return x
