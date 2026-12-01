import pytest
import sympy

from app.services.errors import MathInputError
from app.services.latex import normalize, parse

x, y, n = sympy.symbols("x y n")


def parsed(source: str) -> sympy.Basic:
    return normalize(parse(source))


@pytest.mark.parametrize(
    ("source", "expected"),
    [
        (r"2x+5", 2 * x + 5),
        (r"\frac{x^2-1}{x-1}", (x**2 - 1) / (x - 1)),
        (r"\left(x+1\right)^2", (x + 1) ** 2),
        (r"\mleft(x+1\mright)^2", (x + 1) ** 2),
        (r"\dfrac{1}{2}x", x / 2),
        (r"\sqrt{x+1}", sympy.sqrt(x + 1)),
        (r"\sqrt[3]{x}", sympy.cbrt(x)),
        (r"\left|x-2\right|", sympy.Abs(x - 2)),
        (r"3\cdot4+2", sympy.Integer(14)),
        (r"6\div2", sympy.Integer(3)),
        (r"\sin^2 x+\cos^2 x", sympy.sin(x) ** 2 + sympy.cos(x) ** 2),
        (r"\ln x", sympy.log(x)),
        (r"x\,y", x * y),
    ],
)
def test_parses_expressions(source, expected):
    assert parsed(source) == expected


def test_reads_e_and_pi_as_the_constants():
    assert parsed(r"e^{2x}") == sympy.exp(2 * x)
    assert parsed(r"\exponentialE^{x}") == sympy.exp(x)
    assert parsed(r"\pi x^2") == sympy.pi * x**2


def test_turns_decimals_into_exact_fractions():
    assert parsed(r"1.5x") == sympy.Rational(3, 2) * x
    assert not parse(r"0.1+0.2").atoms(sympy.Float)


def test_parses_calculus_without_carrying_it_out():
    assert parsed(r"\frac{d}{dx}\left(x^3\right)") == sympy.Derivative(x**3, x)
    assert parsed(r"\int_0^1 x^2\,dx") == sympy.Integral(x**2, (x, 0, 1))
    assert parsed(r"\int x^2\,\mathrm{d}x") == sympy.Integral(x**2, x)
    assert parsed(r"\int x^2 \differentialD x") == sympy.Integral(x**2, x)
    assert parsed(r"\sum_{n=1}^{10} n^2") == sympy.Sum(n**2, (n, 1, 10))
    assert isinstance(parsed(r"\lim_{x\to0}\frac{\sin x}{x}"), sympy.Limit)


def test_keeps_relations_as_relations():
    equation = parsed(r"2x+5=15")
    assert isinstance(equation, sympy.Eq)
    assert (equation.lhs, equation.rhs) == (2 * x + 5, 15)
    assert isinstance(parsed(r"x\le 3"), sympy.LessThan)
    assert isinstance(parsed(r"2x+1>5"), sympy.StrictGreaterThan)


@pytest.mark.parametrize("source", [r"x+1=x+2", r"x=x", r"2(x+1)=2x+2"])
def test_keeps_an_equation_whose_sides_cancel(source):
    equation = parsed(source)
    assert isinstance(equation, sympy.Eq)
    assert x in equation.free_symbols


def test_accepts_greek_letters_and_subscripts():
    assert parsed(r"\theta+\alpha").free_symbols == set(sympy.symbols("theta alpha"))
    assert len(parsed(r"x_1+x_{2}").free_symbols) == 2


@pytest.mark.parametrize(
    ("source", "code"),
    [
        ("", "EMPTY_INPUT"),
        ("   ", "EMPTY_INPUT"),
        (r"x+", "INCOMPLETE_INPUT"),
        (r"=5", "INCOMPLETE_INPUT"),
        (r"x \le", "INCOMPLETE_INPUT"),
        (r"\frac{1}{", "INCOMPLETE_INPUT"),
        (r"(x+1", "INCOMPLETE_INPUT"),
        (r"x+1)", "INCOMPLETE_INPUT"),
        (r"|x-2", "INCOMPLETE_INPUT"),
        (r"\frac{\placeholder{}}{2}", "INCOMPLETE_INPUT"),
        (r"\begin{cases}x+y=7\\x-y=1\end{cases}", "UNSUPPORTED_INPUT"),
        (r"\foo x", "UNSUPPORTED_INPUT"),
        (r"x\ne2", "UNSUPPORTED_INPUT"),
        (r"x=\{1\}", "UNSUPPORTED_INPUT"),
        (r"x\pm1", "UNSUPPORTED_INPUT"),
        (r"\text{solve } x", "UNSUPPORTED_INPUT"),
        (r"f(x)", "UNSUPPORTED_INPUT"),
        (r"\frac{d^2}{dx^2}x^3", "UNSUPPORTED_INPUT"),
        (r"\imaginaryI+1", "UNSUPPORTED_INPUT"),
        ("x" * 2001, "UNSUPPORTED_INPUT"),
        (r"x==2", "INVALID_LATEX"),
    ],
)
def test_rejects_input_it_does_not_fully_understand(source, code):
    with pytest.raises(MathInputError) as error:
        parse(source)
    assert error.value.code == code
    assert error.value.message


def test_left_is_not_mistaken_for_a_leading_less_or_equal():
    assert parsed(r"\left(x\right)") == x


def test_refuses_astronomically_large_powers_instead_of_computing_them():
    with pytest.raises(MathInputError) as error:
        normalize(parse(r"9^{9^{9}}"))
    assert error.value.code == "CANNOT_COMPUTE"


def test_a_variable_followed_by_brackets_is_a_product():
    assert parsed(r"x(x+1)") == x * (x + 1)
    assert parsed(r"2x\left(x-3\right)=0").lhs == 2 * x * (x - 3)
    assert parsed(r"y(x+1)") == y * (x + 1)
    assert parsed(r"x(x(x+1))") == x * (x * (x + 1))


def test_named_functions_are_still_rejected():
    for source in (r"f(x)", r"g(x)=2x", r"x(a, b)"):
        with pytest.raises(MathInputError) as error:
            parse(source)
        assert error.value.code == "UNSUPPORTED_INPUT"


@pytest.mark.parametrize(
    "expression",
    [
        x**2 * (x * sympy.cos(x) + 3 * sympy.sin(x)),
        4 * x * (2 * sympy.log(x) + 1),
        (3 * x - 1) * sympy.exp(3 * x) / 9,
        x * sympy.sin(3 * x) / 3 + sympy.cos(3 * x) / 9,
        4 * (-x**2 - x + 1) / (x**4 + 2 * x**2 + 1),
        sympy.sqrt(x + 1) / (x - 2),
        sympy.Abs(x - 2) + sympy.Rational(5, 3),
    ],
)
def test_reads_back_what_the_engine_itself_prints(expression):
    assert sympy.simplify(parsed(sympy.latex(expression)) - expression) == 0
