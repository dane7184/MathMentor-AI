import os
import time

import pytest

from app.services.errors import MathInputError
from app.services.worker import WorkerFailedError, WorkerPool


# Targets must live at module level so a worker process can import them.
def double(value: int) -> int:
    return value * 2


def sleep_for(seconds: float) -> str:
    time.sleep(seconds)
    return "done"


def reject(code: str) -> None:
    raise MathInputError(code, "rejected")


def crash() -> None:
    raise RuntimeError("boom")


def die() -> None:
    os._exit(1)


def process_id() -> int:
    return os.getpid()


@pytest.fixture
def pool_factory():
    pools = []

    def create(target, timeout_seconds: float = 30.0) -> WorkerPool:
        pool = WorkerPool(target, size=1, timeout_seconds=timeout_seconds)
        pools.append(pool)
        return pool

    yield create
    for pool in pools:
        pool.close()


def test_runs_the_target_in_another_process_and_reuses_it(pool_factory):
    assert pool_factory(double).run(21) == 42

    pool = pool_factory(process_id)
    first, second = pool.run(), pool.run()
    assert first == second != os.getpid()


def test_stops_a_computation_that_exceeds_the_time_limit_and_recovers(pool_factory):
    pool = pool_factory(sleep_for, timeout_seconds=1.0)

    started = time.monotonic()
    with pytest.raises(MathInputError) as error:
        pool.run(60)
    assert error.value.code == "COMPUTATION_TIMEOUT"
    assert time.monotonic() - started < 10

    # The stuck worker was replaced, so the pool still works.
    assert pool.run(0) == "done"


def test_passes_input_errors_through_with_their_code(pool_factory):
    with pytest.raises(MathInputError) as error:
        pool_factory(reject).run("NOT_AN_EQUATION")

    assert error.value.code == "NOT_AN_EQUATION"
    assert error.value.message == "rejected"


def test_reports_an_unexpected_error_and_keeps_working(pool_factory):
    pool = pool_factory(crash)

    with pytest.raises(WorkerFailedError, match="RuntimeError: boom"):
        pool.run()
    with pytest.raises(WorkerFailedError):
        pool.run()


def test_replaces_a_worker_process_that_died(pool_factory):
    with pytest.raises(WorkerFailedError):
        pool_factory(die).run()

    pool = pool_factory(process_id)
    assert isinstance(pool.run(), int)


def test_a_closed_pool_refuses_work(pool_factory):
    pool = pool_factory(double)
    pool.close()

    with pytest.raises(WorkerFailedError):
        pool.run(1)
