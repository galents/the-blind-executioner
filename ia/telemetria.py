"""Ventanas de arena y resultados observados, enlazados por ronda."""

from contextlib import closing
from pathlib import Path
import sqlite3
from typing import Annotated, Literal

from fastapi import APIRouter
from pydantic import BaseModel, Field

router = APIRouter()
RUTA = Path(__file__).with_name("telemetria.sqlite3")
NoNegativo = Annotated[float, Field(ge=0, allow_inf_nan=False)]


class Ventana(BaseModel):
    tipo: Literal["ventana"]
    ronda: str
    tick: int = Field(gt=0)
    jugador: str
    ruido_medio: NoNegativo
    ruido_maximo: NoNegativo
    segundos_silencio: NoNegativo
    segundos_agachado: NoNegativo
    segundos_corriendo: NoNegativo
    distancia_minima: NoNegativo
    distancia_media: NoNegativo
    desviacion_velocidad: NoNegativo
    cobertura_media: NoNegativo
    cambios_direccion: int = Field(ge=0)
    segundos_desde_sentencia: NoNegativo
    sentencia_anterior: str


class Resultado(BaseModel):
    tipo: Literal["resultado"]
    ronda: str
    tick: int = Field(gt=0)
    jugador: str
    sobrevivio: bool | None
    segundos_primer_golpe: NoNegativo | None


@router.post("/telemetria")
def guardar(evento: Annotated[Ventana | Resultado, Field(discriminator="tipo")]):
    with closing(sqlite3.connect(RUTA)) as db, db:
        db.execute("""
            CREATE TABLE IF NOT EXISTS eventos (
                ronda TEXT NOT NULL, tipo TEXT NOT NULL, tick INTEGER NOT NULL,
                origen TEXT NOT NULL DEFAULT 'real',
                recibido TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                datos TEXT NOT NULL, PRIMARY KEY (ronda, tipo, tick)
            )
        """)
        db.execute(
            "INSERT OR IGNORE INTO eventos (ronda, tipo, tick, datos) VALUES (?, ?, ?, ?)",
            (evento.ronda, evento.tipo, evento.tick, evento.model_dump_json()),
        )
    return {"guardado": True}
