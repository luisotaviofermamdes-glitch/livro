package net.gojocraft.gojoenchant;

import java.util.ArrayList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

final class BedrockMine implements Listener {
    private final GojoEnchant plugin;
    private final NamespacedKey key;
    private boolean warned;

    BedrockMine(GojoEnchant plugin) {
        this.plugin = plugin;
        key = new NamespacedKey(plugin, "quebra_bedrock");
        Bukkit.getPluginManager().registerEvents(this, plugin);
        plugin.getCommand("quebrabedrock").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player p) apply(p, 0, -1);
            else sender.sendMessage("Segure uma picareta dentro do jogo.");
            return true;
        });
    }

    private boolean marked(ItemStack tool) {
        return tool.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    void apply(Player p, int cost, int bookSlot) {
        var inv = p.getInventory();
        var tool = inv.getItemInMainHand();
        if (!Tag.ITEMS_PICKAXES.isTagged(tool.getType())) {
            p.sendMessage("Segure uma picareta na mão principal.");
            return;
        }
        if (marked(tool)) {
            p.sendMessage("Sua picareta já tem Quebra-Bedrock I.");
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            p.sendMessage("Quebra-Bedrock precisa do WorldGuard ativo.");
            return;
        }
        if (bookSlot >= 0 && p.getGameMode() != GameMode.CREATIVE && p.getLevel() < cost) {
            p.sendMessage("Você precisa de " + cost + " níveis de XP.");
            return;
        }
        var meta = tool.getItemMeta();
        var lore = meta.lore();
        var lines = lore == null ? new ArrayList<Component>() : new ArrayList<>(lore);
        lines.add(Component.text("Quebra-Bedrock I • Apenas nas minas", NamedTextColor.LIGHT_PURPLE));
        meta.lore(lines);
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        if (!tool.setItemMeta(meta)) return;
        inv.setItemInMainHand(tool);
        if (bookSlot >= 0) {
            var book = inv.getItem(bookSlot);
            if (book.getAmount() == 1) inv.setItem(bookSlot, null);
            else book.setAmount(book.getAmount() - 1);
            if (p.getGameMode() != GameMode.CREATIVE) p.giveExpLevels(-cost);
        }
        p.sendMessage("Quebra-Bedrock I aplicado. Use o clique esquerdo na mina.");
    }

    // Optional WorldGuard 7 integration. Check actual region geometry, including height.
    private boolean inside(Player player, Block block) {
        var wg = Bukkit.getPluginManager().getPlugin("WorldGuard");
        if (wg == null || !wg.isEnabled() || player.getWorld() != block.getWorld()) return false;
        try {
            var loader = wg.getClass().getClassLoader();
            var api = loader.loadClass("com.sk89q.worldguard.WorldGuard");
            var platform = api.getMethod("getPlatform").invoke(api.getMethod("getInstance").invoke(null));
            var container = api.getMethod("getPlatform").getReturnType().getMethod("getRegionContainer").invoke(platform);
            var adapter = loader.loadClass("com.sk89q.worldedit.bukkit.BukkitAdapter");
            var world = adapter.getMethod("adapt", World.class).invoke(null, block.getWorld());
            var manager = container.getClass().getMethod("get", loader.loadClass("com.sk89q.worldedit.world.World")).invoke(container, world);
            if (manager == null) return false;
            var vector = loader.loadClass("com.sk89q.worldedit.math.BlockVector3");
            var at = vector.getMethod("at", int.class, int.class, int.class);
            Location pos = player.getLocation();
            var target = at.invoke(null, block.getX(), block.getY(), block.getZ());
            var feet = at.invoke(null, pos.getBlockX(), pos.getBlockY(), pos.getBlockZ());
            var get = manager.getClass().getMethod("getRegion", String.class);
            var normal = plugin.getConfig().getString("bedrock.region", "mina");
            for (String id : java.util.List.of("mina1", "mina2", normal)) {
                if (id.isBlank() || id.equalsIgnoreCase("__global__")) continue;
                var region = get.invoke(manager, id);
                if (region == null) continue;
                var contains = region.getClass().getMethod("contains", vector);
                if (!(boolean) contains.invoke(region, target)) continue;
                if (!(boolean) contains.invoke(region, feet)) return false;
                if (id.equals("mina1") || id.equals("mina2")) {
                    var local = wg.getClass().getMethod("wrapPlayer", Player.class).invoke(wg, player);
                    return player.isOp() || player.hasPermission(id.equals("mina1") ? "group.vipesmeralda" : "group.vipnetherite")
                        || (boolean) region.getClass().getMethod("isMember", loader.loadClass("com.sk89q.worldguard.LocalPlayer")).invoke(region, local);
                }
                return true;
            }
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
            if (!warned) plugin.getLogger().warning("Quebra-Bedrock bloqueado. Verifique o WorldGuard: " + ex);
            warned = true;
            return false;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mine(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.useInteractedBlock() == Event.Result.DENY) return;
        var block = event.getClickedBlock();
        var p = event.getPlayer();
        if (block == null || block.getType() != Material.BEDROCK || p.getGameMode() != GameMode.SURVIVAL) return;
        var tool = p.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_PICKAXES.isTagged(tool.getType()) || !marked(tool) || !inside(p, block)) return;
        event.setCancelled(true);
        // Give WorldGuard and other protection plugins a veto before changing the block.
        var attempt = new BlockBreakEvent(block, p);
        attempt.setDropItems(true);
        attempt.setExpToDrop(0);
        Bukkit.getPluginManager().callEvent(attempt);
        if (attempt.isCancelled() || block.getType() != Material.BEDROCK || !inside(p, block)) return;
        block.getWorld().spawnParticle(Particle.BLOCK, block.getLocation().add(.5, .5, .5), 14, .3, .3, .3, block.getBlockData());
        block.setType(Material.AIR);
        if (attempt.isDropItems() && block.getType().isAir()) {
            block.getWorld().dropItem(block.getLocation().add(.5, .5, .5), new ItemStack(Material.BEDROCK, 1));
        }
        p.damageItemStack(EquipmentSlot.HAND, 1);
    }
}
