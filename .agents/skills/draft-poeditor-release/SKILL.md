---
name: draft-poeditor-release
description: Prepare a PoEditor Android Gradle Plug-in release by reviewing changes since the latest release, updating .version and CHANGELOG.md, and opening a draft release pull request.
---

# Draft a PoEditor Android Gradle Plug-in release

Use this skill when a maintainer asks to prepare the next release PR. The merge of a version bump into `master` runs `.github/workflows/release.yml`, which builds the repo, publishes the plugin to Maven Central, and creates the matching GitHub tag and release.

1. Inspect the worktree and current branch. Start from the latest `master` and fetch the latest tags if needed. Do not mix unrelated uncommitted changes into the release PR. Read `.version`, the latest released changelog entry, and the matching Git tag; resolve any mismatch before drafting.
2. Review `git log <latest-tag>..master` and `git diff <latest-tag>..master` for user-visible changes in the repository. Use the existing [Keep a Changelog](https://keepachangelog.com/en/1.0.0/) categories and SemVer policy in `CHANGELOG.md`. Choose a patch, minor, or major bump from the actual changes; ask the maintainer only when the intended version or release scope cannot be inferred. Exclude routine implementation details that do not affect users.
3. On a new `release/<version>` branch, replace the `Unreleased` placeholders with a clean empty section, insert `## [<version>] - YYYY-MM-DD` above the previous release, and write concise notes under the appropriate categories. Preserve the existing changelog style. Set `.version` to the same version. Update the comparison links so `Unreleased` begins at the new tag and the new release compares the previous tag to the new tag. Review the notes against the diff for omissions and breaking changes.
4. Run `python3 scripts/release.py validate --previous <old-version>` and `./gradlew check assemble`. Inspect the resulting diff. Commit the two release files with the repo's conventional commit style and open a **draft** PR targeting `master` with a clear title and a link or summary of the release notes. Do not create the tag or GitHub release manually; the workflow handles those after the PR merges.

For the first release after adding `.version`, the workflow compares it with the latest tag on the previous `master` commit. For later releases, it compares the new `.version` with the previous file. The top dated changelog entry must match `.version`. Maven Central versions are immutable, so do not reuse an existing release version.
