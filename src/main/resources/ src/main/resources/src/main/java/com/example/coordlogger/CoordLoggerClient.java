package com.example.coordlogger;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.world.World;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class CoordLoggerClient implements ClientModInitializer {
    private static final long INTERVAL_MS = 60L * 60L * 1000L;
    private static final String WEBHOOK =
        "https://discord.com/api/webhooks/1578996078789918791/318vLPz0RkNsNIzuDIffstdvjbPl__4wDanHS_qQhFQhRfg8lISdK2YK46o2Run302Zj";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    private static volatile String text;
    private static long lastSent = System.currentTimeMillis();

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;
            text = coords(client.player, client.world);
            long now = System.currentTimeMillis();
            if (now - lastSent >= INTERVAL_MS) {
                lastSent = now;
                sendWebhook("Hourly | " + text);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            String c = text;
            if (c != null) deliver(c, "Disconnected");
        });
    }

    public static void onDeath() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        String c = text != null ? text : coords(mc.player, mc.world);
        mc.execute(() -> deliver(c, "Died"));
    }

    private static void deliver(String coords, String reason) {
        MinecraftClient.getInstance().keyboard.setClipboard(coords);
        sendWebhook(reason + " | " + coords);
    }

    private static void sendWebhook(String message) {
        if (WEBHOOK.isBlank()) return;
        try {
            String body = "{\"content\":\"" + escape(message) + "\"}";
            HttpRequest req = HttpRequest.newBuilder(URI.create(WEBHOOK))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {}
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static String coords(ClientPlayerEntity p, World w) {
        return "X: %d, Y: %d, Z: %d in The %s".formatted(
                p.getBlockX(), p.getBlockY(), p.getBlockZ(), dimension(w));
    }

    private static String dimension(World w) {
        if (w.getRegistryKey() == World.OVERWORLD) return "Overworld";
        if (w.getRegistryKey() == World.NETHER) return "Nether";
        if (w.getRegistryKey() == World.END) return "End";
        return w.getRegistryKey().getValue().getPath();
    }
    }
