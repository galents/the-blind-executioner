"""Entrenamiento y evaluación de supervivencia y agrupación de perfiles."""

import json
from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from sklearn.cluster import KMeans
from sklearn.ensemble import RandomForestClassifier
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, classification_report, confusion_matrix, f1_score
from sklearn.model_selection import GroupShuffleSplit, StratifiedGroupKFold, cross_val_score
from sklearn.neural_network import MLPClassifier
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.tree import DecisionTreeClassifier

from simular import PERFILES, cargar_reales, simular
from entrenar import COLUMNAS_ENTRADA, SENTENCIAS
from generar_dataset import etiquetar

DIRECTORIO = Path(__file__).resolve().parent
COLUMNAS = [
    "ruido_medio", "ruido_maximo", "segundos_silencio", "segundos_corriendo",
    "distancia_minima", "distancia_media", "desviacion_velocidad", "cobertura_media",
    "cambios_direccion", "segundos_desde_sentencia",
]
COLUMNAS_PERFIL = [
    "ruido_medio", "segundos_silencio", "segundos_corriendo", "desviacion_velocidad",
    "cobertura_media", "cambios_direccion",
]


def particiones(datos):
    train_val, test = next(GroupShuffleSplit(n_splits=1, test_size=0.2, random_state=42)
                           .split(datos, groups=datos.jugador))
    resto = datos.iloc[train_val]
    train, val = next(GroupShuffleSplit(n_splits=1, test_size=0.25, random_state=43)
                      .split(resto, groups=resto.jugador))
    return resto.iloc[train], resto.iloc[val], datos.iloc[test]


def medir(y, pred, clases):
    return {
        "accuracy": accuracy_score(y, pred),
        "f1_macro": f1_score(y, pred, labels=clases, average="macro", zero_division=0),
        "por_clase": classification_report(y, pred, labels=clases, output_dict=True, zero_division=0),
        "matriz": confusion_matrix(y, pred, labels=clases).tolist(),
        "clases": list(clases),
    }


def bases():
    return {
        "logistica": make_pipeline(StandardScaler(), LogisticRegression(max_iter=500)),
        "arbol": DecisionTreeClassifier(max_depth=6, random_state=42),
        "random_forest": RandomForestClassifier(n_estimators=80, min_samples_leaf=8, random_state=42),
    }


def importancia(estimador, x, y, scoring):
    perm = permutation_importance(estimador, x, y, scoring=scoring, n_repeats=4, random_state=42)
    return dict(zip(x.columns, perm.importances_mean.tolist()))


def regla(x):
    return (x.distancia_minima >= 3.1) | (x.ruido_medio < 0.45)


def evaluar_supervivencia(train, val, test):
    principal = make_pipeline(StandardScaler(), MLPClassifier(
        hidden_layer_sizes=(32, 16), max_iter=220, random_state=42))
    modelos = {"mlp": principal, **bases()}
    cv = StratifiedGroupKFold(n_splits=4, shuffle=True, random_state=44)
    resultados = {}
    for nombre, modelo in modelos.items():
        modelo.fit(train[COLUMNAS], train.sobrevivio)
        resultados[nombre] = medir(test.sobrevivio, modelo.predict(test[COLUMNAS]), [False, True])
        resultados[nombre]["validacion"] = medir(val.sobrevivio, modelo.predict(val[COLUMNAS]), [False, True])
        resultados[nombre]["cv_f1_macro"] = cross_val_score(
            modelo, train[COLUMNAS], train.sobrevivio, groups=train.jugador,
            cv=cv, scoring="f1_macro").tolist()
    resultados["regla"] = medir(test.sobrevivio, regla(test), [False, True])
    resultados["regla"]["validacion"] = medir(val.sobrevivio, regla(val), [False, True])
    resultados["mlp"]["importancia"] = importancia(principal, test[COLUMNAS], test.sobrevivio, "f1_macro")
    fuera = pd.DataFrame([train[COLUMNAS].max().to_dict()] * 2)
    fuera.loc[0, "distancia_minima"] *= 2
    fuera.loc[0, "distancia_media"] *= 2
    fuera.loc[1, "desviacion_velocidad"] *= 4
    pred = principal.predict(fuera)
    resultados["mlp"]["fuera_de_rango"] = [
        {"entrada": fila, "red": bool(p), "regla": bool(r), "difieren": bool(p != r)}
        for fila, p, r in zip(fuera.to_dict("records"), pred, regla(fuera))
    ]
    resultados["mlp"]["desacuerdos_test"] = int(np.count_nonzero(
        principal.predict(test[COLUMNAS]) != regla(test)))
    return principal, resultados


