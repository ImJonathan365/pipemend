"""FR-20: one batch against its labels, through the public API only (docs/02 AC-20.1 to AC-20.4).

The .json written next to each report holds everything the .md is rendered from; tests regenerate
every published report from it, so a number edited by hand fails CI (docs/09 section 2.3).
"""

import argparse
import csv
import hashlib
import json
import re
import shlex
import subprocess
import sys
import urllib.request
from collections.abc import Callable, Sequence
from datetime import date
from decimal import ROUND_HALF_UP, Decimal
from pathlib import Path
from typing import Any

REPO_ROOT = Path(__file__).resolve().parent.parent
PAGE_SIZE = 200  # the maximum of docs/06 B
DIRECT, AUTO_CORRECTED, QUARANTINED = "DIRECT", "AUTO_CORRECTED", "QUARANTINED"
UNLABELLED = "(unlabelled)"
LABEL_FIELDS = ("defect_type", "field", "clean_value", "expected_outcome", "expected_operation")
USAGE_FIELDS = ("calls", "cacheHits", "llmCalls", "inputTokens", "outputTokens")

type Json = dict[str, Any]
type Fetch = Callable[[str], Any]


class EvaluationError(Exception):
    """The batch cannot be evaluated; nothing is written."""


def http_fetch(base_url: str) -> Fetch:
    if not base_url.startswith(("http://", "https://")):
        raise EvaluationError(f"--base-url must be http or https: {base_url}")

    def fetch(path: str) -> Any:
        # The scheme is checked above, so urlopen never opens a file: or custom URL.
        with urllib.request.urlopen(base_url.rstrip("/") + path, timeout=30) as response:  # noqa: S310
            return json.load(response)

    return fetch


def pages(fetch: Fetch, path: str) -> list[Json]:
    items: list[Json] = []
    page = 0
    while True:
        body = fetch(f"{path}&page={page}&size={PAGE_SIZE}")
        items.extend(body["content"])
        page += 1
        if page >= body["totalPages"]:
            if len(items) != body["totalElements"]:
                raise EvaluationError(f"{path}: read {len(items)} of {body['totalElements']}")
            return items


def read_labels(path: Path) -> dict[int, list[Json]]:
    """docs/10 section 3; the csv module keeps leading and trailing spaces, as RFC 4180 asks."""
    labels: dict[int, list[Json]] = {}
    with path.open(newline="", encoding="utf-8") as file:
        for entry in csv.DictReader(file):
            kept = {k: entry[k] for k in LABEL_FIELDS}
            labels.setdefault(int(entry["source_row_number"]), []).append(kept)
    return {row: sorted(entries, key=lambda e: e["field"]) for row, entries in labels.items()}


def ai_identity(fetch: Fetch, corrections: list[Json], quarantine: list[Json]) -> Json:
    found = {(c["ai"]["provider"], c["ai"]["model"], c["ai"]["promptVersion"]) for c in corrections}
    if not found:
        for item in quarantine:
            meta = (fetch(f"/api/v1/quarantine/{item['id']}").get("aiAnalysis") or {}).get("meta")
            if meta:
                found = {(meta["provider"], meta["model"], meta["promptVersion"])}
                break
    if len(found) != 1:
        raise EvaluationError(
            f"expected one provider, model and prompt version, found {sorted(found)}"
        )
    provider, model, prompt = found.pop()
    return {"provider": provider, "model": model, "promptVersion": prompt}


def collect(fetch: Fetch, batch_id: str, labels: dict[int, list[Json]]) -> tuple[Json, list[Json]]:
    """The batch as the API gives it; DIRECT rows are inferred once every count agrees (D318)."""
    batch = fetch(f"/api/v1/ingestions/{batch_id}")
    if batch["status"] != "COMPLETED":
        raise EvaluationError(f"batch {batch_id} is {batch['status']}, not COMPLETED")
    counts = batch["counts"]
    corrections = pages(fetch, f"/api/v1/corrections?batchId={batch_id}")
    quarantine = pages(fetch, f"/api/v1/quarantine?batchId={batch_id}")
    corrected: dict[int, list[Json]] = {}
    for c in corrections:
        kept = {k: c[k] for k in ("field", "operation", "correctedValue")}
        corrected.setdefault(c["sourceRowNumber"], []).append(kept)
    reasons = {q["sourceRowNumber"]: q["quarantineReason"] for q in quarantine}
    read = counts["read"]
    problems = [
        len(corrected) != counts["autoCorrected"],
        len(reasons) != len(quarantine) or len(reasons) != counts["quarantined"],
        read != counts["direct"] + counts["autoCorrected"] + counts["quarantined"],
        bool(corrected.keys() & reasons.keys()),
        any(not 1 <= row <= read for row in [*corrected, *reasons, *labels]),
    ]
    if any(problems):
        raise EvaluationError(f"the lists of batch {batch_id} do not match its counts {counts}")
    rows = []
    for row in range(1, read + 1):
        outcome = AUTO_CORRECTED if row in corrected else QUARANTINED if row in reasons else DIRECT
        if row in labels or outcome != DIRECT:
            fixes = sorted(corrected.get(row, []), key=lambda c: c["field"])
            rows.append(
                {
                    "row": row,
                    "labels": labels.get(row, []),
                    "outcome": outcome,
                    "reason": reasons.get(row),
                    "corrections": fixes,
                }
            )
    meta = {
        "batchId": batch_id,
        "sourceFilename": batch["sourceFilename"],
        "counts": counts,
        "ai": ai_identity(fetch, corrections, quarantine),
    }
    return meta, rows


