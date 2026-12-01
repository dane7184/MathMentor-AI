"""Turns LaTeX from the math editor into a SymPy expression.

Parsing is done by SymPy's ANTLR grammar: nothing is ever passed to eval(). That parser is
forgiving to a fault (it drops a trailing "+" and turns unknown commands into symbols), so
the input is checked before and after parsing and rejected when it is not fully understood.
"""

import re
import warnings

import sympy
from sympy.parsing.latex import parse_latex
from sympy.parsing.latex.errors import LaTeXParsingError

from app.services.errors import MathInputError

MAX_LATEX_LENGTH = 2000

# Rewrites applied in order before parsing. Mostly MathLive spellings of standard LaTeX.
_REPLACEMENTS: tuple[tuple[str, str], ...] = (
    (r"\\left\s*\|", "|"),
    (r"\\right\s*\|", "|"),
    (r"\\mleft", r"\\left"),
    (r"\\mright", r"\\right"),
    (r"\\[dt]frac", r"\\frac"),
    (r"\\differentialD(?![A-Za-z])", "d"),
    (r"\\(?:mathrm|operatorname|mathit)\s*\{\s*d\s*\}", "d"),
    (r"\\exponentialE(?![A-Za-z])", "e"),
    (r"\\(?:mathrm|operatorname)\s*\{\s*e\s*\}", "e"),
    (r"\\lt(?![A-Za-z])", "<"),
    (r"\\gt(?![A-Za-z])", ">"),
    (r"\\(?:displaystyle|textstyle|limits)(?![A-Za-z])", " "),
    (r"\\(?:quad|qquad)(?![A-Za-z])", " "),
    (r"\\[,;:! ]", " "),
)

_UNSUPPORTED: tuple[tuple[str, str], ...] = (
    (r"\\begin(?![A-Za-z])", "Systems of equations, matrices and piecewise definitions are not supported yet."),
    (r"\\imaginary[IJ](?![A-Za-z])", "Complex numbers are not supported yet."),
    (r"\\(?:text|textrm|mbox)(?![A-Za-z])", "Remove the text and enter only the mathematics."),
    (r"\\(?:pm|mp)(?![A-Za-z])", "Enter the plus and minus cases as separate problems."),
    (r"\\(?:ne|neq)(?![A-Za-z])", "Problems with 'not equal to' are not supported yet."),
    (r"\\[{}]", "Set notation is not supported yet."),
    (r"\\frac\s*\{\s*(?:d|\\partial)\s*\^", "Higher-order derivatives are not supported yet."),
    (r"\\partial(?![A-Za-z])", "Partial derivatives are not supported yet."),
)

_TRAILING_OPERATOR = re.compile(r"(?:[-+*/^_=<>]|\\(?:cdot|times|div|le|ge|leq|geq|to))\s*$")
# The lookahead keeps \left from being read as \le followed by "ft".
_LEADING_OPERATOR = re.compile(r"^\s*(?:[*/^_=<>]|\\(?:cdot|times|div|le|ge|leq|geq)(?![A-Za-z]))")

_GREEK = frozenset(
    "alpha beta gamma delta epsilon varepsilon zeta eta theta vartheta iota kappa lambda mu nu xi "
    "rho sigma tau upsilon phi varphi chi psi omega Gamma Delta Theta Lambda Xi Pi Sigma Upsilon "
    "Phi Psi Omega".split()
)
# A symbol is one Latin letter or one Greek letter, optionally with a short subscript.
_SYMBOL_NAME = re.compile(r"^([A-Za-z]+)(?:_\{?([A-Za-z0-9]{1,8})\}?)?$")
# Direction markers SymPy stores as symbols inside Limit.
_INTERNAL_SYMBOLS = frozenset({"+-", "+", "-"})

_CONSTANTS = {sympy.Symbol("e"): sympy.E, sympy.Symbol("pi"): sympy.pi}


