"""Samples a function of one variable so a client can draw its graph."""

import math

import sympy

from app.services import latex
from app.services.errors import MathInputError

MAX_POINTS = 1000
# Beyond this the value is treated as off the chart (a pole), so the line breaks there.
_MAX_MAGNITUDE = 1e6


def sample(source: str, x_min: float, x_max: float, points: int = 300, variable: str | None = None) -> dict:
    """Evaluates an expression at evenly spaced values of its variable.

    Returns the points as [x, y] pairs. y is None where the expression has no real value
    there (a division by zero, the square root of a negative number) or is too large to
    plot, which is where a client should lift the pen.
    """
    if not (math.isfinite(x_min) and math.isfinite(x_max)) or x_min >= x_max:
        raise MathInputError("UNSUPPORTED_INPUT", "The left end of the range must be less than the right end.")
    if not 2 <= points <= MAX_POINTS:
        raise MathInputError("UNSUPPORTED_INPUT", f"Ask for between 2 and {MAX_POINTS} points.")

    expression = latex.normalize(latex.parse(source))
    if not isinstance(expression, sympy.Expr):
        raise MathInputError("NOT_AN_EXPRESSION", "Only an expression can be plotted, not an equation or inequality.")
    if expression.atoms(sympy.Integral, sympy.Derivative, sympy.Limit, sympy.Sum):
        raise MathInputError("UNSUPPORTED_INPUT", "Evaluate the derivative, integral, limit or sum first, then plot it.")

    symbols = sorted(expression.free_symbols, key=lambda symbol: symbol.name)
    if variable:
        symbol = next((candidate for candidate in symbols if candidate.name == variable), None)
        if symbol is None:
            raise MathInputError("UNKNOWN_VARIABLE", f"The expression does not contain the variable '{variable}'.")
    elif not symbols:
        symbol = sympy.Symbol("x")
    else:
        symbol = symbols[0]
    if len(symbols) > 1:
        names = ", ".join(candidate.name for candidate in symbols)
        raise MathInputError("AMBIGUOUS_VARIABLE", f"Only a function of one variable can be plotted (found {names}).")

    function = sympy.lambdify(symbol, expression, modules=["math", "sympy"])
    step = (x_max - x_min) / (points - 1)
    sampled: list[list[float | None]] = []
    for index in range(points):
        value = x_min + index * step
        sampled.append([value, _evaluate(function, value)])

    return {"input_latex": sympy.latex(latex.presentable(latex.parse(source))), "variable": symbol.name, "points": sampled}


def _evaluate(function, value: float) -> float | None:
    try:
        result = function(value)
        if isinstance(result, sympy.Basic):
            if not result.is_real:
                return None
            result = float(result)
        elif isinstance(result, complex):
            if abs(result.imag) > 1e-12:
                return None
            result = result.real
        result = float(result)
    except (ValueError, ZeroDivisionError, OverflowError, TypeError, ArithmeticError):
        return None
    if not math.isfinite(result) or abs(result) > _MAX_MAGNITUDE:
        return None
    return result
