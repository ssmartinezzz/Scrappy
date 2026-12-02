# -*- coding: utf-8 -*-
import json
import sys

import pytest

import ml_train


def _fake_text_meta():
    return {
        "accuracy": 0.87,
        "num_classes": 3,
        "num_train": 40,
        "num_test": 10,
        "classes": ["Remera", "Buzo", "Jean"],
        "trained_at": "2026-07-10T00:00:00",
    }


def _install_fakes(monkeypatch, tmp_path):
    monkeypatch.setenv("SCRAPER_MODELS_ROOT", str(tmp_path / "_models"))
    monkeypatch.setattr(
        ml_train, "load_dataset",
        lambda: [("remera negra", "Remera", "indumentaria", "Nike")] * 60,
    )
    monkeypatch.setattr(ml_train, "train_text_model", lambda cleaned, models_dir: _fake_text_meta())



def test_images_flag_is_noop_and_does_not_crash(monkeypatch, tmp_path, capsys):
    _install_fakes(monkeypatch, tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_train.py", "--images"])

    ml_train.main()

    captured = capsys.readouterr()
    combined = (captured.out + captured.err).lower()
    assert "no-op" in combined
    assert "image training removed" in combined


def test_images_flag_result_has_noop_status(monkeypatch, tmp_path, capsys):
    _install_fakes(monkeypatch, tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_train.py", "--images"])

    ml_train.main()

    captured = capsys.readouterr()
    last_line = [line for line in captured.out.strip().splitlines() if line.strip()][-1]
    results = json.loads(last_line)
    assert results["image"]["status"] == "no-op"
    assert "image training removed" in results["image"]["reason"].lower()



def test_image_training_functions_are_removed():
    removed = (
        "train_image_model", "build_model", "get_device_info",
        "load_image_dataset", "download_images", "_download_one",
        "ProductImageDataset",
    )
    for name in removed:
        assert not hasattr(ml_train, name), (
            f"ml_train.{name} should have been removed — image training is "
            f"decommissioned (spec: ml-training-removal)"
        )



def test_text_training_branch_still_runs_and_is_unaffected_by_images_flag(monkeypatch, tmp_path):
    calls = {"text": 0}

    def fake_train_text(cleaned, models_dir):
        calls["text"] += 1
        return _fake_text_meta()

    monkeypatch.setenv("SCRAPER_MODELS_ROOT", str(tmp_path / "_models"))
    monkeypatch.setattr(ml_train, "load_dataset", lambda: [("remera negra", "Remera", "indumentaria", "Nike")] * 60)
    monkeypatch.setattr(ml_train, "train_text_model", fake_train_text)
    monkeypatch.setattr(sys, "argv", ["ml_train.py"])

    ml_train.main()

    assert calls["text"] == 1


def test_text_training_still_runs_when_images_flag_is_also_passed(monkeypatch, tmp_path):
    calls = {"text": 0}

    def fake_train_text(cleaned, models_dir):
        calls["text"] += 1
        return _fake_text_meta()

    monkeypatch.setenv("SCRAPER_MODELS_ROOT", str(tmp_path / "_models"))
    monkeypatch.setattr(ml_train, "load_dataset", lambda: [("remera negra", "Remera", "indumentaria", "Nike")] * 60)
    monkeypatch.setattr(ml_train, "train_text_model", fake_train_text)
    monkeypatch.setattr(sys, "argv", ["ml_train.py", "--images"])

    ml_train.main()

    assert calls["text"] == 1


def test_results_have_no_image_key_when_images_flag_not_passed(monkeypatch, tmp_path, capsys):
    _install_fakes(monkeypatch, tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_train.py"])

    ml_train.main()

    captured = capsys.readouterr()
    last_line = [line for line in captured.out.strip().splitlines() if line.strip()][-1]
    results = json.loads(last_line)
    assert "image" not in results


def test_summary_does_not_report_an_image_error_when_images_were_not_requested(monkeypatch, tmp_path, capsys):
    _install_fakes(monkeypatch, tmp_path)
    monkeypatch.setattr(sys, "argv", ["ml_train.py"])

    ml_train.main()

    assert "Imagen" not in capsys.readouterr().err



def test_load_dataset_returns_empty_when_database_url_unset(monkeypatch):
    monkeypatch.delenv("DATABASE_URL", raising=False)

    rows = ml_train.load_dataset()

    assert rows == []
