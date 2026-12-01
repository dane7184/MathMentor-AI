#!/usr/bin/env python3
"""End-to-end smoke test of a running MathMentor stack.

Checks, through the public API only, that the services are wired together: an account can
be created, a problem solved and verified by the math engine, practice generated and
marked, and a graph sampled. It needs nothing but Python 3.10+.

    python scripts/smoke_test.py                       # http://localhost:8080
    python scripts/smoke_test.py https://example.com   # a deployment (API under /api/v1)

Exit code 0 if every check passed. The test registers one account with a random
smoke-test-*@example.com address and deletes it at the end.
"""

import json
import secrets
import ssl
import sys
import time
import urllib.error
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
API = BASE + "/api/v1"
# Lets the test run against a deployment that uses a self-signed or internal certificate.
INSECURE = "--insecure" in sys.argv
WAIT_SECONDS = 120

failures: list[str] = []


def call(method: str, path: str, body=None, token: str | None = None):
    request = urllib.request.Request(
        API + path, method=method, data=json.dumps(body).encode() if body is not None else None
    )
    request.add_header("Content-Type", "application/json")
    if token:
        request.add_header("Authorization", "Bearer " + token)
    context = ssl._create_unverified_context() if INSECURE else None
    try:
        with urllib.request.urlopen(request, timeout=60, context=context) as response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as error:
        raw = error.read()
        try:
            return error.code, json.loads(raw) if raw else None
        except json.JSONDecodeError:
            return error.code, None


def check(name: str, condition: bool, detail: str = "") -> bool:
    print(f"  {'ok  ' if condition else 'FAIL'}  {name}" + (f"  ({detail})" if detail and not condition else ""))
    if not condition:
        failures.append(name)
    return condition


def wait_until_up() -> None:
    deadline = time.monotonic() + WAIT_SECONDS
    last = "no response"
    while time.monotonic() < deadline:
        try:
            status, body = call("GET", "/system/status")
            if status == 200 and body and body["data"]["status"] == "UP":
                return
            last = f"HTTP {status}: {json.dumps(body)[:200]}"
        except (urllib.error.URLError, ConnectionError, TimeoutError, OSError) as error:
            last = str(error)
        time.sleep(3)
    print(f"The stack at {BASE} did not report UP within {WAIT_SECONDS} seconds. Last answer: {last}")
    sys.exit(1)


def main() -> int:
    print(f"Smoke test against {BASE}")
    wait_until_up()

    print("System")
    status, body = call("GET", "/system/status")
    components = body["data"]["components"]
    check("backend reports the database up", components["database"]["status"] == "UP")
    check("backend reports the math engine up", components["mathEngine"]["status"] == "UP")

    print("Accounts")
    email = f"smoke-test-{secrets.token_hex(6)}@example.com"
    password = secrets.token_urlsafe(18)
    status, body = call("POST", "/auth/register", {"email": email, "password": password, "displayName": "Smoke Test"})
    if not check("register", status == 201, f"HTTP {status}"):
        return 1
    token = body["data"]["accessToken"]
    refresh_token = body["data"]["refreshToken"]
    status, body = call("GET", "/users/me", token=token)
    check("read own profile", status == 200 and body["data"]["email"] == email)
    status, _ = call("GET", "/users/me")
    check("profile needs a token", status == 401, f"HTTP {status}")
    status, body = call("POST", "/auth/login", {"email": email, "password": password})
    check("log in", status == 200)
    status, body = call("POST", "/auth/refresh", {"refreshToken": refresh_token})
    check("refresh the tokens", status == 200)
    status, _ = call("POST", "/auth/refresh", {"refreshToken": refresh_token})
    check("a used refresh token is rejected", status == 401, f"HTTP {status}")
    # Reusing a refresh token signs the user out everywhere, so sign in again.
    status, body = call("POST", "/auth/login", {"email": email, "password": password})
    token = body["data"]["accessToken"]

    print("Solving")
    status, body = call("POST", "/problems", {"inputLatex": "2(x+3)=4x+10"}, token)
    check("save a problem", status == 201)
    problem_id = body["data"]["id"]
    status, body = call("POST", f"/problems/{problem_id}/solutions", {"operation": "SOLVE"}, token)
    solved = check("solve it with the math engine", status == 201, f"HTTP {status}")
    if solved:
        solution = body["data"]
        check("the answer is x = -2", solution["resultLatex"] == "x = -2", solution["resultLatex"])
        check("the answer is verified", solution["verified"] is True)
        check("it has worked steps, all verified", len(solution["steps"]) >= 2 and all(s["verified"] for s in solution["steps"]))
    status, body = call("GET", f"/problems/{problem_id}/solutions", token=token)
    check("the solution was stored", status == 200 and len(body["data"]) == 1)
    status, body = call("POST", "/problems", {"inputLatex": "x+"}, token)
    status, body = call("POST", f"/problems/{body['data']['id']}/solutions", {"operation": "SOLVE"}, token)
    check("unfinished input is rejected with a reason", status == 422 and body["error"]["code"] == "INCOMPLETE_INPUT")

    print("Practice")
    status, body = call("POST", "/practice/sets", {"topic": "LINEAR_EQUATIONS", "difficulty": "EASY", "count": 2}, token)
    if check("generate a practice set", status == 201, f"HTTP {status}"):
        practice = body["data"]
        question = practice["questions"][0]
        check("answers are hidden", all(q["answerLatex"] is None for q in practice["questions"]))
        attempts = f"/practice/sets/{practice['id']}/questions/{question['id']}/attempts"
        status, body = call("POST", attempts, {"answerLatex": "x = 123456"}, token)
        check("a wrong answer is marked wrong", status == 201 and body["data"]["correct"] is False)
        # Work out the right answer with the engine, as a student with a calculator would.
        _, saved = call("POST", "/problems", {"inputLatex": question["questionLatex"]}, token)
        _, worked = call("POST", f"/problems/{saved['data']['id']}/solutions", {"operation": "SOLVE"}, token)
        status, body = call("POST", attempts, {"answerLatex": worked["data"]["resultLatex"]}, token)
        check("the right answer is marked right", status == 201 and body["data"]["correct"] is True)
        status, body = call("GET", "/practice/progress", token=token)
        check("progress counts the solved question", status == 200 and body["data"]["solved"] == 1)

    print("Graphs")
    status, body = call("POST", "/graphs/plot", {"latex": "\\frac{1}{x}", "xMin": -1, "xMax": 1, "points": 3}, token)
    check("plot 1/x with a gap at zero", status == 200 and body["data"]["points"] == [[-1.0, -1.0], [0.0, None], [1.0, 1.0]])

    print("Tutor")
    status, body = call("POST", "/tutor/sessions", {"problemId": problem_id}, token)
    check("start a tutor session", status == 201)
    status, reply = call("POST", f"/tutor/sessions/{body['data']['id']}/messages", {"content": "How do I start?"}, token)
    if status == 503 and reply and reply["error"]["code"] == "AI_NOT_CONFIGURED":
        print("  skip  the tutor's reply (no language model is configured on this server)")
    else:
        check("the tutor replies", status == 201 and bool(reply["data"]["tutorMessage"]["content"]), f"HTTP {status}")

    print("Clean up")
    status, _ = call("POST", "/users/me/deletion", {"password": password}, token)
    check("delete the test account", status == 204, f"HTTP {status}")
    status, _ = call("POST", "/auth/login", {"email": email, "password": password})
    check("the deleted account cannot sign in", status == 401, f"HTTP {status}")

    print()
    if failures:
        print(f"{len(failures)} check(s) failed: " + "; ".join(failures))
        return 1
    print("All checks passed.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
