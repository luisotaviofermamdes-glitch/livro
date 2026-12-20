package net.gojocraft.gojoenchant;

import java.nio.file.Files;
import java.security.MessageDigest;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

final class ArcaneResources implements Listener {
    private final GojoEnchant plugin;
    private byte[] hash;

    ArcaneResources(GojoEnchant plugin) { this.plugin = plugin; }

    void register() {
        try {
            plugin.saveResource("GojoEnchant-Resources.zip", true);
            hash = MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(
                plugin.getDataFolder().toPath().resolve("GojoEnchant-Resources.zip")));
            Bukkit.getPluginManager().registerEvents(this, plugin);
        } catch (Exception ex) {
            plugin.getLogger().warning("Não foi possível extrair o pacote de recursos: " + ex.getMessage());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        String url = plugin.getConfig().getString("resource-pack.url", "").trim();
        if (url.isEmpty() || hash == null) return;
        if (!url.startsWith("https://")) {
            plugin.getLogger().warning("resource-pack.url deve ser um URL HTTPS direto.");
            return;
        }
        event.getPlayer().setResourcePack(url, hash);
    }
}
