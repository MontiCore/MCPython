# Reference: https://docs.python.org/3.15/reference/compound_stmts.html#the-match-statement
# Grammar:   match_stmt
# PEP:       634
# Since:     Python 3.10
# Generated: Claude Opus 5.5 (claude-opus-5-5), 2026-12-17
match a:
    case 1:
        match b:
            case 2: c
            case _: d
    case _: e