def expected_outcome(row: Json) -> str:
    return row["labels"][0]["expected_outcome"] if row["labels"] else DIRECT


def expected_value(label: Json) -> str | None:
    # Ac203MockEvaluationTest.labels(): NULLIFY_TOKEN expects null, written as "" in the labels.
    if label["expected_operation"] == "NULLIFY_TOKEN" and label["clean_value"] == "":
        return None
    return str(label["clean_value"])


def correct_fields(row: Json) -> int:
    expected = {label["field"]: expected_value(label) for label in row["labels"]}
    # Ac203MockEvaluationTest: Objects.equals(correctedValue, clean_value), nothing normalized.
    return sum(
        1
        for c in row["corrections"]
        if c["field"] in expected and c["correctedValue"] == expected[c["field"]]
    )


def row_correct(row: Json) -> bool:
    """Ac203MockEvaluationTest: labelled outcome, every labelled field and no other, all equal."""
    if row["outcome"] != expected_outcome(row):
        return False
    if row["outcome"] != AUTO_CORRECTED:
        return not row["corrections"]
    fields = {c["field"] for c in row["corrections"]}
    labelled = {label["field"] for label in row["labels"]}
    return fields == labelled and correct_fields(row) == len(fields)


def column(row: Json) -> str:
    if row["outcome"] == AUTO_CORRECTED:
        return "AUTO_CORRECTED ok" if row_correct(row) else "AUTO_CORRECTED wrong"
    return f"QUARANTINED {row['reason']}" if row["outcome"] == QUARANTINED else DIRECT


def compute(meta: Json, rows: list[Json]) -> Json:
    read = meta["counts"]["read"]
    labelled = [r for r in rows if r["labels"]]
    fixable = [r for r in labelled if expected_outcome(r) == AUTO_CORRECTED]
    unfixable = [r for r in labelled if expected_outcome(r) == QUARANTINED]
    auto = [r for r in rows if r["outcome"] == AUTO_CORRECTED]
    unlabelled_wrong = [r for r in rows if not r["labels"]]  # stored only when not DIRECT
    metrics = {
        "rows": read,
        "outcomeMatches": read - sum(1 for r in rows if r["outcome"] != expected_outcome(r)),
        "corrections": sum(len(r["corrections"]) for r in rows),
        "correctionsCorrect": sum(correct_fields(r) for r in rows),
        "autoCorrected": len(auto),
        "autoCorrectedWrong": sum(1 for r in auto if not row_correct(r)),
        "expectedFixable": len(fixable),
        "fixableCorrected": sum(1 for r in fixable if row_correct(r)),
        "expectedUnfixable": len(unfixable),
        "unfixableQuarantined": sum(1 for r in unfixable if r["outcome"] == QUARANTINED),
        "unfixableLoaded": sum(1 for r in unfixable if r["outcome"] != QUARANTINED),
        "unlabelled": read - len(labelled),
        "falsePositives": len(unlabelled_wrong),
    }
    matrix: dict[str, dict[str, int]] = {}
    for r in rows:
        for defect in sorted({label["defect_type"] for label in r["labels"]} or {UNLABELLED}):
            cells = matrix.setdefault(defect, {})
            cells[column(r)] = cells.get(column(r), 0) + 1
    if metrics["unlabelled"] > metrics["falsePositives"]:
        cells = matrix.setdefault(UNLABELLED, {})
        cells[DIRECT] = metrics["unlabelled"] - metrics["falsePositives"]
    ordered = {
        d: dict(sorted(matrix[d].items(), key=lambda cell: order(cell[0]))) for d in sorted(matrix)
    }
    return {"metrics": metrics, "matrix": ordered, "cost": cost(meta["usage"], meta["prices"])}


