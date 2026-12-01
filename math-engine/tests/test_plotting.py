import math

import pytest

from app.services.errors import MathInputError
from app.services.plotting import sample


def test_samples_evenly_across_the_range_including_both_ends():
    result = sample("x^2", -2, 2, points=5)

    assert result["variable"] == "x"
    assert result["input_latex"] == "x^{2}"
    assert result["points"] == [[-2.0, 4.0], [-1.0, 1.0], [0.0, 0.0], [1.0, 1.0], [2.0, 4.0]]


def test_values_match_the_function():
    points = sample(r"\sin x + e^{-x}", 0, 3, points=31)["points"]

    for value, height in points:
        assert height == pytest.approx(math.sin(value) + math.exp(-value))


def test_gives_no_value_where_the_function_is_undefined():
    assert sample(r"\frac{1}{x}", -1, 1, points=3)["points"] == [[-1.0, -1.0], [0.0, None], [1.0, 1.0]]
    assert sample(r"\sqrt{x}", -1, 1, points=3)["points"] == [[-1.0, None], [0.0, 0.0], [1.0, 1.0]]
    assert sample(r"\ln x", -1, 1, points=3)["points"][0:2] == [[-1.0, None], [0.0, None]]


def test_treats_values_too_large_to_draw_as_gaps():
    points = sample(r"\frac{1}{x^4}", -1, 1, points=201)["points"]

    heights = [height for _, height in points]
    assert None in heights
    assert all(height is None or abs(height) <= 1e6 for height in heights)


def test_plots_a_constant_and_uses_the_only_variable_whatever_its_name():
    assert sample("5", 0, 1, points=2)["points"] == [[0.0, 5.0], [1.0, 5.0]]
    assert sample("t^2", 0, 2, points=3)["variable"] == "t"


@pytest.mark.parametrize(
    ("source", "arguments", "code"),
    [
        ("x=1", (-1, 1), "NOT_AN_EXPRESSION"),
        ("x+y", (-1, 1), "AMBIGUOUS_VARIABLE"),
        (r"\int x\,dx", (-1, 1), "UNSUPPORTED_INPUT"),
        ("x^2", (1, 1), "UNSUPPORTED_INPUT"),
        ("x^2", (2, 1), "UNSUPPORTED_INPUT"),
        ("x^2", (float("-inf"), 1), "UNSUPPORTED_INPUT"),
        ("x+", (-1, 1), "INCOMPLETE_INPUT"),
    ],
)
def test_rejects_what_cannot_be_plotted(source, arguments, code):
    with pytest.raises(MathInputError) as error:
        sample(source, *arguments)
    assert error.value.code == code


def test_rejects_too_few_or_too_many_points_and_an_unknown_variable():
    for points in (1, 1001):
        with pytest.raises(MathInputError):
            sample("x", 0, 1, points=points)
    with pytest.raises(MathInputError) as error:
        sample("x^2", 0, 1, variable="y")
    assert error.value.code == "UNKNOWN_VARIABLE"
