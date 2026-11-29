"""AC-18.3: every endpoint documented, with examples that match the contract (D280 to D283)."""

import json
from pathlib import Path
from typing import Any

import pytest

from app.api import examples
from app.api.system import HealthResponse, InfoResponse
from app.domain.contracts import ProblemDetail, TriageRequest, TriageResponse
from app.main import create_app

FIXTURES = Path(__file__).resolve().parents[2] / "contracts" / "fixtures"
# No real model name in the spec: the mock's, or a made-up one.
ALLOWED_MODELS = {"mock-rules-v1", "test-model"}


def _spec() -> dict[str, Any]:
    return create_app().openapi()


def _operations() -> list[tuple[str, str, dict[str, Any]]]:
    return [
        (path, method, operation)
        for path, item in _spec()["paths"].items()
        for method, operation in item.items()
    ]


def _examples(content: dict[str, Any]) -> list[Any]:
    values = [media["example"] for media in content.values() if "example" in media]
    values += [
        example["value"]
        for media in content.values()
        for example in media.get("examples", {}).values()
    ]
    return values


@pytest.mark.parametrize(("path", "method", "operation"), _operations())
def test_every_operation_has_a_description_and_an_example_per_response(
    path: str, method: str, operation: dict[str, Any]
) -> None:
    assert operation.get("summary"), (method, path)
    assert operation.get("description"), (method, path)
    for status, response in operation["responses"].items():
        assert response.get("description"), (method, path, status)
        assert _examples(response.get("content", {})), (method, path, status)


def test_the_served_triage_examples_are_the_contract_fixtures_nulls_included() -> None:
    """D281: copies, because the image has no contracts/ directory. As served, not as declared:
    FastAPI drops nulls from the spec, and the response example needs its required nulls."""
    triage = json.loads(json.dumps(_spec()))["paths"]["/v1/triage"]["post"]
    request = json.loads((FIXTURES / "triage-request.format-errors.json").read_text("utf-8"))
    response = json.loads((FIXTURES / "triage-response.auto-fixable.json").read_text("utf-8"))

    assert _examples(triage["requestBody"]["content"]) == [request]
    assert _examples(triage["responses"]["200"]["content"]) == [response]
    TriageRequest.model_validate(request)
    TriageResponse.model_validate(response)


@pytest.mark.parametrize("status", sorted(examples.TRIAGE_PROBLEMS))
def test_each_error_example_is_a_problem_of_its_own_status(status: int) -> None:
    """docs/06 A.5: one example per code, and a valid ProblemDetail."""
    response = _spec()["paths"]["/v1/triage"]["post"]["responses"][str(status)]
    documented = _examples(response["content"])

    assert documented == examples.TRIAGE_PROBLEMS[status]
    for problem in documented:
        ProblemDetail.model_validate(problem)
        assert problem["status"] == status
        assert problem["code"] in response["description"]


def test_the_system_examples_match_their_models_and_use_no_real_model() -> None:
    HealthResponse.model_validate(examples.HEALTH)
    InfoResponse.model_validate(examples.INFO)

    assert examples.HEALTH["provider"] == "mock"
    assert examples.INFO["provider"] == "mock"
    assert examples.INFO["model"] in ALLOWED_MODELS


def _models_named(node: Any) -> list[Any]:
    if isinstance(node, list):
        return [name for item in node for name in _models_named(item)]
    if not isinstance(node, dict):
        return []
    own = [node["model"]] if isinstance(node.get("model"), str) else []
    return own + [name for value in node.values() for name in _models_named(value)]


def test_no_example_of_the_spec_names_a_real_model() -> None:
    names = [
        name
        for _, _, operation in _operations()
        for response in operation["responses"].values()
        for example in _examples(response.get("content", {}))
        for name in _models_named(example)
    ]

    assert names
    assert set(names) <= ALLOWED_MODELS


def test_the_schemas_carry_no_example() -> None:
    """D280: examples live in paths, so components, and OpenApiShape in the pipeline, stay as is."""
    rendered = json.dumps(_spec()["components"])

    assert '"example"' not in rendered
    assert '"examples"' not in rendered