def order(col: str) -> tuple[bool, str]:
    return col != DIRECT, col


def cost(usage: Json, prices: Json | None) -> Json:
    """docs/03 NFR-11: calls x llmCalls average x (input avg x price + output avg x price)."""
    calls, llm = usage["calls"], usage["llmCalls"]
    tokens_in, tokens_out = usage["inputTokens"], usage["outputTokens"]
    # The mock reports llmCalls 0 and no tokens: nothing is divided by zero or by null.
    llm_avg = Decimal(llm) / Decimal(calls) if calls and llm else None
    in_avg = Decimal(tokens_in) / Decimal(llm) if llm and tokens_in else None
    out_avg = Decimal(tokens_out) / Decimal(llm) if llm and tokens_out else None
    total = None
    if prices and llm_avg is not None and in_avg is not None and out_avg is not None:
        per_call = in_avg * Decimal(prices["input"]) + out_avg * Decimal(prices["output"])
        total = calls * llm_avg * per_call / Decimal(1_000_000)
    return {
        "llmCallsAverage": rounded(llm_avg, "0.01"),
        "inputTokensAverage": rounded(in_avg, "0.01"),
        "outputTokensAverage": rounded(out_avg, "0.01"),
        "estimatedUsd": rounded(total, "0.0001"),
    }


def rounded(value: Decimal | None, step: str) -> str | None:
    return None if value is None else str(value.quantize(Decimal(step), rounding=ROUND_HALF_UP))


def ratio(part: int, whole: int) -> str:
    if not whole:
        return "n/a"
    percent = (Decimal(part) * 100 / Decimal(whole)).quantize(Decimal("0.1"), ROUND_HALF_UP)
    return f"{percent} % ({part}/{whole})"


def render(report: Json) -> str:
    meta, m, c = report["meta"], report["metrics"], report["cost"]
    ai, counts, usage, prices = meta["ai"], meta["counts"], meta["usage"], meta["prices"]
    lines = [
        f"# Triage evaluation: {ai['provider']} / {ai['model']}",
        "",
        "Generated by `scripts/evaluate.py` from the `.json` next to this file; "
        "never edited by hand.",
        "",
    ]
    if ai["provider"] == "mock":
        lines += [
            "> This report measures the `mock` provider, which infers corrections from each "
            "request with fixed rules; it says nothing about the quality of an LLM.",
            "",
        ]
    price_text = "not given"
    if prices:
        price_text = (
            f"{prices['input']} in / {prices['output']} out USD per million, as of {prices['date']}"
        )
    lines += [
        "| Item | Value |",
        "|---|---|",
        f"| Date | {meta['date']} |",
        f"| Provider | `{ai['provider']}` |",
        f"| Model | `{ai['model']}` |",
        f"| Prompt version | `{ai['promptVersion']}` |",
        f"| Batch | `{meta['batchId']}` (`{meta['sourceFilename']}`) |",
        f"| Labels | `{meta['labels']['path']}` (SHA-256 `{meta['labels']['sha256']}`) |",
        f"| Commit | `{meta['commit']}` |",
        f"| Command | `{meta['command']}` |",
        f"| Records | {counts['read']} read: {counts['direct']} direct, "
        f"{counts['autoCorrected']} auto-corrected, {counts['quarantined']} quarantined |",
        "",
        "## Metrics (AC-20.1)",
        "",
        "| Metric | Value |",
        "|---|---|",
        f"| Rows ending with their labelled outcome | {ratio(m['outcomeMatches'], m['rows'])} |",
        f"| Auto-correction accuracy (corrected value == clean_value) | "
        f"{ratio(m['correctionsCorrect'], m['corrections'])} |",
        f"| Wrong auto-corrections (rows) | {ratio(m['autoCorrectedWrong'], m['autoCorrected'])} |",
        f"| Auto-correction recall | {ratio(m['fixableCorrected'], m['expectedFixable'])} |",
        f"| Non-fixable defects quarantined | "
        f"{ratio(m['unfixableQuarantined'], m['expectedUnfixable'])} |",
        f"| Non-fixable defects in the clean table | {m['unfixableLoaded']} |",
        f"| False positives (clean rows not DIRECT) | "
        f"{ratio(m['falsePositives'], m['unlabelled'])} |",
        "",
        "## AI usage and cost (NFR-11)",
        "",
        "| Item | Value |",
        "|---|---|",
        f"| AI requests without cache | {usage['calls']} |",
        f"| Cache hits | {usage['cacheHits']} |",
        f"| LLM calls | {usage['llmCalls']} (average {c['llmCallsAverage'] or 'n/a'}) |",
        f"| Input tokens | {usage['inputTokens']} (average per LLM call "
        f"{c['inputTokensAverage'] or 'n/a'}) |",
        f"| Output tokens | {usage['outputTokens']} (average per LLM call "
        f"{c['outputTokensAverage'] or 'n/a'}) |",
        f"| Prices | {price_text} |",
        f"| Estimated cost | {f'{usd} USD' if (usd := c['estimatedUsd']) else 'not calculated'} |",
        "",
        "Cost = requests without cache x average LLM calls x (average input tokens x input "
        "price + average output tokens x output price).",
        "",
        "## Matrix: defect_type x actual outcome",
        "",
    ]
    columns = sorted({col for cells in report["matrix"].values() for col in cells}, key=order)
    lines += ["| defect_type | " + " | ".join(columns) + " |", "|---" * (len(columns) + 1) + "|"]
    for defect, cells in report["matrix"].items():
        lines.append(
            f"| `{defect}` | " + " | ".join(str(cells.get(col, 0)) for col in columns) + " |"
        )
    return "\n".join(lines) + "\n"


