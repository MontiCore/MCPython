# Reference: https://docs.python.org/3.15/reference/compound_stmts.html#the-match-statement
# Grammar:   case_block
# PEP:       634
# Since:     Python 3.10
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
match a:
    case {'b': [C(d=1 | 2 as e), *_], **g} if e: h
