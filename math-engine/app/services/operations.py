"""The operations the engine can perform on a parsed problem.

`compute` is the single entry point. It returns plain data (no SymPy objects) so the
result can cross a process boundary and be serialised as JSON.
"""

from dataclasses import asdict, dataclass, field
from typing import Callable

import sympy
from sympy.core.relational import Relational

from app.services import latex, verification
from app.services.errors import MathInputError
from app.services.steps import Step, polynomial_equation_steps
from app.services.verification import Verification

OPERATIONS = ("solve", "simplify", "expand", "factor", "differentiate", "integrate", "evaluate")


@dataclass(frozen=True)
class Computation:
    operation: str
    input_latex: str
    result_latex: str
    verified: bool
    verification: str
    variable: str | None = None
    steps: list[Step] = field(default_factory=list)


def compute(operation: str, source: str, variable: str | None = None) -> dict:
    """Runs one operation on a LaTeX problem and returns the result as a dict."""
    if operation not in OPERATIONS:
        raise MathInputError("UNSUPPORTED_INPUT", f"Unknown operation '{operation}'.")
    # `shown` is the problem as typed, used for display and as the reference when checking
    # a result; `problem` is the same thing in the form SymPy's algorithms need.
    shown = latex.parse(source)
    try:
        problem = latex.normalize(shown)
        computation = _HANDLERS[operation](problem, shown, variable)
    except MathInputError:
        raise
    except MemoryError as exc:
        raise MathInputError("CANNOT_COMPUTE", "The numbers in this problem are too large to work with.") from exc
    except (NotImplementedError, ValueError, TypeError, ArithmeticError, RecursionError, AttributeError) as exc:
        raise MathInputError("CANNOT_COMPUTE", "The engine could not work this problem out.") from exc
    return asdict(computation)


def inspect(source: str) -> dict:
    """Reads a problem without working on it: what kind of thing it is and what can be done.

    Raises MathInputError exactly when `compute` would reject the input as unreadable, so
    a caller can find that out before choosing an operation.
    """
    shown = latex.parse(source)
    problem = latex.normalize(shown)
    if isinstance(problem, Relational):
        kind = "equation" if isinstance(problem, sympy.Eq) else "inequality"
        operations = ["solve"]
    elif _unevaluated(problem) or not problem.free_symbols:
        kind = "expression"
        operations = ["evaluate"]
    else:
        kind = "expression"
        operations = ["simplify", "expand", "factor", "differentiate", "integrate"]
    return {
        "input_latex": _as_typed(shown),
        "kind": kind,
        "variables": sorted(symbol.name for symbol in problem.free_symbols),
        "operations": operations,
    }


_TASKS = {"compute": compute, "inspect": inspect}


def run_task(task: str, *arguments):
    """Entry point for worker processes: runs one of the engine's tasks by name."""
    return _TASKS[task](*arguments)


# ---------------------------------------------------------------- helpers


def _choose_variable(parsed: sympy.Basic, requested: str | None) -> sympy.Symbol:
    symbols = sorted(parsed.free_symbols, key=lambda symbol: symbol.name)
    if requested:
        for symbol in symbols:
            if symbol.name == requested:
                return symbol
        raise MathInputError("UNKNOWN_VARIABLE", f"The problem does not contain the variable '{requested}'.")
    if not symbols:
        raise MathInputError("NO_VARIABLE", "The problem has no variable to work with.")
    if len(symbols) == 1:
        return symbols[0]
    for symbol in symbols:
        if symbol.name == "x":
            return symbol
    names = ", ".join(symbol.name for symbol in symbols)
    raise MathInputError("AMBIGUOUS_VARIABLE", f"The problem has several variables ({names}). Choose one.")


def _require_expression(parsed: sympy.Basic, action: str) -> sympy.Expr:
    if isinstance(parsed, Relational):
        raise MathInputError("NOT_AN_EXPRESSION", f"Only an expression can be {action}, not an equation or inequality.")
    return parsed


def _as_typed(shown: sympy.Basic) -> str:
    """LaTeX of the problem as it was entered."""
    return sympy.latex(latex.presentable(shown))


def _unevaluated(result: sympy.Basic) -> bool:
    return bool(result.atoms(sympy.Integral, sympy.Derivative, sympy.Limit, sympy.Sum))


def _result_step(description: str, result_latex: str, check: Verification) -> Step:
    return Step(description, result_latex, check.verified)


# ---------------------------------------------------------------- solve


