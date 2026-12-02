"""Simulador reproducible de rondas. Las etiquetas son eventos posteriores."""

import argparse
import json
import sqlite3
from contextlib import closing

import numpy as np
import pandas as pd

from telemetria import RUTA


PERFILES = {
    "sigiloso": (0.12, 0.08, 0.75),
    "temerario": (0.82, 0.8, 0.1),
    "codicioso": (0.55, 0.45, 0.45),
    "torpe": (0.65, 0.25, 0.35),
}


def simular(rondas=600, semilla=42):
    rng = np.random.default_rng(semilla)
    filas = []
    for indice in range(rondas):
        perfil = rng.choice(list(PERFILES))
        ruido_base, carrera, refugio = PERFILES[perfil]
        ruido = ruido_base
        distancia = 15.0
        vida = 4
        primer_golpe = None
        anterior = rng.choice(["", "N1 - Peaje", "N2 - Castigo", "N3 - Duelo"])
        ventanas = []
        for paso in range(1, int(rng.choice([8, 13, 18])) + 1):
            ruido = np.clip(0.75 * ruido + 0.25 * ruido_base + rng.normal(0, 0.16), 0, 1)
            sprint = rng.random() < carrera
            oculto = rng.random() < refugio
            nivel = rng.choice(3, 40, p=[1 - ruido, ruido * 0.72, ruido * 0.28])
            distancia_nueva = max(0.5, distancia + rng.normal(1.8 * sprint - 3 * ruido, 2.2))
            if distancia_nueva < 3.1 and rng.random() < 0.65:
                if primer_golpe is None:
                    primer_golpe = 2 * paso - rng.uniform(0, 2)
                vida -= 1
            ventanas.append({
                "origen": "simulado", "perfil_simulado": perfil,
                "ronda": f"sim-{semilla}-{indice}", "jugador": f"sim-{semilla}-{indice}",
                "tick": 40 * paso, "ruido_medio": nivel.mean(), "ruido_maximo": nivel.max(),
                "segundos_silencio": (nivel == 0).sum() / 20,
                "segundos_agachado": (nivel == 0).sum() / 20,
                "segundos_corriendo": rng.uniform(1, 2) if sprint else rng.uniform(0, 0.2),
                "distancia_minima": min(distancia, distancia_nueva),
                "distancia_media": (distancia + distancia_nueva) / 2,
                "desviacion_velocidad": abs(rng.normal(1.6 + ruido * 2, 0.8)),
                "cobertura_media": rng.uniform(1.5, 4) if oculto else rng.uniform(0, 1.5),
                "cambios_direccion": rng.poisson(2 + ruido * 4),
                "segundos_desde_sentencia": 2 * paso, "sentencia_anterior": anterior,
            })
            distancia = distancia_nueva
            if not vida:
                break
        for fila in ventanas:
            fila["sobrevivio"] = bool(vida)
            fila["segundos_primer_golpe"] = primer_golpe
        filas.extend(ventanas)
    return pd.DataFrame(filas)


def cargar_reales(ruta=RUTA):
    if not ruta.exists():
        return pd.DataFrame()
    with closing(sqlite3.connect(ruta)) as db:
        eventos = db.execute("SELECT datos FROM eventos WHERE origen = 'real'").fetchall()
    ventanas = []
    resultados = {}
    for (dato,) in eventos:
        fila = json.loads(dato)
        if fila.pop("tipo") == "resultado":
            resultados[fila["ronda"]] = fila
        elif fila["tick"] % 40 == 0:
            ventanas.append(fila)
    filas = []
    for ventana in ventanas:
        resultado = resultados.get(ventana["ronda"])
        if resultado and resultado["sobrevivio"] is not None:
            filas.append(dict(ventana, origen="real", sobrevivio=resultado["sobrevivio"],
                              segundos_primer_golpe=resultado["segundos_primer_golpe"]))
    return pd.DataFrame(filas)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--rondas", type=int, default=600)
    parser.add_argument("--semilla", type=int, default=42)
    parser.add_argument("--mezclar-reales", action="store_true")
    parser.add_argument("--salida", default="rondas.csv")
    args = parser.parse_args()
    datos = simular(args.rondas, args.semilla)
    if args.mezclar_reales:
        datos = pd.concat([datos, cargar_reales()], ignore_index=True)
    datos.to_csv(args.salida, index=False)
    print(datos.groupby("origen")["ronda"].nunique().to_string())
