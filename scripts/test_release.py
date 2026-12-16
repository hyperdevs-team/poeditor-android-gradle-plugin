import tempfile
import unittest
from pathlib import Path

from release import release_data


class ReleaseDataTests(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        (self.root / ".version").write_text("5.1.0\n", encoding="utf-8")
        self.changelog = """# Changelog
<!--
## [Unreleased]
### Added
- No new features!
-->
## [Unreleased]
### Added
- No new features!

## [5.1.0] - 2026-12-16
### Added
- Add a public feature.

## [5.0.0] - 2026-07-28
### Fixed
- Fix a bug.

[Unreleased]: https://github.com/hyperdevs-team/poeditor-android-gradle-plugin/compare/5.1.0...HEAD
[5.1.0]: https://github.com/hyperdevs-team/poeditor-android-gradle-plugin/compare/5.0.0...5.1.0
"""
        self.write_changelog()

    def write_changelog(self):
        (self.root / "CHANGELOG.md").write_text(self.changelog, encoding="utf-8")

    def test_extracts_only_current_release_notes(self):
        version, notes = release_data(self.root, "5.0.0")
        self.assertEqual(version, "5.1.0")
        self.assertEqual(notes, "### Added\n- Add a public feature.\n")

    def test_rejects_reused_version(self):
        with self.assertRaisesRegex(ValueError, "must be newer"):
            release_data(self.root, "5.1.0")

    def test_rejects_mismatched_comparison_link(self):
        self.changelog = self.changelog.replace("5.0.0...5.1.0", "4.3.1...5.1.0")
        self.write_changelog()
        with self.assertRaisesRegex(ValueError, "comparison link"):
            release_data(self.root, "5.0.0")

    def test_rejects_placeholder_notes(self):
        self.changelog = self.changelog.replace("Add a public feature.", "No new features!")
        self.write_changelog()
        with self.assertRaisesRegex(ValueError, "no actual changes"):
            release_data(self.root, "5.0.0")


if __name__ == "__main__":
    unittest.main()
