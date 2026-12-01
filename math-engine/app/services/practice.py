"""Practice questions and the checking of students' answers to them.

Questions are built from templates with random numbers. A template only writes the
question; the answer comes from the same `compute` path as every other result, and a
question is used only if that answer passed its independent check. No language model is
involved, so a practice answer key cannot be wrong in a way the engine did not catch.
"""

import random
import re
from typing import Callable

import sympy

from app.services import latex, verification
from app.services.errors import MathInputError
from app.services.operations import compute

TOPICS = ("linear_equations", "quadratic_equations", "expanding", "factoring", "derivatives", "integrals")
DIFFICULTIES = ("easy", "medium", "hard")
MAX_QUESTIONS = 20

x = sympy.Symbol("x")

Template = Callable[[random.Random], str]


def _nonzero(rng: random.Random, low: int, high: int) -> int:
    value = 0
    while value == 0:
        value = rng.randint(low, high)
    return value


def _equation(lhs: sympy.Expr, rhs: sympy.Expr) -> str:
    return f"{sympy.latex(lhs)} = {sympy.latex(rhs)}"


def _product(*factors: sympy.Expr) -> str:
    """LaTeX of a product left unexpanded, e.g. (x + 1)(x - 2)."""
    return sympy.latex(sympy.Mul(*factors, evaluate=False))


# Each template returns the question as LaTeX. Numbers are chosen so that answers at
# "easy" are integers, and get less tidy as the difficulty rises.


