"""The checks must catch wrong answers, not only accept right ones."""

import sympy

from app.services import verification

x = sympy.Symbol("x")


def test_equivalent_expressions_detects_a_wrong_rewrite():
    assert verification.equivalent_expressions((x + 1) ** 2, x**2 + 2 * x + 1).verified
    assert not verification.equivalent_expressions((x + 1) ** 2, x**2 + 1).verified
    assert not verification.equivalent_expressions(sympy.Integer(14), sympy.Integer(15)).verified


def test_equivalent_expressions_ignores_points_where_the_original_is_undefined():
    # (x^2 - 1)/(x - 1) is undefined at x = 1 but equals x + 1 everywhere else.
    assert verification.equivalent_expressions((x**2 - 1) / (x - 1), x + 1).verified


def test_roots_satisfy_detects_a_wrong_root():
    equation = sympy.Eq(x**2 - 5 * x + 6, 0)

    assert verification.roots_satisfy(equation, x, [sympy.Integer(2), sympy.Integer(3)]).verified
    wrong = verification.roots_satisfy(equation, x, [sympy.Integer(2), sympy.Integer(4)])
    assert not wrong.verified
    assert "x = 4" in wrong.detail


def test_roots_satisfy_accepts_roots_that_need_numeric_confirmation():
    equation = sympy.Eq(x**2, 2)

    assert verification.roots_satisfy(equation, x, [sympy.sqrt(2), -sympy.sqrt(2)]).verified


def test_solution_set_matches_detects_a_wrong_interval_or_boundary():
    inequality = 2 * x + 1 > 5

    assert verification.solution_set_matches(inequality, x, sympy.Interval.open(2, sympy.oo)).verified
    assert not verification.solution_set_matches(inequality, x, sympy.Interval.open(3, sympy.oo)).verified
    # Right endpoint, wrong inclusion: x = 2 does not satisfy a strict inequality.
    assert not verification.solution_set_matches(inequality, x, sympy.Interval(2, sympy.oo)).verified


def test_solution_set_matches_detects_a_wrong_claim_of_no_solution():
    assert verification.solution_set_matches(sympy.Eq(x**2 + 1, 0), x, sympy.S.EmptySet).verified
    assert not verification.solution_set_matches(sympy.Eq(x**2, 4), x, sympy.S.EmptySet).verified
    assert not verification.solution_set_matches(sympy.Eq(x**2, 4), x, sympy.S.Reals).verified


def test_derivative_matches_detects_a_wrong_derivative():
    assert verification.derivative_matches(x**3, x, 3 * x**2).verified
    assert not verification.derivative_matches(x**3, x, 3 * x).verified
    assert not verification.derivative_matches(sympy.sin(x), x, -sympy.cos(x)).verified


def test_antiderivative_matches_detects_a_wrong_antiderivative():
    assert verification.antiderivative_matches(x * sympy.cos(x), x, x * sympy.sin(x) + sympy.cos(x)).verified
    assert not verification.antiderivative_matches(x * sympy.cos(x), x, x * sympy.sin(x)).verified


def test_definite_integral_matches_detects_a_wrong_value():
    integral = sympy.Integral(x**2, (x, 0, 1))

    assert verification.definite_integral_matches(integral, sympy.Rational(1, 3)).verified
    assert not verification.definite_integral_matches(integral, sympy.Rational(1, 2)).verified


def test_limit_matches_detects_a_wrong_limit():
    limit = sympy.Limit(sympy.sin(x) / x, x, 0, "+-")

    assert verification.limit_matches(limit, sympy.Integer(1)).verified
    assert not verification.limit_matches(limit, sympy.Integer(0)).verified
    assert verification.limit_matches(sympy.Limit((2 * x + 1) / x, x, sympy.oo), sympy.Integer(2)).verified


def test_limit_matches_checks_both_sides_of_a_two_sided_limit():
    # |x|/x tends to 1 from the right and -1 from the left.
    limit = sympy.Limit(sympy.Abs(x) / x, x, 0, "+-")

    assert not verification.limit_matches(limit, sympy.Integer(1)).verified
    assert verification.limit_matches(sympy.Limit(sympy.Abs(x) / x, x, 0, "+"), sympy.Integer(1)).verified


def test_sum_matches_detects_a_wrong_total():
    n = sympy.Symbol("n")
    total = sympy.Sum(n**2, (n, 1, 10))

    assert verification.sum_matches(total, sympy.Integer(385)).verified
    assert not verification.sum_matches(total, sympy.Integer(384)).verified
    assert not verification.sum_matches(sympy.Sum(1 / n**2, (n, 1, sympy.oo)), sympy.pi**2 / 6).verified
