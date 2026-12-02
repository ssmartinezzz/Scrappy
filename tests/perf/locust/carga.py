from __future__ import annotations

import os
import random

from locust import HttpUser, between, task

ENDPOINTS = [
    ("status", "/api/status", 1, 30),
    ("indices", "/api/indices", 1, 30),
    ("marcas", "/api/marcas-browser", 1, 30),
    ("data", "/api/data?page=0&size=24", 5, 50),
    ("data_filtrado", "/api/data?page=0&size=24&rubro=tecnologia&orden=precio_asc", 3, 90),
    ("facets", "/api/facets", 2, 30),
    ("grupos", "/api/grupos?minSitios=2&page=0&size=20", 2, 30),
    ("mejores", "/api/mejores", 1, 40),
    ("recomendados", "/api/recomendados?page=0&size=24", 2, 140),
    ("outfits_builder",
     "/api/outfits/builder?categorias=Remera,Jean,Zapatilla&presupuesto=150000&estilo=gym",
     1, 40),
    ("suplementos_builder",
     "/api/suplementos/builder?tipos=Prote%C3%ADna%20en%20Polvo,Creatina&presupuesto=100000",
     1, 40),
    ("pcs_builder", "/api/pcs/builder?presupuesto=2000000&conGpu=true&gama=alta", 1, 80),
]

PRESUPUESTO = {nombre: p95 for nombre, _, _, p95 in ENDPOINTS}
PRESUPUESTO["login"] = 90

TOKEN: str | None = None


class CatalogoUser(HttpUser):
    wait_time = between(0.5, 2.0)

    def on_start(self):
        self.client.headers["Authorization"] = f"Bearer {TOKEN}"

    @task
    def navegar(self):
        nombre, path, _, _ = random.choices(ENDPOINTS, weights=[e[2] for e in ENDPOINTS])[0]
        self.client.get(path, name=nombre)


class BaselineUser(HttpUser):
    wait_time = between(0, 0)

    def on_start(self):
        self.client.headers["Authorization"] = f"Bearer {TOKEN}"

    @task
    def recorrer_todo(self):
        for nombre, path, _, _ in ENDPOINTS:
            self.client.get(path, name=nombre)


class LoginUser(HttpUser):
    wait_time = between(1.0, 3.0)

    @task
    def login(self):
        self.client.post(
            "/api/auth/login",
            json={
                "username": os.environ.get("PERF_USERNAME"),
                "password": os.environ.get("PERF_PASSWORD"),
            },
            name="login",
        )