def safe(name: str) -> str:
    return re.sub(r"[^A-Za-z0-9._-]", "_", name)


def git_describe() -> str:
    # Read-only and local: the commit of the report, "-dirty" if the tree had changes.
    return subprocess.run(
        ["git", "describe", "--always", "--dirty"],  # noqa: S607
        cwd=REPO_ROOT,
        capture_output=True,
        text=True,
        check=True,
    ).stdout.strip()


def relative(path: Path) -> str:
    resolved = path.resolve()
    return str(resolved.relative_to(REPO_ROOT)) if resolved.is_relative_to(REPO_ROOT) else str(path)


def main(
    argv: Sequence[str] | None = None,
    fetch: Fetch | None = None,
    describe: Callable[[], str] = git_describe,
    today: Callable[[], date] = date.today,
) -> int:
    parser = argparse.ArgumentParser(prog="scripts/evaluate.py", description=__doc__)
    parser.add_argument("--batch", required=True, help="batchId of a COMPLETED batch")
    parser.add_argument("--base-url", default="http://localhost:8080")
    parser.add_argument("--labels", type=Path, help="default: data/samples/<sample>.labels.csv")
    parser.add_argument("--out", type=Path, default=REPO_ROOT / "reports")
    parser.add_argument("--input-price", type=Decimal, help="USD per million input tokens")
    parser.add_argument("--output-price", type=Decimal, help="USD per million output tokens")
    parser.add_argument("--prices-date", help="date of the prices, required with them")
    args = parser.parse_args(argv)
    given = [args.input_price, args.output_price, args.prices_date]
    if any(p is not None for p in given) and not all(p is not None for p in given):
        parser.error("--input-price, --output-price and --prices-date go together")
    try:
        fetch = fetch or http_fetch(args.base_url)
        source = fetch(f"/api/v1/ingestions/{args.batch}")["sourceFilename"]
        labels_path = (
            args.labels or REPO_ROOT / "data" / "samples" / f"{Path(source).stem}.labels.csv"
        )
        if labels_path.name != f"{Path(source).stem}.labels.csv":
            raise EvaluationError(f"{labels_path.name} are not the labels of {source}")
        meta, rows = collect(fetch, args.batch, read_labels(labels_path))
        summary = fetch(f"/api/v1/metrics/summary?batchId={args.batch}")["ai"]
        meta |= {
            "command": shlex.join(["scripts/evaluate.py", *(argv or sys.argv[1:])]),
            "commit": describe(),
            "date": today().isoformat(),
            "labels": {
                "path": relative(labels_path),
                "sha256": hashlib.sha256(labels_path.read_bytes()).hexdigest(),
            },
            "usage": {k: summary[k] for k in USAGE_FIELDS},
            "prices": None,
        }
        if args.input_price is not None:
            prices = (str(args.input_price), str(args.output_price), args.prices_date)
            meta["prices"] = dict(zip(("input", "output", "date"), prices, strict=True))
        report = {"meta": meta, "rows": rows} | compute(meta, rows)
        stem = f"eval-{meta['date']}-{safe(meta['ai']['provider'])}-{safe(meta['ai']['model'])}"
        md, js = args.out / f"{stem}.md", args.out / f"{stem}.json"
        if md.exists() or js.exists():
            raise EvaluationError(f"{md} already exists; a published report is never overwritten")
    except EvaluationError as error:
        print(f"evaluate: {error}", file=sys.stderr)
        return 1
    args.out.mkdir(parents=True, exist_ok=True)
    js.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    md.write_text(render(report), encoding="utf-8")
    print(f"{md}\n{json.dumps(report['metrics'])}\n{json.dumps(report['cost'])}")
    return 0
