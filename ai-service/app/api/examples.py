"""The examples of the OpenAPI spec (AC-18.3), always at path level so components stay unchanged.

The image has no contracts/ directory, so the triage examples are copies of contracts/fixtures
that a test keeps equal (D281). Models are the mock's: no real model name in the spec.
"""

# ruff: noqa: E501 - the fixtures are copied verbatim, and their texts cannot be wrapped.

import json
from typing import Any

from app import __version__

# Raw strings, so the JSON escapes of the fixtures reach json.loads untouched.
TRIAGE_REQUEST: dict[str, Any] = json.loads(
    r"""
{
  "requestId": "0b6c3f5e-7f0f-4a55-9d0e-2a1f0f1b6a10",
  "batchId": "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f",
  "schema": {
    "name": "sales_transaction",
    "version": "1"
  },
  "source": {
    "filename": "dirty-1k.csv",
    "type": "CSV"
  },
  "record": {
    "sourceRowNumber": 152,
    "raw": {
      "Invoice": "536520",
      "StockCode": "21123",
      "Description": "SET/10 IVORY POLKADOT PARTY CANDLES",
      "Quantity": "12",
      "InvoiceDate": "25/12/2010 08:26",
      "Price": "£1,25",
      "Customer ID": "[REDACTED]",
      "Country": "UK"
    }
  },
  "violations": [
    {
      "violationId": "v1",
      "field": "invoice_date",
      "sourceHeader": "InvoiceDate",
      "errorCode": "INVALID_FORMAT",
      "receivedValue": "25/12/2010 08:26",
      "expected": {
        "type": "datetime",
        "format": "yyyy-MM-dd HH:mm:ss",
        "min": "2009-01-01 00:00:00"
      },
      "technicalMessage": "Text '25/12/2010 08:26' could not be parsed at index 2",
      "exceptionType": "java.time.format.DateTimeParseException"
    },
    {
      "violationId": "v2",
      "field": "unit_price",
      "sourceHeader": "Price",
      "errorCode": "INVALID_FORMAT",
      "receivedValue": "£1,25",
      "expected": {
        "type": "decimal",
        "scale": 2,
        "min": "0",
        "max": "100000",
        "decimalSeparator": "."
      },
      "technicalMessage": "Character £ is neither a decimal digit number, decimal point, nor \"e\" notation exponential mark.",
      "exceptionType": "java.lang.NumberFormatException"
    },
    {
      "violationId": "v3",
      "field": "country",
      "sourceHeader": "Country",
      "errorCode": "INVALID_ENUM_VALUE",
      "receivedValue": "UK",
      "expected": {
        "type": "enum",
        "allowedValues": [
          "Australia",
          "Austria",
          "Belgium",
          "EIRE",
          "France",
          "Germany",
          "Spain",
          "United Kingdom"
        ]
      },
      "technicalMessage": "Value 'UK' is not in catalog countries.v1",
      "exceptionType": null
    }
  ],
  "options": {
    "explanationLanguage": "es"
  }
}
"""
)

TRIAGE_RESPONSE: dict[str, Any] = json.loads(
    r"""
{
  "requestId": "0b6c3f5e-7f0f-4a55-9d0e-2a1f0f1b6a10",
  "recordDecision": "AUTO_FIXABLE",
  "maxSeverity": "LOW",
  "summary": "La fila tiene tres problemas de formato sin pérdida de información: fecha en formato día/mes/año, precio con símbolo de libra y coma decimal, y país abreviado.",
  "analyses": [
    {
      "violationId": "v1",
      "field": "invoice_date",
      "rootCause": "FORMAT_MISMATCH",
      "explanation": "La fecha viene en formato día/mes/año (25/12/2010). Como el día es 25, no hay ambigüedad con el mes.",
      "severity": "LOW",
      "classification": "AUTO_FIXABLE",
      "confidence": 0.97,
      "correction": {
        "operation": "PARSE_DATE",
        "originalValue": "25/12/2010 08:26",
        "proposedValue": "2010-12-25 08:26:00",
        "parameters": {
          "sourcePattern": "dd/MM/yyyy HH:mm"
        }
      },
      "suggestedHumanAction": null
    },
    {
      "violationId": "v2",
      "field": "unit_price",
      "rootCause": "LOCALE_FORMAT",
      "explanation": "El precio incluye el símbolo £ y usa coma como separador decimal (formato europeo).",
      "severity": "LOW",
      "classification": "AUTO_FIXABLE",
      "confidence": 0.95,
      "correction": {
        "operation": "PARSE_NUMBER",
        "originalValue": "£1,25",
        "proposedValue": "1.25",
        "parameters": {
          "decimalSeparator": ",",
          "groupingSeparator": null,
          "strippedSymbols": [
            "£"
          ]
        }
      },
      "suggestedHumanAction": null
    },
    {
      "violationId": "v3",
      "field": "country",
      "rootCause": "SYNONYM",
      "explanation": "'UK' es la abreviatura habitual de Reino Unido; el catálogo usa 'United Kingdom'.",
      "severity": "LOW",
      "classification": "AUTO_FIXABLE",
      "confidence": 0.96,
      "correction": {
        "operation": "MAP_TO_ENUM",
        "originalValue": "UK",
        "proposedValue": "United Kingdom",
        "parameters": {}
      },
      "suggestedHumanAction": null
    }
  ],
  "meta": {
    "provider": "mock",
    "model": "mock-rules-v1",
    "promptVersion": "triage_v1",
    "latencyMs": 3,
    "cacheHit": false,
    "inputTokens": null,
    "outputTokens": null,
    "llmCalls": 0
  }
}
"""
)

