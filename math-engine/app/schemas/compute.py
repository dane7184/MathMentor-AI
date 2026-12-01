from typing import Literal

from pydantic import BaseModel, Field

from app.services.latex import MAX_LATEX_LENGTH

Operation = Literal["solve", "simplify", "expand", "factor", "differentiate", "integrate", "evaluate"]


class ComputeRequest(BaseModel):
    operation: Operation
    # Longer input is turned away by the parser with a proper error code, not by this schema.
    latex: str = Field(min_length=1, max_length=10 * MAX_LATEX_LENGTH, description="The problem, as LaTeX.")
    variable: str | None = Field(
        default=None,
        max_length=20,
        description="Variable to solve for or work with. Needed only when the problem has several.",
    )


class StepResponse(BaseModel):
    description: str = Field(description="What was done in this step.")
    expression_latex: str
    verified: bool = Field(description="Whether this step was independently checked.")


class ComputeResponse(BaseModel):
    operation: Operation
    input_latex: str = Field(description="The problem as the engine read it.")
    variable: str | None
    result_latex: str
    verified: bool = Field(description="Whether the result was confirmed by an independent check.")
    verification: str = Field(description="How the result was checked, or why it could not be.")
    steps: list[StepResponse]


class InspectRequest(BaseModel):
    latex: str = Field(min_length=1, max_length=10 * MAX_LATEX_LENGTH, description="The problem, as LaTeX.")


class InspectResponse(BaseModel):
    input_latex: str = Field(description="The problem as the engine read it.")
    kind: Literal["equation", "inequality", "expression"]
    variables: list[str]
    operations: list[Operation] = Field(description="The operations that make sense for this problem.")


PracticeTopic = Literal["linear_equations", "quadratic_equations", "expanding", "factoring", "derivatives", "integrals"]
Difficulty = Literal["easy", "medium", "hard"]


class PracticeRequest(BaseModel):
    topic: PracticeTopic
    difficulty: Difficulty
    count: int = Field(default=5, ge=1, le=20)
    seed: int | None = Field(default=None, description="Fix this to get the same questions again.")


class PracticeQuestion(BaseModel):
    question_latex: str
    operation: Operation
    variable: str
    instruction: str = Field(description="What the student is asked to do.")
    answer_latex: str = Field(description="The engine's verified answer. Keep it from the student until they answer.")


class PracticeResponse(BaseModel):
    topic: PracticeTopic
    difficulty: Difficulty
    questions: list[PracticeQuestion]


class CheckRequest(BaseModel):
    operation: Operation
    question_latex: str = Field(min_length=1, max_length=10 * MAX_LATEX_LENGTH)
    answer_latex: str = Field(min_length=1, max_length=10 * MAX_LATEX_LENGTH, description="The student's answer.")
    variable: str | None = Field(default=None, max_length=20)


class CheckResponse(BaseModel):
    correct: bool
    expected_latex: str = Field(description="The engine's own answer to the question.")


class PlotRequest(BaseModel):
    latex: str = Field(min_length=1, max_length=10 * MAX_LATEX_LENGTH, description="An expression in one variable.")
    x_min: float = -10
    x_max: float = 10
    points: int = Field(default=300, ge=2, le=1000)
    variable: str | None = Field(default=None, max_length=20)


class PlotResponse(BaseModel):
    input_latex: str
    variable: str
    points: list[tuple[float, float | None]] = Field(
        description="[x, y] pairs. y is null where the expression has no real value or is off the chart."
    )


class ErrorDetail(BaseModel):
    code: str
    message: str


class ErrorResponse(BaseModel):
    error: ErrorDetail
