#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import os
import sys
import threading
from datetime import datetime, timezone
from pathlib import Path

MODEL_ID = "hf-hub:Marqo/marqo-fashionSigLIP"
MODEL_VERSION = "marqo-fashionSigLIP-v1"

_CUDA_LOCK = threading.Lock()

_model = None
_preprocess = None
_model_load_attempted = False
_model_lock = threading.Lock()



def _get_connection():
    import psycopg2

    dsn = os.environ.get("DATABASE_URL")
    if not dsn:
        raise RuntimeError("DATABASE_URL no está configurado")
    return psycopg2.connect(dsn)



def _models_root():
    root = os.environ.get("SCRAPER_MODELS_ROOT")
    return Path(root) if root else Path("_models")


def _default_hf_home():
    return _models_root() / "marqo"


def _ensure_hf_home():
    if os.environ.get("HF_HOME"):
        return
    os.environ["HF_HOME"] = str(_default_hf_home())



def _load_model():
    global _model, _preprocess, _model_load_attempted
    if _model_load_attempted:
        return _model, _preprocess
    with _model_lock:
        if _model_load_attempted:
            return _model, _preprocess
        _model_load_attempted = True
        try:
            _ensure_hf_home()
            import torch
            import open_clip

            model, _, preprocess = open_clip.create_model_and_transforms(MODEL_ID)
            device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
            model = model.to(device).eval()
            _model, _preprocess = model, preprocess
            print(
                f"[ml_embeddings] Model loaded ({MODEL_ID}, device={device})",
                file=sys.stderr,
            )
        except Exception as e:
            print(f"[ml_embeddings] Model unavailable: {e}", file=sys.stderr)
            _model, _preprocess = None, None
    return _model, _preprocess



def get_cached(conn, url, model_version):
    cur = conn.cursor()
    try:
        cur.execute(
            "SELECT embedding, dim, model_version FROM image_embeddings WHERE url = %s",
            (url,),
        )
        row = cur.fetchone()
    finally:
        cur.close()
    if row is None:
        return None
    blob, dim, cached_version = row
    blob = bytes(blob)
    if cached_version != model_version:
        return None
    if len(blob) != dim * 4:
        print(
            f"[ml_embeddings] Corrupted cache row for {url}: "
            f"blob length {len(blob)} != dim*4 ({dim * 4})",
            file=sys.stderr,
        )
        return None
    import numpy as np

    return np.frombuffer(blob, dtype="<f4", count=dim).copy()


def insert_cache(conn, url, embedding, dim, model_version):
    import psycopg2
    import numpy as np

    blob = np.asarray(embedding, dtype="<f4").tobytes()
    cur = conn.cursor()
    try:
        cur.execute(
            """
            INSERT INTO image_embeddings (url, embedding, dim, model_version, computed_at)
            VALUES (%s, %s, %s, %s, %s)
            ON CONFLICT (url) DO UPDATE SET
                embedding = EXCLUDED.embedding,
                dim = EXCLUDED.dim,
                model_version = EXCLUDED.model_version,
                computed_at = EXCLUDED.computed_at
            """,
            (url, psycopg2.Binary(blob), dim, model_version, datetime.now(timezone.utc)),
        )
        conn.commit()
    finally:
        cur.close()



def _download_image(url):
    import urllib.request
    from io import BytesIO
    from PIL import Image

    if url.startswith("//"):
        url = "https:" + url
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    data = urllib.request.urlopen(req, timeout=8).read()
    return Image.open(BytesIO(data)).convert("RGB")


def _compute_embedding(model, preprocess, image):
    import torch

    tensor = preprocess(image).unsqueeze(0)
    device = next(model.parameters()).device

    with _CUDA_LOCK:
        tensor = tensor.to(device)
        with torch.no_grad():
            features = model.encode_image(tensor)
            features = features / features.norm(dim=-1, keepdim=True)

    return features[0].cpu().numpy().astype("float32")



def embed_images(urls, model_version=MODEL_VERSION, preloaded_images=None):
    results = {}
    try:
        conn = _get_connection()
    except Exception as e:
        print(f"[ml_embeddings] DB connect failed: {e}", file=sys.stderr)
        return {url: None for url in urls}

    try:
        model = preprocess = None
        model_load_tried = False
        for url in urls:
            if not url:
                results[url] = None
                continue

            try:
                cached = get_cached(conn, url, model_version)
            except Exception as e:
                print(f"[ml_embeddings] Cache lookup failed for {url}: {e}", file=sys.stderr)
                results[url] = None
                continue

            if cached is not None:
                results[url] = cached
                continue

            if not model_load_tried:
                model, preprocess = _load_model()
                model_load_tried = True

            if model is None:
                results[url] = None
                continue

            try:
                if preloaded_images is not None and url in preloaded_images:
                    preloaded = preloaded_images[url]
                    if preloaded is None:
                        results[url] = None
                        continue
                    image = preloaded
                else:
                    image = _download_image(url)
                embedding = _compute_embedding(model, preprocess, image)
                insert_cache(conn, url, embedding, embedding.shape[0], model_version)
                results[url] = embedding
            except Exception as e:
                print(f"[ml_embeddings] Failed processing {url}: {e}", file=sys.stderr)
                results[url] = None
    finally:
        try:
            conn.close()
        except Exception:
            pass
    return results


