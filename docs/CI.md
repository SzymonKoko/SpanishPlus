# Automated checks

`.github/workflows/ci.yml` runs one job, **`Android checks`**, for every pull request and every push to `main`. It needs no secrets or API keys, and its token can only read the repository.

| Step | Fails when |
|---|---|
| Validate the Gradle wrapper | `gradle-wrapper.jar` is not one that Gradle has published |
| Check the course and its tools | A word is used before it is taught, a built file differs from its source, a released ID is missing, or a test of the tools fails ([AUTHORING.md](AUTHORING.md)) |
| Build the app and the emulator tests | The app or any test does not compile |
| Run unit tests and validate the content | A test fails or the bundled content is invalid ([CONTENT_FORMAT.md](CONTENT_FORMAT.md)) |
| Check that the tests really ran | No test ran, or `BundledCatalogTest`, which loads the bundled content, did not run |
| Run lint | Lint reports an error. Warnings do not fail it |

When the job fails, its reports are attached to the run for 7 days. [DEVELOPMENT.md](DEVELOPMENT.md) has the same checks for your computer.

## Decisions

- **Actions are pinned to full commit hashes**, with the version in a comment, because a tag can be moved to other code. To update one, look up the hash of the new release, read its release notes, and open a normal PR. There is no update bot: it would open PRs without the owner's approval.
- **Few actions.** Three come from GitHub and one from Gradle. `setup-java` caches the dependencies, so `gradle/actions` is used only to validate the wrapper.
- **`--no-build-cache`**, so that tests run every time instead of being restored from an earlier result.
- **`ubuntu-24.04` instead of `ubuntu-latest`**, so that the Ubuntu version changes only in a PR. GitHub still updates the tools in this image. It includes Android platform 36.
- **`pull_request`, not `pull_request_target`**, so that code from a fork never runs with write access.
- **Lint warnings are allowed.** Most of them say that a newer library exists, so they appear without any change in this repository.
- **No formatter check.** The project has no formatter, and adding one would reformat existing code. The style is `kotlin.code.style=official`, checked in review.

## Emulator tests stay local

The tests in `app/src/androidTest` are compiled in CI but not run there. During issues #6 to #8, full runs failed several times because the emulator was overloaded: windows without focus, a playback limit of 10 seconds, a device that Gradle could not see. The same code passed later. A required check that fails like this teaches people to run it again until it is green, which also hides real failures. It would also need another third-party action and make every PR wait for an emulator to start.

The price is that CI does not notice broken screens, navigation, database migrations on Android, or audio. Therefore run them locally before a PR and after the last code change, as [DEVELOPMENT.md](DEVELOPMENT.md) describes, and put the number of tests in the PR. Only a change that cannot affect the app, such as documentation, can go without them.

Reconsider this when full local runs have passed for some weeks without a rerun, or when somebody other than the owner contributes regularly. Start with a job that is not required.

## Recommended rules for `main`

Only the owner can set this up, and nothing here has been changed. Checked on 2026-12-28: `main` has no protection, so anyone with write access can push to it directly, with or without passing checks.

First let `Android checks` run once on a PR. Then, on GitHub:

1. Open **Settings**, choose **Rulesets** in the left sidebar, and then **New ruleset > New branch ruleset**.
2. Name it `main` and set the enforcement status to **Active**.
3. Leave the **Bypass list** empty. With the administrator role on it, the rules would not stop the owner's account, which Claude Code also uses.
4. Under **Target branches**, include the default branch.
5. Keep **Restrict deletions** and **Block force pushes** selected.
6. Select **Require a pull request before merging** and set **Required approvals to 0**.
7. Select **Require status checks to pass**, add **`Android checks`**, and choose **GitHub Actions** as its source. Also select **Require branches to be up to date before merging**.
8. Create the ruleset. To check it, open the next PR and see that merging is blocked until `Android checks` has passed.

These settings would block a sole maintainer:

- **One or more required approvals.** GitHub does not let authors approve their own PRs, and PRs opened by Claude Code belong to the owner's account.
- **Review from code owners** or **approval of the most recent push by someone else**, for the same reason.
- **A required check that never reports.** That happens when the job is renamed or the workflow gets a path filter. Change the rules together with the name, and do not add path filters.

Auto-merge is off and should stay off: it would merge without a separate decision by the owner.

### What the rules cannot do

GitHub sees Claude Code as the owner. The rules can require a PR and passing checks, but they cannot tell whether the owner approved a push, a PR, or a merge, or whether ChatGPT reviewed it. The owner can also change the rules at any time. [WORKFLOW.md](WORKFLOW.md#what-is-not-enforced) describes what remains a matter of agreement.
