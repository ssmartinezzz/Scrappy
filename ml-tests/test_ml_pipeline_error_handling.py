# -*- coding: utf-8 -*-
import json
import sys

import pytest

import ml_pipeline



def _serie():
    return [
        {'fecha': '2026-01-01', 'precio': 100.0},
        {'fecha': '2026-01-11', 'precio': 90.0},
    ]


def test_price_velocity_computes_over_a_well_formed_series():
    assert ml_pipeline.HistoricalAnalysis(_serie()).price_velocity() == pytest.approx(-1.0)


def test_price_velocity_degrades_to_zero_on_an_unparseable_date():
    serie = [
        {'fecha': '2026-01-01', 'precio': 100.0},
        {'fecha': 'no-es-una-fecha', 'precio': 90.0},
    ]
    assert ml_pipeline.HistoricalAnalysis(serie).price_velocity() == 0


def test_price_velocity_degrades_to_zero_when_the_first_price_is_zero():
    serie = [
        {'fecha': '2026-01-01', 'precio': 0.0},
        {'fecha': '2026-01-11', 'precio': 90.0},
    ]
    assert ml_pipeline.HistoricalAnalysis(serie).price_velocity() == 0


def test_price_velocity_lets_a_keyboard_interrupt_through(monkeypatch):
    class _InterruptingClock:
        @staticmethod
        def strptime(*_args, **_kwargs):
            raise KeyboardInterrupt("operator pressed ctrl-c mid-analysis")

    monkeypatch.setattr(ml_pipeline, 'datetime', _InterruptingClock)

    analysis = ml_pipeline.HistoricalAnalysis(_serie())
    with pytest.raises(KeyboardInterrupt):
        analysis.price_velocity()


def test_price_velocity_lets_a_system_exit_through(monkeypatch):
    class _ExitingClock:
        @staticmethod
        def strptime(*_args, **_kwargs):
            raise SystemExit(0)

    monkeypatch.setattr(ml_pipeline, 'datetime', _ExitingClock)

    analysis = ml_pipeline.HistoricalAnalysis(_serie())
    with pytest.raises(SystemExit):
        analysis.price_velocity()



def test_cargar_historial_returns_empty_when_no_path_is_given():
    assert ml_pipeline.cargar_historial('') == {}
    assert ml_pipeline.cargar_historial(None) == {}


def test_cargar_historial_returns_empty_when_the_file_does_not_exist(tmp_path):
    assert ml_pipeline.cargar_historial(str(tmp_path / 'nope.json')) == {}


def test_cargar_historial_reads_a_well_formed_file(tmp_path):
    destino = tmp_path / 'historial.json'
    destino.write_text(json.dumps({'http://x/p': [{'fecha': '2026-01-01', 'precio': 10.0}]}),
                       encoding='utf-8')
    assert ml_pipeline.cargar_historial(str(destino)) == {
        'http://x/p': [{'fecha': '2026-01-01', 'precio': 10.0}]
    }


def test_cargar_historial_degrades_to_empty_on_a_corrupt_file(tmp_path):
    destino = tmp_path / 'historial.json'
    destino.write_text('{"roto": ', encoding='utf-8')
    assert ml_pipeline.cargar_historial(str(destino)) == {}


def test_cargar_historial_lets_a_keyboard_interrupt_through(tmp_path, monkeypatch):
    destino = tmp_path / 'historial.json'
    destino.write_text('{}', encoding='utf-8')

    def _interrupting_load(*_args, **_kwargs):
        raise KeyboardInterrupt("operator pressed ctrl-c mid-load")

    monkeypatch.setattr(ml_pipeline.json, 'load', _interrupting_load)

    with pytest.raises(KeyboardInterrupt):
        ml_pipeline.cargar_historial(str(destino))



def test_main_refuses_an_output_path_outside_the_working_directory(tmp_path, monkeypatch):
    trabajo = tmp_path / 'work'
    trabajo.mkdir()
    productos = trabajo / 'ml_productos.json'
    productos.write_text('[]', encoding='utf-8')
    fuera = tmp_path / 'ml_output.json'
    monkeypatch.chdir(trabajo)
    monkeypatch.setattr(sys, 'argv', ['ml_pipeline.py', str(productos), str(fuera)])

    with pytest.raises(ValueError):
        ml_pipeline.main()

    assert not fuera.exists()


def test_main_refuses_a_relative_path_that_climbs_out(tmp_path, monkeypatch):
    trabajo = tmp_path / 'work'
    trabajo.mkdir()
    (tmp_path / 'ml_productos.json').write_text('[]', encoding='utf-8')
    monkeypatch.chdir(trabajo)
    monkeypatch.setattr(sys, 'argv', ['ml_pipeline.py', '../ml_productos.json', 'ml_output.json'])

    with pytest.raises(ValueError):
        ml_pipeline.main()
