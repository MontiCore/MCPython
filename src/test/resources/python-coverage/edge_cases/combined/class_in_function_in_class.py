# Reference: https://docs.python.org/3.15/reference/compound_stmts.html#class-definitions
# Grammar:   class_def
# Since:     original syntax (before Python 2.0)
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
class A:
    def f(self):
        class B:
            def g(self): pass
        return B
