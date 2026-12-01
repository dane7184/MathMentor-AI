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


class ErrorDetail(BaseModel):
    code: str
    message: str


class ErrorResponse(BaseModel):
    error: ErrorDetail