PROMPTS = {
    "categoria": [
        ("a photo of running sneakers", "Zapatilla Running"),
        ("a photo of training or gym sneakers", "Zapatilla Entrenamiento"),
        ("a photo of skateboarding sneakers", "Zapatilla Skate"),
        ("a photo of hiking or trekking shoes", "Zapatilla Trekking"),
        ("a photo of casual urban sneakers", "Zapatilla Urbana"),
        ("a photo of retro or lifestyle sneakers", "Sneaker"),
        ("a photo of sneakers or athletic shoes", "Zapatilla"),
        ("a photo of ankle boots", "Botines"),
        ("a photo of combat boots or work boots", "Borcego"),
        ("a photo of house slippers", "Pantufla"),
        ("a photo of formal dress shoes", "Zapato"),
        ("a photo of loafers or moccasins", "Mocasin"),
        ("a photo of strappy sandals", "Sandalia"),
        ("a photo of flip flops or thong sandals", "Ojotas"),
        ("a photo of tall boots", "Botas"),
        ("a photo of men's underwear or boxers", "Calzoncillos"),
        ("a photo of women's panties or bikini briefs underwear, not swimwear", "Bombacha"),
        ("a photo of a bra or bralette", "Corpino"),
        ("a photo of a swimsuit or bikini", "Malla"),
        ("a photo of a puffer jacket", "Puffer"),
        ("a photo of a raincoat", "Piloto"),
        ("a photo of a formal suit", "Traje"),
        ("a photo of a blazer", "Saco"),
        ("a photo of a vest or gilet", "Chaleco"),
        ("a photo of a jacket or coat", "Campera"),
        ("a photo of a knit sweater", "Sweater"),
        ("a photo of a hoodie or sweatshirt", "Buzo"),
        ("a photo of a sports jersey", "Casaca"),
        ("a photo of a polo shirt", "Chomba"),
        ("a photo of a tank top or sleeveless top", "Musculosa"),
        ("a photo of a button-up collared shirt", "Camisa"),
        ("a photo of a t-shirt", "Remera"),
        ("a photo of leggings", "Calza"),
        ("a photo of baggy or wide-leg pants", "Baggy"),
        ("a photo of blue jeans", "Jean"),
        ("a photo of jogger sweatpants", "Jogging"),
        ("a photo of bermuda shorts", "Bermuda"),
        ("a photo of shorts", "Short"),
        ("a photo of a dress", "Vestido"),
        ("a photo of a jumpsuit or romper", "Enterito"),
        ("a photo of a skirt", "Pollera"),
        ("a photo of dress pants or trousers", "Pantalón"),
        ("a photo of a wallet", "Billetera"),
        ("a photo of a fanny pack or waist bag", "Riñonera"),
        ("a photo of a backpack", "Mochila"),
        ("a photo of a handbag or tote bag", "Bolso"),
        ("a photo of a belt", "Cinturón"),
        ("a photo of a scarf", "Bufanda"),
        ("a photo of gloves", "Guantes"),
        ("a photo of sunglasses", "Lentes"),
        ("a photo of a beanie hat", "Gorro"),
        ("a photo of a baseball cap", "Gorra"),
        ("a photo of socks", "Medias"),
    ],
    "fit": [
        ("a photo of an oversized, loose-fitting garment", "oversize"),
        ("a photo of a tight, slim-fit garment", "entallado"),
        ("a photo of a regular, standard-fit garment", "regular"),
    ],
    "estampado": [
        ("a photo of a garment with a printed graphic or pattern", "estampado"),
        ("a photo of a plain solid-color garment with no print", "liso"),
    ],
    "escote": [
        ("a photo of a garment with a round crew neckline", "cuello redondo"),
        ("a photo of a garment with a v-shaped neckline", "en v"),
        ("a photo of a hooded garment", "capucha"),
        ("a photo of a garment with a collar", "con cuello"),
    ],
    "genero": [
        ("a photo of menswear fashion", "hombre"),
        ("a photo of womenswear fashion", "mujer"),
    ],
}