def agrupar(datos):
    return datos.groupby(["jugador", "ronda", "perfil_simulado"])[COLUMNAS_PERFIL].mean().reset_index()


def ajustar_perfil(train, reales=None):
    km = make_pipeline(StandardScaler(), KMeans(n_clusters=len(PERFILES), n_init=10, random_state=42))
    entradas = train[COLUMNAS_PERFIL]
    if reales is not None and len(reales):
        acumuladas = reales.groupby(["jugador", "ronda"])[COLUMNAS_PERFIL].mean()
        entradas = pd.concat([entradas, acumuladas], ignore_index=True)
    km.fit(entradas)
    tabla = pd.crosstab(km.predict(train[COLUMNAS_PERFIL]), train.perfil_simulado)
    nombres = {i: f"grupo {i}" for i in range(len(PERFILES))}
    nombres.update(tabla.idxmax(axis=1).to_dict())
    return km, nombres


def regla_perfil(x):
    return np.select(
        [x.ruido_medio < 0.3, x.segundos_corriendo >= 1, x.cobertura_media >= 1.5],
        ["sigiloso", "temerario", "codicioso"], default="torpe",
    )


def evaluar_perfil(train, val, test, reales=None):
    train, val, test = map(agrupar, (train, val, test))
    clases = list(PERFILES)
    km, nombres = ajustar_perfil(train, reales)

    def puntuar(modelo, x, y):
        pred = [nombres[i] for i in modelo.predict(x)]
        return f1_score(y, pred, labels=clases, average="macro", zero_division=0)

    resultados = {"kmeans": medir(test.perfil_simulado, [
        nombres[i] for i in km.predict(test[COLUMNAS_PERFIL])], clases)}
    resultados["kmeans"]["validacion"] = medir(val.perfil_simulado, [
        nombres[i] for i in km.predict(val[COLUMNAS_PERFIL])], clases)
    resultados["kmeans"]["importancia"] = importancia(km, test[COLUMNAS_PERFIL], test.perfil_simulado, puntuar)
    resultados["regla"] = medir(test.perfil_simulado, regla_perfil(test), clases)
    resultados["regla"]["validacion"] = medir(val.perfil_simulado, regla_perfil(val), clases)
    fuera = pd.DataFrame([train[COLUMNAS_PERFIL].median().to_dict()] * 2)
    fuera.loc[0, "desviacion_velocidad"] = train.desviacion_velocidad.max() * 4
    fuera.loc[1, "cambios_direccion"] = train.cambios_direccion.max() * 2
    resultados["kmeans"]["fuera_de_rango"] = [
        {"entrada": fila, "perfil": nombres[p], "regla": r, "difieren": bool(nombres[p] != r)}
        for fila, p, r in zip(fuera.to_dict("records"), km.predict(fuera), regla_perfil(fuera))
    ]
    cv = StratifiedGroupKFold(n_splits=4, shuffle=True, random_state=44)
    resultados["kmeans"]["cv_f1_macro"] = []
    for fit, eval_ in cv.split(train, train.perfil_simulado, train.jugador):
        a, b = train.iloc[fit], train.iloc[eval_]
        modelo, mapa = ajustar_perfil(a)
        pred = [mapa[i] for i in modelo.predict(b[COLUMNAS_PERFIL])]
        resultados["kmeans"]["cv_f1_macro"].append(f1_score(
            b.perfil_simulado, pred, labels=clases, average="macro", zero_division=0))
    for nombre, modelo in bases().items():
        modelo.fit(train[COLUMNAS_PERFIL], train.perfil_simulado)
        resultados[nombre] = medir(test.perfil_simulado, modelo.predict(test[COLUMNAS_PERFIL]), clases)
        resultados[nombre]["validacion"] = medir(val.perfil_simulado, modelo.predict(val[COLUMNAS_PERFIL]), clases)
        resultados[nombre]["cv_f1_macro"] = cross_val_score(
            modelo, train[COLUMNAS_PERFIL], train.perfil_simulado, groups=train.jugador,
            cv=cv, scoring="f1_macro").tolist()
    return km, nombres, resultados


