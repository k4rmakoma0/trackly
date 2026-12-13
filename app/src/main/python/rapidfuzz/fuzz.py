"""Pure-Python implementation of rapidfuzz.fuzz scoring helpers."""

from __future__ import annotations

import re
from difflib import SequenceMatcher
from typing import Callable, Optional

_NON_ALNUM_RE = re.compile(r"[^\w\s]", re.UNICODE)


def _default_process(text: str) -> str:
    if not text:
        return ""
    cleaned = _NON_ALNUM_RE.sub(" ", str(text).lower())
    return " ".join(cleaned.split())


def _apply_processor(
    s1: Optional[str],
    s2: Optional[str],
    processor: Optional[Callable[[str], str]] = None,
) -> tuple[str, str]:
    a = "" if s1 is None else str(s1)
    b = "" if s2 is None else str(s2)
    if processor is not None:
        a = processor(a)
        b = processor(b)
    return a, b


def _cutoff(score: float, score_cutoff: Optional[float]) -> float:
    if score_cutoff is not None and score < score_cutoff:
        return 0.0
    return float(score)


def ratio(
    s1: Optional[str],
    s2: Optional[str],
    *,
    processor: Optional[Callable[[str], str]] = None,
    score_cutoff: Optional[float] = None,
) -> float:
    a, b = _apply_processor(s1, s2, processor)
    if not a and not b:
        return _cutoff(100.0, score_cutoff)
    if not a or not b:
        return _cutoff(0.0, score_cutoff)
    score = SequenceMatcher(None, a, b).ratio() * 100.0
    return _cutoff(score, score_cutoff)


def partial_ratio(
    s1: Optional[str],
    s2: Optional[str],
    *,
    processor: Optional[Callable[[str], str]] = None,
    score_cutoff: Optional[float] = None,
) -> float:
    a, b = _apply_processor(s1, s2, processor)
    if not a and not b:
        return _cutoff(100.0, score_cutoff)
    if not a or not b:
        return _cutoff(0.0, score_cutoff)
    shorter, longer = (a, b) if len(a) <= len(b) else (b, a)
    matcher = SequenceMatcher(None, shorter, longer)
    best = 0.0
    for _, j, _ in matcher.get_matching_blocks():
        start = max(0, j - len(shorter))
        end = start + len(shorter)
        candidate = longer[start:end]
        if candidate:
            best = max(best, SequenceMatcher(None, shorter, candidate).ratio() * 100.0)
    return _cutoff(best, score_cutoff)


def token_sort_ratio(
    s1: Optional[str],
    s2: Optional[str],
    *,
    processor: Optional[Callable[[str], str]] = _default_process,
    score_cutoff: Optional[float] = None,
) -> float:
    a, b = _apply_processor(s1, s2, processor)
    sa = " ".join(sorted(a.split()))
    sb = " ".join(sorted(b.split()))
    return ratio(sa, sb, processor=None, score_cutoff=score_cutoff)


def token_set_ratio(
    s1: Optional[str],
    s2: Optional[str],
    *,
    processor: Optional[Callable[[str], str]] = _default_process,
    score_cutoff: Optional[float] = None,
) -> float:
    a, b = _apply_processor(s1, s2, processor)
    tokens_a = set(a.split())
    tokens_b = set(b.split())
    if not tokens_a and not tokens_b:
        return _cutoff(100.0, score_cutoff)
    if not tokens_a or not tokens_b:
        return _cutoff(0.0, score_cutoff)

    intersection = sorted(tokens_a & tokens_b)
    diff_a = sorted(tokens_a - tokens_b)
    diff_b = sorted(tokens_b - tokens_a)

    sect = " ".join(intersection)
    comb_a = " ".join(intersection + diff_a).strip()
    comb_b = " ".join(intersection + diff_b).strip()

    candidates = [
        ratio(sect, comb_a) if sect else 0.0,
        ratio(sect, comb_b) if sect else 0.0,
        ratio(comb_a, comb_b),
    ]
    return _cutoff(max(candidates), score_cutoff)


def WRatio(
    s1: Optional[str],
    s2: Optional[str],
    *,
    processor: Optional[Callable[[str], str]] = _default_process,
    score_cutoff: Optional[float] = None,
) -> float:
    a, b = _apply_processor(s1, s2, processor)
    if not a or not b:
        return _cutoff(0.0, score_cutoff)
    scores = [
        ratio(a, b),
        partial_ratio(a, b) * 0.9,
        token_sort_ratio(a, b, processor=None) * 0.95,
        token_set_ratio(a, b, processor=None) * 0.95,
    ]
    return _cutoff(max(scores), score_cutoff)


__all__ = ["ratio", "partial_ratio", "token_sort_ratio", "token_set_ratio", "WRatio"]
