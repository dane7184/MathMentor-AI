import logging
from functools import lru_cache

from fastapi import APIRouter
from fastapi.responses import JSONResponse

from app.core.config import get_settings
from app.schemas.compute import ComputeRequest, ComputeResponse, ErrorResponse
from app.services.errors import MathInputError
from app.services.operations import compute
from app.services.worker import EngineBusyError, WorkerFailedError, WorkerPool

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/v1", tags=["compute"])


@lru_cache
def get_worker_pool() -> WorkerPool:
    settings = get_settings()
    return WorkerPool(
        compute,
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
    try:
        return get_worker_pool().run(request.operation, request.latex, request.variable)
    except MathInputError as exc:
        return _error(422, exc.code, exc.message)
    except EngineBusyError:
        return _error(503, "ENGINE_BUSY", "The engine is busy. Try again shortly.")
    except WorkerFailedError as exc:
        logger.error("Computation failed: %s", exc)
        return _error(503, "ENGINE_FAILURE", "The engine failed on this problem.")
