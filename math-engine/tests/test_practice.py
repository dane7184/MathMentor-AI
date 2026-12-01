import pytest

from app.services.errors import MathInputError
from app.services.operations import compute
from app.services.practice import DIFFICULTIES, TOPICS, check_answer, generate


def is_correct(operation: str, question: str, answer: str) -> bool:
    return check_answer(operation, question, answer)["correct"]


# ------------------------------------------------------------------ generating


@pytest.mark.parametrize("topic", TOPICS)
@pytest.mark.parametrize("difficulty", DIFFICULTIES)
def test_generates_distinct_questions_whose_answers_the_engine_verified(topic, difficulty):
    result = generate(topic, difficulty, 5, seed=11)

    questions = result["questions"]
    assert (result["topic"], result["difficulty"]) == (topic, difficulty)
    assert len(questions) == 5
    assert len({question["question_latex"] for question in questions}) == 5
    for question in questions:
        assert question["instruction"]
        assert question["variable"] == "x"
        # The stored answer is exactly what the engine computes for the question, verified.
        computation = compute(question["operation"], question["question_latex"], "x")
        assert computation["verified"] is True
        assert computation["result_latex"] == question["answer_latex"]


@pytest.mark.parametrize("topic", TOPICS)
def test_the_engines_own_answer_is_accepted_by_the_checker(topic):
    for question in generate(topic, "medium", 4, seed=3)["questions"]:
        answer = question["answer_latex"]
        if question["operation"] == "solve":
            # "x = 5" or "x \in \left\{2, 3\right\}" -> the values, as a student would type them.
            answer = answer.split("=", 1)[1] if "=" in answer else answer
            answer = answer.replace(r"x \in \left\{", "").replace(r"\right\}", "")
        assert is_correct(question["operation"], question["question_latex"], answer), question


def test_the_same_seed_gives_the_same_questions_and_another_seed_different_ones():
    first = generate("linear_equations", "easy", 5, seed=1)
    again = generate("linear_equations", "easy", 5, seed=1)
    other = generate("linear_equations", "easy", 5, seed=2)

    assert first == again
    assert first != other


def test_easy_linear_equations_have_whole_number_answers():
    for question in generate("linear_equations", "easy", 10, seed=5)["questions"]:
        assert question["answer_latex"].removeprefix("x = ").lstrip("-").isdigit()


def test_questions_show_the_bare_expression_not_the_operation():
    derivative = generate("derivatives", "easy", 1, seed=1)["questions"][0]
    integral = generate("integrals", "easy", 1, seed=1)["questions"][0]

    assert r"\frac{d}{d x}" not in derivative["question_latex"]
    assert r"\int" not in integral["question_latex"]
    assert integral["answer_latex"].endswith("+ C")


def test_rejects_unknown_topics_difficulties_and_counts():
    for arguments in [("geometry", "easy", 3), ("derivatives", "brutal", 3), ("derivatives", "easy", 0), ("derivatives", "easy", 21)]:
        with pytest.raises(MathInputError) as error:
            generate(*arguments)
        assert error.value.code == "UNSUPPORTED_INPUT"


# ------------------------------------------------------------------ checking: solve


@pytest.mark.parametrize("answer", ["5", "x=5", "x = 5", "5=x", r"\frac{10}{2}", "5.0"])
def test_accepts_a_single_solution_in_any_equivalent_form(answer):
    assert is_correct("solve", "2x+5=15", answer)


@pytest.mark.parametrize("answer", ["2,3", "3, 2", "x=2, x=3", r"x=3 \text{ or } x=2", "2;3", "2 or 3", "2, 3, 2"])
def test_accepts_all_solutions_in_any_order_and_notation(answer):
    assert is_correct("solve", "x^2-5x+6=0", answer)


@pytest.mark.parametrize("answer", ["2", "3", "2, 3, 4", "2, 4", "-2, -3", "0"])
def test_rejects_missing_extra_or_wrong_solutions(answer):
    assert not is_correct("solve", "x^2-5x+6=0", answer)


