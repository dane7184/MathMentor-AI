from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Service settings, read from MATH_ENGINE_* environment variables."""

    model_config = SettingsConfigDict(env_prefix="MATH_ENGINE_")

    app_name: str = "MathMentor Math Engine"
    version: str = "0.1.0"
    log_level: str = "INFO"


@lru_cache
def get_settings() -> Settings:
    return Settings()