def parse(latex: str) -> sympy.Basic:
    """Parses LaTeX into a SymPy expression or relation.

    `e` is read as Euler's number and `\\pi` as the circle constant; decimals become
    exact fractions. Raises MathInputError when the input is not fully understood.
    """
    source = latex.strip()
    if not source:
        raise MathInputError("EMPTY_INPUT", "Enter a problem first.")
    if len(source) > MAX_LATEX_LENGTH:
        raise MathInputError("UNSUPPORTED_INPUT", f"The problem is longer than {MAX_LATEX_LENGTH} characters.")
    if "\\placeholder" in source:
        raise MathInputError("INCOMPLETE_INPUT", "The problem has an empty box. Fill it in or remove it.")
    for pattern, message in _UNSUPPORTED:
        if re.search(pattern, source):
            raise MathInputError("UNSUPPORTED_INPUT", message)

    for pattern, replacement in _REPLACEMENTS:
        source = re.sub(pattern, replacement, source)
    source = source.strip()

    _check_shape(source)

    parsed = _parse_checked(source)
    if isinstance(parsed, sympy.logic.boolalg.BooleanAtom):
        # The parser has reduced an equation such as x + 1 = x + 2 to "false". Parse the
        # two sides separately so it stays an equation that can be solved and shown.
        sides = _split_equation(source)
        if sides is None or not all(side.strip() for side in sides):
            raise MathInputError("INVALID_LATEX", "This could not be read as mathematics. Check the notation.")
        parsed = sympy.Eq(_parse_checked(sides[0]), _parse_checked(sides[1]), evaluate=False)

    if not isinstance(parsed, (sympy.Expr, sympy.core.relational.Relational)):
        raise MathInputError("INVALID_LATEX", "This could not be read as mathematics. Check the notation.")

    parsed = _implicit_products(parsed)
    if parsed.atoms(sympy.core.function.AppliedUndef):
        raise MathInputError(
            "UNSUPPORTED_INPUT", "Function names such as f(x) are not supported. Enter the expression itself."
        )
    _check_symbols(parsed)
    return _exact(parsed.xreplace(_CONSTANTS))


def _parse_checked(source: str) -> sympy.Basic:
    try:
        with warnings.catch_warnings():
            warnings.simplefilter("ignore")
            return parse_latex(source, backend="antlr")
    except LaTeXParsingError as exc:
        raise MathInputError("INVALID_LATEX", "This could not be read as mathematics. Check the notation.") from exc
    except RecursionError as exc:
        raise MathInputError("UNSUPPORTED_INPUT", "The problem is nested too deeply.") from exc


# Letters conventionally used to name functions; f(x) is left as a function (and rejected).
_FUNCTION_NAMES = frozenset({"f", "g", "h"})


def _implicit_products(parsed: sympy.Basic) -> sympy.Basic:
    """Reads x(x + 1) as x times (x + 1).

    The parser takes any letter followed by brackets to be a function call. Since named
    functions are not supported, a variable followed by brackets is a product, which is
    what a student writing x(x + 1) or 2x(x - 3) means.
    """

    def is_product(node: sympy.Basic) -> bool:
        return (
            isinstance(node, sympy.core.function.AppliedUndef)
            and len(node.args) == 1
            and node.func.__name__ not in _FUNCTION_NAMES
        )

    def as_product(node: sympy.Basic) -> sympy.Basic:
        return sympy.Mul(sympy.Symbol(node.func.__name__), node.args[0], evaluate=False)

    return parsed.replace(is_product, as_product)


def _check_shape(source: str) -> None:
    """Rejects input the parser would accept by silently ignoring part of it."""
    if _TRAILING_OPERATOR.search(source) or _LEADING_OPERATOR.search(source):
        raise MathInputError("INCOMPLETE_INPUT", "The problem looks unfinished: it starts or ends with an operator.")

    depth = {"{": 0, "(": 0, "[": 0}
    closers = {"}": "{", ")": "(", "]": "["}
    for char in source:
        if char in depth:
            depth[char] += 1
        elif char in closers:
            depth[closers[char]] -= 1
            if depth[closers[char]] < 0:
                raise MathInputError("INCOMPLETE_INPUT", "A bracket is closed that was never opened.")
    if any(depth.values()):
        raise MathInputError("INCOMPLETE_INPUT", "A bracket is opened but never closed.")
    if source.count("|") % 2:
        raise MathInputError("INCOMPLETE_INPUT", "An absolute value bar is missing its partner.")