def entrenar():
    simuladas = particiones(simular())
    reales = cargar_reales()
    train, val, test = simuladas
    if len(reales):
        train = pd.concat([train, reales], ignore_index=True)
    modelo, supervivencia = evaluar_supervivencia(train, val, test)
    perfil, nombres, perfiles = evaluar_perfil(*simuladas, reales=reales)
    metricas = {
        "test_origen": "simulado", "rondas_reales_train": reales.ronda.nunique() if len(reales) else 0,
        "rondas_test": test.ronda.nunique(), "supervivencia": supervivencia, "perfil": perfiles,
    }
    return {"modelo": modelo, "perfil": perfil, "nombres": nombres}, metricas


def evaluar_sentencias():
    from sklearn.model_selection import StratifiedKFold, train_test_split

    datos = pd.read_csv(DIRECTORIO / "sentencias.csv")
    resto, test = train_test_split(datos, test_size=0.2, stratify=datos.sentencia, random_state=42)
    train, val = train_test_split(resto, test_size=0.25, stratify=resto.sentencia, random_state=43)
    cv = StratifiedKFold(n_splits=4, shuffle=True, random_state=44)
    clases = list(SENTENCIAS)
    red = make_pipeline(StandardScaler(), MLPClassifier(
        hidden_layer_sizes=(64, 32), max_iter=500, early_stopping=True, random_state=42))
    resultados = {}
    for nombre, modelo in {"mlp": red, **bases()}.items():
        modelo.fit(train[COLUMNAS_ENTRADA], train.sentencia)
        resultados[nombre] = medir(test.sentencia, modelo.predict(test[COLUMNAS_ENTRADA]), clases)
        resultados[nombre]["validacion"] = medir(val.sentencia, modelo.predict(val[COLUMNAS_ENTRADA]), clases)
        resultados[nombre]["cv_f1_macro"] = cross_val_score(
            modelo, train[COLUMNAS_ENTRADA], train.sentencia, cv=cv, scoring="f1_macro").tolist()
    regla_test = test[COLUMNAS_ENTRADA].apply(lambda fila: etiquetar(*fila), axis=1)
    resultados["regla"] = medir(test.sentencia, regla_test, clases)
    resultados["mlp"]["importancia"] = importancia(red, test[COLUMNAS_ENTRADA], test.sentencia, "f1_macro")
    resultados["mlp"]["desacuerdos_test"] = int(np.count_nonzero(
        red.predict(test[COLUMNAS_ENTRADA]) != regla_test))
    fuera = pd.DataFrame([[100, 0, 0, 0, 0, 0, 0], [100, 100, 0, 1, 1, 30, 0],
                          [0, 0, 0, 1, 1, 30, 1]], columns=COLUMNAS_ENTRADA)
    resultados["mlp"]["fuera_de_rango"] = [
        {"entrada": datos, "red": int(p), "regla": int(r), "difieren": bool(p != r)}
        for datos, p, r in zip(fuera.to_dict("records"), red.predict(fuera),
                               fuera.apply(lambda fila: etiquetar(*fila), axis=1))
    ]
    return red, resultados


if __name__ == "__main__":
    paquete, metricas = entrenar()
    red, metricas["sentencias_imitacion_regla"] = evaluar_sentencias()
    joblib.dump(paquete, DIRECTORIO / "modelo_comportamiento.joblib")
    joblib.dump(red, DIRECTORIO / "modelo_verdugo.joblib")
    (DIRECTORIO / "metrics.json").write_text(
        json.dumps(metricas, ensure_ascii=False, indent=2), encoding="utf-8")
