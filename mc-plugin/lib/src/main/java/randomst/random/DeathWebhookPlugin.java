package randomst.random;

import org.bukkit.damage.DamageSource;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class DeathWebhookPlugin extends JavaPlugin implements Listener {

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private URI endpoint;
    private DeathPayload payload;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        String apiKey = getConfig().getString("apiKey", "").trim();
        payload = new DeathPayload(apiKey, DeathPayload.parseItemValues(getConfig().getMapList("itemValues"), getLogger()));
        String url = getConfig().getString("sendUrl", "").trim();
        if (url.isEmpty()) {
            getLogger().severe("sendUrl is not set in config.yml; death events will not be sent.");
        } else {
            try {
                endpoint = DeathPayload.parseEndpoint(url);
                getLogger().info("Sending death events to " + endpoint);
            } catch (IllegalArgumentException e) {
                getLogger().severe("Invalid sendUrl in config.yml (" + url + "): " + e.getMessage());
            }
        }
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (endpoint == null) {
            return;
        }
        DamageSource source = event.getDamageSource();
        String cause = source.getDamageType().getKey().getKey();
        send(payload.build(event.getPlayer(), cause, source).toString());
    }

    private void send(String json) {
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .whenComplete((response, error) -> {
                    if (error != null) {
                        getLogger().warning("Failed to send death event: " + error.getMessage());
                    } else if (response.statusCode() >= 400) {
                        getLogger().warning("Death event endpoint returned HTTP " + response.statusCode());
                    }
                });
    }
}
