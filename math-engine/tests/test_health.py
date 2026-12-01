import sympy
from fastapi.testclient import TestClient

from app.api.routes import health as health_route
from app.main import app
from app.services.health import sympy_self_check

client = TestClient(app)


def test_sympy_self_check_passes():
    assert sympy_self_check() is True


def test_health_reports_ok_with_versions():
    response = client.get("/health")

    assert response.status_code == 200
    body = response.json()
    assert body == {"status": "ok", "version": "0.4.0", "sympy_version": sympy.__version__}


def test_health_returns_503_when_self_check_fails(monkeypatch):
    monkeypatch.setattr(health_route, "sympy_self_check", lambda: False)

    response = client.get("/health")

    assert response.status_code == 503
    assert response.json()["status"] == "error"
    assert response.json()["detail"] == "SymPy self-check failed"


def test_health_returns_503_when_self_check_raises(monkeypatch):
    def broken():
        raise RuntimeError("sympy exploded")

    monkeypatch.setattr(health_route, "sympy_self_check", broken)

    response = client.get("/health")

    assert response.status_code == 503
    assert response.json()["status"] == "error"
