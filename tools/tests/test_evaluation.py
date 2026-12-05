"""FR-20 (AC-20.1, AC-20.2, AC-20.4) on synthetic batches from a fake API, with no HTTP."""

import hashlib
import json
import runpy
import sys
from datetime import date
from pathlib import Path
from typing import Any
from urllib.parse import parse_qs, urlsplit

import pytest

import evaluation
from evaluation import REPO_ROOT, compute, cost, main, read_labels, render, row_correct

BATCH = "8a2e6d1c-43b2-4f55-8f6b-1f2b3c4d5e6f"
HEADER = (
    "source_row_number,defect_type,field,clean_value,dirty_value,"
    "expected_error_code,expected_outcome,expected_operation\n"
)
LABELS = HEADER + (
    "1,WHITESPACE,stock_code,85123A,  85123A ,PATTERN_MISMATCH,AUTO_CORRECTED,TRIM\n"
    "2,CASE,country,United Kingdom,united kingdom,INVALID_ENUM_VALUE,AUTO_CORRECTED,"
    "NORMALIZE_CASE\n"
    "3,NULL_TOKEN_OPTIONAL,customer_id,,N/A,PATTERN_MISMATCH,AUTO_CORRECTED,NULLIFY_TOKEN\n"
    "4,NEGATIVE_PRICE,unit_price,2.55,-2.55,OUT_OF_RANGE,QUARANTINED,\n"
    "5,GARBAGE_NUMBER,quantity,6,seis,INVALID_TYPE,QUARANTINED,\n"
    '6,COMBINED_FIXABLE,invoice_date,2010-12-25 08:26:00,"25/12/2010 08:26",INVALID_FORMAT,'
    "AUTO_CORRECTED,PARSE_DATE\n"
    "6,COMBINED_FIXABLE,unit_price,2.55,£2.55,INVALID_FORMAT,AUTO_CORRECTED,PARSE_NUMBER\n"
    "7,DATE_DMY_UNAMBIGUOUS,invoice_date,2010-12-25 08:26:00,25/12/2010 08:26,INVALID_FORMAT,"
    "AUTO_CORRECTED,PARSE_DATE\n"
)
AI = {"provider": "acme", "model": "model-x", "promptVersion": "triage_v1"}
USAGE = {"calls": 10, "cacheHits": 2, "llmCalls": 20, "inputTokens": 40000, "outputTokens": 2000}


def correction(row: int, field: str, operation: str, value: str | None) -> dict[str, Any]:
    return {
        "id": row * 10,
        "sourceRowNumber": row,
        "field": field,
        "operation": operation,
        "correctedValue": value,
        "aiExplanation": "not kept",
        "ai": AI,
    }


# Rows 1 and 3 right, 2 wrong by case only, 6 misses a labelled field, 7 should have been corrected,
# 5 is a non-fixable defect loaded DIRECT, 8 is a clean row quarantined, 9 and 10 clean and DIRECT.
CORRECTIONS = [
    correction(1, "stock_code", "TRIM", "85123A"),
    correction(2, "country", "NORMALIZE_CASE", "United kingdom"),
    correction(3, "customer_id", "NULLIFY_TOKEN", None),
    correction(6, "invoice_date", "PARSE_DATE", "2010-12-25 08:26:00"),
]
QUARANTINE = [
    {
        "id": 1,
        "sourceRowNumber": 4,
        "quarantineReason": "AI_REVIEW_REQUIRED",
        "summary": "not kept",
    },
    {
        "id": 2,
        "sourceRowNumber": 7,
        "quarantineReason": "VERIFICATION_FAILED",
        "summary": "not kept",
    },
    {"id": 3, "sourceRowNumber": 8, "quarantineReason": "POLICY_REJECTED", "summary": "not kept"},
]
COUNTS = {"read": 10, "direct": 3, "autoCorrected": 4, "quarantined": 3}


