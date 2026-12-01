import logging
from functools import lru_cache

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.core.config import get_settings
from app.schemas.compute import ComputeRequest, ComputeResponse, ErrorResponse, InspectRequest, InspectResponse
from app.services.errors import MathInputError
from app.services.operations import run_task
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
