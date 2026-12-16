#!/usr/bin/env python3
"""
Release Helper Script for Materialisheep
Handles semantic version bumping, changelog generation, APK checksum calculation, and release packaging.
"""

import argparse
import hashlib
import os
import re
import subprocess
import sys
from typing import Dict, List, Optional, Tuple


def read_version_properties(filepath: str) -> Dict[str, str]:
    props = {}
    if not os.path.exists(filepath):
        return {
            "VERSION_MAJOR": "3",
            "VERSION_MINOR": "4",
            "VERSION_PATCH": "13",
            "VERSION_CODE": "93",
        }
    with open(filepath, "r", encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                key, val = line.split("=", 1)
                # Strip comments and surrounding quotes
                clean_val = val.split("#")[0].strip().strip("\"'")
                props[key.strip()] = clean_val
    return props


def write_version_properties(filepath: str, props: Dict[str, str]) -> None:
    with open(filepath, "w", encoding="utf-8") as f:
        f.write(f"VERSION_MAJOR={props.get('VERSION_MAJOR', '3')}\n")
        f.write(f"VERSION_MINOR={props.get('VERSION_MINOR', '4')}\n")
        f.write(f"VERSION_PATCH={props.get('VERSION_PATCH', '0')}\n")
        f.write(f"VERSION_CODE={props.get('VERSION_CODE', '1')}\n")


def calculate_bump(
    current_major: int,
    current_minor: int,
    current_patch: int,
    current_code: int,
    bump_type: str,
    custom_version: Optional[str] = None,
    custom_code: Optional[int] = None,
) -> Tuple[int, int, int, int, str]:
    """Returns (new_major, new_minor, new_patch, new_code, full_version_string)"""
    if custom_version:
        clean_v = custom_version.lstrip("v").strip()
        match = re.match(r"^(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?$", clean_v)
        if not match:
            raise ValueError(f"Invalid custom version format: {custom_version}. Expected e.g. 3.5.0 or 4.0.0-beta.1")
        new_major = int(match.group(1))
        new_minor = int(match.group(2))
        new_patch = int(match.group(3) or 0)
        prerelease = match.group(4) or ""
        full_version = f"{new_major}.{new_minor}.{new_patch}" + (f"-{prerelease}" if prerelease else "")
    else:
        b_type = bump_type.lower()
        if b_type == "major":
            new_major = current_major + 1
            new_minor = 0
            new_patch = 0
        elif b_type == "minor":
            new_major = current_major
            new_minor = current_minor + 1
            new_patch = 0
        elif b_type == "patch":
            new_major = current_major
            new_minor = current_minor
            new_patch = current_patch + 1
        else:
            raise ValueError(f"Unknown bump type: {bump_type}. Choose 'patch', 'minor', or 'major'.")
        full_version = f"{new_major}.{new_minor}.{new_patch}"

    if custom_code is not None:
        new_code = custom_code
    elif custom_version and (new_major, new_minor, new_patch) == (current_major, current_minor, current_patch):
        new_code = current_code
    else:
        new_code = current_code + 1

    return new_major, new_minor, new_patch, new_code, full_version


def run_git(cmd: List[str]) -> str:
    result = subprocess.run(
        ["git"] + cmd,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=True,
    )
    return result.stdout.strip()


def get_previous_tag(current_tag: Optional[str] = None) -> Optional[str]:
    try:
        tags_output = run_git(["tag", "--sort=-v:refname"])
        tags = [t.strip() for t in tags_output.splitlines() if t.strip() and re.match(r"^v?\d+\.\d+", t.strip())]
        if not tags:
            return None
        clean_curr = current_tag.lstrip("v").strip() if current_tag else None
        normalized = [t.lstrip("v").strip() for t in tags]
        if clean_curr and clean_curr in normalized:
            idx = normalized.index(clean_curr)
            if idx + 1 < len(tags):
                return tags[idx + 1]
            return None
        return tags[0]
    except Exception:
        return None


def categorize_commit(subject: str) -> str:
    sub = subject.strip().lower()
    if re.match(r"^(feat|feature)(\(.*\))?!?:", sub) or "✨" in sub:
        return "features"
    if re.match(r"^(fix|bug|bugfix)(\(.*\))?!?:", sub) or "🐛" in sub or "hotfix" in sub:
        return "fixes"
    if re.match(r"^(perf|optimize)(\(.*\))?!?:", sub) or "⚡" in sub:
        return "performance"
    if re.match(r"^(security|sec|refactor)(\(.*\))?!?:", sub) or "🧹" in sub or "🛡️" in sub:
        return "quality"
    if re.match(r"^(deps|dependencies|build|ci|chore)(\(.*\))?!?:", sub):
        return "maintenance"
    if re.match(r"^(test|docs|doc)(\(.*\))?!?:", sub) or "🧪" in sub:
        return "tests_docs"
    return "other"


def format_commit_line(commit_hash: str, subject: str, author: str, repo: Optional[str] = None) -> str:
    clean_sub = subject.strip()
    
    # Escape unlinked XML/HTML angle brackets to prevent markdown breakage
    clean_sub = re.sub(r'<([a-zA-Z0-9_]+)>', r'`<\1>`', clean_sub)

    # Format PR links: #123 -> [#123](https://github.com/repo/pull/123) without breaking existing markdown links
    if repo:
        clean_sub = re.sub(
            r'(?<!\[)#(\d+)\b(?![^\[]*\])',
            rf"[#\1](https://github.com/{repo}/pull/\1)",
            clean_sub,
        )
        short_hash = commit_hash[:8]
        hash_link = f"[`{short_hash}`](https://github.com/{repo}/commit/{commit_hash})"
    else:
        short_hash = commit_hash[:8]
        hash_link = f"`{short_hash}`"

    return f"- {clean_sub} ({hash_link} by @{author})"


def generate_changelog(
    prev_tag: Optional[str],
    current_tag: str,
    repo: Optional[str] = "xRahul/materialisheep",
    apk_dir: Optional[str] = None,
) -> str:
    # Check if current_tag exists in git to scope range
    target = "HEAD"
    try:
        run_git(["rev-parse", "--verify", f"refs/tags/{current_tag}"])
        target = current_tag
    except Exception:
        pass

    if prev_tag:
        range_spec = f"{prev_tag}..{target}"
    else:
        # Fallback to recent 50 commits if previous tag unavailable
        range_spec = f"{target} -n 50"

    try:
        cmd = ["log", '--pretty=format:%H%x09%s%x09%an']
        if " -n " in range_spec:
            parts = range_spec.split(" -n ")
            cmd.extend([parts[0], "-n", parts[1]])
        else:
            cmd.append(range_spec)
        log_raw = run_git(cmd)
    except Exception:
        log_raw = ""

    categories = {
        "features": ("🚀 Features & Enhancements", []),
        "fixes": ("🐛 Bug Fixes", []),
        "performance": ("⚡ Performance Improvements", []),
        "quality": ("🛡️ Security & Code Quality", []),
        "maintenance": ("📦 Dependencies & Maintenance", []),
        "tests_docs": ("🧪 Tests & Documentation", []),
        "other": ("📝 Other Changes", []),
    }

    if log_raw:
        for line in log_raw.splitlines():
            if not line.strip() or len(line) < 42:
                continue
            c_hash = line[:40]
            remainder = line[41:] if line[40] == "\t" else line[40:]
            if "\t" in remainder:
                c_subject, c_author = remainder.rsplit("\t", 1)
            else:
                c_subject, c_author = remainder, "unknown"

            # Filter out release commits
            if re.match(r"^chore\(release\):", c_subject, re.IGNORECASE):
                continue
            cat_key = categorize_commit(c_subject)
            formatted_line = format_commit_line(c_hash, c_subject, c_author, repo)
            categories[cat_key][1].append(formatted_line)

    lines = []
    lines.append(f"## Release {current_tag}")
    lines.append("")
    if prev_tag and repo:
        lines.append(f"**Full Changelog**: [https://github.com/{repo}/compare/{prev_tag}...{current_tag}](https://github.com/{repo}/compare/{prev_tag}...{current_tag})")
        lines.append("")

    has_content = False
    for _, (title, item_list) in categories.items():
        if item_list:
            has_content = True
            lines.append(f"### {title}")
            for item in item_list:
                lines.append(item)
            lines.append("")

    if not has_content:
        lines.append("Maintenance release and quality improvements.")
        lines.append("")

    # Add APK Details & Checksums if APK directory exists
    if apk_dir and os.path.isdir(apk_dir):
        all_apks = [f for f in os.listdir(apk_dir) if f.endswith(".apk")]
        named_apks = [f for f in all_apks if f.startswith("materialisheep-")]
        apk_files = named_apks if named_apks else all_apks
        if apk_files:
            lines.append("### 📦 Assets & Verification")
            lines.append("| File | Size | SHA-256 Checksum |")
            lines.append("|---|---|---|")
            for apk_name in sorted(apk_files):
                apk_path = os.path.join(apk_dir, apk_name)
                size_mb = os.path.getsize(apk_path) / (1024 * 1024)
                with open(apk_path, "rb") as f:
                    sha256 = hashlib.sha256(f.read()).hexdigest()
                lines.append(f"| `{apk_name}` | {size_mb:.2f} MB | `{sha256}` |")
            lines.append("")

    lines.append("---")
    lines.append("*Compatible with Android 12+ (API 31–36)*")
    return "\n".join(lines)


def sync_fdroid_recipe(filepath: str, version: str, code: int, tag: str) -> None:
    """Updates the F-Droid recipe current version and appends a Builds entry."""
    with open(filepath, "r", encoding="utf-8") as f:
        text = f.read()
    if "\nAutoUpdateMode:" not in text:
        raise ValueError(f"{filepath} has no AutoUpdateMode section")
    text = re.sub(r"(?m)^CurrentVersion:.*$", f"CurrentVersion: {version}", text)
    text = re.sub(r"(?m)^CurrentVersionCode:.*$", f"CurrentVersionCode: {code}", text)
    if not re.search(rf"(?m)^\s+versionCode:\s*{int(code)}\s*$", text):
        build_block = (
            f"  - versionName: {version}\n"
            f"    versionCode: {code}\n"
            f"    commit: {tag}\n"
            "    gradle:\n"
            "      - yes\n"
            f"      - -PversionCode={code}\n"
            f"      - -PversionName={version}\n"
        )
        text = text.replace("\nAutoUpdateMode:", "\n" + build_block + "\nAutoUpdateMode:", 1)
    with open(filepath, "w", encoding="utf-8") as f:
        f.write(text)


def run_tests() -> None:
    print("Running release_helper tests...")
    # Test 1: Patch bump
    assert calculate_bump(3, 4, 13, 93, "patch") == (3, 4, 14, 94, "3.4.14")
    # Test 2: Minor bump
    assert calculate_bump(3, 4, 13, 93, "minor") == (3, 5, 0, 94, "3.5.0")
    # Test 3: Major bump
    assert calculate_bump(3, 4, 13, 93, "major") == (4, 0, 0, 94, "4.0.0")
    # Test 4: Custom version bump with pre-release tag
    assert calculate_bump(3, 4, 13, 93, "patch", custom_version="4.0.0-beta.1") == (4, 0, 0, 94, "4.0.0-beta.1")
    # Test 5: Custom version sync (no bump if same)
    assert calculate_bump(3, 4, 13, 93, "patch", custom_version="3.4.13") == (3, 4, 13, 93, "3.4.13")
    # Test 6: Categorize commits including breaking change syntax
    assert categorize_commit("feat(ui): add dark mode switch") == "features"
    assert categorize_commit("feat!: breaking api change") == "features"
    assert categorize_commit("fix(auth)!: critical auth fix") == "fixes"
    assert categorize_commit("fix: resolve crash on startup") == "fixes"
    assert categorize_commit("perf: pre-compile regex") == "performance"
    assert categorize_commit("deps: bump dagger") == "maintenance"
    # Test 7: PR formatting
    line = format_commit_line("1234567890123456789012345678901234567890", "feat: add <View> feature (#42)", "author", "xRahul/materialisheep")
    assert "[#42](https://github.com/xRahul/materialisheep/pull/42)" in line
    assert "`<View>`" in line
    print("All release_helper tests passed successfully!")


def main():
    parser = argparse.ArgumentParser(description="Materialisheep Release Helper")
    subparsers = parser.add_subparsers(dest="command")

    # Bump command
    bump_parser = subparsers.add_parser("bump", help="Bump version in version.properties")
    bump_parser.add_argument("--properties-file", default="version.properties", help="Path to version.properties")
    bump_parser.add_argument("--type", choices=["patch", "minor", "major"], default="patch", help="Bump type")
    bump_parser.add_argument("--custom-version", default=None, help="Explicit x.y.z version (e.g. 3.5.0 or 4.0.0-beta.1)")
    bump_parser.add_argument("--custom-code", type=int, default=None, help="Explicit versionCode")
    bump_parser.add_argument("--dry-run", action="store_true", help="Print changes without writing file")

    # Changelog command
    ch_parser = subparsers.add_parser("changelog", help="Generate release changelog")
    ch_parser.add_argument("--prev-tag", default=None, help="Previous release tag (default: latest tag)")
    ch_parser.add_argument("--curr-tag", required=True, help="Current release tag (e.g. v3.4.14)")
    ch_parser.add_argument("--repo", default="xRahul/materialisheep", help="GitHub repo for PR and commit links")
    ch_parser.add_argument("--apk-dir", default=None, help="Path to release APK directory for checksums")
    ch_parser.add_argument("--output", default=None, help="Output markdown file path")

    recipe_parser = subparsers.add_parser(
        "sync-recipe", help="Sync the F-Droid recipe to a release version"
    )
    recipe_parser.add_argument(
        "--file", default="metadata/in.rahulja.materialhn.yml", help="Path to F-Droid recipe"
    )
    recipe_parser.add_argument("--version", required=True, help="Release version, e.g. 4.7.7")
    recipe_parser.add_argument("--code", type=int, required=True, help="Release versionCode")
    recipe_parser.add_argument("--tag", required=True, help="Release tag, e.g. v4.7.7")

    # Test argument
    parser.add_argument("--test", action="store_true", help="Run self-tests")

    args = parser.parse_args()

    if args.test:
        run_tests()
        sys.exit(0)

    if args.command == "bump":
        props = read_version_properties(args.properties_file)
        cur_maj = int(props.get("VERSION_MAJOR", "3"))
        cur_min = int(props.get("VERSION_MINOR", "4"))
        cur_patch = int(props.get("VERSION_PATCH", "13"))
        cur_code = int(props.get("VERSION_CODE", "93"))

        new_maj, new_min, new_patch, new_code, full_version_str = calculate_bump(
            cur_maj,
            cur_min,
            cur_patch,
            cur_code,
            args.type,
            custom_version=args.custom_version if args.custom_version else None,
            custom_code=args.custom_code,
        )

        new_tag_str = f"v{full_version_str}"

        updated_props = {
            "VERSION_MAJOR": str(new_maj),
            "VERSION_MINOR": str(new_min),
            "VERSION_PATCH": str(new_patch),
            "VERSION_CODE": str(new_code),
        }

        if not args.dry_run:
            write_version_properties(args.properties_file, updated_props)

        print(f"BUMPED_VERSION={full_version_str}")
        print(f"BUMPED_TAG={new_tag_str}")
        print(f"BUMPED_CODE={new_code}")

    elif args.command == "sync-recipe":
        sync_fdroid_recipe(args.file, args.version, args.code, args.tag)
        print(f"Recipe synced to {args.version} ({args.code}) {args.tag}")

    elif args.command == "changelog":
        prev_tag = args.prev_tag or get_previous_tag(args.curr_tag)
        changelog_md = generate_changelog(
            prev_tag=prev_tag,
            current_tag=args.curr_tag,
            repo=args.repo,
            apk_dir=args.apk_dir,
        )

        if args.output:
            with open(args.output, "w", encoding="utf-8") as f:
                f.write(changelog_md)
            print(f"Changelog written to {args.output}")
        else:
            print(changelog_md)

    else:
        parser.print_help()


if __name__ == "__main__":
    main()
