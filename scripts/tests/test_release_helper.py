from __future__ import annotations

import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import release_helper as rh


def test_calculate_bump_patch_minor_major():
    assert rh.calculate_bump(3, 4, 13, 93, "patch") == (3, 4, 14, 94, "3.4.14")
    assert rh.calculate_bump(3, 4, 13, 93, "minor") == (3, 5, 0, 94, "3.5.0")
    assert rh.calculate_bump(3, 4, 13, 93, "major") == (4, 0, 0, 94, "4.0.0")


def test_calculate_bump_custom_version_and_code():
    assert rh.calculate_bump(3, 4, 13, 93, "patch", custom_version="4.0.0-beta.1") == (
        4,
        0,
        0,
        94,
        "4.0.0-beta.1",
    )
    assert rh.calculate_bump(3, 4, 13, 93, "patch", custom_version="3.4.13") == (
        3,
        4,
        13,
        93,
        "3.4.13",
    )
    assert rh.calculate_bump(3, 4, 13, 93, "patch", custom_version="v3.4.13", custom_code=120) == (
        3,
        4,
        13,
        120,
        "3.4.13",
    )


def test_calculate_bump_rejects_invalid_input():
    with pytest.raises(ValueError):
        rh.calculate_bump(3, 4, 13, 93, "huge")
    with pytest.raises(ValueError):
        rh.calculate_bump(3, 4, 13, 93, "patch", custom_version="not-a-version")


def test_categorize_commit():
    assert rh.categorize_commit("feat(ui): add dark mode switch") == "features"
    assert rh.categorize_commit("feat!: breaking api change") == "features"
    assert rh.categorize_commit("fix(auth)!: critical auth fix") == "fixes"
    assert rh.categorize_commit("fix: resolve crash on startup") == "fixes"
    assert rh.categorize_commit("perf: pre-compile regex") == "performance"
    assert rh.categorize_commit("refactor: split preferences") == "quality"
    assert rh.categorize_commit("deps: bump dagger") == "maintenance"
    assert rh.categorize_commit("docs: update readme") == "tests_docs"
    assert rh.categorize_commit("random subject") == "other"


def test_format_commit_line_links_and_escapes():
    line = rh.format_commit_line(
        "1234567890123456789012345678901234567890",
        "feat: add <View> feature (#42)",
        "author",
        "xRahul/materialisheep",
    )
    assert "[#42](https://github.com/xRahul/materialisheep/pull/42)" in line
    assert "`<View>`" in line
    assert "[`12345678`](https://github.com/xRahul/materialisheep/commit/1234567890123456789012345678901234567890)" in line
    plain = rh.format_commit_line("1234567890123456789012345678901234567890", "fix: thing", "dev")
    assert plain == "- fix: thing (`12345678` by @dev)"


def test_get_previous_tag_selection(monkeypatch):
    monkeypatch.setattr(rh, "run_git", lambda cmd: "v4.7.6\nv4.7.5\nv4.7.4\n")
    assert rh.get_previous_tag("v4.7.5") == "v4.7.4"
    assert rh.get_previous_tag("v4.7.4") is None
    assert rh.get_previous_tag() == "v4.7.6"


def test_get_previous_tag_empty_and_failure(monkeypatch):
    monkeypatch.setattr(rh, "run_git", lambda cmd: "not-a-tag\n")
    assert rh.get_previous_tag("v1.0.0") is None

    def fail(cmd):
        raise RuntimeError("git unavailable")

    monkeypatch.setattr(rh, "run_git", fail)
    assert rh.get_previous_tag("v1.0.0") is None


