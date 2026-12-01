"""Worked steps for the equation types where every step can be derived and checked.

Each step is an equation (or a statement such as the discriminant) plus a short note of
what was done. A step is marked verified only after it has been checked against the final
answer: an intermediate equation must have exactly the same solutions.
"""

from dataclasses import dataclass

import sympy


@dataclass(frozen=True)
class Step:
    description: str
    expression_latex: str
    verified: bool


def _same_solutions(equation: sympy.Eq, variable: sympy.Symbol, solutions: sympy.Set) -> bool:
    try:
        return sympy.solveset(equation, variable, domain=sympy.S.Reals) == solutions
    except (NotImplementedError, ValueError, TypeError):
        return False


def _equation(lhs: sympy.Expr, rhs: sympy.Expr) -> sympy.Eq:
    # evaluate=False keeps an equation such as 3 = 3 as an equation instead of True.
    return sympy.Eq(lhs, rhs, evaluate=False)


def polynomial_equation_steps(
    equation: sympy.Eq, shown: sympy.Eq, variable: sympy.Symbol, solutions: sympy.Set
) -> list[Step] | None:
    """Steps for a linear or quadratic equation with numeric coefficients, else None.

    `shown` is the equation as typed (brackets and repeated terms intact); `equation` is
    its normalised form.
    """
    if equation.free_symbols != {variable}:
        return None
    try:
        polynomial = sympy.Poly(sympy.expand(equation.lhs - equation.rhs), variable)
    except sympy.PolynomialError:
        return None
    if not all(coefficient.is_rational for coefficient in polynomial.all_coeffs()):
        return None
    if polynomial.degree() == 1:
        return _linear_steps(equation, shown, variable, solutions)
    if polynomial.degree() == 2:
        return _quadratic_steps(equation, variable, solutions, polynomial)
    return None


def _terms(expression: sympy.Expr) -> list[sympy.Expr]:
    """The terms of a sum as typed, looking through the parser's nested additions."""
    if isinstance(expression, sympy.Add):
        return [term for argument in expression.args for term in _terms(argument)]
    return [expression]


def _was_tidied(typed: sympy.Expr, expanded: sympy.Expr) -> bool:
    """True if expanding removed brackets or merged like terms (not merely reordered)."""
    has_brackets = any(
        isinstance(node, (sympy.Mul, sympy.Pow)) and any(isinstance(argument, sympy.Add) for argument in node.args)
        for node in sympy.preorder_traversal(typed)
    )
    return has_brackets or len(_terms(typed)) != len(sympy.Add.make_args(expanded))


def _linear_steps(
    equation: sympy.Eq, shown: sympy.Eq, variable: sympy.Symbol, solutions: sympy.Set
) -> list[Step]:
    steps: list[Step] = []

    def add(description: str, step: sympy.Eq) -> None:
        steps.append(Step(description, sympy.latex(step), _same_solutions(step, variable, solutions)))

    lhs, rhs = sympy.expand(equation.lhs), sympy.expand(equation.rhs)
    if _was_tidied(shown.lhs, lhs) or _was_tidied(shown.rhs, rhs):
        add("Expand the brackets and combine like terms on each side.", _equation(lhs, rhs))

    left_coefficient, left_constant = lhs.coeff(variable, 1), lhs.coeff(variable, 0)
    right_coefficient, right_constant = rhs.coeff(variable, 1), rhs.coeff(variable, 0)
    coefficient = left_coefficient - right_coefficient
    constant = right_constant - left_constant

    if right_coefficient != 0 or left_constant != 0:
        moves = []
        if right_coefficient != 0:
            moves.append(f"{_move(right_coefficient * variable)} to bring the terms with {variable} to the left")
        if left_constant != 0:
            moves.append(f"{_move(left_constant)} to bring the numbers to the right")
        add(f"On both sides, {' and '.join(moves)}.", _equation(coefficient * variable, constant))

    if coefficient != 1:
        add(f"Divide both sides by {_text(coefficient)}.", _equation(variable, constant / coefficient))
    return steps


def _move(term: sympy.Expr) -> str:
    """'subtract 5' for +5, 'add 5' for -5."""
    negative = term.could_extract_minus_sign()
    return f"{'add' if negative else 'subtract'} {_text(-term if negative else term)}"


def _text(expression: sympy.Expr) -> str:
    """Plain-text form for use in a sentence: 4x rather than 4*x."""
    return sympy.sstr(expression).replace("*", "")


def _quadratic_steps(
    equation: sympy.Eq, variable: sympy.Symbol, solutions: sympy.Set, polynomial: sympy.Poly
) -> list[Step]:
    steps: list[Step] = []
    a, b, c = polynomial.all_coeffs()
    standard = _equation(polynomial.as_expr(), sympy.Integer(0))

    if sympy.latex(standard) != sympy.latex(equation):
        steps.append(
            Step(
                "Move every term to the left side to get the standard form ax² + bx + c = 0.",
                sympy.latex(standard),
                _same_solutions(standard, variable, solutions),
            )
        )

    discriminant = b**2 - 4 * a * c
    # sympy.discriminant computes it from the polynomial's resultant, not from this formula.
    steps.append(
        Step(
            f"Compute the discriminant b² − 4ac with a = {a}, b = {b}, c = {c}.",
            rf"\Delta = {sympy.latex(discriminant)}",
            sympy.discriminant(polynomial) == discriminant,
        )
    )

    if discriminant < 0:
        steps.append(
            Step(
                "The discriminant is negative, so there is no real solution.",
                rf"{sympy.latex(variable)} \in \emptyset",
                solutions == sympy.S.EmptySet,
            )
        )
        return steps

    root = sympy.sqrt(discriminant)
    roots = sorted({(-b - root) / (2 * a), (-b + root) / (2 * a)}, key=float)
    formula = rf"{sympy.latex(variable)} = \frac{{-b \pm \sqrt{{\Delta}}}}{{2a}}"
    values = r",\ ".join(rf"{sympy.latex(variable)} = {sympy.latex(value)}" for value in roots)
    note = "one repeated solution" if discriminant == 0 else "two solutions"
    steps.append(
        Step(
            f"Apply the quadratic formula. The discriminant is {'zero' if discriminant == 0 else 'positive'}, "
            f"so there {'is' if discriminant == 0 else 'are'} {note}.",
            rf"{formula} \;\Rightarrow\; {values}",
            sympy.FiniteSet(*roots) == solutions,
        )
    )
    return steps
