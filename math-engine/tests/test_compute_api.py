import pytest
from fastapi.testclient import TestClient

from app.api.routes import compute as compute_route
from app.main import app
from app.services.worker import EngineBusyError, WorkerFailedError


@pytest.fixture(scope="module")
def client():
    # Entering the context runs the app's lifespan, which starts the real worker processes.
    with TestClient(app) as test_client:
        yield test_client


def test_solves_a_problem_through_a_worker_process(client):
    response = client.post("/v1/compute", json={"operation": "solve", "latex": "2x+5=15"})

    assert response.status_code == 200
    assert response.json() == {
        "operation": "solve",
        "input_latex": "2 x + 5 = 15",
        "variable": "x",
        "result_latex": "x = 5",
        "verified": True,
        "verification": "The solution satisfies the original equation when substituted back in.",
        "steps": [
            {
                "description": "On both sides, subtract 5 to bring the numbers to the right.",
                "expression_latex": "2 x = 10",
                "verified": True,
            },
            {"description": "Divide both sides by 2.", "expression_latex": "x = 5", "verified": True},
        ],
    }


def test_uses_the_requested_variable(client):
    response = client.post("/v1/compute", json={"operation": "solve", "latex": "a+b=3", "variable": "b"})

    assert response.status_code == 200
    assert response.json()["result_latex"] == "b = 3 - a"


def test_reports_a_problem_it_cannot_work_out_as_422_with_a_code(client):
    response = client.post("/v1/compute", json={"operation": "solve", "latex": "x^2-5x+6"})

    assert response.status_code == 422
    assert response.json() == {
        "error": {
            "code": "NOT_AN_EQUATION",
            "message": "There is nothing to solve. Enter an equation or an inequality.",
        }
    }


@pytest.mark.parametrize(
    "body",
    [
        {"operation": "destroy", "latex": "x"},
        {"operation": "solve"},
        {"operation": "solve", "latex": ""},
        {"operation": "solve", "latex": "x" * 20001},
    ],
)
def test_rejects_a_malformed_request(client, body):
    assert client.post("/v1/compute", json=body).status_code == 422


def test_reports_engine_trouble_as_503(client, monkeypatch):
    class BusyPool:
        def run(self, *_):
            raise EngineBusyError

    class BrokenPool:
        def run(self, *_):
            raise WorkerFailedError("worker died")

    monkeypatch.setattr(compute_route, "get_worker_pool", lambda: BusyPool())
    busy = client.post("/v1/compute", json={"operation": "solve", "latex": "x=1"})
    assert (busy.status_code, busy.json()["error"]["code"]) == (503, "ENGINE_BUSY")

    monkeypatch.setattr(compute_route, "get_worker_pool", lambda: BrokenPool())
    broken = client.post("/v1/compute", json={"operation": "solve", "latex": "x=1"})
    assert (broken.status_code, broken.json()["error"]["code"]) == (503, "ENGINE_FAILURE")
    assert "worker died" not in broken.text


def test_inspects_a_problem_through_a_worker_process(client):
    response = client.post("/v1/inspect", json={"latex": "2x+5=15"})

    assert response.status_code == 200
    assert response.json() == {
        "input_latex": "2 x + 5 = 15",
        "kind": "equation",
        "variables": ["x"],
        "operations": ["solve"],
    }


def test_inspect_reports_unreadable_input_as_422_with_a_code(client):
    response = client.post("/v1/inspect", json={"latex": "x+"})

    assert response.status_code == 422
    assert response.json()["error"]["code"] == "INCOMPLETE_INPUT"