def _solve(parsed: sympy.Basic, shown: sympy.Basic, requested: str | None) -> Computation:
    if not isinstance(parsed, Relational):
        raise MathInputError("NOT_AN_EQUATION", "There is nothing to solve. Enter an equation or an inequality.")
    variable = _choose_variable(parsed, requested)
    solutions = sympy.solveset(parsed, variable, domain=sympy.S.Reals)
    if isinstance(solutions, sympy.Intersection) and sympy.S.Reals in solutions.args:
        # "x = 3 - y, provided that is real". Other symbols are taken to be real numbers.
        rest = [part for part in solutions.args if part != sympy.S.Reals]
        if len(rest) == 1 and isinstance(rest[0], sympy.FiniteSet):
            solutions = rest[0]

    if isinstance(solutions, sympy.ConditionSet) or solutions.atoms(sympy.ConditionSet):
        raise MathInputError("CANNOT_COMPUTE", "The engine could not solve this in closed form.")

    name = sympy.latex(variable)
    steps: list[Step] = []
    if isinstance(solutions, sympy.FiniteSet):
        roots = sorted(solutions, key=sympy.default_sort_key)
        check = verification.roots_satisfy(parsed, variable, roots)
        if len(roots) == 1:
            result_latex = f"{name} = {sympy.latex(roots[0])}"
        else:
            result_latex = rf"{name} \in {sympy.latex(solutions)}"
        if isinstance(parsed, sympy.Eq):
            steps = polynomial_equation_steps(parsed, shown, variable, solutions) or []
        description = "Solve the equation." if not steps else "State the solution."
    elif solutions == sympy.S.EmptySet:
        check = verification.solution_set_matches(parsed, variable, solutions)
        result_latex = rf"{name} \in \emptyset"
        if isinstance(parsed, sympy.Eq):
            steps = polynomial_equation_steps(parsed, shown, variable, solutions) or []
        description = "No real number satisfies this."
    elif solutions == sympy.S.Reals:
        check = verification.solution_set_matches(parsed, variable, solutions)
        result_latex = rf"{name} \in \mathbb{{R}}"
        description = "Every real number satisfies this."
    elif solutions.atoms(sympy.ImageSet):
        # Infinitely many solutions in a pattern, e.g. sin x = 0. Check the first few.
        samples = [value for value in _take(solutions, 6)]
        check = (
            verification.roots_satisfy(parsed, variable, samples)
            if samples
            else Verification.failed("The solutions could not be listed to check them.")
        )
        if check.verified:
            check = Verification.passed(f"{len(samples)} of the solutions were substituted back in and satisfy it.")
        result_latex = rf"{name} \in {sympy.latex(solutions)}"
        description = "The solutions repeat in a pattern."
    else:
        check = verification.solution_set_matches(parsed, variable, solutions)
        result_latex = rf"{name} \in {sympy.latex(solutions)}"
        description = "Solve for the values that satisfy this."

    if not steps or steps[-1].expression_latex != result_latex:
        steps.append(_result_step(description, result_latex, check))
    return Computation(
        operation="solve",
        input_latex=_as_typed(shown),
        result_latex=result_latex,
        verified=check.verified,
        verification=check.detail,
        variable=variable.name,
        steps=steps,
    )


def _take(solutions: sympy.Set, count: int) -> list[sympy.Expr]:
    values = []
    for value in solutions:
        values.append(value)
        if len(values) == count:
            break
    return values


# ---------------------------------------------------------------- rewriting


def _rewrite(
    operation: str, transform: Callable[[sympy.Expr], sympy.Expr], description: str, action: str
) -> Callable[[sympy.Basic, sympy.Basic, str | None], Computation]:
    def handler(parsed: sympy.Basic, shown: sympy.Basic, requested: str | None) -> Computation:
        expression = _require_expression(parsed, action)
        if _unevaluated(expression):
            raise MathInputError(
                "UNSUPPORTED_INPUT", f"Use 'evaluate' for a derivative, integral, limit or sum; it cannot be {action}."
            )
        result = transform(expression)
        check = verification.equivalent_expressions(shown, result)
        result_latex = sympy.latex(result)
        return Computation(
            operation=operation,
            input_latex=_as_typed(shown),
            result_latex=result_latex,
            verified=check.verified,
            verification=check.detail,
            steps=[_result_step(description, result_latex, check)],
        )

    return handler


# ---------------------------------------------------------------- calculus


def _derivative(expression: sympy.Expr, variable: sympy.Symbol) -> tuple[sympy.Expr, Verification]:
    result = sympy.simplify(sympy.diff(expression, variable))
    return result, verification.derivative_matches(expression, variable, result)


def _differentiate(parsed: sympy.Basic, shown: sympy.Basic, requested: str | None) -> Computation:
    expression = _require_expression(parsed, "differentiated")
    if isinstance(expression, sympy.Derivative):
        return _evaluate(expression, shown, requested)
    if _unevaluated(expression):
        raise MathInputError("UNSUPPORTED_INPUT", "Evaluate the integral, limit or sum first, then differentiate.")
    variable = _choose_variable(expression, requested)
    result, check = _derivative(expression, variable)
    result_latex = sympy.latex(result)
    return Computation(
        operation="differentiate",
        input_latex=_as_typed(sympy.Derivative(shown, variable)),
        result_latex=result_latex,
        verified=check.verified,
        verification=check.detail,
        variable=variable.name,
        steps=[_result_step(f"Differentiate with respect to {variable}.", result_latex, check)],
    )


