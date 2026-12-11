import json
import sys

import ml_pipeline

CATEGORIA = 'almacenamiento'
SUB = 'almacenamiento/nvme'
HOJA_1TB = 'almacenamiento/nvme/1tb'
HOJA_500GB = 'almacenamiento/nvme/500gb'
RUTA_1TB = [HOJA_1TB, SUB, CATEGORIA]
RUTA_500GB = [HOJA_500GB, SUB, CATEGORIA]
RUTA_SATA = ['almacenamiento/sata', CATEGORIA]


def _producto(i, precio, ruta, prefijo='ssd'):
    fila = {'url': f'https://site.test/{prefijo}-{i}', 'nombre': f'SSD {prefijo} {i}', 'precio': precio,
            'categoria': 'Almacenamiento', 'genero': '', 'sitio': 'Test', 'subCategoria': 'nvme'}
    if ruta is not None:
        fila['segmento'] = ruta
    return fila


def _correr(tmp_path, monkeypatch, productos):
    entrada = tmp_path / 'ml_productos.json'
    entrada.write_text(json.dumps(productos), encoding='utf-8')
    salida = tmp_path / 'ml_output.json'
    monkeypatch.chdir(tmp_path)
    monkeypatch.setattr(sys, 'argv', ['ml_pipeline.py', str(entrada), str(salida)])
    ml_pipeline.main()
    return json.loads(salida.read_text(encoding='utf-8'))


def _puntaje(salida, prefijo, i):
    return salida['scores'][f'https://site.test/{prefijo}-{i}']


def test_elegir_segmento_toma_la_primera_hoja_con_masa_suficiente():
    poblaciones = {HOJA_1TB: [1] * ml_pipeline.MIN_GROUP, SUB: [1] * 30, CATEGORIA: [1] * 50}
    assert ml_pipeline.elegir_segmento(RUTA_1TB, poblaciones) == HOJA_1TB


def test_elegir_segmento_cae_al_padre_cuando_la_hoja_es_chica():
    poblaciones = {HOJA_1TB: [1] * (ml_pipeline.MIN_GROUP - 1), SUB: [1] * 30, CATEGORIA: [1] * 50}
    assert ml_pipeline.elegir_segmento(RUTA_1TB, poblaciones) == SUB
    poblaciones[SUB] = [1] * 3
    assert ml_pipeline.elegir_segmento(RUTA_1TB, poblaciones) == CATEGORIA


def test_elegir_segmento_sin_ruta_o_sin_masa_no_elige_nada():
    assert ml_pipeline.elegir_segmento([], {CATEGORIA: [1] * 50}) == ''
    assert ml_pipeline.elegir_segmento(RUTA_1TB, {CATEGORIA: [1] * 3}) == ''


def test_ruta_de_segmento_ignora_lo_que_no_es_una_lista_de_slugs():
    assert ml_pipeline.ruta_de_segmento({}) == []
    assert ml_pipeline.ruta_de_segmento({'segmento': 'almacenamiento'}) == []
    assert ml_pipeline.ruta_de_segmento({'segmento': [HOJA_1TB, '', None, 3, CATEGORIA]}) == [HOJA_1TB, CATEGORIA]


def test_la_hoja_con_diez_productos_se_puntua_contra_si_misma(tmp_path, monkeypatch):
    uno_tb = [_producto(i, 300000 + i * 10000, RUTA_1TB, 'tb') for i in range(12)]
    medio_tb = [_producto(i, 100000 + i * 5000, RUTA_500GB, 'gb') for i in range(12)]

    salida = _correr(tmp_path, monkeypatch, uno_tb + medio_tb)

    assert _puntaje(salida, 'tb', 0)['segmento'] == HOJA_1TB
    assert _puntaje(salida, 'gb', 0)['segmento'] == HOJA_500GB
    assert _puntaje(salida, 'tb', 0)['statN'] == 12
    assert set(salida['segmentosStats']) == {HOJA_1TB, HOJA_500GB}
    assert salida['segmentosStats'][HOJA_1TB]['n'] == 12
    assert salida['segmentosStats'][HOJA_1TB]['median'] == 355000
    assert _puntaje(salida, 'tb', 0)['pctil'] < 10
    assert _puntaje(salida, 'tb', 11)['pctil'] > 90


