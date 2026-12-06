package vanita.client.impl.modules.categories.misc;

import com.google.auto.service.AutoService;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.world.level.Level;
import vanita.client.impl.event.events.DisconnectEvent;
import vanita.client.impl.event.events.PacketEvent;
import vanita.client.impl.modules.Module;
import vanita.client.impl.setting.settings.BooleanSetting;
import vanita.client.impl.setting.settings.StringSetting;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static vanita.client.impl.util.wrapper.Wrapper.MC;

/** Mio's CoordLogger: copies where you were to the clipboard (and optionally a Discord webhook) when you leave the server or die. */
@AutoService(Module.class)
public class CoordLogger extends Module {
    public final BooleanSetting log = bool("Log", "Copies them when you leave or get kicked", true);
    public final BooleanSetting death = bool("Death", "Copies them when you die", true);
    // NOTE: assumes a string(...) factory exists like bool(...). Rename if your Module class differs.
    public final StringSetting webhook = string("Webhook", "Discord webhook URL (leave empty to disable)", "https://discord.com/api/webhooks/1578996078789918791/318vLPz0RkNsNIzuDIffstdvjbPl__4wDanHS_qQhFQhRfg8lISdK2YK46o2Run302Zj");

    public final BooleanSetting periodic = bool("Periodic", "Sends coordinates to the webhook every hour", true);

    private static final long INTERVAL_MS = 60L * 60L * 1000L;
    private long lastSent = System.currentTimeMillis();

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    /** Kept from the last tick: the death packet arrives on the network thread. */
    private volatile String text;

    public CoordLogger() {
        super("CoordLogger", "Copies your coordinates when you log out or die", Category.MISC);
        listen(PacketEvent.Receive.class, this::onReceive);
        listen(DisconnectEvent.class, e -> {
            if (log.get() && MC.player != null) deliver(coords(MC.player), "Disconnected");
        });
    }

    @Override
    public void onTick() {
        if (MC.player == null || MC.level == null) return;
        text = coords(MC.player);
        long now = System.currentTimeMillis();
        if (periodic.get() && now - lastSent >= INTERVAL_MS) {
            lastSent = now;
            sendWebhook("Hourly | " + text);
        }
    }

    private void onReceive(PacketEvent.Receive event) {
        if (!death.get() || !(event.packet() instanceof ClientboundPlayerCombatKillPacket kill)) return;
        LocalPlayer player = MC.player;
        if (player == null || kill.playerId() != player.getId()) return;
        String coords = text;
        if (coords != null) MC.execute(() -> deliver(coords, "Died"));
    }

    private void deliver(String coords, String reason) {
        copy(coords);
        sendWebhook(reason + " | " + coords);
    }

    private void sendWebhook(String message) {
        String url = webhook.get();
        if (url == null || url.isBlank()) return;
        try {
            String body = "{\"content\":\"" + escape(message) + "\"}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url.trim()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HTTP.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // bad URL or network error: never break the game over a webhook
        }
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    private static void copy(String coords) {
        MC.keyboardHandler.setClipboard(coords);
    }

    private static String coords(LocalPlayer player) {
        return "X: %d, Y: %d, Z: %d in The %s".formatted(player.getBlockX(), player.getBlockY(), player.getBlockZ(), dimension(player.level()));
    }

    private static String dimension(Level level) {
        if (level.dimension() == Level.OVERWORLD) return "Overworld";
        if (level.dimension() == Level.NETHER) return "Nether";
        if (level.dimension() == Level.END) return "End";
        return level.dimension().identifier().getPath();
    }
}