def _antiderivative(integrand: sympy.Expr, variable: sympy.Symbol) -> tuple[sympy.Expr, Verification]:
    result = sympy.integrate(integrand, variable)
    if result.has(sympy.Integral):
        raise MathInputError("CANNOT_COMPUTE", "The engine could not find an antiderivative in closed form.")
    return result, verification.antiderivative_matches(integrand, variable, result)


def _integrate(parsed: sympy.Basic, shown: sympy.Basic, requested: str | None) -> Computation:
    expression = _require_expression(parsed, "integrated")
    if isinstance(expression, sympy.Integral):
        return _evaluate(expression, shown, requested)
    if _unevaluated(expression):
        raise MathInputError("UNSUPPORTED_INPUT", "Evaluate the derivative, limit or sum first, then integrate.")
    variable = _choose_variable(expression, requested) if expression.free_symbols else sympy.Symbol("x")
    result, check = _antiderivative(expression, variable)
    result_latex = f"{sympy.latex(result)} + C"
    return Computation(
        operation="integrate",
        input_latex=_as_typed(sympy.Integral(shown, variable)),
        result_latex=result_latex,
        verified=check.verified,
        verification=check.detail,
        variable=variable.name,
        steps=[_result_step(f"Integrate with respect to {variable}.", result_latex, check)],
    )


def _evaluate(parsed: sympy.Basic, shown: sympy.Basic, requested: str | None) -> Computation:
    expression = _require_expression(parsed, "evaluated")
    variable: sympy.Symbol | None = None
    suffix = ""

    if isinstance(expression, sympy.Derivative) and len(expression.variable_count) == 1:
        variable, order = expression.variable_count[0]
        if order != 1 or _unevaluated(expression.expr):
            raise MathInputError("UNSUPPORTED_INPUT", "Only a single first derivative can be evaluated.")
        result, check = _derivative(expression.expr, variable)
        description = f"Differentiate with respect to {variable}."
    elif isinstance(expression, sympy.Integral) and len(expression.limits) == 1:
        if _unevaluated(expression.function):
            raise MathInputError("UNSUPPORTED_INPUT", "Nested integrals and derivatives are not supported yet.")
        variable = expression.limits[0][0]
        if len(expression.limits[0]) == 1:
            result, check = _antiderivative(expression.function, variable)
            suffix = " + C"
            description = f"Integrate with respect to {variable}."
        else:
            result = sympy.simplify(expression.doit())
            if result.has(sympy.Integral):
                raise MathInputError("CANNOT_COMPUTE", "The engine could not evaluate this integral in closed form.")
            check = verification.definite_integral_matches(expression, result)
            description = "Evaluate the definite integral."
    elif isinstance(expression, sympy.Limit):
        variable = expression.args[1]
        result = sympy.simplify(expression.doit())
        if result.has(sympy.Limit):
            raise MathInputError("CANNOT_COMPUTE", "The engine could not evaluate this limit.")
        if result.has(sympy.AccumBounds, sympy.zoo, sympy.nan):
            raise MathInputError("CANNOT_COMPUTE", "This limit does not exist.")
        check = verification.limit_matches(expression, result)
        description = f"Evaluate the limit as {variable} approaches {sympy.sstr(expression.args[2])}."
    elif isinstance(expression, sympy.Sum):
        result = sympy.simplify(expression.doit())
        if result.has(sympy.Sum):
            raise MathInputError("CANNOT_COMPUTE", "The engine could not evaluate this sum in closed form.")
        check = verification.sum_matches(expression, result)
        description = "Evaluate the sum."
    elif _unevaluated(expression):
        raise MathInputError(
            "UNSUPPORTED_INPUT",
            "Enter a single derivative, integral, limit or sum on its own, without other terms around it.",
        )
    else:
        result = sympy.simplify(expression)
        check = verification.equivalent_expressions(shown, result)
        description = "Evaluate the expression." if not expression.free_symbols else "Simplify the expression."

    if result.has(sympy.zoo, sympy.nan):
        raise MathInputError("CANNOT_COMPUTE", "The result is undefined (for example, a division by zero).")

    result_latex = sympy.latex(result) + suffix
    return Computation(
        operation="evaluate",
        input_latex=_as_typed(shown),
        result_latex=result_latex,
        verified=check.verified,
        verification=check.detail,
        variable=variable.name if variable is not None else None,
        steps=[_result_step(description, result_latex, check)],
    )


_HANDLERS: dict[str, Callable[[sympy.Basic, sympy.Basic, str | None], Computation]] = {
    "solve": _solve,
    "simplify": _rewrite("simplify", sympy.simplify, "Simplify the expression.", "simplified"),
    "expand": _rewrite("expand", sympy.expand, "Expand the expression.", "expanded"),
    "factor": _rewrite("factor", sympy.factor, "Factor the expression.", "factored"),
    "differentiate": _differentiate,
    "integrate": _integrate,
    "evaluate": _evaluate,
}