THRESHOLDS = {
    "categoria": {"min_prob": 0.22, "min_margin": 0.02},
    "fit": {"min_prob": 0.20, "min_margin": 0.02},
    "estampado": {"min_prob": 0.20, "min_margin": 0.02},
    "escote": {"min_prob": 0.20, "min_margin": 0.02},
    "genero": {"min_prob": 0.20, "min_margin": 0.02},
}

_prompt_embeddings = None
_prompt_embeddings_attempted = False
_prompt_embeddings_lock = threading.Lock()


def _get_prompt_embeddings():
    global _prompt_embeddings, _prompt_embeddings_attempted
    if _prompt_embeddings_attempted:
        return _prompt_embeddings
    with _prompt_embeddings_lock:
        if _prompt_embeddings_attempted:
            return _prompt_embeddings
        _prompt_embeddings_attempted = True

        model, _preprocess = _load_model()
        if model is None:
            return None

        try:
            import torch
            import open_clip

            tokenizer = open_clip.get_tokenizer(MODEL_ID)
            device = next(model.parameters()).device
            computed = {}
            for signal, entries in PROMPTS.items():
                texts = [english for english, _label in entries]
                tokens = tokenizer(texts)
                with _CUDA_LOCK:
                    tokens = tokens.to(device)
                    with torch.no_grad():
                        features = model.encode_text(tokens)
                        features = features / features.norm(dim=-1, keepdim=True)
                    features = features.cpu().numpy().astype("float32")
                computed[signal] = [
                    (label, features[i]) for i, (_english, label) in enumerate(entries)
                ]
            _prompt_embeddings = computed
        except Exception as e:
            print(f"[ml_embeddings] Prompt embeddings unavailable: {e}", file=sys.stderr)
            _prompt_embeddings = None
    return _prompt_embeddings


def _cosine_top_and_margin(embedding, candidates):
    import numpy as np

    scores = [(label, float(np.dot(embedding, vec))) for label, vec in candidates]
    scores.sort(key=lambda pair: pair[1], reverse=True)
    best_label, best_score = scores[0]
    second_score = scores[1][1] if len(scores) > 1 else -1.0
    return best_label, best_score, best_score - second_score


def classify(embedding):
    empty = {
        "categoria": "",
        "fit": "",
        "estampado": "",
        "escote": "",
        "genero": "",
        "genImgConf": 0.0,
        "catMLConf": 0.0,
    }
    if embedding is None:
        return empty

    prompt_embeddings = _get_prompt_embeddings()
    if prompt_embeddings is None:
        return empty

    result = dict(empty)
    try:
        for signal in ("categoria", "fit", "estampado", "escote"):
            label, score, margin = _cosine_top_and_margin(embedding, prompt_embeddings[signal])
            th = THRESHOLDS[signal]
            if signal == "categoria":
                result["catMLConf"] = score
            if score >= th["min_prob"] and margin >= th["min_margin"]:
                result[signal] = label

        label, score, margin = _cosine_top_and_margin(embedding, prompt_embeddings["genero"])
        th = THRESHOLDS["genero"]
        result["genImgConf"] = score
        result["genero"] = label if (score >= th["min_prob"] and margin >= th["min_margin"]) else "unisex"
    except Exception as e:
        print(f"[ml_embeddings] classify() failed, degrading to text-only: {e}", file=sys.stderr)
        return empty

    return result


COLOR_PALETTE = {
    "negro": (20, 20, 20),
    "blanco": (240, 240, 240),
    "gris": (128, 128, 128),
    "rojo": (200, 30, 30),
    "rosa": (230, 150, 180),
    "naranja": (230, 120, 30),
    "amarillo": (220, 200, 40),
    "verde": (40, 130, 60),
    "azul": (30, 80, 180),
    "celeste": (120, 180, 220),
    "violeta": (120, 60, 160),
    "marron": (110, 70, 40),
    "beige": (210, 190, 150),
}


def _closest_palette_color(rgb):
    best_name, best_dist = "", None
    for name, ref in COLOR_PALETTE.items():
        dist = sum((a - b) ** 2 for a, b in zip(rgb, ref))
        if best_dist is None or dist < best_dist:
            best_name, best_dist = name, dist
    return best_name


def dominant_color(image):
    try:
        small = image.convert("RGB").resize((32, 32))
        colors = small.getcolors(32 * 32) or []
    except Exception as e:
        print(f"[ml_embeddings] dominant_color failed: {e}", file=sys.stderr)
        return ""
    if not colors:
        return ""
    _, dominant_rgb = max(colors, key=lambda c: c[0])
    return _closest_palette_color(dominant_rgb)



