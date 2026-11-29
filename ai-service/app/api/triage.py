from typing import Annotated, Any
from uuid import UUID

from fastapi import APIRouter, Body, Depends, Header, Request

from app.api.errors import (
    PROBLEM_MEDIA_TYPE,
    REQUEST_ID_HEADER,
    RequestIdMismatchError,
    problem_schema,
)
from app.api.examples import TRIAGE_PROBLEMS, TRIAGE_REQUEST, TRIAGE_RESPONSE
from app.api.system import SettingsDep
from app.config import Settings
from app.domain.contracts import TriageRequest, TriageResponse
from app.providers.base import LLMProvider, ProviderNotConfiguredError
from app.providers.factory import create_provider
from app.services.triage_service import TriageService

router = APIRouter(tags=["triage"])

# All of docs/06 A.5.
_ERRORS = {
    400: "INVALID_REQUEST",
    422: "VALIDATION_ERROR",
    429: "RATE_LIMITED or LLM_BUDGET_EXHAUSTED",
    500: "INTERNAL_ERROR",
    502: "LLM_INVALID_OUTPUT or LLM_PROVIDER_ERROR",
    503: "PROVIDER_NOT_CONFIGURED",
    504: "LLM_TIMEOUT",
}
_RESPONSES: dict[int | str, dict[str, Any]] = {
    200: {"content": {"application/json": {"example": TRIAGE_RESPONSE}}},
    **{
        status: {
            "description": codes,
            "content": {
                PROBLEM_MEDIA_TYPE: {
                    "schema": problem_schema(),
                    "examples": {
                        problem["code"]: {"summary": problem["title"], "value": problem}
                        for problem in TRIAGE_PROBLEMS[status]
                    },
                }
            },
        }
        for status, codes in _ERRORS.items()
    },
}


def get_provider(settings: SettingsDep, request: Request) -> LLMProvider:
    if not settings.provider_configured:
        raise ProviderNotConfiguredError(f"LLM_PROVIDER={settings.llm_provider.value} has no key")
    # D246: one per app and settings, so its connection pool lives as long as the app.
    providers: dict[Settings, LLMProvider] = request.app.state.providers
    if settings not in providers:
        providers[settings] = create_provider(settings)
    return providers[settings]


@router.post("/v1/triage", summary="Analyse one invalid record", responses=_RESPONSES)
async def triage(
    body: Annotated[
        TriageRequest,
        Body(
            openapi_examples={
                "formatErrors": {
                    "summary": "A row with three format errors",
                    "value": TRIAGE_REQUEST,
                }
            }
        ),
    ],
    request: Request,
    settings: SettingsDep,
    provider: Annotated[LLMProvider, Depends(get_provider)],
    header_id: Annotated[UUID | None, Header(alias=REQUEST_ID_HEADER)] = None,
) -> TriageResponse:
    """Explains, classifies and proposes a correction for each violation of one record (AC-08.1).

    It only proposes: the deterministic policy in pipeline-service decides (ADR-0003). Every error
    is problem+json with a stable `code` (docs/06 A.5).
    """
    if header_id is not None and header_id != body.request_id:
        raise RequestIdMismatchError
    service = TriageService(
        provider,
        settings,
        request.app.state.triage_cache,
        daily_calls=request.app.state.daily_calls,
    )
    return await service.triage(body)
