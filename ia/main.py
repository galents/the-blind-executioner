"""Punto de entrada local para la API de El Verdugo Ciego."""
import uvicorn

if __name__ == "__main__":
    uvicorn.run("api:app", host="127.0.0.1", port=8000)