def test_accepts_exact_irrational_and_fractional_solutions():
    assert is_correct("solve", "x^2=2", r"\sqrt{2}, -\sqrt{2}")
    assert not is_correct("solve", "x^2=2", "1.41, -1.41")
    assert is_correct("solve", "3x=1", r"\frac{1}{3}")
    assert is_correct("solve", "4x=2", "0.5")


def test_handles_equations_without_solutions():
    assert is_correct("solve", "x^2+1=0", "no solution")
    assert is_correct("solve", "x^2+1=0", r"\emptyset")
    assert not is_correct("solve", "x^2+1=0", "1")
    assert not is_correct("solve", "x^2=4", "no solution")


# ------------------------------------------------------------------ checking: other operations


def test_expanding_needs_the_expanded_form_not_just_an_equal_expression():
    question = r"\left(x+1\right)\left(x+2\right)"

    assert is_correct("expand", question, "x^2+3x+2")
    assert is_correct("expand", question, "2+3x+x^2")
    assert not is_correct("expand", question, r"\left(x+2\right)\left(x+1\right)")
    assert not is_correct("expand", question, "x^2+3x+3")


def test_factoring_needs_a_factored_form_not_just_an_equal_expression():
    assert is_correct("factor", "x^2-5x+6", r"\left(x-2\right)\left(x-3\right)")
    assert is_correct("factor", "x^2-5x+6", r"(x-3)(x-2)")
    assert not is_correct("factor", "x^2-5x+6", "x^2-5x+6")
    assert not is_correct("factor", "x^2-5x+6", r"(x-2)(x+3)")
    # Factored, but not completely.
    assert not is_correct("factor", "x^3-7x+6", r"(x-1)(x^2+x-6)")
    assert is_correct("factor", "2x^2-8x-24", r"2(x-6)(x+2)")


def test_derivatives_are_compared_by_value():
    assert is_correct("differentiate", r"x^3\sin x", r"3x^2\sin x + x^3\cos x")
    assert is_correct("differentiate", r"x^3\sin x", r"x^2\left(3\sin x + x\cos x\right)")
    assert not is_correct("differentiate", r"x^3\sin x", r"3x^2\cos x")
    assert is_correct("differentiate", r"\frac{d}{dx}\left(x^3\right)", "3x^2")


def test_antiderivatives_may_differ_by_a_constant_and_may_include_plus_c():
    assert is_correct("integrate", "2x", "x^2")
    assert is_correct("integrate", "2x", "x^2 + C")
    assert is_correct("integrate", "2x", "x^2+7")
    assert not is_correct("integrate", "2x", "2x^2")
    assert not is_correct("integrate", "2x", "x^2 + k")
    assert is_correct("integrate", r"x\cos x", r"x\sin x+\cos x+C")


def test_reports_the_engines_answer_alongside_the_verdict():
    result = check_answer("solve", "2x+5=15", "4")

    assert result == {"correct": False, "expected_latex": "x = 5"}


@pytest.mark.parametrize(
    ("operation", "question", "answer", "code"),
    [
        ("solve", "2x+5=15", "", "EMPTY_INPUT"),
        ("solve", "2x+5=15", "x+", "INCOMPLETE_INPUT"),
        ("solve", "2x+5=15", "y=5", "INVALID_LATEX"),
        ("solve", "2x+5=15", "a", "INVALID_LATEX"),
        ("expand", "(x+1)^2", "x=1", "NOT_AN_EXPRESSION"),
        ("differentiate", "x^2", r"\foo", "UNSUPPORTED_INPUT"),
    ],
)
def test_an_answer_that_cannot_be_read_is_an_error_not_a_wrong_answer(operation, question, answer, code):
    with pytest.raises(MathInputError) as error:
        check_answer(operation, question, answer)
    assert error.value.code == code
