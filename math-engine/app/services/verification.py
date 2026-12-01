"""Independent checks of computed results.

A result is only reported as verified when it has been confirmed by a method that does not
repeat the computation that produced it: substituting roots back in, differentiating an
antiderivative, comparing against numerical quadrature or finite differences, or evaluating
both forms at sample points. When no such check applies the result is returned unverified,
with the reason.
"""

from dataclasses import dataclass

import mpmath
import sympy
from sympy.core.relational import Relational

# Exact sample values. They avoid 0 and ±1, where many expressions are singular or
# accidentally equal, and mix signs and magnitudes.
_SAMPLES = [sympy.Rational(n, d) for n, d in ((-7, 2), (-9, 5), (-1, 3), (2, 7), (3, 4), (8, 5), (5, 2), (17, 4))]
_MIN_POINTS = 3
_TOLERANCE = 1e-9
_PRECISION = 30
_MAX_SUM_TERMS = 5000


@dataclass(frozen=True)
class Verification:
    verified: bool
    detail: str

    @staticmethod
    def passed(detail: str) -> "Verification":
        return Verification(True, detail)

    @staticmethod
    def failed(detail: str) -> "Verification":
        return Verification(False, detail)


def _close(a: complex, b: complex, tolerance: float = _TOLERANCE) -> bool:
    return abs(a - b) <= tolerance * max(1.0, abs(a), abs(b))


def _value(expr: sympy.Basic, substitutions: dict | None = None) -> complex | None:
    """Numeric value of an expression, or None where it is undefined or not a number."""
    try:
        value = sympy.N(expr.subs(substitutions) if substitutions else expr, _PRECISION)
        if not value.is_number or value.has(sympy.nan, sympy.zoo, sympy.oo, -sympy.oo):
            return None
        return complex(value)
    except (TypeError, ValueError, ZeroDivisionError, ArithmeticError, NotImplementedError):
        return None


def _sample_assignments(symbols: list[sympy.Symbol]) -> list[dict]:
    """One assignment per sample, giving each symbol a different value."""
    return [
        {symbol: _SAMPLES[(index + 3 * position) % len(_SAMPLES)] for position, symbol in enumerate(symbols)}
        for index in range(len(_SAMPLES))
    ]


def _free_symbols(*expressions: sympy.Basic) -> list[sympy.Symbol]:
    symbols: set[sympy.Symbol] = set()
    for expression in expressions:
        symbols |= expression.free_symbols
    return sorted(symbols, key=lambda symbol: symbol.name)


def _agreement(original: sympy.Basic, result: sympy.Basic) -> tuple[int, bool]:
    """Compares two expressions at the sample points; returns (points compared, all equal)."""
    compared = 0
    for assignment in _sample_assignments(_free_symbols(original, result)) or [{}]:
        a, b = _value(original, assignment), _value(result, assignment)
        if a is None or b is None:
            continue
        compared += 1
        if not _close(a, b):
            return compared, False
    return compared, True


def equivalent_expressions(original: sympy.Expr, result: sympy.Expr) -> Verification:
    """Checks that a rewritten expression has the same value as the original."""
    if not _free_symbols(original, result):
        a, b = _value(original), _value(result)
        if a is None or b is None:
            return Verification.failed("The value could not be evaluated numerically to check it.")
        if _close(a, b):
            return Verification.passed("The result has the same numerical value as the original expression.")
        return Verification.failed("The result does not have the same value as the original expression.")

    compared, equal = _agreement(original, result)
    if not equal:
        return Verification.failed("The result differs from the original expression at a test value.")
    if compared < _MIN_POINTS:
        return Verification.failed("Too few test values were defined for both expressions to compare them.")
    return Verification.passed(f"The result equals the original expression at {compared} test values.")


def roots_satisfy(relation: Relational, variable: sympy.Symbol, roots: list[sympy.Expr]) -> Verification:
    """Checks each root by substituting it into the original equation."""
    difference = relation.lhs - relation.rhs
    for root in roots:
        residual = difference.subs(variable, root)
        exact = sympy.simplify(residual) == 0
        if not exact:
            # Symbolic simplification can miss a true zero; fall back to the numbers.
            compared, equal = _agreement(residual, sympy.Integer(0))
            if not (equal and compared >= 1):
                return Verification.failed(
                    f"Substituting {variable} = {sympy.sstr(root)} does not satisfy the original equation."
                )
    count = "The solution" if len(roots) == 1 else f"Each of the {len(roots)} solutions"
    return Verification.passed(f"{count} satisfies the original equation when substituted back in.")


def solution_set_matches(relation: Relational, variable: sympy.Symbol, solutions: sympy.Set) -> Verification:
    """Checks a solution set by testing values inside and outside it against the relation.

    Used when the solutions cannot be listed: intervals, all real numbers, no solution.
    """
    if relation.free_symbols - {variable}:
        return Verification.failed("The answer depends on other symbols, so it could not be checked numerically.")

    candidates = set(_SAMPLES) | {sympy.Integer(n) for n in range(-6, 7)}
    # Values next to each boundary are where a wrong answer is most likely to show.
    for boundary in solutions.boundary if isinstance(solutions.boundary, sympy.FiniteSet) else []:
        if boundary.is_real:
            candidates |= {boundary, boundary - sympy.Rational(1, 8), boundary + sympy.Rational(1, 8)}

    compared = 0
    for candidate in sorted(candidates, key=float):
        try:
            holds = relation.subs(variable, candidate)
            member = solutions.contains(candidate)
        except (TypeError, ValueError, ZeroDivisionError):
            continue
        if holds not in (sympy.true, sympy.false) or member not in (sympy.true, sympy.false):
            continue  # undefined at this value, or undecidable
        compared += 1
        if bool(holds) != bool(member):
            return Verification.failed(f"{variable} = {sympy.sstr(candidate)} contradicts the answer.")
    if compared < _MIN_POINTS:
        return Verification.failed("Too few test values could be evaluated to check the answer.")
    return Verification.passed(f"The answer agrees with the original problem at {compared} test values.")