HEALTH: dict[str, Any] = {"status": "ok", "provider": "mock", "providerConfigured": True}

INFO: dict[str, Any] = {
    "service": "pipemend-ai-service",
    "version": __version__,
    "provider": "mock",
    "model": "mock-rules-v1",
    "promptVersions": {"triage": "triage_v1", "schemaDrift": "schema_drift_v1"},
    "cache": {"entries": 12, "maxEntries": 5000},
    "limits": {"requestDeadlineSeconds": 25, "maxLlmCallsPerDay": 2000, "llmCallsToday": 0},
}


def _problem(status: int, code: str, title: str, detail: str, **extra: Any) -> dict[str, Any]:
    return {
        "type": f"https://pipemend.dev/problems/{code.lower().replace('_', '-')}",
        "title": title,
        "status": status,
        "detail": detail,
        "instance": "/v1/triage",
        "code": code,
        "requestId": TRIAGE_REQUEST["requestId"],
        **extra,
    }


# docs/06 A.5, with the titles and details that app/api/errors.py writes.
TRIAGE_PROBLEMS: dict[int, list[dict[str, Any]]] = {
    400: [
        _problem(
            400,
            "INVALID_REQUEST",
            "Invalid request",
            "requestId and the X-Request-Id header are different.",
        )
    ],
    422: [
        _problem(
            422,
            "VALIDATION_ERROR",
            "Validation error",
            "The request does not match the contract.",
            errors=[{"loc": ["body", "violations", 0, "errorCode"], "type": "enum"}],
        )
    ],
    429: [
        _problem(
            429,
            "RATE_LIMITED",
            "Rate limited",
            "The LLM provider limited the calls and the retry did not fit in the deadline.",
        ),
        _problem(
            429,
            "LLM_BUDGET_EXHAUSTED",
            "LLM budget exhausted",
            "LLM_MAX_CALLS_PER_DAY has been reached; only cached analyses are answered.",
        ),
    ],
    500: [_problem(500, "INTERNAL_ERROR", "Internal error", "The request could not be completed.")],
    502: [
        _problem(
            502,
            "LLM_INVALID_OUTPUT",
            "Invalid LLM output",
            "The LLM answered something outside the contract.",
        ),
        _problem(
            502,
            "LLM_PROVIDER_ERROR",
            "LLM provider error",
            "The LLM provider failed or refused the call.",
        ),
    ],
    503: [
        _problem(
            503,
            "PROVIDER_NOT_CONFIGURED",
            "Provider not configured",
            "The configured LLM provider cannot run.",
        )
    ],
    504: [
        _problem(
            504, "LLM_TIMEOUT", "LLM timeout", "The LLM did not answer within the request deadline."
        )
    ],
}


def with_null_examples(spec: dict[str, Any]) -> dict[str, Any]:
    """FastAPI writes the spec with exclude_none, which also drops the nulls of the examples.

    Without them the triage response example misses required fields such as
    suggestedHumanAction, so the two triage examples, the only ones with nulls, go back as they are.
    """
    triage = spec["paths"]["/v1/triage"]["post"]
    # Only where the route declares them: the route stays the source of the examples.
    request = triage["requestBody"]["content"]["application/json"].get("examples", {})
    if "formatErrors" in request:
        request["formatErrors"]["value"] = TRIAGE_REQUEST
    response = triage["responses"]["200"]["content"]["application/json"]
    if "example" in response:
        response["example"] = TRIAGE_RESPONSE
    return spec
