import logging

from fastapi import FastAPI

from app.api.routes import health
from app.core.config import get_settings


def create_app() -> FastAPI:
    settings = get_settings()
    logging.basicConfig(level=settings.log_level)

    app = FastAPI(
        title=settings.app_name,
        version=settings.version,
        description="Symbolic mathematics service for MathMentor AI. Called only by the backend.",
    )
    app.include_router(health.router)
    return app


app = create_app()
