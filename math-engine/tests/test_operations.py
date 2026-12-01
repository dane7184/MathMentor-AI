import pytest
import sympy

from app.services.errors import MathInputError
from app.services.latex import parse
from app.services.operations import compute

x = sympy.Symbol("x")


def value(latex_result: str) -> sympy.Basic:
    """Parses a result back so tests compare mathematics, not LaTeX spelling."""
    return sympy.simplify(parse(latex_result.removesuffix(" + C")).doit())


def error_code(operation: str, source: str, variable: str | None = None) -> str:
    with pytest.raises(MathInputError) as error:
        compute(operation, source, variable)
    return error.value.code


# ------------------------------------------------------------------ solve


@pytest.mark.parametrize(
    ("source", "result"),
    [
        (r"2x+5=15", "x = 5"),
        (r"2(x+3)=4x", "x = 3"),
        (r"\frac{1}{2}x=4", "x = 8"),
        (r"1.5x=3", "x = 2"),
        (r"\sqrt{x+1}=3", "x = 8"),
        (r"\frac{1}{x}=2", r"x = \frac{1}{2}"),
        (r"x^2+2x+1=0", "x = -1"),
        (r"x^2-5x+6=0", r"x \in \left\{2, 3\right\}"),
        (r"\left|x-2\right|=3", r"x \in \left\{-1, 5\right\}"),
        (r"x^3-6x^2+11x-6=0", r"x \in \left\{1, 2, 3\right\}"),
        (r"x^2+1=0", r"x \in \emptyset"),
        (r"x+1=x+2", r"x \in \emptyset"),
        (r"2(x+1)=2x+2", r"x \in \mathbb{R}"),
        (r"2x+1>5", r"x \in \left(2, \infty\right)"),
        (r"x^2\le 4", r"x \in \left[-2, 2\right]"),
    ],
)
def test_solve_gives_a_verified_answer(source, result):
    computation = compute("solve", source)

    assert computation["result_latex"] == result
    assert computation["verified"] is True
    assert computation["variable"] == "x"
    assert computation["steps"][-1]["expression_latex"] == result
    assert all(step["verified"] for step in computation["steps"])


def test_solve_shows_each_step_of_a_linear_equation():
    steps = compute("solve", r"2(x+3)=4x+10")["steps"]

    assert [step["expression_latex"] for step in steps] == [
        "2 x + 6 = 4 x + 10",
        "- 2 x = 4",
        "x = -2",
    ]
    assert steps[0]["description"] == "Expand the brackets and combine like terms on each side."
    assert "subtract 4x" in steps[1]["description"] and "subtract 6" in steps[1]["description"]
    assert steps[2]["description"] == "Divide both sides by -2."
    assert all(step["verified"] for step in steps)


def test_solve_adds_instead_of_subtracting_a_negative_term():
    steps = compute("solve", r"3x-7=11")["steps"]

    assert "add 7" in steps[0]["description"]
    assert steps[0]["expression_latex"] == "3 x = 18"


def test_solve_shows_the_discriminant_and_formula_for_a_quadratic():
    steps = compute("solve", r"x^2=5x-6")["steps"]

    assert steps[0]["expression_latex"] == "x^{2} - 5 x + 6 = 0"
    assert steps[1]["expression_latex"] == r"\Delta = 1"
    assert "a = 1, b = -5, c = 6" in steps[1]["description"]
    assert "x = 2" in steps[2]["expression_latex"] and "x = 3" in steps[2]["expression_latex"]
    assert all(step["verified"] for step in steps)


def test_solve_explains_a_quadratic_without_real_solutions():
    steps = compute("solve", r"x^2+x+1=0")["steps"]

    assert steps[0]["expression_latex"] == r"\Delta = -3"
    assert steps[-1]["description"] == "The discriminant is negative, so there is no real solution."


def test_solve_gives_exact_irrational_roots():
    computation = compute("solve", r"x^2=2")

    assert computation["result_latex"] == r"x \in \left\{- \sqrt{2}, \sqrt{2}\right\}"
    assert computation["verified"] is True


def test_solve_handles_infinitely_many_solutions():
    computation = compute("solve", r"\sin x=0")

    assert r"\mathbb{Z}" in computation["result_latex"]
    assert computation["verified"] is True


def test_solve_for_a_chosen_variable_with_other_symbols():
    assert compute("solve", r"ax+b=0")["result_latex"] == r"x = - \frac{b}{a}"

    computation = compute("solve", r"a+b=3", variable="b")
    assert computation["result_latex"] == "b = 3 - a"
    assert computation["variable"] == "b"
    assert computation["verified"] is True


