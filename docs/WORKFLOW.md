# Development workflow and governance

## Issue-driven implementation

- Claude Code starts from one GitHub issue and reads the project brief and relevant docs.
- Issues should be medium-sized, outcome-oriented, and have observable acceptance criteria.
- Before coding, inspect current repository state and identify affected areas.
- Implement locally, run appropriate checks, and summarize changed files, behavior, risks, and test results.

## Approval gates

The project owner retains control over publication and integration:

| Action | Required authorization |
|---|---|
| Local edits and local tests | May proceed under the assigned issue |
| Create a commit | Explicit owner approval, unless a clearly scoped standing authorization exists |
| Push a branch | Explicit owner approval, unless a clearly scoped standing authorization exists |
| Create or update a PR | Explicit owner approval, unless a clearly scoped standing authorization exists |
| Merge a PR | Explicit owner approval; never inferred from review/CI |
| Enable auto-merge, force-push, or bypass protections | Separate explicit authorization for that operation |

Approval for one action does not imply approval for the next action. Silence is not approval. Before a gated action, state exactly what will be published and wait.

## Mandatory ChatGPT review

Every PR receives a ChatGPT review before merge. The review should inspect:
- Full diff and issue acceptance criteria.
- Correctness, edge cases, and maintainability.
- Tests and build output.
- Offline behavior and hidden network dependencies.
- Local data handling, privacy, and permissions.
- Accessibility, UI behavior, and performance.
- Learning-content accuracy and answer evaluation where relevant.

Record the review findings on the PR. Fix them or document why a finding is not applicable. A ChatGPT review is not a substitute for owner approval to merge.

## Review conversation lifecycle

After review, close or archive the temporary working session where the product supports it. Automatic deletion of a ChatGPT conversation is not assumed to be available through GitHub or Claude Code. Do not claim to delete it or attempt an unsupported destructive action. Keep the PR review comments and decision history for auditability. If the owner wants the chat itself deleted, that may require a separate manual action in the ChatGPT interface.

## Graphics workflow via Claude in Chrome

When a task requires custom graphics, Claude Code should use the Claude in Chrome workflow to collaborate with ChatGPT, if the extension is installed, available, and authorized. Prepare a visual brief that states:
- What the asset is for and where it appears.
- Subject, style, mood, palette, and composition.
- Target dimensions/aspect ratio and display scale.
- Background or transparency requirements.
- Export format and filename convention.
- Any constraints for consistency with existing screens/assets.

Briefs, naming, formats, and the register of sources are in [ASSETS.md](ASSETS.md). Review generated assets at actual device size. Check readability, visual consistency, transparency edges, file size, and provenance/rights notes. If the browser workflow is unavailable, leave a clear blocker and the ready-to-use brief. Adding graphics to a local working tree is allowed under the assigned issue; committing/pushing them follows the same approval gates.

## Pull request checklist

- [ ] Linked issue and acceptance criteria addressed.
- [ ] Build and relevant tests run; results recorded.
- [ ] Offline behavior checked for affected flows.
- [ ] JSON content validated where relevant.
- [ ] Accessibility and permissions reviewed.
- [ ] Screenshots/recordings attached for UI changes.
- [ ] ChatGPT review completed and findings dispositioned.
- [ ] Owner explicitly authorized merge.

## Enforcement limitation

Agent instructions describe required behavior but cannot, by themselves, technically prevent a local agent from making a Git commit. Repository branch protection and required status checks can protect remote branches, but local commit/push approval still depends on the agent/tool workflow and owner-controlled permissions. Configure GitHub rules separately and do not claim these docs are a technical enforcement mechanism.
