package com.example.examplemod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

public class ClienteIA {

    private static final String API_URL = "http://127.0.0.1:8000/juzgar";

    public static void solicitarJuicioAsync(PlayerEntity player, int sangre, int codicia, int cobardia,
                                            boolean esNoche, boolean enCueva, int reincidencias, boolean obstruccion) {

        CompletableFuture.runAsync(() -> {
            try {
                JsonObject payload = new JsonObject();
                payload.addProperty("sangre", sangre);
                payload.addProperty("codicia", codicia);
                payload.addProperty("cobardia", cobardia);
                payload.addProperty("es_noche", esNoche ? 1 : 0);
                payload.addProperty("en_cueva", enCueva ? 1 : 0);
                payload.addProperty("reincidencias", reincidencias);
                payload.addProperty("obstruccion", obstruccion ? 1 : 0);

                URL url = new URL(API_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; utf-8");
                conn.setRequestProperty("Accept", "application/json");
                conn.setConnectTimeout(2000);
                conn.setReadTimeout(2000);
                conn.setDoOutput(true);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int status = conn.getResponseCode();
                if (status == 200) {
                    StringBuilder response = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) {
                            response.append(line.trim());
                        }
                    }

                    JsonObject jsonResp = new JsonParser().parse(response.toString()).getAsJsonObject();
                    String sentencia = jsonResp.get("sentencia").getAsString();
                    double confianza = jsonResp.get("confianza").getAsDouble();

                    if (player.getServer() != null) {
                        player.getServer().execute(() ->
                            player.sendMessage(
                                new StringTextComponent(
                                    TextFormatting.GOLD + "[Verdugo IA] " +
                                    TextFormatting.WHITE + "Sentencia: " +
                                    TextFormatting.RED + sentencia +
                                    TextFormatting.GRAY + " (" + String.format("%.1f", confianza * 100) + "%)"
                                ),
                                Util.NIL_UUID
                            )
                        );
                    }
                }
            } catch (Exception e) {
                if (player.getServer() != null) {
                    player.getServer().execute(() ->
                        player.sendMessage(
                            new StringTextComponent(
                                TextFormatting.RED + "[Verdugo IA] No se pudo conectar con la API en puerto 8000."
                            ),
                            Util.NIL_UUID
                        )
                    );
                }
            }
        });
    }
}