def test_solve_reports_what_it_cannot_do():
    assert error_code("solve", r"x^2-5x+6") == "NOT_AN_EQUATION"
    assert error_code("solve", r"a+b=3") == "AMBIGUOUS_VARIABLE"
    assert error_code("solve", r"x+1=2", variable="y") == "UNKNOWN_VARIABLE"
    assert error_code("solve", r"1=2") == "NO_VARIABLE"
    assert error_code("solve", r"e^x=x^2") == "CANNOT_COMPUTE"


# ------------------------------------------------------------------ rewriting


@pytest.mark.parametrize(
    ("operation", "source", "expected"),
    [
        ("simplify", r"\frac{x^2-1}{x-1}", x + 1),
        ("simplify", r"\sin^2 x+\cos^2 x", sympy.Integer(1)),
        ("simplify", r"2x+3x", 5 * x),
        ("expand", r"\left(x+1\right)^3", x**3 + 3 * x**2 + 3 * x + 1),
        ("factor", r"x^2-5x+6", (x - 2) * (x - 3)),
        ("factor", r"x^3-1", (x - 1) * (x**2 + x + 1)),
    ],
)
def test_rewriting_keeps_the_value_and_is_verified(operation, source, expected):
    computation = compute(operation, source)

    assert sympy.simplify(value(computation["result_latex"]) - expected) == 0
    assert computation["verified"] is True
    assert computation["operation"] == operation
    assert len(computation["steps"]) == 1


def test_factor_returns_the_factored_form_not_just_an_equal_expression():
    assert compute("factor", r"x^2-5x+6")["result_latex"] == r"\left(x - 3\right) \left(x - 2\right)"


def test_rewriting_rejects_equations_and_calculus():
    assert error_code("simplify", r"x=1") == "NOT_AN_EXPRESSION"
    assert error_code("expand", r"\int x\,dx") == "UNSUPPORTED_INPUT"


# ------------------------------------------------------------------ calculus


@pytest.mark.parametrize(
    ("source", "expected"),
    [
        (r"x^3", 3 * x**2),
        (r"x^3\sin x", 3 * x**2 * sympy.sin(x) + x**3 * sympy.cos(x)),
        (r"\ln x", 1 / x),
        (r"e^{2x}", 2 * sympy.exp(2 * x)),
        (r"\frac{d}{dx}\left(x^3\sin x\right)", 3 * x**2 * sympy.sin(x) + x**3 * sympy.cos(x)),
    ],
)
def test_differentiate(source, expected):
    computation = compute("differentiate", source)

    assert sympy.simplify(value(computation["result_latex"]) - expected) == 0
    assert computation["verified"] is True
    assert "numerical derivative" in computation["verification"]
    assert computation["variable"] == "x"


def test_differentiate_with_respect_to_a_chosen_variable():
    assert compute("differentiate", r"a x^2", variable="a")["result_latex"] == "x^{2}"
    assert error_code("differentiate", "5") == "NO_VARIABLE"


@pytest.mark.parametrize(
    ("source", "expected"),
    [
        (r"x^2", x**3 / 3),
        (r"x\cos x", x * sympy.sin(x) + sympy.cos(x)),
        (r"\frac{1}{x}", sympy.log(x)),
        (r"\int x^2\,dx", x**3 / 3),
    ],
)
def test_integrate_gives_an_antiderivative_with_the_constant(source, expected):
    computation = compute("integrate", source)

    assert computation["result_latex"].endswith(" + C")
    assert sympy.simplify(value(computation["result_latex"]) - expected) == 0
    assert computation["verified"] is True
    assert "gives back the integrand" in computation["verification"]


def test_integrate_reports_when_there_is_no_closed_form():
    assert error_code("integrate", r"x^x") == "CANNOT_COMPUTE"


@pytest.mark.parametrize(
    ("source", "result"),
    [
        (r"\int_0^1 x^2\,dx", r"\frac{1}{3}"),
        (r"\int_0^{\infty} e^{-x} dx", "1"),
        (r"\lim_{x\to0}\frac{\sin x}{x}", "1"),
        (r"\lim_{x\to\infty}\frac{2x+1}{x}", "2"),
        (r"\sum_{n=1}^{10} n^2", "385"),
        (r"3\cdot4+2", "14"),
        (r"\frac{1}{2}+\frac{1}{3}", r"\frac{5}{6}"),
        (r"\sqrt{16}+2^3", "12"),
        (r"1.5+2.25", r"\frac{15}{4}"),
        (r"5!", "120"),
        (r"x+x", "2 x"),
    ],
)
def test_evaluate_gives_a_verified_result(source, result):
    computation = compute("evaluate", source)

    assert computation["result_latex"] == result
    assert computation["verified"] is True


