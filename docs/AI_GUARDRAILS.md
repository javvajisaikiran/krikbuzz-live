# AI Guardrails & Grounding

## Feature A — Non-Blocking Ball-by-Ball Commentary
- Delivery commits to MySQL and broadcasts immediately with factual fallback commentary (`commentarySource: "FALLBACK"`).
- `AiService.generateCommentaryAsync` sends ONLY verified JSON facts (`batter`, `bowler`, `runs`, `over`, `wicket`, `extraType`) to Gemini.
- Response is validated, persisted against the original `seq`, and broadcast as `commentary_update` (never a duplicate `ball` event).

## Feature B — Grounded Ask the Match
- Backend computes verified statistics deterministically from MySQL (`MatchService.getScorecard` & current innings `balls`).
- Common statistical queries return verified backend templates; optional Gemini phrasing is checked by `AiGuardrails.validateNumericClaims` so invented numbers are rejected.
- Prompt injection markers (`ignore previous instructions`, `api key`, `drop table`, etc.) are blocked.
- Unsupported questions return the exact refusal:
  `"I cannot answer that question using the available match data."`

## Feature C — Layered Chat Moderation
- Deterministic regex/spam check executes first (blocks slurs, abuse, threats, repetition spam).
- When `GEMINI_API_KEY` is set, Gemini returns structured JSON `{"allowed": boolean, "reason": string}`.
- Blocked messages return HTTP `422`, are logged as `BLOCKED`, and are never broadcast.
