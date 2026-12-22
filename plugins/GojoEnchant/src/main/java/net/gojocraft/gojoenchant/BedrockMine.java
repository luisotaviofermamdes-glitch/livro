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
        plugin.getCommand("testardropmina").setExecutor((sender, cmd, label, args) -> {
            if (!(sender instanceof org.bukkit.command.ConsoleCommandSender) || args.length != 1) return false;
            World map = Bukkit.getWorld(args[0]);
            if (map == null) return false;
            for (String id : java.util.List.of("mina", "mina1", "mina2")) {
                try { sender.sendMessage("[TesteDrop] " + id + " " + probe(map, id)); }
                catch (Exception | LinkageError ex) { sender.sendMessage("[TesteDrop] " + id + " erro " + ex); }
            }
            return true;
        });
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
            var manager = manager(loader, block.getWorld());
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
        breakAndDrop(block, attempt.isDropItems(), false);
        p.damageItemStack(EquipmentSlot.HAND, 1);
    }

    private org.bukkit.entity.Item breakAndDrop(Block block, boolean drop, boolean testing) {
        if (block.getType() != Material.BEDROCK) return null;
        if (!testing) block.getWorld().spawnParticle(Particle.BLOCK, block.getLocation().add(.5, .5, .5), 14, .3, .3, .3, block.getBlockData());
        block.setType(Material.AIR, !testing);
        if (!drop || !block.getType().isAir()) return null;
        return block.getWorld().dropItem(block.getLocation().add(.5, .5, .5), new ItemStack(Material.BEDROCK, 1));
    }

    private Object manager(ClassLoader loader, World map) throws ReflectiveOperationException {
            var api = loader.loadClass("com.sk89q.worldguard.WorldGuard");
            var platform = api.getMethod("getPlatform").invoke(api.getMethod("getInstance").invoke(null));
            var container = api.getMethod("getPlatform").getReturnType().getMethod("getRegionContainer").invoke(platform);
            var adapter = loader.loadClass("com.sk89q.worldedit.bukkit.BukkitAdapter");
            var world = adapter.getMethod("adapt", World.class).invoke(null, map);
            return container.getClass().getMethod("get", loader.loadClass("com.sk89q.worldedit.world.World")).invoke(container, world);
    }

    // Synchronous console test. Only use empty space, never remove an existing block.
    private String probe(World map, String id) throws ReflectiveOperationException {
        var wg = Bukkit.getPluginManager().getPlugin("WorldGuard");
        if (wg == null || !wg.isEnabled()) return "WorldGuard inativo";
        var loader = wg.getClass().getClassLoader();
        var mgr = manager(loader, map);
        if (mgr == null) return "sem regiões";
        var region = mgr.getClass().getMethod("getRegion", String.class).invoke(mgr, id);
        if (region == null) return "região ausente";
        var vector = loader.loadClass("com.sk89q.worldedit.math.BlockVector3");
        var min = region.getClass().getMethod("getMinimumPoint").invoke(region);
        var max = region.getClass().getMethod("getMaximumPoint").invoke(region);
        var at = vector.getMethod("at", int.class, int.class, int.class);
        var contains = region.getClass().getMethod("contains", vector);
        int x = ((int)vector.getMethod("x").invoke(min) + (int)vector.getMethod("x").invoke(max)) / 2;
        int z = ((int)vector.getMethod("z").invoke(min) + (int)vector.getMethod("z").invoke(max)) / 2;
        int top = Math.min(map.getMaxHeight()-2, (int)vector.getMethod("y").invoke(max));
        int bottom = Math.max(map.getMinHeight()+1, (int)vector.getMethod("y").invoke(min));
        for (int offset : new int[]{0, 3, -3, 6, -6, 9, -9, 12, -12}) {
            int px = x + offset;
            if (!map.isChunkGenerated(px >> 4, z >> 4)) continue;
            for (int y = top; y >= bottom; y--) {
                if (!(boolean) contains.invoke(region, at.invoke(null, px, y, z))) continue;
                Block block = map.getBlockAt(px,y,z);
                if (block.getType() != Material.AIR) continue;
                boolean empty = true;
                for (var face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN,
                    org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST})
                    if (block.getRelative(face).getType() != Material.AIR) empty = false;
                if (!empty || !map.getNearbyEntities(block.getLocation(), 2, 2, 2).isEmpty()) continue;
                org.bukkit.entity.Item item = null;
                try {
                    block.setType(Material.BEDROCK, false);
                    item = breakAndDrop(block, true, true);
                    boolean ok = item != null && item.isValid() && item.getItemStack().getType() == Material.BEDROCK
                        && item.getItemStack().getAmount() == 1 && block.getType() == Material.AIR;
                    return (ok ? "OK 1 BEDROCK" : "falhou") + " em " + px + "," + y + "," + z;
                } finally {
                    if (item != null) item.remove();
                    if (block.getType() == Material.BEDROCK) block.setType(Material.AIR, false);
                }
            }
        }
        return "sem espaço vazio seguro";
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void noPlacement(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() != Material.BEDROCK && event.getItemInHand().getType() != Material.BEDROCK) return;
        event.setCancelled(true);
        event.getPlayer().sendMessage("Bedrock só para venda. Use /sellgui.");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void noDispense(BlockDispenseEvent event) {
        if (event.getItem().getType() == Material.BEDROCK) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void noFrame(org.bukkit.event.player.PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof org.bukkit.entity.ItemFrame
            && event.getPlayer().getInventory().getItem(event.getHand()).getType() == Material.BEDROCK) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void noCraft(org.bukkit.event.inventory.PrepareItemCraftEvent event) {
        for (var item : event.getInventory().getMatrix())
            if (item != null && item.getType() == Material.BEDROCK) event.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void sellShortcut(org.bukkit.event.player.PlayerCommandPreprocessEvent event) {
        if (event.getMessage().trim().equalsIgnoreCase("/sell") && Bukkit.getPluginManager().isPluginEnabled("EconomyShopGUI"))
            event.setMessage("/sellgui");
    }
}