def test_una_hoja_chica_cae_a_la_sub(tmp_path, monkeypatch):
    chica = [_producto(i, 300000 + i * 10000, RUTA_1TB, 'tb') for i in range(3)]
    hermana = [_producto(i, 100000 + i * 5000, RUTA_500GB, 'gb') for i in range(8)]

    salida = _correr(tmp_path, monkeypatch, chica + hermana)

    assert _puntaje(salida, 'tb', 0)['segmento'] == SUB
    assert _puntaje(salida, 'gb', 0)['segmento'] == SUB
    assert _puntaje(salida, 'tb', 0)['statN'] == 11
    assert set(salida['segmentosStats']) == {SUB}


def test_una_sub_chica_cae_a_la_categoria(tmp_path, monkeypatch):
    nvme = [_producto(i, 300000 + i * 10000, RUTA_1TB, 'tb') for i in range(3)]
    sata = [_producto(i, 50000 + i * 1000, RUTA_SATA, 'sata') for i in range(8)]

    salida = _correr(tmp_path, monkeypatch, nvme + sata)

    assert _puntaje(salida, 'tb', 0)['segmento'] == CATEGORIA
    assert _puntaje(salida, 'sata', 0)['segmento'] == CATEGORIA
    assert _puntaje(salida, 'tb', 0)['statN'] == 11
    assert set(salida['segmentosStats']) == {CATEGORIA}


def test_sin_segmento_se_puntua_como_siempre(tmp_path, monkeypatch):
    sin_ruta = [_producto(i, 300000 + i * 10000, None, 'tb') for i in range(12)]
    con_ruta_vacia = [_producto(i, 100000 + i * 5000, [], 'gb') for i in range(12)]

    salida = _correr(tmp_path, monkeypatch, sin_ruta + con_ruta_vacia)

    assert salida['segmentosStats'] == {}
    for prefijo in ('tb', 'gb'):
        puntaje = _puntaje(salida, prefijo, 0)
        assert puntaje['segmento'] == ''
        assert puntaje['statN'] == 24
        assert 'grupo' not in puntaje
    assert 'gruposStats' not in salida


def test_el_percentil_de_una_hoja_difiere_del_de_la_mezcla(tmp_path, monkeypatch):
    uno_tb = [_producto(i, 300000 + i * 10000, RUTA_1TB, 'tb') for i in range(12)]
    medio_tb = [_producto(i, 100000 + i * 5000, RUTA_500GB, 'gb') for i in range(12)]
    sin_segmento = [dict(p) for p in uno_tb + medio_tb]
    for p in sin_segmento:
        del p['segmento']

    con = _correr(tmp_path, monkeypatch, uno_tb + medio_tb)
    sin = _correr(tmp_path, monkeypatch, sin_segmento)

    medio_de_la_hoja = _puntaje(con, 'tb', 5)['pctil']
    medio_de_la_mezcla = _puntaje(sin, 'tb', 5)['pctil']
    assert 40 <= medio_de_la_hoja <= 60
    assert medio_de_la_mezcla >= 65


def test_los_productos_de_precio_cero_no_inflan_la_poblacion_de_un_segmento(tmp_path, monkeypatch):
    nueve = [_producto(i, 300000 + i * 10000, RUTA_1TB, 'tb') for i in range(ml_pipeline.MIN_GROUP - 1)]
    gratis = [_producto(99, 0, RUTA_1TB, 'cero')]

    salida = _correr(tmp_path, monkeypatch, nueve + gratis)

    assert _puntaje(salida, 'tb', 0)['segmento'] == ''
    assert salida['segmentosStats'] == {}
