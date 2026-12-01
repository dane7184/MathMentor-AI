"""The work a worker process can be asked to do, by name."""

from app.services.operations import compute, inspect
from app.services.plotting import sample
from app.services.practice import check_answer, generate

_TASKS = {
    "compute": compute,
    "inspect": inspect,
    "practice": generate,
    "check": check_answer,
    "plot": sample,
}


def run_task(task: str, *arguments):
    """Entry point for worker processes: runs one of the engine's tasks."""
    return _TASKS[task](*arguments)
