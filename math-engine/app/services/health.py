import sympy


def sympy_self_check() -> bool:
    """Run a tiny known-answer calculation to prove SymPy actually works here.

    Solves 2x + 5 = 15 and checks the result symbolically, so the health endpoint
    reports on the engine's ability to compute, not just on the process being alive.
    """
    x = sympy.Symbol("x")
    solutions = sympy.solveset(sympy.Eq(2 * x + 5, 15), x, domain=sympy.S.Reals)
    return solutions == sympy.FiniteSet(5)
