package net.gojocraft.gojoenchant;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public final class GojoEnchant extends JavaPlugin implements Listener {
    private int maxLevel;
    private int tableLevel;
    private boolean allowIncompatible;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        maxLevel = Math.max(1, getConfig().getInt("max-level", 1000));
        tableLevel = Math.max(1, Math.min(maxLevel, getConfig().getInt("enchanting-table-level", 1000)));
        allowIncompatible = getConfig().getBoolean("allow-incompatible", true);
        getServer().getPluginManager().registerEvents(this, this);
        getCommand("gojoenchant").setExecutor((sender, command, label, args) -> {
            if (!sender.hasPermission("gojoenchant.admin")) {
                sender.sendMessage(ChatColor.RED + "Não tens permissão.");
                return true;
            }
            if (!(sender instanceof org.bukkit.entity.Player player)) {
                sender.sendMessage("Este comando tem de ser usado por um jogador.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(ChatColor.YELLOW + "Usa: /gojoenchant <all|list|encantamento> [nivel]");
                return true;
            }
            if (args[0].equalsIgnoreCase("list")) {
                List<String> keys = new ArrayList<>();
                for (Enchantment enchantment : Registry.ENCHANTMENT) keys.add(enchantment.getKey().toString());
                keys.sort(String.CASE_INSENSITIVE_ORDER);
                sender.sendMessage(ChatColor.GOLD + "Encantamentos vanilla (" + keys.size() + "): " + String.join(", ", keys));
                return true;
            }
            ItemStack item = player.getInventory().getItemInMainHand();
            if (item.getType() == Material.AIR) {
                sender.sendMessage(ChatColor.RED + "Segura um item ou livro encantado na mão.");
                return true;
            }
            int level = maxLevel;
            if (args.length >= 2) {
                try { level = Math.max(1, Math.min(maxLevel, Integer.parseInt(args[1]))); }
                catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Nível inválido."); return true; }
            }
            if (args[0].equalsIgnoreCase("all")) {
                int applied = 0;
                for (Enchantment enchantment : Registry.ENCHANTMENT) {
                    if (addEnchant(item, enchantment, level)) applied++;
                }
                player.getInventory().setItemInMainHand(item);
                sender.sendMessage(ChatColor.GREEN + "Aplicados " + applied + " encantamentos vanilla no nível " + level + ".");
                return true;
            }
            NamespacedKey key = NamespacedKey.fromString(args[0].toLowerCase(Locale.ROOT));
            Enchantment enchantment = key == null ? null : Registry.ENCHANTMENT.get(key);
            if (enchantment == null) {
                sender.sendMessage(ChatColor.RED + "Encantamento não encontrado. Usa /gojoenchant list.");
                return true;
            }
            if (addEnchant(item, enchantment, level)) {
                player.getInventory().setItemInMainHand(item);
                sender.sendMessage(ChatColor.GREEN + "Aplicado " + key + " nível " + level + ".");
            } else sender.sendMessage(ChatColor.RED + "Não foi possível aplicar este encantamento ao item.");
            return true;
        });
        getCommand("gojoenchant").setTabCompleter((sender, command, alias, args) -> {
            if (!sender.hasPermission("gojoenchant.admin")) return List.of();
            if (args.length == 1) {
                List<String> options = new ArrayList<>(List.of("all", "list"));
                for (Enchantment enchantment : Registry.ENCHANTMENT) options.add(enchantment.getKey().toString());
                String prefix = args[0].toLowerCase(Locale.ROOT);
                options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(prefix));
                options.sort(String.CASE_INSENSITIVE_ORDER);
                return options;
            }
            if (args.length == 2 && !args[0].equalsIgnoreCase("list")) {
                return List.of("1", "5", "10", "100", "255", "1000");
            }
            return List.of();
        });
        getLogger().info("GojoEnchant ativado; nível máximo: " + maxLevel);
    }

    private boolean addEnchant(ItemStack item, Enchantment enchantment, int level) {
        if (item.getItemMeta() instanceof EnchantmentStorageMeta book) {
            book.addStoredEnchant(enchantment, level, true);
            item.setItemMeta(book);
            return true;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        meta.addEnchant(enchantment, level, true);
        item.setItemMeta(meta);
        return true;
    }

    @EventHandler
    public void onEnchant(EnchantItemEvent event) {
        if (event.getEnchantsToAdd().isEmpty()) return;
        event.getEnchantsToAdd().replaceAll((enchantment, level) -> tableLevel);
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!allowIncompatible) return;
        ItemStack first = event.getInventory().getFirstItem();
        ItemStack second = event.getInventory().getSecondItem();
        ItemStack result = event.getResult();
        if (first == null || second == null || result == null) return;
        ItemStack combined = result.clone();
        Map<Enchantment, Integer> enchants = getEnchantments(first);
        getEnchantments(second).forEach((enchantment, level) -> enchants.merge(enchantment, level,
            (a, b) -> a.equals(b) ? Math.min(maxLevel, Math.max(a, b) + 1) : Math.max(a, b)));
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            addEnchant(combined, entry.getKey(), Math.min(maxLevel, entry.getValue()));
        }
        event.setResult(combined);
    }

    private Map<Enchantment, Integer> getEnchantments(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || item.getItemMeta() == null) return Map.of();
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta book) return book.getStoredEnchants();
        return meta.getEnchants();
    }
}
