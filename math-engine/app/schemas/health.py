from typing import Literal

from pydantic import BaseModel


class HealthResponse(BaseModel):
    status: Literal["ok", "error"]
    version: str
    sympy_version: str
    detail: str | None = None
