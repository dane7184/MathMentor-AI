import logging

import sympy
from fastapi import APIRouter, Response, status

from app.core.config import get_settings
from app.schemas.health import HealthResponse
from app.services.health import sympy_self_check

logger = logging.getLogger(__name__)

router = APIRouter(tags=["health"])


@router.get("/health", response_model=HealthResponse, response_model_exclude_none=True)
def health(response: Response) -> HealthResponse:
    settings = get_settings()
    try:
        healthy = sympy_self_check()
    except Exception:
        logger.exception("SymPy self-check raised an error")
        healthy = False

    if not healthy:
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE
        return HealthResponse(
            status="error",
            version=settings.version,
            sympy_version=sympy.__version__,
            detail="SymPy self-check failed",
        )
    return HealthResponse(status="ok", version=settings.version, sympy_version=sympy.__version__)
