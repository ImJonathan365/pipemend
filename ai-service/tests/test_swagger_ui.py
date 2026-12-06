"""AC-18.2: Swagger UI at /docs and the spec at /openapi.json, served in process with no network."""

import re
from collections.abc import Iterator

import pytest
from fastapi.testclient import TestClient

from app.main import create_app

# FastAPI's page asks the browser for these; the server never fetches them. uv.lock pins FastAPI,
# so the list only changes on a deliberate upgrade, and then the README limitation about /docs
# without internet needs a review.
EXTERNAL_URLS = {
    "https://cdn.jsdelivr.net/npm/swagger-ui-dist@5/swagger-ui-bundle.js",
    "https://cdn.jsdelivr.net/npm/swagger-ui-dist@5/swagger-ui.css",
    "https://fastapi.tiangolo.com/img/favicon.png",
}


@pytest.fixture
def client() -> Iterator[TestClient]:
    with TestClient(create_app()) as test_client:
        yield test_client


def test_ac_18_2_docs_serves_swagger_ui_pointing_at_the_spec(client: TestClient) -> None:
    response = client.get("/docs")

    assert response.status_code == 200
    assert response.headers["content-type"].startswith("text/html")
    assert "SwaggerUIBundle" in response.text
    assert "url: '/openapi.json'" in response.text
    assert set(re.findall(r"https?://[^\"' )]+", response.text)) == EXTERNAL_URLS


def test_ac_18_2_openapi_json_serves_the_spec_of_the_app() -> None:
    app = create_app()
    with TestClient(app) as client:
        response = client.get("/openapi.json")

    assert response.status_code == 200
    assert response.headers["content-type"].startswith("application/json")
    spec = response.json()
    assert spec == app.openapi()
    assert spec["openapi"].startswith("3.")
    assert spec["info"]["title"] == "PipeMend ai-service"
