#!/usr/bin/env python3
# -*- coding: utf-8 -*-
import json, sys, os, math, re
from datetime import datetime, timedelta
from collections import defaultdict

_TEXT_LABEL_SET: frozenset = frozenset()

GENERICAS = frozenset({'indumentaria', 'general', 'ropa', 'pc & tech', 'tecnologia', ''})

ZAPATILLA_SUBTIPOS = ('zapatilla running', 'zapatilla urbana',
                      'zapatilla entrenamiento', 'zapatilla skate')



def load_trained_models():
    from pathlib import Path
    models_root = os.environ.get("SCRAPER_MODELS_ROOT")
    models_dir = Path(models_root) if models_root else Path("_models")
    text_model = le = None

    try:
        import pickle
        tp = models_dir / "text_classifier.pkl"
        lp = models_dir / "label_encoder.pkl"
        if tp.exists() and lp.exists():
            with open(tp, 'rb') as f: text_model = pickle.load(f)
            with open(lp, 'rb') as f: le          = pickle.load(f)
            global _TEXT_LABEL_SET
            _TEXT_LABEL_SET = frozenset(str(c) for c in le.classes_)
            meta_path = models_dir / "text_meta.json"
            acc = json.load(open(meta_path))['accuracy'] if meta_path.exists() else 0
            print(f"[ML] Modelo texto cargado (acc={acc*100:.1f}%, {len(le.classes_)} clases)",
                  file=sys.stderr)
    except Exception as e:
        print(f"[ML] Sin modelo de texto: {e}", file=sys.stderr)

    return text_model, le

ETIQUETAS_RENOMBRADAS = {'Red': 'Networking', 'Mousepad': 'Mousepad y Mat', 'Mat Escritorio': 'Mousepad y Mat'}


def predict_category(text_model, le, nombre, confianza_min=0.70):
    if text_model is None or le is None: return None, 0.0
    try:
        probs = text_model.predict_proba([nombre])[0]
        best_idx  = probs.argmax()
        best_prob = probs[best_idx]
        if best_prob >= confianza_min:
            etiqueta = str(le.classes_[best_idx])
            return ETIQUETAS_RENOMBRADAS.get(etiqueta, etiqueta), float(best_prob)
    except Exception:
        pass
    return None, 0.0


def needs_image_fallback(txt_conf, categoria, genero, genericas=GENERICAS):
    cat_norm = (categoria or '').strip().lower()
    return (txt_conf < 0.75) or (cat_norm in genericas) or not (genero or '').strip()


def category_override_allowed(txt_conf, cat_actual, genericas=GENERICAS):
    cat_norm = (cat_actual or '').strip().lower()
    return (txt_conf < 0.75) or (cat_norm in genericas)


