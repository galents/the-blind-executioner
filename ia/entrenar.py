import joblib
import pandas as pd
from sklearn.metrics import accuracy_score, classification_report
from sklearn.model_selection import train_test_split
from sklearn.neural_network import MLPClassifier
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler

COLUMNAS_ENTRADA = [
    "sangre",
    "codicia",
    "cobardia",
    "es_noche",
    "en_cueva",
    "reincidencias",
    "obstruccion",
]

SENTENCIAS = {
    0: "SIN_JUICIO",
    1: "MARCA_DEL_CARNICERO",
    2: "JUICIO_DE_SANGRE",
    3: "SENTENCIA_DE_SANGRE",
    4: "PEAJE",
    5: "JUICIO_DE_CODICIA",
    6: "EMBARGO",
    7: "SUSTO",
    8: "JUICIO_DE_VALOR",
    9: "DUELO",
    10: "EJECUCION",
}


def entrenar():
    df = pd.read_csv("sentencias.csv")
    X = df[COLUMNAS_ENTRADA]
    y = df["sentencia"]

    X_train, X_test, y_train, y_test = train_test_split(
        X, y, test_size=0.2, random_state=42, stratify=y
    )

    modelo = make_pipeline(
        StandardScaler(),
        MLPClassifier(
            hidden_layer_sizes=(64, 32),
            activation="relu",
            max_iter=500,
            random_state=42,
            early_stopping=True,
            validation_fraction=0.1,
        ),
    )

    modelo.fit(X_train, y_train)

    y_pred = modelo.predict(X_test)
    precision = accuracy_score(y_test, y_pred)

    print(f"Precisión en prueba (accuracy): {precision * 100:.2f}%\n")
    nombres = [SENTENCIAS[i] for i in range(11)]
    print(classification_report(y_test, y_pred, target_names=nombres))

    joblib.dump(modelo, "modelo_verdugo.joblib")
    print("Modelo guardado en: modelo_verdugo.joblib")


if __name__ == "__main__":
    entrenar()