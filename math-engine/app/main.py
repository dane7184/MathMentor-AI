import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.api.routes import compute, health
from app.core.config import get_settings


@asynccontextmanager
async def lifespan(_: FastAPI):
    # Start the worker processes before serving, and stop them on shutdown.
    pool = compute.get_worker_pool()
    pool.start()
    yield
    pool.close()
    compute.get_worker_pool.cache_clear()


def create_app() -> FastAPI:
    settings = get_settings()
    logging.basicConfig(level=settings.log_level)

    app = FastAPI(
        title=settings.app_name,
        version=settings.version,
        description="Symbolic mathematics service for MathMentor AI. Called only by the backend.",
        lifespan=lifespan,
    )
    app.include_router(health.router)
    app.include_router(compute.router)
    return app


app = create_app()
