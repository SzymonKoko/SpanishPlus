# Claude Code working agreement

Read `README.md` and the relevant issue before making changes. Follow `docs/WORKFLOW.md`.

## Mandatory human approval gates

- Work and test locally first.
- Do not create a commit, push a branch, or create/update a pull request until the project owner explicitly approves that exact next action, unless a clearly scoped standing authorization already applies.
- Do not merge any pull request without explicit owner approval.
- A green CI run, completed task, or ChatGPT review does not grant permission to publish or merge.
- Permission is scoped per action. Commit, push, PR creation/update, and merge are separate approvals.
- Do not enable auto-merge, force-push, or bypass repository protections without explicit authorization.
- Before a gated action, summarize what will happen and wait for approval. Never infer approval from silence.

## Required ChatGPT PR review

Every PR must be reviewed by ChatGPT before merge. Provide the PR URL and ask for review of the complete diff, correctness, tests, offline behavior, data/content integrity, accessibility, privacy/security, and issue acceptance criteria. Record findings on the PR, fix them or document why they are not applicable, and wait for owner approval before merge.

After review, close/archive the temporary review session where supported. Do not claim that a ChatGPT conversation can be automatically deleted unless a supported and explicitly authorized mechanism exists. Keep the review record on the PR.

## Visual asset collaboration

For bespoke graphics, collaborate with ChatGPT through the Claude in Chrome browser workflow when available and authorized. Supply a concrete brief: purpose, subject, style, palette, composition, target dimensions/aspect ratio, background/alpha requirements, output format, and intended UI placement. Review the result at actual display size and check consistency before adding it locally. Record source/creation notes. If the workflow is unavailable, prepare the brief and report the blocker rather than silently using unrelated assets.

## Engineering expectations

- Core MVP learning flows must work offline.
- Do not require backend services, user accounts, API keys, or network access for MVP features.
- Keep bundled learning content in validated JSON assets with stable IDs.
- Keep learner progress separate from immutable bundled content.
- Prefer cohesive, medium-sized tasks; avoid breaking work into tiny unrelated issues.
- Add or update tests and documentation with each feature.
- Report test/build commands and their actual results. Never claim a test passed if it was not run.
