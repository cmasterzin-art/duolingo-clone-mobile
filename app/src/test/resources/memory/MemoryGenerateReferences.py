"""Replay the bee-fsrs v0.1.0 vectors through py-fsrs v6.3.1.

Run with PYTHONPATH pointing to the pinned py-fsrs checkout. The first
argument is bee-fsrs v0.1.0 testdata/upstream-reference-cases.json.
The second is src/test/resources/memory/fsrs-reference.json.
"""
import copy
from datetime import datetime, timedelta, timezone
import json
from pathlib import Path
import sys

from fsrs import Card, Rating, Scheduler, State


def replay(case):
    if case["kind"] == "validation":
        return

    scheduler = Scheduler(
        parameters=case["parameters"],
        desired_retention=case.get("desiredRetention", 0.9),
        maximum_interval=case.get("maximumInterval", 36500),
        learning_steps=(),
        relearning_steps=(),
        enable_fuzzing=False,
    )
    kind = case["kind"]
    if kind == "interval":
        case["expectedNextIntervalDays"] = scheduler._next_interval(stability=case["stability"])
        return

    rating = Rating[case["rating"].title()]
    if kind == "initial":
        case["expectedInitialState"] = {
            "stability": scheduler._initial_stability(rating=rating),
            "difficulty": scheduler._initial_difficulty(rating=rating, clamp=True),
        }
    elif kind == "shortTerm":
        case["expectedShortTermStability"] = scheduler._short_term_stability(
            stability=case["stability"], rating=rating
        )
    elif kind == "review":
        now = datetime(2026, 12, 4, tzinfo=timezone.utc)
        card = Card(
            card_id=1,
            state=State.Review,
            stability=case["previousState"]["stability"],
            difficulty=case["previousState"]["difficulty"],
            last_review=now - timedelta(days=case["elapsedDays"]),
            due=now,
        )
        updated, _ = scheduler.review_card(card, rating, now)
        case["expectedNextState"] = {
            "stability": updated.stability,
            "difficulty": updated.difficulty,
        }
        case["expectedRetrievability"] = scheduler.get_card_retrievability(card, now)
        case["expectedNextIntervalDays"] = (updated.due - now).days
    else:
        raise ValueError(f"Unknown case type {kind}")


def main(seed, output):
    baseline = json.loads(Path(seed).read_text(encoding="utf-8"))
    oracle = copy.deepcopy(baseline)
    oracle["generatedBy"] = "MemoryGenerateReferences.py / py-fsrs v6.3.1"
    oracle["reference"]["notes"] = [
        "Inputs from bee-fsrs v0.1.0, outputs replayed against py-fsrs v6.3.1.",
        "Validation cases cover the vendored Kotlin library's own public contracts.",
        "One exact half-day interval was added to exercise the reference rounding rule.",
    ]
    interval = copy.deepcopy(next(case for case in baseline["cases"] if case["kind"] == "interval"))
    interval["name"] = "interval_rounds_exact_half_to_nearest_even"
    interval["stability"] = 2.5
    oracle["cases"].append(interval)
    for case in oracle["cases"]:
        replay(case)
    Path(output).write_text(json.dumps(oracle, indent=2, sort_keys=True) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main(*sys.argv[1:])