class PriceStats:
    MIN_SAMPLE = 3

    def __init__(self, values):
        self.raw    = [v for v in values if v > 0]
        self.values = sorted(self.raw)
        self.n      = len(self.values)

        if self.n == 0:
            self._init_empty(); return

        self.mean   = sum(self.values) / self.n
        self.median = self._percentile_val(50)

        self.q1     = self._percentile_val(25)
        self.q3     = self._percentile_val(75)
        self.iqr    = self.q3 - self.q1

        self.mode   = self._calc_mode()

        variance    = sum((x - self.mean) ** 2 for x in self.values) / self.n
        self.std    = math.sqrt(variance)
        self.var    = variance

        deviations  = sorted(abs(x - self.median) for x in self.values)
        self.mad    = self._median_of(deviations)

        self.cv     = (self.std / self.mean * 100) if self.mean > 0 else 0

        self.fence_low  = self.q1 - 1.5 * self.iqr
        self.fence_high = self.q3 + 1.5 * self.iqr

        self.fence_low_ext  = self.q1 - 3.0 * self.iqr
        self.fence_high_ext = self.q3 + 3.0 * self.iqr

    def _init_empty(self):
        self.mean = self.median = self.mode = self.std = self.var = 0
        self.q1 = self.q3 = self.iqr = self.mad = self.cv = 0
        self.fence_low = self.fence_high = 0
        self.fence_low_ext = self.fence_high_ext = 0

    def _percentile_val(self, p):
        if self.n == 0: return 0
        idx = (p / 100) * (self.n - 1)
        lo, hi = int(idx), min(int(idx) + 1, self.n - 1)
        return self.values[lo] + (idx - lo) * (self.values[hi] - self.values[lo])

    def _median_of(self, vals):
        if not vals: return 0
        s = sorted(vals); n = len(s)
        return s[n // 2] if n % 2 else (s[n//2 - 1] + s[n//2]) / 2

    def _calc_mode(self):
        if self.n == 0: return 0
        from collections import Counter
        bin_size = max(5000, int(self.iqr / 5) if self.iqr > 0 else 5000)
        bins = Counter(int(v // bin_size) * bin_size for v in self.values)
        modal_bin = bins.most_common(1)[0][0]
        bin_vals = [v for v in self.values if int(v // bin_size) * bin_size == modal_bin]
        return self._median_of(bin_vals)

    def percentile_rank(self, x):
        if self.n < 2: return 50
        below = sum(1 for v in self.values if v < x)
        return int(100 * below / self.n)

    def z_score(self, x):
        if self.std == 0 or self.n < self.MIN_SAMPLE: return 0
        return (x - self.mean) / self.std

    def z_score_modified(self, x):
        if self.mad == 0 or self.n < self.MIN_SAMPLE: return self.z_score(x)
        return 0.6745 * (x - self.median) / self.mad

    def composite_score(self, x):
        if self.n < self.MIN_SAMPLE:
            return self.percentile_rank(x)

        pct = self.percentile_rank(x)

        mz  = self.z_score_modified(x)
        mz_norm = min(100, max(0, (mz + 3) / 6 * 100))

        if self.iqr > 0:
            dist = (x - self.median) / self.iqr
            dist_norm = min(100, max(0, (dist + 2) / 4 * 100))
        else:
            dist_norm = 50

        return round(0.40 * pct + 0.35 * mz_norm + 0.25 * dist_norm)

    def price_segment(self, x):
        if self.n < self.MIN_SAMPLE:
            return 'standard'
        if x < self.q1:   return 'budget'
        if x <= self.q3:  return 'standard'
        if x <= self.fence_high: return 'premium'
        return 'luxury'

    def is_cheap_outlier(self, x):
        return self.n >= self.MIN_SAMPLE and self.iqr > 0 and x < self.fence_low

    def is_expensive_outlier(self, x):
        return self.n >= self.MIN_SAMPLE and self.iqr > 0 and x > self.fence_high

    def to_dict(self):
        return {
            'n': self.n, 'mean': round(self.mean), 'median': round(self.median),
            'mode': round(self.mode), 'std': round(self.std), 'cv': round(self.cv, 1),
            'q1': round(self.q1), 'q3': round(self.q3), 'iqr': round(self.iqr),
            'mad': round(self.mad), 'fence_low': round(self.fence_low),
            'fence_high': round(self.fence_high)
        }


class HistoricalAnalysis:
    def __init__(self, history_points):
        self.points = sorted(history_points, key=lambda p: p['fecha'])

    def moving_average(self, window=7):
        if len(self.points) < 2: return None
        recent = self.points[-window:]
        return sum(p['precio'] for p in recent) / len(recent)

    def trend(self):
        if len(self.points) < 2: return 'estable'
        current = self.points[-1]['precio']
        ma = self.moving_average()
        if ma is None or ma == 0: return 'estable'
        delta_pct = (current - ma) / ma * 100
        if delta_pct <= -5:  return 'bajando'
        if delta_pct >= 5:   return 'subiendo'
        return 'estable'

    def price_velocity(self):
        if len(self.points) < 2: return 0
        p0, p1 = self.points[0], self.points[-1]
        try:
            d0 = datetime.strptime(p0['fecha'], '%Y-%m-%d')
            d1 = datetime.strptime(p1['fecha'], '%Y-%m-%d')
            days = max(1, (d1 - d0).days)
            return round((p1['precio'] - p0['precio']) / p0['precio'] / days * 100, 4)
        except Exception:
            return 0

    def min_price(self):
        return min(p['precio'] for p in self.points) if self.points else 0

    def max_price(self):
        return max(p['precio'] for p in self.points) if self.points else 0

    def is_historical_low(self, current, tolerance=0.05):
        hist_min = self.min_price()
        if not (hist_min > 0 and current <= hist_min * (1 + tolerance)):
            return False
        return any(p['precio'] > current for p in self.points)



def ruta_en_directorio_de_trabajo(ruta):
    base = os.path.realpath(os.getcwd())
    resuelta = os.path.realpath(ruta)
    if os.path.commonpath([base, resuelta]) != base:
        raise ValueError(f"Ruta fuera del directorio de trabajo: {ruta}")
    return resuelta


def cargar_historial(hist_path):
    if not hist_path or not os.path.exists(hist_path):
        return {}
    try:
        with open(hist_path, 'r', encoding='utf-8') as f:
            return json.load(f)
    except Exception:
        return {}


def tfidf_simple(docs):
    stop = {'de','la','el','los','las','un','una','para','con','en','y','a',
            'zapatillas','remera','campera','pantalon','short','buzo','calza',
            'pollera','mochila','gorra','medias','bota','ojota'}
    tf = []
    documentos_por_termino = defaultdict(int)
    for doc in docs:
        terms = [w for w in re.findall(r'[a-zA-ZáéíóúñÁÉÍÓÚÑ]+', doc.lower())
                 if w not in stop and len(w) > 2]
        freq = defaultdict(int)
        for t in terms: freq[t] += 1
        tf.append(freq)
        for t in freq: documentos_por_termino[t] += 1

    n = len(docs)
    idf = {t: math.log((n+1) / (df + 1)) + 1 for t, df in documentos_por_termino.items()}
    tfidf = []
    for freq in tf:
        total = max(sum(freq.values()), 1)
        tfidf.append({t: (freq[t] / total) * idf.get(t, 1) for t in freq})
    return tfidf


def cluster_productos(nombres, threshold=0.28):
    if not nombres: return []
    vecs = tfidf_simple(nombres)
    cluster_id = [-1] * len(vecs)
    centroids  = []
    normas     = []
    miembros   = []
    postings   = defaultdict(set)

    for i, vec in enumerate(vecs):
        norma_vec = math.sqrt(sum(v*v for v in vec.values()))

        candidatos = set()
        for termino in vec:
            clusters = postings.get(termino)
            if clusters: candidatos |= clusters

        mejor, mejor_sim = -1, threshold
        for ci in sorted(candidatos):
            centroide = centroids[ci]
            denom = norma_vec * normas[ci]
            if not denom: continue
            sim = sum(vec[k] * centroide[k] for k in vec.keys() & centroide.keys()) / denom
            if sim > mejor_sim:
                mejor_sim, mejor = sim, ci

        if mejor == -1:
            nuevo = len(centroids)
            cluster_id[i] = nuevo
            centroids.append(dict(vec))
            normas.append(norma_vec)
            miembros.append(1)
            for termino in vec:
                postings[termino].add(nuevo)
        else:
            cluster_id[i] = mejor
            centroide = centroids[mejor]
            miembros[mejor] += 1
            m = miembros[mejor]
            nuevos = vec.keys() - centroide.keys()
            for k in centroide.keys() | vec.keys():
                centroide[k] = (centroide.get(k, 0) * (m - 1) + vec.get(k, 0)) / m
            normas[mejor] = math.sqrt(sum(v*v for v in centroide.values()))
            for termino in nuevos:
                postings[termino].add(mejor)

    return cluster_id


BADGE_PRIORITY_ORDER = (
    'all_time_low', 'below_market', 'verified_deal',
    'trending', 'price_dropping', 'above_market', 'fake_discount',
)

def assign_badges(hist, comp, mz, cheap, alta, trend, exp, ratio, desc_pct, es_oferta_real):
    badges = []

    es_minimo = bool(hist and comp <= 35)
    esta_bajando = trend == 'bajando' and comp <= 40

    if es_minimo:
        badges.append('all_time_low')

    if (cheap or (comp <= 20 and mz <= -1.5)) and (es_minimo or es_oferta_real or esta_bajando):
        badges.append('below_market')

    if es_oferta_real:
        badges.append('verified_deal')

    if alta and comp <= 65:
        badges.append('trending')

    if esta_bajando:
        badges.append('price_dropping')

    if exp or (comp >= 80 and mz >= 1.5):
        badges.append('above_market')

    if ratio > 1.0 and desc_pct < 12:
        badges.append('fake_discount')

    return badges


MIN_GROUP = 10

SUBS_DE_DEPORTE = frozenset({'natacion', 'hockey', 'futbol', 'padel', 'tenis', 'running', 'voley', 'basquet',
                             'ciclismo', 'escalada', 'snowboarding'})
CATEGORIAS_DONDE_EL_DEPORTE_ES_TIPO = frozenset({'pelota', 'paleta', 'repuesto de bicicleta'})


def sub_que_parte(nc, sub_nc):
    if not sub_nc or sub_nc == 'general':
        return ''
    if sub_nc in SUBS_DE_DEPORTE and nc not in CATEGORIAS_DONDE_EL_DEPORTE_ES_TIPO:
        return ''
    return sub_nc


def clave_de_precio(nc, rubro, sub_nc, cat_counts, sub_counts, parents):
    if rubro == 'tecnologia':
        base = f"tech|{nc}"
    elif cat_counts.get(nc, 0) >= MIN_GROUP:
        base = nc
    else:
        parent = parents.get(nc)
        base = parent if parent and cat_counts.get(parent, 0) >= MIN_GROUP else nc
    sub = sub_que_parte(nc, sub_nc)
    if sub and sub_counts.get((nc, sub), 0) >= MIN_GROUP:
        return base, f"{base}|{sub}"
    return base, None


def ruta_de_segmento(p):
    ruta = p.get('segmento')
    if not isinstance(ruta, list):
        return []
    return [slug for slug in ruta if isinstance(slug, str) and slug]


def elegir_segmento(ruta, precios_por_segmento):
    for slug in ruta:
        if len(precios_por_segmento.get(slug, ())) >= MIN_GROUP:
            return slug
    return ''


def main():
    if len(sys.argv) < 3:
        print("Uso: ml_pipeline.py productos.json ml_output.json [ml_historial.json]",
              file=sys.stderr)
        sys.exit(1)

    prod_path = ruta_en_directorio_de_trabajo(sys.argv[1])
    out_path  = ruta_en_directorio_de_trabajo(sys.argv[2])
    hist_path = ruta_en_directorio_de_trabajo(sys.argv[3]) if len(sys.argv) > 3 else None

    with open(prod_path, 'r', encoding='utf-8') as f:
        productos = json.load(f)
    print(f"[ML] {len(productos)} productos", file=sys.stderr)

    today = datetime.now().strftime('%Y-%m-%d')

    print("[ML] Calculando estadísticas por categoría+género...", file=sys.stderr)
    text_model, label_enc = load_trained_models()
    ml_refinements = 0

    def norm_cat(raw):
        if not raw: return 'general'
        s = str(raw).lower().strip()
        for a, b in [('á','a'),('é','e'),('í','i'),('ó','o'),('ú','u'),('ü','u'),('ñ','n')]:
            s = s.replace(a, b)
        return s.strip()

    CAT_PARENTS = {
        **dict.fromkeys(ZAPATILLA_SUBTIPOS, 'zapatilla'),
        'sneaker': 'zapatilla',
        'jean': 'pantalon', 'jogging': 'pantalon', 'baggy': 'pantalon',
        'short': 'pantalon', 'calza': 'pantalon', 'pollera': 'pantalon',
        'remera': 'indumentaria', 'buzo': 'indumentaria', 'sweater': 'indumentaria',
        'campera': 'indumentaria', 'puffer': 'indumentaria', 'musculosa': 'indumentaria',
        'camisa': 'indumentaria', 'ropa training': 'indumentaria',
        'botas': 'calzado', 'botines': 'calzado', 'ojotas': 'calzado',
        'mochila': 'accesorio', 'gorra': 'accesorio', 'medias': 'accesorio',
        'borcego':      'calzado',
        'sandalia':     'calzado',
        'mocasin':      'calzado',
        'zapato':       'calzado',
        'pantufla':     'calzado',
        'chomba':       'indumentaria',
        'casaca':       'indumentaria',
        'chaleco':      'indumentaria',
        'saco':         'indumentaria',
        'traje':        'indumentaria',
        'piloto':       'indumentaria',
        'vestido':      'indumentaria',
        'enterito':     'indumentaria',
        'bermuda':      'pantalon',
        'malla':        'indumentaria',
        'calzoncillos': 'indumentaria',
        'corpino':      'indumentaria',
        'rinonera':     'accesorio',
        'riñonera':     'accesorio',
        'billetera':    'accesorio',
        'cinturon':     'accesorio',
        'cinturón':     'accesorio',
        'gorro':        'accesorio',
        'bufanda':      'accesorio',
        'guantes':      'accesorio',
        'lentes':       'accesorio',
        'bolso':        'accesorio',
        'tarjetero':    'accesorio',
        'notebook':     'tecnologia',
        'monitor':      'tecnologia',
        'teclado':      'tecnologia',
        'mouse':        'tecnologia',
        'gpu':          'tecnologia',
        'ram':          'tecnologia',
        'cpu':          'tecnologia',
        'gabinete':     'tecnologia',
        'auricular':    'tecnologia',
        'perfume':      'nutricion',
    }

    cat_counts = defaultdict(int)
    sub_counts = defaultdict(int)
    for p in productos:
        nc = norm_cat(p.get('categoria'))
        cat_counts[nc] += 1
        sub = sub_que_parte(nc, norm_cat(p.get('subCategoria')) if p.get('subCategoria') else '')
        if sub:
            sub_counts[(nc, sub)] += 1

    def claves(p, rubro):
        cat    = (p.get('categoria') or 'General').strip() or 'General'
        genero = (p.get('genero') or '').strip()
        nc     = norm_cat(cat)
        sub_nc = norm_cat(p.get('subCategoria')) if p.get('subCategoria') else ''
        base, clave_sub = clave_de_precio(nc, rubro, sub_nc, cat_counts, sub_counts, CAT_PARENTS)
        con_genero = rubro != 'tecnologia' and genero
        clave_cat = f"{base}|{genero}" if con_genero and cat_counts.get(nc, 0) >= 20 else base
        if clave_sub and con_genero and sub_counts.get((nc, sub_que_parte(nc, sub_nc)), 0) >= 20:
            clave_sub = f"{clave_sub}|{genero}"
        return clave_cat, clave_sub

    def precio_unitario(p):
        unidades = max(1, int(p.get('cantidadUnidades', 1) or 1))
        precio   = p.get('precio', 0)
        return precio / unidades if unidades > 1 else precio

    def etiqueta_de(p, clave, con_sub):
        cat = (p.get('categoria') or 'General').strip() or 'General'
        nc = norm_cat(cat)
        base = clave.split('|', 2)[1] if clave.startswith('tech|') else clave.split('|', 1)[0]
        partes = [cat if base == nc else base.capitalize()]
        sub = (p.get('subCategoria') or '').strip()
        if con_sub and sub:
            partes.append(sub[:1].upper() + sub[1:])
        genero = (p.get('genero') or '').strip()
        if genero and clave.endswith('|' + genero):
            partes.append(genero)
        return ' · '.join(partes)

    grupos_precios = defaultdict(list)
    etiquetas_grupos = {}
    for p in productos:
        rubro = (p.get('rubro') or 'indumentaria').strip()
        clave_cat, clave_sub = claves(p, rubro)
        grupos_precios[clave_cat].append(precio_unitario(p))
        etiquetas_grupos.setdefault(clave_cat, etiqueta_de(p, clave_cat, False))
        if clave_sub:
            grupos_precios[clave_sub].append(precio_unitario(p))
            etiquetas_grupos.setdefault(clave_sub, etiqueta_de(p, clave_sub, True))

    cats_precios = defaultdict(list)
    for p in productos:
        cat = (p.get('categoria') or '').strip() or 'Otros'
        cats_precios[cat].append(precio_unitario(p))

    segmentos_precios = defaultdict(list)
    for p in productos:
        precio_seg = precio_unitario(p)
        if precio_seg > 0:
            for slug in ruta_de_segmento(p):
                segmentos_precios[slug].append(precio_seg)
    stats_segmentos = {slug: PriceStats(vals) for slug, vals in segmentos_precios.items()
                       if len(vals) >= MIN_GROUP}

    stats_grupos = {key: PriceStats(vals) for key, vals in grupos_precios.items()}
    stats_cats   = {cat:  PriceStats(vals) for cat,  vals in cats_precios.items()}

    for cat, st in sorted(stats_cats.items(), key=lambda x: -x[1].n)[:8]:
        print(f"[ML]   {cat}: n={st.n} med=${st.median:,.0f} "
              f"mad=${st.mad:,.0f} cv={st.cv:.0f}% "
              f"fence=[${st.fence_low:,.0f}, ${st.fence_high:,.0f}]",
              file=sys.stderr)

    print("[ML] Cargando historial...", file=sys.stderr)
    history = cargar_historial(hist_path)

    for p in productos:
        pid = p.get('url', '') or p.get('nombre', '')
        if not pid: continue
        if pid not in history:
            history[pid] = []
        last = history[pid][-1] if history[pid] else None
        if not last or last['fecha'] != today or abs(last['precio'] - p.get('precio', 0)) > 0.01:
            history[pid].append({'fecha': today, 'precio': p.get('precio', 0)})
            if len(history[pid]) > 60:
                history[pid] = history[pid][-60:]

    print("[ML] Analizando distribución de descuentos...", file=sys.stderr)
    descuentos_por_cat = defaultdict(list)
    for p in productos:
        precio = p.get('precio', 0)
        orig = p.get('precioOriginal') or 0.0
        if orig > 0 and orig < precio * 1.20:
            orig = 0.0
        if orig > precio > 0 and 1.0 < orig/precio <= 5.0:
            cat = (p.get('categoria') or 'General').strip() or 'General'
            descuentos_por_cat[cat].append(orig / precio)

    stats_descuentos = {cat: PriceStats(vals) for cat, vals in descuentos_por_cat.items()}

    all_descuentos = [r for vals in descuentos_por_cat.values() for r in vals]
    stats_desc_global = PriceStats(all_descuentos) if len(all_descuentos) >= 5 else None
    n_fallback_global = 0

    print("[ML] Calculando scores compuestos...", file=sys.stderr)
    scores = {}
    grupos_usados = set()
    segmentos_usados = set()

    for p in productos:
        pid    = p.get('url', '') or p.get('nombre', '')
        rubro  = (p.get('rubro') or 'indumentaria').strip()
        precio = p.get('precio', 0)
        precio_unit = precio_unitario(p)
        cat    = (p.get('categoria') or 'General').strip() or 'General'

        cat_nc = norm_cat(cat)
        clave_cat, clave_sub = claves(p, rubro)
        if clave_sub and clave_sub in stats_grupos:
            grupo = clave_sub
        elif clave_cat in stats_grupos:
            grupo = clave_cat
        elif cat_nc in stats_cats:
            grupo = cat_nc
        else:
            grupo = ''
        st = stats_grupos.get(grupo) or stats_cats.get(grupo) or PriceStats([precio_unit])
        grupos_usados.add(grupo)
        segmento = elegir_segmento(ruta_de_segmento(p), segmentos_precios) if precio_unit > 0 else ''
        if segmento:
            st = stats_segmentos[segmento]
            segmentos_usados.add(segmento)

        pct          = st.percentile_rank(precio_unit)
        z            = st.z_score(precio_unit)
        mz           = st.z_score_modified(precio_unit)
        composite    = st.composite_score(precio_unit)
        segment      = st.price_segment(precio_unit)
        cheap_outlier = st.is_cheap_outlier(precio_unit)
        exp_outlier   = st.is_expensive_outlier(precio_unit)

        hist_pts  = history.get(pid, [])
        hist_anal = HistoricalAnalysis(hist_pts)
        trend     = hist_anal.trend()
        velocity  = hist_anal.price_velocity()
        hist_low  = hist_anal.is_historical_low(precio) if len(hist_pts) >= 3 else False
        hist_min  = hist_anal.min_price()
        hist_max  = hist_anal.max_price()

        orig  = p.get('precioOriginal') or 0.0
        ratio = orig / precio if orig > precio > 0 else 1.0
        descuento_pct = (1 - precio / orig) * 100 if orig > precio > 0 else 0
        orig_price = orig

        st_desc = stats_descuentos.get(cat)
        descuento_significativo = False
        if ratio > 1.0:
            if st_desc and st_desc.n >= 5 and st_desc.median > 1.05:
                threshold = max(st_desc.median, 1.25)
                descuento_significativo = ratio >= threshold
            elif stats_desc_global and stats_desc_global.n >= 5:
                threshold_global = max(stats_desc_global.median, 1.25)
                if stats_desc_global.median > 1.05 and ratio >= threshold_global:
                    descuento_significativo = True
                n_fallback_global += 1

        stat_quality = 'alta' if st.cv < 40 else ('media' if st.cv < 80 else 'baja')

        cat_refinada = p.get('categoria') if p.get('ml_cat_conf') else None

        scores[pid] = {
            'pctil':        pct,
            'composite':    composite,
            'zScore':       round(z, 2),
            'mzScore':      round(mz, 2),
            'segment':      segment,
            'cheapOutlier': cheap_outlier,
            'expOutlier':   exp_outlier,
            'ratio':        round(ratio, 3),
            'descuentoPct': round(descuento_pct, 1),
            'descuentoSig': descuento_significativo,
            'origPrice':    orig_price,
            'tendenciaPrecio': trend,
            'categoriaML': cat_refinada,
            'catMLConf':   round(p.get('ml_cat_conf', 0.0), 3),
            'priceVelocity':   velocity,
            'histLow':         hist_low,
            'histMin':         hist_min,
            'histMax':         hist_max,
            'histN':           len(hist_pts),
            'rubro':        rubro,
            'statQuality':  stat_quality,
            'statN':        st.n,
            'grupo':        grupo,
            'segmento':     segmento,
            'badge': '',
            'badges': [],
            'fit':        '',
            'print':      '',
            'neckline':   '',
            'color':      '',
            'generoML':   '',
            'genImgConf': 0.0,
        }

    if stats_desc_global:
        print(f"[ML] descuentos: fallback global usado en {n_fallback_global} productos "
              f"(median_global={stats_desc_global.median:.3f}, n={stats_desc_global.n})",
              file=sys.stderr)
    else:
        print(f"[ML] descuentos: sin muestra global suficiente para fallback "
              f"(n_total_descuentos={len(all_descuentos)})", file=sys.stderr)

    print("[ML] Clustering TF-IDF...", file=sys.stderr)
    nombres_clustering = [
        (p.get('marca', '') + ' ' + p.get('nombre', '')).strip()
        for p in productos
    ]
    cluster_ids   = cluster_productos(nombres_clustering)
    cluster_sizes = defaultdict(int)
    for cid in cluster_ids: cluster_sizes[cid] += 1

    sizes = sorted(cluster_sizes.values(), reverse=True)
    if sizes:
        import statistics
        p90 = sizes[max(0, int(len(sizes) * 0.10) - 1)]
        median_size = statistics.median(sizes)
        threshold_alta = max(8, min(p90, median_size * 3))
    else:
        median_size = 0
        threshold_alta = 8

    for i, p in enumerate(productos):
        pid = p.get('url', '') or p.get('nombre', '')
        cid = cluster_ids[i] if i < len(cluster_ids) else -1
        scores[pid]['clusterId']    = cid
        scores[pid]['clusterSize']  = cluster_sizes.get(cid, 1)
        scores[pid]['altaDemanda']  = cluster_sizes.get(cid, 1) >= threshold_alta

    n_clusters_alta = sum(1 for sz in sizes if sz >= threshold_alta)
    n_prods_alta    = sum(1 for v in scores.values() if v.get('altaDemanda'))
    print(f"[ML] threshold_alta efectivo={threshold_alta} "
          f"(clusters={len(sizes)}, max={sizes[0] if sizes else 0}, mediana={median_size}, "
          f"clusters_sobre_umbral={n_clusters_alta}, productos_altaDemanda={n_prods_alta})",
          file=sys.stderr)

    try:
        _script_dir = os.path.dirname(os.path.abspath(__file__))
        if _script_dir not in sys.path:
            sys.path.insert(0, _script_dir)
        import ml_embeddings
    except Exception as e:
        ml_embeddings = None
        print(f"[ML] ml_embeddings no disponible, clasificación de imagen deshabilitada: {e}",
              file=sys.stderr)

    if text_model is not None or ml_embeddings is not None:
        print("[ML] Refinando categorias con ensemble texto+imagen...", file=sys.stderr)
        genericas = GENERICAS

        MAX_IMG_INFERENCES = 400

        txt_preds = [predict_category(text_model, label_enc,
                                      (p.get('nombre') or '').lower())
                     for p in productos]

        img_candidates = [
            i for i, (p, (_txt_cat, txt_conf)) in enumerate(zip(productos, txt_preds))
            if ml_embeddings is not None
            and needs_image_fallback(txt_conf, p.get('categoria'), p.get('genero'), genericas)
            and (p.get('img') or p.get('imagenUrl') or '')
        ]
        if len(img_candidates) > MAX_IMG_INFERENCES:
            img_candidates.sort(key=lambda i: txt_preds[i][1])
            img_candidates = img_candidates[:MAX_IMG_INFERENCES]

        img_results = {}
        if img_candidates:
            candidate_urls_by_idx = {
                i: (productos[i].get('img') or productos[i].get('imagenUrl') or '')
                for i in img_candidates
            }
            distinct_urls = list(dict.fromkeys(candidate_urls_by_idx.values()))

            IMG_DOWNLOAD_WORKERS = 8
            images = {}
            if distinct_urls:
                from concurrent.futures import ThreadPoolExecutor

                def _dl(url):
                    try:
                        return url, ml_embeddings._download_image(url)
                    except Exception as e:
                        print(f"[ML] Descarga de imagen fallida para {url}: {e}", file=sys.stderr)
                        return url, None

                with ThreadPoolExecutor(max_workers=min(IMG_DOWNLOAD_WORKERS, len(distinct_urls))) as ex:
                    for url, image in ex.map(_dl, distinct_urls):
                        images[url] = image

            try:
                embeddings = ml_embeddings.embed_images(
                    distinct_urls,
                    model_version=ml_embeddings.MODEL_VERSION,
                    preloaded_images=images,
                )
            except Exception as e:
                print(f"[ML] embed_images() fallido, degradando a solo-texto: {e}", file=sys.stderr)
                embeddings = {}

            for i in img_candidates:
                url = candidate_urls_by_idx[i]
                try:
                    embedding = embeddings.get(url)
                    attrs = ml_embeddings.classify(embedding, categoria=(productos[i].get('categoria') or '').strip())
                    color = ''
                    image = images.get(url)
                    if image is not None:
                        try:
                            color = ml_embeddings.dominant_color(image)
                        except Exception as e:
                            print(f"[ML] dominant_color fallido para {url}: {e}", file=sys.stderr)
                    img_results[i] = (attrs, color)
                except Exception as e:
                    print(f"[ML] Clasificación de imagen fallida para producto {i}: {e}", file=sys.stderr)
            print(f"[ML] Inferencia imagen: {len(img_results)}/{len(img_candidates)} OK "
                  f"({len(img_candidates)} candidatos de {len(productos)} productos)",
                  file=sys.stderr)

        for idx, p in enumerate(productos):
            nombre     = (p.get('nombre') or '').lower()
            cat_actual = (p.get('categoria') or '').strip()
            pid        = p.get('url', '') or p.get('nombre', '')

            if cat_actual.lower() == 'conjunto':
                continue

            txt_cat, txt_conf = txt_preds[idx]

            attrs, color = img_results.get(idx, (None, ''))
            img_cat, img_conf = ('', 0.0)
            if attrs is not None:
                img_cat  = attrs.get('categoria', '') or ''
                img_conf = attrs.get('catMLConf', 0.0) or 0.0
                if img_cat and _TEXT_LABEL_SET and img_cat not in _TEXT_LABEL_SET:
                    img_cat, img_conf = '', 0.0

                scores[pid]['fit']        = attrs.get('fit', '')
                scores[pid]['print']      = attrs.get('estampado', '')
                scores[pid]['neckline']   = attrs.get('escote', '')
                scores[pid]['color']      = color
                scores[pid]['generoML']   = attrs.get('genero', '')
                scores[pid]['genImgConf'] = attrs.get('genImgConf', 0.0)

            if img_cat and img_conf > txt_conf:
                pred_cat, confianza = img_cat, img_conf
                pred_from_image = True
            elif txt_cat:
                pred_cat, confianza = txt_cat, txt_conf
                pred_from_image = False
            else:
                continue

            if pred_cat != cat_actual and confianza >= 0.82:
                TIPOS = {
                    'calzado':    {'zapatilla',*ZAPATILLA_SUBTIPOS,'sneaker',
                                   'botines','botas','ojotas','borcego','sandalia',
                                   'mocasin','zapato','pantufla'},
                    'superior':   {'remera','musculosa','camisa','chomba','casaca','sweater',
                                   'buzo','campera','puffer','piloto','chaleco','saco',
                                   'traje','remeron','corpino','malla'},
                    'inferior':   {'jean','pantalon','jogging','short','bermuda','calza',
                                   'baggy','pollera','shorts','vestido','enterito'},
                    'interior':   {'calzoncillos','corpino','malla'},
                    'accesorios': {'gorra','gorro','mochila','bolso','billetera','rinonera',
                                   'riñonera','medias','cinturon','cinturón','bufanda',
                                   'guantes','lentes','tarjetero','bandolera'},
                    'tech':       {'notebook','monitor','gabinete','gpu','ram','teclado',
                                   'pc','auricular','mouse','cpu','cooling'},
                    'nutricion':  {'suplemento','alimentos','perfumes','perfume','perfumina'},
                }
                def tipo_de(cat):
                    c_l = cat.lower().replace('ó','o').replace('á','a').replace('ú','u')
                    for tipo, cats in TIPOS.items():
                        if c_l in cats: return tipo
                    return 'generico'

                tipo_actual = tipo_de(cat_actual)
                tipo_pred   = tipo_de(pred_cat)

                if tipo_actual != 'generico' and tipo_pred != 'generico' and tipo_actual != tipo_pred:
                    continue

                CAT_PADRES = {
                    **dict.fromkeys(ZAPATILLA_SUBTIPOS, 'zapatilla'),
                    'sneaker':'zapatilla','ojotas':'zapatilla',
                    'botines':'calzado','botas':'calzado',
                    'jean':'pantalon','jogging':'pantalon','baggy':'pantalon',
                }
                parent_actual = CAT_PADRES.get(cat_actual.lower(), '')
                if parent_actual and pred_cat.lower() == parent_actual:
                    continue

                if ((cat_actual.lower() in genericas or confianza >= 0.92)
                        and (not pred_from_image
                             or category_override_allowed(txt_conf, cat_actual, genericas))):
                    p['categoria_original'] = cat_actual
                    p['categoria']   = pred_cat
                    p['ml_cat_conf'] = round(confianza, 3)
                    ml_refinements  += 1
        print(f"[ML] Categorias refinadas (texto+imagen): {ml_refinements}", file=sys.stderr)

    print("[ML] Asignando badges estadísticos...", file=sys.stderr)
    badge_counts = defaultdict(int)

    for p in productos:
        pid  = p.get('url', '') or p.get('nombre', '')
        s    = scores[pid]
        comp = s['composite']
        mz   = s['mzScore']
        alta = s['altaDemanda']
        hist = s['histLow']
        trend = s['tendenciaPrecio']
        cheap = s['cheapOutlier']
        exp   = s['expOutlier']
        ratio = s['ratio']
        desc_sig = s['descuentoSig']
        desc_pct = s['descuentoPct']
        orig_p   = s['origPrice']
        hist_n   = s['histN']

        no_es_cosmetica_vs_historial = (hist_n < 3) or hist

        es_oferta_real = (ratio > 0
              and 1.20 <= ratio <= 3.5
              and orig_p > 0
              and desc_pct >= 20
              and comp <= 40
              and desc_sig
              and no_es_cosmetica_vs_historial
              and not (isinstance(ratio, float) and math.isnan(ratio)))
        scores[pid]['ofertaReal'] = bool(es_oferta_real)

        badges = assign_badges(hist, comp, mz, cheap, alta, trend, exp, ratio, desc_pct, es_oferta_real)
        scores[pid]['badges'] = badges
        scores[pid]['badge']  = badges[0] if badges else ''
        for b in badges:
            badge_counts[b] += 1

    print("[ML] Badges asignados:", dict(badge_counts), file=sys.stderr)

    n_oferta_real = sum(1 for v in scores.values() if v.get('ofertaReal'))
    print(f"[ML] ofertaReal=True en {n_oferta_real} productos "
          f"(badge verified_deal={badge_counts.get('verified_deal', 0)})", file=sys.stderr)

    n_sin_precio_orig = sum(1 for p in productos if not p.get('precioOriginal'))
    print(f"[ML] precioOriginal: {n_sin_precio_orig}/{len(productos)} productos sin precio original",
          file=sys.stderr)

    cat_counts  = defaultdict(int)
    cat_prices  = defaultdict(list)
    for p in productos:
        cat = (p.get('categoria') or 'General').strip() or 'General'
        cat_counts[cat] += 1
        cat_prices[cat].append(p.get('precio', 0))

    cat_stats_output = []
    for cat, cnt in sorted(cat_counts.items(), key=lambda x: -x[1])[:12]:
        st = stats_cats.get(cat, PriceStats([]))
        cat_stats_output.append({
            'categoria': cat,
            'count':     cnt,
            'avgPrecio': round(st.mean),
            'medPrecio': round(st.median),
            'q1':        round(st.q1),
            'q3':        round(st.q3),
            'cv':        round(st.cv, 1)
        })

    def make_prod_dict(p, badge_override=None):
        pid = p.get('url','') or p.get('nombre','')
        sc  = scores.get(pid, {})
        return {
            'url':       p.get('url',''),
            'nombre':    p.get('nombre',''),
            'precio':    p.get('precio',0),
            'img':       p.get('img','') or p.get('imagenUrl',''),
            'sitio':     p.get('sitio',''),
            'marca':     p.get('marca',''),
            'composite': sc.get('composite',50),
            'badge':     badge_override or sc.get('badge',''),
            'badges':    sc.get('badges', []),
            'segment':   sc.get('segment','standard'),
            'categoria': p.get('categoria',''),
        }

    hist_bajos = [make_prod_dict(p) for p in productos
        if 'all_time_low' in scores.get(p.get('url','') or p.get('nombre',''),{}).get('badges', [])][:4]

    ofertas = [make_prod_dict(p) for p in productos
        if 'verified_deal' in scores.get(p.get('url','') or p.get('nombre',''),{}).get('badges', [])][:4]

    seen_cats_budget = set()
    budget_picks = []
    for p in sorted(productos,
            key=lambda p: scores.get(p.get('url','') or p.get('nombre',''),{}).get('composite',50)):
        cat = p.get('categoria','')
        if cat and cat not in seen_cats_budget:
            seen_cats_budget.add(cat)
            budget_picks.append(make_prod_dict(p))
            if len(budget_picks) >= 5: break

    seen_cats_prem = set()
    premium_picks = []
    for p in sorted(productos,
            key=lambda p: -scores.get(p.get('url','') or p.get('nombre',''),{}).get('composite',50)):
        pid = p.get('url','') or p.get('nombre','')
        sc  = scores.get(pid,{})
        cat = p.get('categoria','')
        if sc.get('segment') in ('premium','standard') and 40 <= sc.get('composite',50) <= 75:
            if cat and cat not in seen_cats_prem:
                seen_cats_prem.add(cat)
                premium_picks.append(make_prod_dict(p))
                if len(premium_picks) >= 4: break

    top_prods_full = hist_bajos + ofertas + budget_picks + premium_picks

    stop_label = {'de','la','el','los','las','un','una','para','con','en','y','a',
                  'talle','color','negro','blanco','gris','azul','rojo','verde',
                  'hombre','mujer','unisex'}
    cluster_bigrams = defaultdict(list)
    for i, p in enumerate(productos):
        cid    = cluster_ids[i] if i < len(cluster_ids) else -1
        nombre = p.get('nombre', '')
        words  = [w.lower() for w in nombre.split()
                  if len(w) > 2 and w.lower() not in stop_label]
        for j in range(len(words) - 1):
            cluster_bigrams[cid].append(f"{words[j].capitalize()} {words[j+1].capitalize()}")
        if words:
            cluster_bigrams[cid].append(words[0].capitalize())

    def _label_key(label):
        return frozenset(
            w for w in re.sub(r'[^\w\s]', '', label.lower()).split()
            if w not in stop_label and len(w) > 2
        )

    candidatos_considerados = 0
    trending_clusters = []
    seen_keys = set()
    for cid, size in sorted(cluster_sizes.items(), key=lambda x: -x[1])[:20]:
        labels = cluster_bigrams.get(cid, [])
        if not labels: continue
        candidatos_considerados += 1
        label_counts = sorted(set(labels), key=lambda l: -labels.count(l))
        label, key = None, None
        for cand in label_counts:
            k = _label_key(cand)
            if k and k not in seen_keys:
                label, key = cand, k
                break
        if label is None: continue
        seen_keys.add(key)
        trending_clusters.append({'cluster': cid, 'label': label, 'size': size})
        if len(trending_clusters) >= 10: break

    print(f"[ML] trending_clusters: {len(trending_clusters)} únicos de "
          f"{candidatos_considerados} candidatos", file=sys.stderr)

    all_prices = [p.get('precio', 0) for p in productos if p.get('precio', 0) > 0]
    global_stats = PriceStats(all_prices).to_dict() if all_prices else {}

    output = {
        'scores': scores,
        'globalStats': global_stats,
        'categoriaStats': {cat: stats_cats[cat].to_dict()
                           for cat in list(cats_precios.keys())[:20]},
        'gruposStats': {g: {**(stats_grupos.get(g) or stats_cats[g]).to_dict(),
                            'etiqueta': etiquetas_grupos.get(g, g)}
                        for g in sorted(grupos_usados) if g},
        'segmentosStats': {slug: stats_segmentos[slug].to_dict() for slug in sorted(segmentos_usados)},
        'tendencias': {
            'categoriaStats':   cat_stats_output,
            'topProductos':     top_prods_full,
            'trendingClusters': trending_clusters,
            'totalProductos':   len(productos),
            'badgeCounts':      dict(badge_counts),
            'fecha':            today
        }
    }

    with open(out_path, 'w', encoding='utf-8') as f:
        json.dump(output, f, ensure_ascii=False, indent=2)

    print(f"[ML] Output → {out_path}", file=sys.stderr)


if __name__ == '__main__':
    main()
