import numpy as np
import pandas as pd

SENTENCIAS = {
    0: "SIN_JUICIO",
    1: "MARCA_DEL_CARNICERO", 2: "JUICIO_DE_SANGRE", 3: "SENTENCIA_DE_SANGRE",
    4: "PEAJE", 5: "JUICIO_DE_CODICIA", 6: "EMBARGO",
    7: "SUSTO", 8: "JUICIO_DE_VALOR", 9: "DUELO",
    10: "EJECUCION",
}


def nivel_base(puntos):
    if puntos <= 4:
        return 1
    if puntos <= 9:
        return 2
    return 3


def etiquetar(sangre, codicia, cobardia, es_noche, en_cueva, reincidencias, obstruccion):
    # Crimen grave: matar al testigo frente a otro cuervo
    if obstruccion == 1:
        return 10

    mayor = max(sangre, codicia, cobardia)
    if mayor <= 0:
        return 0

    nivel = nivel_base(mayor)
    if reincidencias >= 2:
        nivel += 1
    if es_noche == 1 or en_cueva == 1:
        nivel += 1
    nivel = min(nivel, 3)

    # Pecado dominante (en empate: sangre, luego codicia, luego cobardia)
    if sangre == mayor:
        base = 1
    elif codicia == mayor:
        base = 4
    else:
        base = 7

    return base + (nivel - 1)


def generar(n=5000, semilla=42):
    rng = np.random.default_rng(semilla)

    def pecado():
        # Muchos jugadores tienen 0 en algun pecado
        return rng.poisson(4, n) * (rng.random(n) > 0.35)

    df = pd.DataFrame({
        "sangre": pecado(),
        "codicia": pecado(),
        "cobardia": pecado(),
        "es_noche": rng.integers(0, 2, n),
        "en_cueva": (rng.random(n) < 0.3).astype(int),
        "reincidencias": rng.integers(0, 5, n),
        "obstruccion": (rng.random(n) < 0.05).astype(int),
    })

    df["sentencia"] = df.apply(
        lambda f: etiquetar(f["sangre"], f["codicia"], f["cobardia"],
                            f["es_noche"], f["en_cueva"],
                            f["reincidencias"], f["obstruccion"]),
        axis=1,
    )
    return df


if __name__ == "__main__":
    df = generar()
    df.to_csv("sentencias.csv", index=False)

    print("Filas:", len(df))
    print(df.head())
    print()
    print("Filas por sentencia:")
    for clase, cantidad in df["sentencia"].value_counts().sort_index().items():
        print(f"  {clase:>2} {SENTENCIAS[clase]:<22} {cantidad}")