def _check_symbols(parsed: sympy.Basic) -> None:
    """The parser turns commands it does not know into symbols; report those instead."""
    for symbol in parsed.atoms(sympy.Symbol):
        if symbol.name in _INTERNAL_SYMBOLS:
            continue
        match = _SYMBOL_NAME.match(symbol.name)
        base = match.group(1) if match else None
        if base is None or not (len(base) == 1 or base in _GREEK or base == "pi"):
            raise MathInputError("UNSUPPORTED_INPUT", f"'{symbol.name}' is not something the engine understands.")


def _exact(parsed: sympy.Basic) -> sympy.Basic:
    """Replaces decimals such as 1.5 with exact fractions so results stay exact."""
    floats = {number: sympy.Rational(str(number)) for number in parsed.atoms(sympy.Float)}
    return parsed.xreplace(floats) if floats else parsed


_MAX_EXPONENT = 10_000


def normalize(parsed: sympy.Basic) -> sympy.Basic:
    """Rebuilds a parsed tree so SymPy's algorithms accept it.

    The parser leaves sums and products unevaluated and oddly nested (which is what keeps
    the input displayable as typed), and several SymPy routines fail on that shape.
    Rebuilding combines like terms and does arithmetic, but does not carry out
    derivatives, integrals, limits or sums, and keeps an equation an equation even when
    its two sides are identical.
    """
    if isinstance(parsed, sympy.core.relational.Relational):
        return type(parsed)(normalize(parsed.lhs), normalize(parsed.rhs), evaluate=False)
    if not parsed.args:
        return parsed
    arguments = [normalize(argument) for argument in parsed.args]
    if isinstance(parsed, sympy.Pow):
        exponent = arguments[1]
        if exponent.is_number and exponent.is_real and abs(exponent) > _MAX_EXPONENT:
            raise MathInputError("CANNOT_COMPUTE", "The numbers in this problem are too large to work with.")
    return parsed.func(*arguments)


def _split_equation(source: str) -> tuple[str, str] | None:
    """Splits on a single top-level '=' (one that is not inside braces, as in \\sum_{n=1})."""
    depth = 0
    positions = []
    for index, char in enumerate(source):
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
        elif char == "=" and depth == 0:
            positions.append(index)
    if len(positions) != 1:
        return None
    return source[: positions[0]], source[positions[0] + 1 :]


def presentable(parsed: sympy.Basic) -> sympy.Basic:
    """The problem as typed, tidied only enough to print well.

    The parser nests a sum of three terms as (a + b) + c, which would print with brackets
    nobody wrote. This flattens such sums and changes nothing else: no arithmetic and no
    simplification. (When printed, SymPy may still order the terms of a sum its own way.)
    """
    if isinstance(parsed, sympy.core.relational.Relational):
        return type(parsed)(presentable(parsed.lhs), presentable(parsed.rhs), evaluate=False)
    if not parsed.args:
        return parsed
    arguments = [presentable(argument) for argument in parsed.args]
    if isinstance(parsed, sympy.Add):
        terms: list[sympy.Basic] = []
        for argument in arguments:
            terms.extend(argument.args if isinstance(argument, sympy.Add) else [argument])
        return sympy.Add(*terms, evaluate=False)
    if isinstance(parsed, (sympy.Mul, sympy.Pow)):
        return parsed.func(*arguments, evaluate=False)
    if all(new is old for new, old in zip(arguments, parsed.args)):
        return parsed
    return parsed.func(*arguments)
