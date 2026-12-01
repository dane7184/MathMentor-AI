import logging
from functools import lru_cache

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.core.config import get_settings
from app.schemas.compute import (
    CheckRequest,
    CheckResponse,
    ComputeRequest,
    ComputeResponse,
    ErrorResponse,
    InspectRequest,
    InspectResponse,
    PlotRequest,
    PlotResponse,
    PracticeRequest,
    PracticeResponse,
)
from app.services.errors import MathInputError
from app.services.tasks import run_task
from app.services.worker import EngineBusyError, WorkerFailedError, WorkerPool

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/v1", tags=["compute"])


@lru_cache
def get_worker_pool() -> WorkerPool:
    settings = get_settings()
    return WorkerPool(
        run_task,
        size=settings.compute_workers,
        timeout_seconds=settings.compute_timeout_seconds,
        memory_limit_mb=settings.compute_memory_limit_mb,
    )


def _error(status_code: int, code: str, message: str) -> JSONResponse:
    return JSONResponse(status_code=status_code, content={"error": {"code": code, "message": message}})


@router.post(
    "/compute",
    response_model=ComputeResponse,
    responses={
        422: {"model": ErrorResponse, "description": "The problem cannot be worked out; see error.code."},
        503: {"model": ErrorResponse, "description": "The engine is busy or failed; try again."},
    },
)
def compute_problem(request: ComputeRequest):
    """Performs one operation on a problem and independently checks the result."""
    return _run("compute", request.operation, request.latex, request.variable)


@router.post(
    "/inspect",
    response_model=InspectResponse,
    responses={
        422: {"model": ErrorResponse, "description": "The problem cannot be read; see error.code."},
        503: {"model": ErrorResponse, "description": "The engine is busy or failed; try again."},
    },
)
def inspect_problem(request: InspectRequest):
    """Reads a problem without solving it: its kind, its variables, and what can be done with it."""
    return _run("inspect", request.latex)


_ERRORS = {
    422: {"model": ErrorResponse, "description": "The request cannot be carried out; see error.code."},
    503: {"model": ErrorResponse, "description": "The engine is busy or failed; try again."},
}


@router.post("/practice/generate", response_model=PracticeResponse, responses=_ERRORS)
def generate_practice(request: PracticeRequest):
    """Generates practice questions on a topic, each with an answer the engine has verified."""
    return _run("practice", request.topic, request.difficulty, request.count, request.seed)


@router.post("/practice/check", response_model=CheckResponse, responses=_ERRORS)
def check_practice_answer(request: CheckRequest):
    """Decides whether an answer to a question is mathematically right."""
    return _run("check", request.operation, request.question_latex, request.answer_latex, request.variable)


@router.post("/plot", response_model=PlotResponse, responses=_ERRORS)
def plot(request: PlotRequest):
    """Samples a function of one variable over a range, for drawing its graph."""
    return _run("plot", request.latex, request.x_min, request.x_max, request.points, request.variable)


def _run(task: str, *arguments):
    try:
        return get_worker_pool().run(task, *arguments)
    except MathInputError as exc:
        return _error(422, exc.code, exc.message)
    except EngineBusyError:
        return _error(503, "ENGINE_BUSY", "The engine is busy. Try again shortly.")
    except WorkerFailedError as exc:
        logger.error("Computation failed: %s", exc)
        return _error(503, "ENGINE_FAILURE", "The engine failed on this problem.")
