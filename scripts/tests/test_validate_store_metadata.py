from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import validate_store_metadata as v


def test_read_version_matches_version_properties():
    version, code = v.read_version()
    assert version.count(".") == 2
    assert code > 0


def test_check_records_errors():
    v.errors.clear()
    v.check(True, "ok")
    v.check(False, "broken")
    assert v.errors == ["broken"]
    v.errors.clear()


def test_repository_metadata_validates(capsys):
    v.errors.clear()
    assert v.main() == 0
    out = capsys.readouterr().out
    assert out.startswith("store metadata ok: in.rahulja.materialhn")