def fake_api(
    corrections: list[dict[str, Any]] = CORRECTIONS,
    quarantine: list[dict[str, Any]] = QUARANTINE,
    counts: dict[str, int] = COUNTS,
    usage: dict[str, Any] = USAGE,
    status: str = "COMPLETED",
    details: dict[int, Any] | None = None,
) -> evaluation.Fetch:
    def page(items: list[dict[str, Any]], query: dict[str, list[str]]) -> dict[str, Any]:
        number, size = int(query["page"][0]), int(query["size"][0])
        assert size <= evaluation.PAGE_SIZE
        return {
            "content": items[number * size : (number + 1) * size],
            "page": number,
            "size": size,
            "totalElements": len(items),
            "totalPages": (len(items) + size - 1) // size,
        }

    def fetch(path: str) -> Any:
        url = urlsplit(path)
        query = parse_qs(url.query)
        if url.path == f"/api/v1/ingestions/{BATCH}":
            return {
                "batchId": BATCH,
                "status": status,
                "sourceFilename": "sample.csv",
                "counts": counts,
            }
        if url.path == "/api/v1/corrections":
            assert query["batchId"] == [BATCH]
            return page(corrections, query)
        if url.path == "/api/v1/quarantine":
            assert query["batchId"] == [BATCH]
            return page(quarantine, query)
        if url.path.startswith("/api/v1/quarantine/"):
            return (details or {})[int(url.path.rsplit("/", 1)[1])]
        if url.path == "/api/v1/metrics/summary":
            return {"ai": usage | {"failures": 0, "avgLatencyMs": None, "p95LatencyMs": None}}
        raise AssertionError(path)

    return fetch


@pytest.fixture
def labels(tmp_path: Path) -> Path:
    path = tmp_path / "sample.labels.csv"
    path.write_text(LABELS, encoding="utf-8")
    return path


def run(labels: Path, out: Path, fetch: evaluation.Fetch, *extra: str) -> int:
    argv = ["--batch", BATCH, "--labels", str(labels), "--out", str(out), *extra]
    return main(
        argv, fetch=fetch, describe=lambda: "abc1234-dirty", today=lambda: date(2026, 12, 4)
    )


def written(out: Path) -> dict[str, Any]:
    (report,) = out.glob("*.json")
    loaded: dict[str, Any] = json.loads(report.read_text(encoding="utf-8"))
    return loaded


def test_ac_20_1_the_metrics_of_a_known_batch(labels: Path, tmp_path: Path) -> None:
    assert run(labels, tmp_path / "out", fake_api()) == 0
    report = written(tmp_path / "out")

    assert report["metrics"] == {
        "rows": 10,
        "outcomeMatches": 7,
        "corrections": 4,
        "correctionsCorrect": 3,
        "autoCorrected": 4,
        "autoCorrectedWrong": 2,
        "expectedFixable": 5,
        "fixableCorrected": 2,
        "expectedUnfixable": 2,
        "unfixableQuarantined": 1,
        "unfixableLoaded": 1,
        "unlabelled": 3,
        "falsePositives": 1,
    }
    assert report["matrix"] == {
        "(unlabelled)": {"DIRECT": 2, "QUARANTINED POLICY_REJECTED": 1},
        "CASE": {"AUTO_CORRECTED wrong": 1},
        "COMBINED_FIXABLE": {"AUTO_CORRECTED wrong": 1},
        "DATE_DMY_UNAMBIGUOUS": {"QUARANTINED VERIFICATION_FAILED": 1},
        "GARBAGE_NUMBER": {"DIRECT": 1},
        "NEGATIVE_PRICE": {"QUARANTINED AI_REVIEW_REQUIRED": 1},
        "NULL_TOKEN_OPTIONAL": {"AUTO_CORRECTED ok": 1},
        "WHITESPACE": {"AUTO_CORRECTED ok": 1},
    }
    # Only the rows that tell something are kept, and none of the AI texts.
    assert [row["row"] for row in report["rows"]] == [1, 2, 3, 4, 5, 6, 7, 8]
    assert "aiExplanation" not in json.dumps(report)
    assert "summary" not in json.dumps(report)


def label(field: str, clean: str, operation: str) -> dict[str, str]:
    return {
        "defect_type": "X",
        "field": field,
        "clean_value": clean,
        "expected_outcome": "AUTO_CORRECTED",
        "expected_operation": operation,
    }


def fixed(labels: list[dict[str, str]], *fixes: tuple[str, str | None]) -> dict[str, Any]:
    corrections = [{"field": f, "operation": "OP", "correctedValue": v} for f, v in fixes]
    return {
        "labels": labels,
        "outcome": "AUTO_CORRECTED",
        "reason": None,
        "corrections": corrections,
    }