def _pending_urls(conn, force, model_version):
    cur = conn.cursor()
    try:
        cur.execute(
            "SELECT url, imagen_url FROM productos "
            "WHERE activo AND imagen_url IS NOT NULL AND imagen_url != ''"
        )
        rows = cur.fetchall()
    finally:
        cur.close()
    if force:
        return rows
    pending = []
    for url, imagen_url in rows:
        try:
            cached = get_cached(conn, imagen_url, model_version)
        except Exception as e:
            print(f"[ml_embeddings] backfill: cache lookup failed for {imagen_url}: {e}", file=sys.stderr)
            cached = None
        if cached is None:
            pending.append((url, imagen_url))
    return pending


def _persist_visual_attrs(conn, url, attrs, color):
    cur = conn.cursor()
    try:
        cur.execute(
            "UPDATE productos SET fit = %s, estampado = %s, escote = %s, "
            "color_dominante = COALESCE(%s, color_dominante) WHERE url = %s",
            (attrs.get("fit", ""), attrs.get("estampado", ""), attrs.get("escote", ""), color, url),
        )
    finally:
        cur.close()


def _emit_progress(pct, msg):
    import json

    try:
        print(json.dumps({"phase": "embedding", "pct": pct, "msg": msg}), flush=True)
    except (BrokenPipeError, OSError):
        pass


_BACKFILL_CHUNK_SIZE = 20


def backfill(force=False, use_gpu=True):
    if not use_gpu:
        os.environ["CUDA_VISIBLE_DEVICES"] = "-1"

    try:
        conn = _get_connection()
    except Exception as e:
        print(f"[ml_embeddings] backfill: DB connect failed: {e}", file=sys.stderr)
        _emit_progress(0, "error: no se pudo conectar a la base de datos")
        return

    try:
        pending = _pending_urls(conn, force, MODEL_VERSION)
    except Exception as e:
        print(f"[ml_embeddings] backfill: query failed: {e}", file=sys.stderr)
        _emit_progress(0, "error: no se pudieron leer productos")
        try:
            conn.close()
        except Exception:
            pass
        return

    total = len(pending)
    if total == 0:
        _emit_progress(100, "sin productos pendientes")
        try:
            conn.close()
        except Exception:
            pass
        return

    _emit_progress(0, f"iniciando backfill de {total} productos")
    processed = 0
    for chunk_start in range(0, total, _BACKFILL_CHUNK_SIZE):
        chunk = pending[chunk_start:chunk_start + _BACKFILL_CHUNK_SIZE]

        chunk_imagen_urls = list(dict.fromkeys(imagen_url for _url, imagen_url in chunk))

        images = {}
        for imagen_url in chunk_imagen_urls:
            try:
                images[imagen_url] = _download_image(imagen_url)
            except Exception as e:
                print(f"[ml_embeddings] backfill: image download failed for {imagen_url}: {e}", file=sys.stderr)
                images[imagen_url] = None

        embeddings = embed_images(
            chunk_imagen_urls,
            model_version=MODEL_VERSION,
            preloaded_images=images,
        )

        for url, imagen_url in chunk:
            try:
                embedding = embeddings.get(imagen_url)
                attrs = classify(embedding)

                if attrs.get("genero", "") == "":
                    print(
                        f"[ml_embeddings] backfill: no visual signal for {url}, leaving existing attrs untouched",
                        file=sys.stderr,
                    )
                else:
                    color = None
                    image = images.get(imagen_url)
                    if image is not None:
                        try:
                            color = dominant_color(image)
                        except Exception as e:
                            print(f"[ml_embeddings] backfill: color extraction failed for {imagen_url}: {e}", file=sys.stderr)

                    _persist_visual_attrs(conn, url, attrs, color)
            except Exception as e:
                print(f"[ml_embeddings] backfill: failed processing {url}: {e}", file=sys.stderr)

            processed += 1
            _emit_progress(int(processed * 100 / total), f"{processed}/{total} — {url}")

        try:
            conn.commit()
        except Exception as e:
            print(f"[ml_embeddings] backfill: commit failed for chunk: {e}", file=sys.stderr)

    try:
        conn.close()
    except Exception:
        pass
    _emit_progress(100, "backfill completo")


if __name__ == "__main__":
    if len(sys.argv) >= 2 and sys.argv[1] == "smoke":
        m, p = _load_model()
        if m is not None:
            print("OK: model loaded successfully")
            sys.exit(0)
        print("FAIL: model could not be loaded (see stderr above)")
        sys.exit(1)

    if len(sys.argv) >= 2 and sys.argv[1] == "backfill":
        flags = sys.argv[2:]
        backfill(
            force="--force" in flags,
            use_gpu="--no-gpu" not in flags,
        )
        sys.exit(0)

    print("Usage: python ml_embeddings.py smoke|backfill [--force] [--no-gpu]", file=sys.stderr)
    sys.exit(2)