def test_evaluate_returns_an_unverified_result_when_no_independent_check_applies():
    computation = compute("evaluate", r"\sum_{n=1}^{\infty} \frac{1}{n^2}")

    assert computation["result_latex"] == r"\frac{\pi^{2}}{6}"
    assert computation["verified"] is False
    assert computation["verification"]
    assert computation["steps"][0]["verified"] is False


def test_evaluate_reports_undefined_and_unsupported_problems():
    assert error_code("evaluate", r"\frac{1}{0}") == "CANNOT_COMPUTE"
    assert error_code("evaluate", r"\lim_{x\to0}\frac{1}{x}") == "CANNOT_COMPUTE"
    assert error_code("evaluate", r"\lim_{x\to0}\sin\frac{1}{x}") == "CANNOT_COMPUTE"
    assert error_code("evaluate", r"\int_0^1 x^2 dx + 1") == "UNSUPPORTED_INPUT"
    assert error_code("evaluate", r"x=1") == "NOT_AN_EXPRESSION"


def test_compute_reports_the_problem_as_it_was_read():
    assert compute("solve", r"2x+5=15")["input_latex"] == "2 x + 5 = 15"
    assert compute("differentiate", r"x^3")["input_latex"] == r"\frac{d}{d x} x^{3}"
    assert compute("integrate", r"x^2")["input_latex"] == r"\int x^{2}\, dx"


def test_compute_rejects_an_unknown_operation():
    assert error_code("destroy", "x") == "UNSUPPORTED_INPUT"


def test_solve_combines_like_terms_as_a_step_but_not_a_mere_reordering():
    combined = compute("solve", r"2x+3x=10")["steps"]
    assert combined[0]["description"] == "Expand the brackets and combine like terms on each side."
    assert combined[0]["expression_latex"] == "5 x = 10"

    reordered = compute("solve", r"5+2x=15")["steps"]
    assert "Expand" not in reordered[0]["description"]


# ------------------------------------------------------------------ inspect


@pytest.mark.parametrize(
    ("source", "kind", "variables", "operations"),
    [
        (r"2x+5=15", "equation", ["x"], ["solve"]),
        (r"x+1=x+2", "equation", ["x"], ["solve"]),
        (r"2x+1>5", "inequality", ["x"], ["solve"]),
        (r"a x+b=0", "equation", ["a", "b", "x"], ["solve"]),
        (r"x^2-5x+6", "expression", ["x"], ["simplify", "expand", "factor", "differentiate", "integrate"]),
        (r"\int_0^1 x^2\,dx", "expression", [], ["evaluate"]),
        (r"\frac{d}{dx}\left(x^3\right)", "expression", ["x"], ["evaluate"]),
        (r"3\cdot4+2", "expression", [], ["evaluate"]),
    ],
)
def test_inspect_describes_a_problem_without_solving_it(source, kind, variables, operations):
    from app.services.operations import inspect

    description = inspect(source)

    assert description["kind"] == kind
    assert description["variables"] == variables
    assert description["operations"] == operations
    assert description["input_latex"]


def test_inspect_rejects_what_compute_would_reject_as_unreadable():
    from app.services.operations import inspect

    for source, code in [(r"x+", "INCOMPLETE_INPUT"), (r"\foo x", "UNSUPPORTED_INPUT"), (r"9^{9^{9}}", "CANNOT_COMPUTE")]:
        with pytest.raises(MathInputError) as error:
            inspect(source)
        assert error.value.code == code


def test_every_operation_inspect_suggests_can_be_computed():
    from app.services.operations import inspect

    for source in [r"2x+5=15", r"x^2\le 4", r"x^2-5x+6", r"\int_0^1 x^2\,dx", r"\frac{1}{2}+\frac{1}{3}"]:
        for operation in inspect(source)["operations"]:
            assert compute(operation, source)["result_latex"]


@pytest.mark.parametrize(
    ("operation", "source", "expected"),
    [
        ("solve", r"x^2-5x+6=0", "x^{2} - 5 x + 6 = 0"),
        ("factor", r"x^2-5x+6", "x^{2} - 5 x + 6"),
        ("solve", r"2(x+3)=4x+10", r"2 \left(x + 3\right) = 4 x + 10"),
        ("simplify", r"\frac{x^2-1}{x-1}", r"\frac{x^{2} - 1}{x - 1}"),
        # SymPy prints the terms of a sum in its own order; nothing is computed.
        ("evaluate", r"3\cdot4+2", r"2 + 3 \cdot 4"),
        ("evaluate", r"1+2+3+4", "1 + 2 + 3 + 4"),
        ("evaluate", r"\int_0^1 x^2+x+1\,dx", r"\int\limits_{0}^{1} \left(x^{2} + x + 1\right)\, dx"),
    ],
)
def test_the_problem_is_echoed_unevaluated_and_without_brackets_nobody_wrote(operation, source, expected):
    assert compute(operation, source)["input_latex"] == expected