@pytest.mark.parametrize(
    ("labels", "fixes", "correct"),
    [
        ([label("customer_id", "", "NULLIFY_TOKEN")], [("customer_id", None)], True),
        ([label("customer_id", "", "NULLIFY_TOKEN")], [("customer_id", "")], False),
        ([label("unit_price", "", "PARSE_NUMBER")], [("unit_price", None)], False),
        (
            [label("country", "United Kingdom", "MAP_TO_ENUM")],
            [("country", "united kingdom")],
            False,
        ),
        ([label("stock_code", "85123A", "TRIM")], [("stock_code", "85123A ")], False),
        (
            [label("stock_code", "85123A", "TRIM")],
            [("stock_code", "85123A"), ("country", "France")],
            False,
        ),
        (
            [label("stock_code", "85123A", "TRIM"), label("country", "France", "TRIM")],
            [("stock_code", "85123A")],
            False,
        ),
    ],
)
def test_ac_20_1_the_comparison_rule_is_the_one_of_ac_20_3(
    labels: list[dict[str, str]], fixes: list[tuple[str, str | None]], correct: bool
) -> None:
    assert row_correct(fixed(labels, *fixes)) is correct


def test_ac_20_1_every_page_is_read(tmp_path: Path) -> None:
    labels = tmp_path / "sample.labels.csv"
    labels.write_text(HEADER, encoding="utf-8")
    many = [correction(row, "stock_code", "TRIM", "A") for row in range(1, 251)]
    counts = {"read": 300, "direct": 50, "autoCorrected": 250, "quarantined": 0}

    assert run(labels, tmp_path / "out", fake_api(many, [], counts)) == 0
    assert written(tmp_path / "out")["metrics"]["autoCorrected"] == 250


@pytest.mark.parametrize(
    "api",
    [
        fake_api(status="RUNNING"),
        fake_api(counts=COUNTS | {"autoCorrected": 5, "direct": 2}),
        fake_api(
            quarantine=[*QUARANTINE, {"id": 4, "sourceRowNumber": 1, "quarantineReason": "X"}],
            counts=COUNTS | {"quarantined": 4, "direct": 2},
        ),
        fake_api(corrections=[*CORRECTIONS[:3], CORRECTIONS[3] | {"ai": AI | {"model": "other"}}]),
    ],
    ids=["not completed", "counts differ", "row in both lists", "two models"],
)
def test_ac_20_1_a_batch_that_cannot_be_evaluated_writes_nothing(
    api: evaluation.Fetch, labels: Path, tmp_path: Path
) -> None:
    assert run(labels, tmp_path / "out", api) == 1
    assert not (tmp_path / "out").exists()


def test_ac_20_1_labels_of_another_sample_are_refused(tmp_path: Path) -> None:
    other = tmp_path / "dirty-1k.labels.csv"
    other.write_text(LABELS, encoding="utf-8")

    assert run(other, tmp_path / "out", fake_api()) == 1
    assert not (tmp_path / "out").exists()


def test_ac_20_2_the_report_is_named_by_date_provider_and_model(
    labels: Path, tmp_path: Path
) -> None:
    details = {
        1: {"aiAnalysis": {"meta": {"provider": "acme", "model": "../x y", "promptVersion": "p"}}}
    }
    counts = {"read": 10, "direct": 7, "autoCorrected": 0, "quarantined": 3}

    assert run(labels, tmp_path / "out", fake_api([], QUARANTINE, counts, details=details)) == 0
    assert sorted(p.name for p in (tmp_path / "out").iterdir()) == [
        "eval-2026-12-04-acme-.._x_y.json",
        "eval-2026-12-04-acme-.._x_y.md",
    ]


def test_ac_20_2_a_published_report_is_never_overwritten(labels: Path, tmp_path: Path) -> None:
    assert run(labels, tmp_path / "out", fake_api()) == 0
    before = {p.name: p.read_bytes() for p in (tmp_path / "out").iterdir()}

    assert run(labels, tmp_path / "out", fake_api()) == 1
    assert {p.name: p.read_bytes() for p in (tmp_path / "out").iterdir()} == before


def test_ac_20_4_the_report_carries_what_ac_20_4_lists(labels: Path, tmp_path: Path) -> None:
    prices = ["--input-price", "1", "--output-price", "5", "--prices-date", "2026-12-01"]
    assert run(labels, tmp_path / "out", fake_api(), *prices) == 0
    (md,) = (tmp_path / "out").glob("*.md")
    text = md.read_text(encoding="utf-8")

    for expected in [
        "| Provider | `acme` |",
        "| Model | `model-x` |",
        "| Prompt version | `triage_v1` |",
        "| Date | 2026-12-04 |",
        "| AI requests without cache | 10 |",
        "| LLM calls | 20 (average 2.00) |",
        "| Input tokens | 40000 (average per LLM call 2000.00) |",
        "| Prices | 1 in / 5 out USD per million, as of 2026-12-01 |",
        "| Estimated cost | 0.0500 USD |",
        "| defect_type | DIRECT | AUTO_CORRECTED ok | AUTO_CORRECTED wrong |",
        "| Auto-correction recall | 40.0 % (2/5) |",
        "| Commit | `abc1234-dirty` |",
        f"SHA-256 `{hashlib.sha256(LABELS.encode()).hexdigest()}`",
    ]:
        assert expected in text
    assert "mock" not in text