def _linear(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        solution, a, b = rng.randint(-9, 9), rng.randint(2, 9), _nonzero(rng, -9, 9)
        return _equation(a * x + b, sympy.Integer(a * solution + b))

    def medium(rng: random.Random) -> str:
        solution, a = rng.randint(-9, 9), rng.randint(3, 9)
        c = rng.choice([value for value in range(1, 9) if value != a])
        b = _nonzero(rng, -9, 9)
        return _equation(a * x + b, c * x + (a - c) * solution + b)

    def hard(rng: random.Random) -> str:
        a, b, c = rng.randint(2, 6), _nonzero(rng, -6, 6), rng.randint(2, 9)
        c = c if c != a else c + 1
        return f"{_product(sympy.Integer(a), x + b)} = {sympy.latex(c * x + _nonzero(rng, -9, 9))}"

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


def _quadratic(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        r1, r2 = rng.randint(-7, 7), rng.randint(-7, 7)
        return _equation(sympy.expand((x - r1) * (x - r2)), sympy.Integer(0))

    def medium(rng: random.Random) -> str:
        a, m, n = rng.randint(2, 4), _nonzero(rng, -7, 7), rng.randint(-6, 6)
        return _equation(sympy.expand((a * x - m) * (x - n)), sympy.Integer(0))

    def hard(rng: random.Random) -> str:
        # Roots are irrational: the discriminant is positive and not a perfect square.
        while True:
            b, c = rng.randint(-8, 8), rng.randint(-8, 8)
            discriminant = b * b - 4 * c
            if discriminant > 0 and sympy.sqrt(discriminant).is_integer is False:
                return _equation(x**2 + b * x + c, sympy.Integer(0))

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


def _expanding(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        return _product(x + _nonzero(rng, -9, 9), x + _nonzero(rng, -9, 9))

    def medium(rng: random.Random) -> str:
        return _product(rng.randint(2, 5) * x + _nonzero(rng, -7, 7), rng.randint(2, 5) * x + _nonzero(rng, -7, 7))

    def hard(rng: random.Random) -> str:
        if rng.random() < 0.5:
            return sympy.latex(sympy.Pow(x + _nonzero(rng, -4, 4), 3, evaluate=False))
        return _product(x + _nonzero(rng, -5, 5), x**2 + _nonzero(rng, -5, 5) * x + _nonzero(rng, -5, 5))

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


def _factoring(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        return sympy.latex(sympy.expand((x + _nonzero(rng, -8, 8)) * (x + _nonzero(rng, -8, 8))))

    def medium(rng: random.Random) -> str:
        if rng.random() < 0.3:
            a, b = rng.randint(1, 5), rng.randint(1, 9)
            return sympy.latex(sympy.expand((a * x - b) * (a * x + b)))
        return sympy.latex(sympy.expand((rng.randint(2, 4) * x + _nonzero(rng, -6, 6)) * (x + _nonzero(rng, -6, 6))))

    def hard(rng: random.Random) -> str:
        roots = rng.sample([value for value in range(-5, 6) if value != 0], 3)
        return sympy.latex(sympy.expand((x - roots[0]) * (x - roots[1]) * (x - roots[2])))

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


def _derivatives(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        return sympy.latex(
            rng.randint(2, 9) * x ** rng.randint(2, 5) + _nonzero(rng, -9, 9) * x + rng.randint(-9, 9)
        )

    def medium(rng: random.Random) -> str:
        a, n = rng.randint(2, 6), rng.randint(2, 4)
        return sympy.latex(
            rng.choice([a * x**n * sympy.sin(x), a * x**n * sympy.cos(x), x**n * sympy.exp(a * x), a * x**n * sympy.log(x)])
        )

    def hard(rng: random.Random) -> str:
        a, b = rng.randint(2, 5), rng.randint(1, 7)
        return sympy.latex(
            rng.choice(
                [sympy.sin(a * x**2 + b), sympy.log(a * x**2 + b), sympy.exp(a * x) * sympy.cos(b * x), (a * x + b) / (x**2 + 1)]
            )
        )

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


def _integrals(difficulty: str) -> Template:
    def easy(rng: random.Random) -> str:
        n = rng.randint(1, 4)
        # Coefficients divisible by the new exponents keep the antiderivative free of fractions.
        return sympy.latex((n + 1) * rng.randint(1, 4) * x**n + 2 * _nonzero(rng, -5, 5) * x + rng.randint(-9, 9))

    def medium(rng: random.Random) -> str:
        a, b = rng.randint(2, 6), rng.randint(2, 5)
        return sympy.latex(rng.choice([a * sympy.cos(b * x), a * sympy.sin(b * x), a * sympy.exp(b * x), a / x]))

    def hard(rng: random.Random) -> str:
        a = rng.randint(2, 4)
        return sympy.latex(rng.choice([x * sympy.exp(a * x), x * sympy.cos(a * x), x * sympy.sin(a * x), x**2 * sympy.log(x)]))

    return {"easy": easy, "medium": medium, "hard": hard}[difficulty]


# topic -> (operation performed, instruction shown to the student, template factory)
_TOPICS: dict[str, tuple[str, str, Callable[[str], Template]]] = {
    "linear_equations": ("solve", "Solve for x.", _linear),
    "quadratic_equations": ("solve", "Solve for x. Give every real solution.", _quadratic),
    "expanding": ("expand", "Expand and simplify.", _expanding),
    "factoring": ("factor", "Factor completely.", _factoring),
    "derivatives": ("differentiate", "Differentiate with respect to x.", _derivatives),
    "integrals": ("integrate", "Find an antiderivative with respect to x.", _integrals),
}


def generate(topic: str, difficulty: str, count: int, seed: int | None = None) -> dict:
    """Generates distinct practice questions with engine-verified answers."""
    if topic not in _TOPICS:
        raise MathInputError("UNSUPPORTED_INPUT", f"Unknown practice topic '{topic}'.")
    if difficulty not in DIFFICULTIES:
        raise MathInputError("UNSUPPORTED_INPUT", f"Unknown difficulty '{difficulty}'.")
    if not 1 <= count <= MAX_QUESTIONS:
        raise MathInputError("UNSUPPORTED_INPUT", f"Ask for between 1 and {MAX_QUESTIONS} questions.")

    operation, instruction, factory = _TOPICS[topic]
    template = factory(difficulty)
    rng = random.Random(seed)
    questions: list[dict] = []
    seen: set[str] = set()

    for _ in range(count * 30):
        if len(questions) == count:
            break
        question = template(rng)
        if question in seen:
            continue
        seen.add(question)
        try:
            computation = compute(operation, question, "x")
        except MathInputError:
            continue
        if not computation["verified"] or _too_trivial(operation, question, computation):
            continue
        questions.append(
            {
                # The bare equation or expression; the instruction says what to do with it.
                "question_latex": sympy.latex(latex.presentable(latex.parse(question))),
                "operation": operation,
                "variable": "x",
                "instruction": instruction,
                "answer_latex": computation["result_latex"],
            }
        )

    if len(questions) < count:
        raise MathInputError("CANNOT_COMPUTE", "Not enough distinct questions could be generated. Ask for fewer.")
    return {"topic": topic, "difficulty": difficulty, "questions": questions}


def _too_trivial(operation: str, question: str, computation: dict) -> bool:
    """A question whose answer is the question itself teaches nothing."""
    if operation in ("expand", "factor"):
        return computation["result_latex"] == computation["input_latex"]
    return False


# ------------------------------------------------------------------ checking answers

_SEPARATORS = re.compile(r"\s*(?:,|;|\\text\s*\{\s*(?:or|and)\s*\}|\\(?:lor|vee|quad)(?![A-Za-z])|\bor\b|\band\b)\s*")
_NO_SOLUTION = re.compile(r"^\s*(?:\\emptyset|\\varnothing|no (?:real )?solutions?|none)\s*$", re.IGNORECASE)
_CONSTANT_OF_INTEGRATION = re.compile(r"\s*\+\s*[Cc]\s*$")


def check_answer(operation: str, question: str, answer: str, variable: str | None = None) -> dict:
    """Decides whether a student's answer to a question is right.

    The answer is compared mathematically, not as text: x = 2.5 and x = 5/2 are the same,
    and an antiderivative may differ from the engine's by a constant. Raises
    MathInputError if the answer cannot be read, so a typo is not counted as a wrong answer.
    """
    if not answer or not answer.strip():
        raise MathInputError("EMPTY_INPUT", "Enter an answer first.")
    expected = compute(operation, question, variable)
    problem = latex.normalize(latex.parse(question))
    # A question written as d/dx(...) or as an integral is about what is inside it.
    if operation == "differentiate" and isinstance(problem, sympy.Derivative):
        problem = problem.expr
    if operation == "integrate" and isinstance(problem, sympy.Integral) and len(problem.limits[0]) == 1:
        problem = problem.function
    symbol = _variable(problem, expected["variable"])

    if operation == "solve":
        correct = _check_solutions(problem, symbol, answer)
    elif operation == "integrate":
        correct = _check_antiderivative(problem, symbol, answer)
    elif operation == "differentiate":
        correct = _equivalent(_parse_expression(answer), sympy.diff(problem, symbol))
    elif operation in ("expand", "factor", "simplify", "evaluate"):
        correct = _check_rewrite(operation, problem, answer)
    else:
        raise MathInputError("UNSUPPORTED_INPUT", f"Answers to '{operation}' questions cannot be checked.")

    return {"correct": bool(correct), "expected_latex": expected["result_latex"]}


def _variable(problem: sympy.Basic, name: str | None) -> sympy.Symbol:
    for symbol in problem.free_symbols:
        if symbol.name == name:
            return symbol
    return sympy.Symbol(name or "x")


def _parse_expression(source: str) -> sympy.Expr:
    parsed = latex.normalize(latex.parse(source))
    if not isinstance(parsed, sympy.Expr):
        raise MathInputError("NOT_AN_EXPRESSION", "Enter an expression, not an equation.")
    return parsed


def _equivalent(a: sympy.Expr, b: sympy.Expr) -> bool:
    try:
        if sympy.simplify(a - b) == 0:
            return True
    except (TypeError, ValueError, NotImplementedError):
        pass
    if not (a.free_symbols | b.free_symbols):
        return False
    return verification.equivalent_expressions(a, b).verified


def _check_solutions(equation: sympy.Basic, symbol: sympy.Symbol, answer: str) -> bool:
    solutions = sympy.solveset(equation, symbol, domain=sympy.S.Reals)
    if _NO_SOLUTION.match(answer):
        return solutions == sympy.S.EmptySet
    if solutions == sympy.S.EmptySet:
        expected: list[sympy.Expr] = []
    elif isinstance(solutions, sympy.FiniteSet):
        expected = list(solutions)
    else:
        raise MathInputError("UNSUPPORTED_INPUT", "Answers to this kind of question cannot be checked yet.")

    values: list[sympy.Expr] = []
    for part in (piece for piece in _SEPARATORS.split(answer.strip()) if piece.strip()):
        parsed = latex.normalize(latex.parse(part))
        if isinstance(parsed, sympy.Eq):
            # "x = 5" or "5 = x": take the side that is not the variable.
            if parsed.lhs == symbol:
                parsed = parsed.rhs
            elif parsed.rhs == symbol:
                parsed = parsed.lhs
            else:
                raise MathInputError("INVALID_LATEX", f"Give values for {symbol}, for example {symbol} = 2.")
        if not isinstance(parsed, sympy.Expr) or parsed.free_symbols:
            raise MathInputError("INVALID_LATEX", f"Give values for {symbol}, for example {symbol} = 2.")
        if not any(_same_number(parsed, value) for value in values):
            values.append(parsed)

    return len(values) == len(expected) and all(
        any(_same_number(value, target) for target in expected) for value in values
    )


def _same_number(a: sympy.Expr, b: sympy.Expr) -> bool:
    try:
        if sympy.simplify(a - b) == 0:
            return True
        return abs(complex(sympy.N(a - b, 30))) < 1e-12
    except (TypeError, ValueError):
        return False


def _check_antiderivative(integrand: sympy.Expr, symbol: sympy.Symbol, answer: str) -> bool:
    # "+ C" is conventional but not something the parser should treat as a variable.
    candidate = _parse_expression(_CONSTANT_OF_INTEGRATION.sub("", answer.strip()))
    if candidate.free_symbols - {symbol} - integrand.free_symbols:
        return False
    return _equivalent(sympy.diff(candidate, symbol), integrand)


def _check_rewrite(operation: str, problem: sympy.Basic, answer: str) -> bool:
    if not isinstance(problem, sympy.Expr):
        raise MathInputError("NOT_AN_EXPRESSION", "This question is not an expression.")
    candidate = _parse_expression(answer)
    if not _equivalent(candidate, problem):
        return False
    if operation == "expand":
        # Equal is not enough: the brackets must actually be multiplied out.
        return sympy.expand(candidate) == candidate
    if operation == "factor":
        # A factored answer is a product (or a power); a sum means it was not factored.
        factored = sympy.factor(problem)
        if isinstance(factored, sympy.Add):
            return True  # the expression does not factor, so any equal form is right
        return not isinstance(candidate, sympy.Add) and sympy.factor(candidate) == candidate
    return True
