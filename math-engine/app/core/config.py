from functools import lru_cache

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Service settings, read from MATH_ENGINE_* environment variables."""

    model_config = SettingsConfigDict(env_prefix="MATH_ENGINE_")

    app_name: str = "MathMentor Math Engine"
    version: str = "0.2.0"
    log_level: str = "INFO"

    # A computation that runs longer than this is stopped and reported as too hard.
    compute_timeout_seconds: float = Field(default=10.0, gt=0)
    # Number of computations that can run at the same time (one process each).
    compute_workers: int = Field(default=2, ge=1)
    # Address-space cap per worker process (Linux only). 0 disables the cap.
    compute_memory_limit_mb: int = Field(default=1024, ge=0)


@lru_cache
def get_settings() -> Settings:
    return Settings()