def derivative_matches(expression: sympy.Expr, variable: sympy.Symbol, result: sympy.Expr) -> Verification:
    """Checks a derivative against numerical differentiation of the original function."""
    others = [symbol for symbol in _free_symbols(expression, result) if symbol != variable]
    compared = 0
    for index, point in enumerate(_SAMPLES):
        fixed = {symbol: _SAMPLES[(index + 3 * (position + 1)) % len(_SAMPLES)] for position, symbol in enumerate(others)}
        try:
            function = sympy.lambdify(variable, expression.subs(fixed), "mpmath")
            with mpmath.workprec(100):
                numeric = complex(mpmath.diff(function, mpmath.mpf(point.p) / point.q))
        except (TypeError, ValueError, ZeroDivisionError, ArithmeticError, NameError, mpmath.libmp.NoConvergence):
            continue
        expected = _value(result, {variable: point, **fixed})
        if expected is None or numeric != numeric:  # NaN check
            continue
        compared += 1
        if not _close(numeric, expected, 1e-6):
            return Verification.failed("The result does not match a numerical derivative of the original function.")
    if compared < _MIN_POINTS:
        return Verification.failed("The function could not be differentiated numerically at enough points to check.")
    return Verification.passed(f"The result matches a numerical derivative of the function at {compared} test values.")


def antiderivative_matches(integrand: sympy.Expr, variable: sympy.Symbol, result: sympy.Expr) -> Verification:
    """Checks an antiderivative by differentiating it and comparing with the integrand."""
    compared, equal = _agreement(sympy.diff(result, variable), integrand)
    if not equal:
        return Verification.failed("Differentiating the result does not give back the integrand.")
    if compared < _MIN_POINTS:
        return Verification.failed("Too few test values were defined to compare the derivative with the integrand.")
    return Verification.passed(f"Differentiating the result gives back the integrand ({compared} test values).")


def definite_integral_matches(integral: sympy.Integral, result: sympy.Expr) -> Verification:
    """Checks a definite integral against numerical quadrature."""
    if integral.free_symbols or result.free_symbols:
        return Verification.failed("The integral depends on other symbols, so it could not be checked numerically.")
    try:
        numeric = integral.evalf(_PRECISION)  # numerical quadrature, independent of the symbolic result
    except (TypeError, ValueError, ZeroDivisionError, ArithmeticError, NotImplementedError):
        numeric = None
    numeric_value = _value(numeric) if numeric is not None and not numeric.has(sympy.Integral) else None
    expected = _value(result)
    if numeric_value is None or expected is None:
        return Verification.failed("The integral could not be evaluated numerically to check it.")
    if _close(numeric_value, expected, 1e-8):
        return Verification.passed("The result matches a numerical evaluation of the integral.")
    return Verification.failed("The result does not match a numerical evaluation of the integral.")


def limit_matches(limit: sympy.Limit, result: sympy.Expr) -> Verification:
    """Checks a limit by evaluating the function ever closer to the point."""
    expression, variable, point, direction = limit.args
    if expression.free_symbols - {variable} or result.free_symbols:
        return Verification.failed("The limit depends on other symbols, so it could not be checked numerically.")
    expected = _value(result)
    if expected is None:
        return Verification.failed("An unbounded or undefined limit could not be checked numerically.")

    if point in (sympy.oo, -sympy.oo):
        sign = 1 if point == sympy.oo else -1
        approaches = [[sign * sympy.Integer(10) ** k for k in (4, 6, 8)]]
    else:
        sides = {"+": [1], "-": [-1]}.get(str(direction), [1, -1])
        approaches = [[point + side * sympy.Rational(1, 10**k) for k in (4, 6, 8)] for side in sides]

    for approach in approaches:
        values = [_value(expression, {variable: x}) for x in approach]
        if values[-1] is None:
            return Verification.failed("The function could not be evaluated near the point to check the limit.")
        if not _close(values[-1], expected, 1e-4):
            return Verification.failed("Values of the function near the point do not approach the result.")
    return Verification.passed("Values of the function close to the point approach the result.")


def sum_matches(total: sympy.Sum, result: sympy.Expr) -> Verification:
    """Checks a finite sum by adding up its terms one by one."""
    if len(total.limits) != 1 or total.free_symbols or result.free_symbols:
        return Verification.failed("This sum could not be checked by adding its terms.")
    index, lower, upper = total.limits[0]
    if not (lower.is_Integer and upper.is_Integer) or upper - lower + 1 > _MAX_SUM_TERMS:
        return Verification.failed("The sum has too many terms to check by adding them up.")
    accumulated = sympy.Integer(0)
    for k in range(int(lower), int(upper) + 1):
        accumulated += total.function.subs(index, k)
    a, b = _value(accumulated), _value(result)
    if a is None or b is None:
        return Verification.failed("The terms of the sum could not be evaluated to check it.")
    if _close(a, b):
        return Verification.passed(f"Adding the {int(upper - lower + 1)} terms one by one gives the same result.")
    return Verification.failed("Adding the terms one by one gives a different result.")