def test_generate_changelog_groups_commits(monkeypatch):
    log = (
        "1111111111111111111111111111111111111111\tfeat: add thing (#7)\tAlice\n"
        "2222222222222222222222222222222222222222\tfix: repair thing\tBob\n"
        "3333333333333333333333333333333333333333\tchore(release): prepare release\tBot\n"
        "4444444444444444444444444444444444444444\tdocs: explain thing\tCarol\n"
    )

    def fake_run_git(cmd):
        if cmd and cmd[0] == "rev-parse":
            return ""
        return log

    monkeypatch.setattr(rh, "run_git", fake_run_git)
    out = rh.generate_changelog("v1.0.0", "v1.1.0", repo="xRahul/materialisheep")
    assert "## Release v1.1.0" in out
    assert "**Full Changelog**: [https://github.com/xRahul/materialisheep/compare/v1.0.0...v1.1.0]" in out
    assert "### 🚀 Features & Enhancements" in out
    assert "### 🐛 Bug Fixes" in out
    assert "### 🧪 Tests & Documentation" in out
    assert "chore(release)" not in out
    assert "[#7](https://github.com/xRahul/materialisheep/pull/7)" in out


def test_generate_changelog_empty_fallback_and_apk_checksums(monkeypatch, tmp_path):
    monkeypatch.setattr(rh, "run_git", lambda cmd: (_ for _ in ()).throw(RuntimeError("no git")))
    apk = tmp_path / "materialisheep-1.2.3.apk"
    apk.write_bytes(b"fake-apk")
    out = rh.generate_changelog(None, "v1.2.3", repo="xRahul/materialisheep", apk_dir=str(tmp_path))
    assert "Maintenance release and quality improvements." in out
    assert "`materialisheep-1.2.3.apk`" in out
    assert "### 📦 Assets & Verification" in out


def test_sync_fdroid_recipe_updates_version_and_appends_build_idempotently(tmp_path):
    import yaml

    recipe = tmp_path / "recipe.yml"
    recipe.write_text(
        "License: GPL-3.0-or-later\n"
        "Builds:\n"
        "  - versionName: 4.7.6\n"
        "    versionCode: 109\n"
        "    commit: v4.7.6\n"
        "    gradle:\n"
        "      - yes\n"
        "      - -PversionCode=109\n"
        "      - -PversionName=4.7.6\n"
        "AutoUpdateMode: Version\n"
        "UpdateCheckMode: Tags\n"
        "CurrentVersion: 4.7.6\n"
        "CurrentVersionCode: 109\n"
    )

    rh.sync_fdroid_recipe(str(recipe), "4.7.7", 110, "v4.7.7")
    data = yaml.safe_load(recipe.read_text())
    assert data["CurrentVersion"] == "4.7.7"
    assert data["CurrentVersionCode"] == 110
    assert len(data["Builds"]) == 2
    assert data["Builds"][-1]["versionName"] == "4.7.7"
    assert data["Builds"][-1]["versionCode"] == 110
    assert data["Builds"][-1]["commit"] == "v4.7.7"
    assert data["UpdateCheckMode"] == "Tags"

    rh.sync_fdroid_recipe(str(recipe), "4.7.7", 110, "v4.7.7")
    assert len(yaml.safe_load(recipe.read_text())["Builds"]) == 2


def test_sync_fdroid_recipe_rejects_missing_auto_update(tmp_path):
    recipe = tmp_path / "bad.yml"
    recipe.write_text("Builds: []\n")
    with pytest.raises(ValueError):
        rh.sync_fdroid_recipe(str(recipe), "4.7.7", 110, "v4.7.7")


def test_version_properties_round_trip(tmp_path):
    props_file = tmp_path / "version.properties"
    assert rh.read_version_properties(str(props_file))["VERSION_MAJOR"] == "3"
    rh.write_version_properties(
        str(props_file),
        {"VERSION_MAJOR": "4", "VERSION_MINOR": "8", "VERSION_PATCH": "0", "VERSION_CODE": "110"},
    )
    props = rh.read_version_properties(str(props_file))
    assert props == {
        "VERSION_MAJOR": "4",
        "VERSION_MINOR": "8",
        "VERSION_PATCH": "0",
        "VERSION_CODE": "110",
    }
