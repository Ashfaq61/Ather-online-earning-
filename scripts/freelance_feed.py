#!/usr/bin/env python3
"""Build an attributed feed of public remote freelance/contract opportunities.

Only public feeds are queried. Generic salaried vacancies are excluded even when
their descriptions happen to mention contract work or consulting.
"""
from __future__ import annotations
import json
import re
import time
import urllib.request
from pathlib import Path

OUT = Path("data/freelance-opportunities.json")
CONTRACT_TERMS = re.compile(
    r"\\b(freelanc(?:e|er|ing)|contract(?:or|ual)?|part[- ]time|project[- ]based|hourly|fixed[- ]price|gig)\\b",
    re.I,
)
EXCLUDE = re.compile(
    r"\\b(onsite|on-site|must be located in|US only|USA only|UK only|no remote|"
    r"US citizenship required|U\\.S\\. citizenship|required residency in the U\\.S\\.|"
    r"must reside in the United States|security clearance required)\\b",
    re.I,
)
REMOTE = re.compile(
    r"\\b(remote|worldwide|anywhere|global|work from home|distributed|Pakistan|EMEA|APAC|Asia)\\b",
    re.I,
)


def get_json(url: str):
    req = urllib.request.Request(
        url,
        headers={"User-Agent": "AETHER-FreelanceFeed/1.1 (public listing aggregator; source links retained)"},
    )
    with urllib.request.urlopen(req, timeout=25) as response:
        return json.loads(response.read().decode("utf-8"))


def clean(value) -> str:
    if isinstance(value, (dict, list)):
        value = json.dumps(value, ensure_ascii=False)
    return re.sub(r"\\s+", " ", str(value or "")).strip()


def normalize(title, company, url, description, source, extra=""):
    title, company, url = clean(title), clean(company), clean(url)
    description, extra = clean(description), clean(extra)
    # Match engagement type against the title and structured metadata only.
    # Long descriptions often mention "contract" incidentally and caused salaried
    # engineering/consulting jobs to leak into the freelance feed.
    engagement = " ".join((title, extra))
    if not title or not url.startswith("https://") or not CONTRACT_TERMS.search(engagement):
        return None
    eligibility = " ".join((title, description, extra))
    if EXCLUDE.search(eligibility) or not REMOTE.search(engagement + " " + description[:1200]):
        return None
    return {
        "title": title[:240],
        "company": company[:160] or "Company not listed",
        "url": url,
        "description": description[:5000],
        "source": source,
        "discovered_at": int(time.time()),
    }


def main():
    jobs = {}
    errors = []
    try:
        payload = get_json("https://himalayas.app/jobs/api?limit=100")
        rows = payload if isinstance(payload, list) else payload.get("jobs", payload.get("data", []))
        for item in rows if isinstance(rows, list) else []:
            item = item if isinstance(item, dict) else {}
            url = item.get("applicationLink") or item.get("application_url") or item.get("url") or item.get("link")
            categories = item.get("categories", [])
            row = normalize(
                item.get("title") or item.get("position"),
                item.get("companyName") or item.get("company_name") or item.get("company"),
                url,
                item.get("description") or item.get("excerpt"),
                "Himalayas",
                " ".join(map(clean, categories if isinstance(categories, list) else []))
                + " " + clean(item.get("employmentType") or item.get("employment_type"))
                + " " + clean(item.get("locationRestrictions") or item.get("location")),
            )
            if row:
                jobs[row["url"]] = row
    except Exception as exc:
        errors.append("Himalayas: " + str(exc)[:240])

    try:
        payload = get_json("https://remoteok.com/api")
        rows = payload[1:] if isinstance(payload, list) else []
        for item in rows:
            if not isinstance(item, dict):
                continue
            tags = item.get("tags", [])
            row = normalize(
                item.get("position") or item.get("title"),
                item.get("company"),
                item.get("url"),
                item.get("description"),
                "Remote OK",
                " ".join(map(clean, tags if isinstance(tags, list) else [])) + " "
                + clean(item.get("employment_type") or item.get("location")),
            )
            if row:
                jobs[row["url"]] = row

    except Exception as exc:
        errors.append("Remote OK: " + str(exc)[:240])

    result = sorted(jobs.values(), key=lambda x: x["discovered_at"], reverse=True)[:150]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(
        json.dumps(
            {
                "schema_version": 1,
                "generated_at": int(time.time()),
                "count": len(result),
                "sources": ["Himalayas", "Remote OK"],
                "attribution": "Open each original listing; source attribution and canonical URL are retained.",
                "errors": errors,
                "jobs": result,
            },
            ensure_ascii=False,
            indent=2,
        )
        + "\\n",
        encoding="utf-8",
    )
    print(f"Wrote {len(result)} freelance/contract opportunities; source errors={len(errors)}")
    for error in errors:
        print(error)


if __name__ == "__main__":
    main()
