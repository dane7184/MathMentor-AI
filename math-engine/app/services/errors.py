class MathInputError(Exception):
    """The request was understood but cannot be carried out; the message is shown to the user.

    `code` is a stable identifier clients can branch on:

    - EMPTY_INPUT, INCOMPLETE_INPUT, INVALID_LATEX, UNSUPPORTED_INPUT: the input itself
    - NOT_AN_EQUATION, NOT_AN_EXPRESSION: the input does not fit the operation
    - NO_VARIABLE, AMBIGUOUS_VARIABLE, UNKNOWN_VARIABLE: which variable to work with
    - CANNOT_COMPUTE: valid input the engine has no answer for
    - COMPUTATION_TIMEOUT: stopped after the time limit
    """

    def __init__(self, code: str, message: str) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
