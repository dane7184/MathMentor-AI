"""Runs computations in separate processes so they can be stopped.

Symbolic computation has no upper bound on time or memory: a short input can keep SymPy
busy for hours. A thread cannot be interrupted, a process can. Each worker is a long-lived
process (so SymPy is imported once); one that exceeds the time limit is killed and
replaced.
"""

import logging
import multiprocessing
import queue
import threading
from multiprocessing.connection import Connection
from typing import Any, Callable

from app.services.errors import MathInputError

logger = logging.getLogger(__name__)

_MEGABYTE = 1024 * 1024

# Workers are started fresh ("spawn") on every platform. Forking would be faster, but a
# replacement worker is created from a request thread, and forking a multi-threaded
# process can deadlock the child.
_PROCESSES = multiprocessing.get_context("spawn")


class EngineBusyError(Exception):
    """Every worker stayed busy for the whole time limit."""


class WorkerFailedError(Exception):
    """The worker died or raised an unexpected error."""


def _limit_memory(megabytes: int) -> None:
    if megabytes <= 0:
        return
    try:
        import resource  # Unix only; on Windows the time limit is the only protection.
    except ImportError:
        return
    limit = megabytes * _MEGABYTE
    resource.setrlimit(resource.RLIMIT_AS, (limit, limit))


def _worker_main(connection: Connection, target: Callable[..., Any], memory_limit_mb: int) -> None:
    _limit_memory(memory_limit_mb)
    while True:
        try:
            arguments = connection.recv()
        except (EOFError, OSError):
            return
        try:
            connection.send(("ok", target(*arguments)))
        except MathInputError as exc:
            connection.send(("input_error", (exc.code, exc.message)))
        except MemoryError:
            connection.send(("input_error", ("CANNOT_COMPUTE", "The numbers in this problem are too large.")))
        except Exception as exc:  # noqa: BLE001 - report anything else instead of dying silently
            connection.send(("failure", f"{type(exc).__name__}: {exc}"))


class _Worker:
    def __init__(self, target: Callable[..., Any], memory_limit_mb: int) -> None:
        self._target = target
        self._memory_limit_mb = memory_limit_mb
        self.connection: Connection | None = None
        self._process: multiprocessing.process.BaseProcess | None = None

    def ensure_started(self) -> None:
        if self._process is not None and self._process.is_alive():
            return
        parent, child = _PROCESSES.Pipe()
        self._process = _PROCESSES.Process(
            target=_worker_main, args=(child, self._target, self._memory_limit_mb), daemon=True
        )
        self._process.start()
        child.close()
        self.connection = parent

    def stop(self) -> None:
        if self.connection is not None:
            self.connection.close()
            self.connection = None
        if self._process is not None:
            if self._process.is_alive():
                self._process.kill()
            self._process.join(timeout=5)
            self._process = None


class WorkerPool:
    """A fixed number of worker processes that each run one call of `target` at a time.

    `target` must be importable at module level (it is sent to the worker by reference)
    and must return something picklable.
    """

    def __init__(
        self, target: Callable[..., Any], size: int, timeout_seconds: float, memory_limit_mb: int = 0
    ) -> None:
        self._timeout = timeout_seconds
        self._workers = [_Worker(target, memory_limit_mb) for _ in range(size)]
        self._idle: queue.Queue[_Worker] = queue.Queue()
        for worker in self._workers:
            self._idle.put(worker)
        self._closed = threading.Event()

    def start(self) -> None:
        """Starts every worker now, so the first request does not pay for it."""
        for worker in self._workers:
            worker.ensure_started()

    def run(self, *arguments: Any) -> Any:
        """Runs target(*arguments) in a worker.

        Raises MathInputError for a rejected input or a timeout, EngineBusyError when no
        worker became free, WorkerFailedError when the worker crashed.
        """
        if self._closed.is_set():
            raise WorkerFailedError("The worker pool is closed.")
        try:
            worker = self._idle.get(timeout=self._timeout)
        except queue.Empty:
            raise EngineBusyError from None

        try:
            worker.ensure_started()
            assert worker.connection is not None
            worker.connection.send(arguments)
            if not worker.connection.poll(self._timeout):
                worker.stop()
                raise MathInputError(
                    "COMPUTATION_TIMEOUT",
                    f"The engine stopped after {self._timeout:g} seconds without an answer. "
                    "The problem may be too hard for it.",
                )
            kind, payload = worker.connection.recv()
        except (EOFError, OSError, BrokenPipeError) as exc:
            # The process died mid-computation, most likely killed for using too much memory.
            worker.stop()
            raise WorkerFailedError("The worker process ended unexpectedly.") from exc
        finally:
            self._idle.put(worker)

        if kind == "ok":
            return payload
        if kind == "input_error":
            raise MathInputError(*payload)
        raise WorkerFailedError(payload)

    def close(self) -> None:
        self._closed.set()
        for worker in self._workers:
            worker.stop()