def test_ac_20_4_the_cost_follows_the_formula_of_nfr_11() -> None:
    # 10 requests x 2 LLM calls x (2000 x 1 + 100 x 5) / 1e6: the average LLM calls are a factor.
    assert cost(USAGE, {"input": "1", "output": "5", "date": "d"}) == {
        "llmCallsAverage": "2.00",
        "inputTokensAverage": "2000.00",
        "outputTokensAverage": "100.00",
        "estimatedUsd": "0.0500",
    }


@pytest.mark.parametrize(
    "usage",
    [
        {"calls": 5, "cacheHits": 1, "llmCalls": 0, "inputTokens": None, "outputTokens": None},
        {"calls": 0, "cacheHits": 0, "llmCalls": 0, "inputTokens": 0, "outputTokens": 0},
        {"calls": 5, "cacheHits": 0, "llmCalls": None, "inputTokens": 10, "outputTokens": 10},
    ],
    ids=["mock", "no calls", "null llm calls"],
)
def test_ac_20_4_without_llm_calls_or_tokens_there_is_no_average_and_no_cost(
    usage: dict[str, Any],
) -> None:
    result = cost(usage, {"input": "1", "output": "5", "date": "d"})

    assert result["inputTokensAverage"] is None
    assert result["outputTokensAverage"] is None
    assert result["estimatedUsd"] is None
    assert result["llmCallsAverage"] is None


def test_ac_20_4_a_mock_report_says_it_does_not_measure_an_llm(
    labels: Path, tmp_path: Path
) -> None:
    mock = [c | {"ai": AI | {"provider": "mock"}} for c in CORRECTIONS]
    usage = {"calls": 7, "cacheHits": 0, "llmCalls": 0, "inputTokens": None, "outputTokens": None}
    prices = ["--input-price", "1", "--output-price", "5", "--prices-date", "2026-12-01"]

    assert run(labels, tmp_path / "out", fake_api(mock, usage=usage), *prices) == 0
    (md,) = (tmp_path / "out").glob("*.md")
    text = md.read_text(encoding="utf-8")
    assert "it says nothing about the quality of an LLM" in text
    assert "| LLM calls | 0 (average n/a) |" in text
    assert "| Estimated cost | not calculated |" in text


def regenerates(report_json: Path) -> None:
    report = json.loads(report_json.read_text(encoding="utf-8"))
    assert compute(report["meta"], report["rows"]) == {
        k: report[k] for k in ("metrics", "matrix", "cost")
    }
    md = report_json.with_suffix(".md")
    assert md.read_bytes() == render(report).encode("utf-8")


def test_ac_20_4_a_written_report_regenerates_byte_for_byte(labels: Path, tmp_path: Path) -> None:
    assert run(labels, tmp_path / "out", fake_api()) == 0
    (report_json,) = (tmp_path / "out").glob("*.json")
    regenerates(report_json)


REPORTS = REPO_ROOT / "reports"


def test_ac_20_4_every_published_report_regenerates_from_its_json_and_its_labels() -> None:
    published = sorted(REPORTS.glob("*.json"))
    assert published, "reports/ has no evaluation report"
    assert sorted(p.stem for p in REPORTS.glob("*.md")) == [p.stem for p in published]
    for report_json in published:
        regenerates(report_json)
        meta = json.loads(report_json.read_text(encoding="utf-8"))["meta"]
        labels = REPO_ROOT / meta["labels"]["path"]
        assert hashlib.sha256(labels.read_bytes()).hexdigest() == meta["labels"]["sha256"], (
            report_json
        )
        kept = {
            r["row"]: r["labels"]
            for r in json.loads(report_json.read_text())["rows"]
            if r["labels"]
        }
        assert kept == read_labels(labels), report_json


def test_ac_20_2_every_published_report_is_linked_from_the_readme() -> None:
    readme = (REPO_ROOT / "README.md").read_text(encoding="utf-8")
    for md in sorted(REPORTS.glob("*.md")):
        assert f"(reports/{md.name})" in readme, md.name


def test_the_launcher_answers_help(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(sys, "argv", ["scripts/evaluate.py", "--help"])
    with pytest.raises(SystemExit) as exit_info:
        runpy.run_path(str(REPO_ROOT / "scripts" / "evaluate.py"), run_name="__main__")
    assert exit_info.value.code == 0
