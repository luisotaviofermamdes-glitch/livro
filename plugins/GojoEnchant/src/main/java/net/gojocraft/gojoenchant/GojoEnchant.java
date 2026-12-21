package net.gojocraft.gojoenchant;

import java.util.ArrayList;
import java.util.HashMap;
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
    private boolean applyToBooks;
    private int anvilCost;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        getServer().getPluginManager().registerEvents(this, this);
        MagicTable magicTable = new MagicTable(this, () -> tableLevel);
        magicTable.register();
        new ArcaneResources(this).register();
        getCommand("gojoenchant").setExecutor((sender, command, label, args) -> {
            if (!sender.hasPermission("gojoenchant.admin")) {
                sender.sendMessage(ChatColor.RED + "Não tens permissão.");
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(ChatColor.YELLOW + "Usa: /gojoenchant <all|list|reload|mesa|encantamento> [nivel]");
                return true;
            }
            if (args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                loadSettings();
                sender.sendMessage(ChatColor.GREEN + "Configuração recarregada. Nível máximo efetivo: " + maxLevel);
                return true;
            }
            if (args[0].equalsIgnoreCase("list")) {
                List<String> keys = new ArrayList<>();
                for (Enchantment enchantment : vanillaEnchantments()) keys.add(enchantment.getKey().toString());
                keys.sort(String.CASE_INSENSITIVE_ORDER);
                sender.sendMessage(ChatColor.GOLD + "Encantamentos vanilla (" + keys.size() + "): " + String.join(", ", keys));
                return true;
            }
            if (!(sender instanceof org.bukkit.entity.Player player)) {
                sender.sendMessage("Este comando precisa de um jogador com item na mão.");
                return true;
            }
            if (args[0].equalsIgnoreCase("mesa")) {
                magicTable.unlockRecipes(player);
                if (player.getInventory().addItem(magicTable.tableItem()).isEmpty()) {
                    player.sendMessage(ChatColor.GREEN + "Você recebeu uma Mesa Arcana.");
                } else {
                    player.sendMessage(ChatColor.RED + "Libere um espaço no inventário e tente novamente.");
                }
                return true;
            }
            ItemStack item = player.getInventory().getItemInMainHand().clone();
            if (item.getType() == Material.AIR) {
                sender.sendMessage(ChatColor.RED + "Segura um item ou livro encantado na mão.");
                return true;
            }
            if (isBook(item) && !applyToBooks) {
                sender.sendMessage(ChatColor.RED + "Encantamento de livros desativado na configuração.");
                return true;
            }
            if (item.getType() == Material.BOOK) {
                if (item.getAmount() != 1) {
                    sender.sendMessage(ChatColor.RED + "Segure apenas um livro para encantá-lo.");
                    return true;
                }
                item = new ItemStack(Material.ENCHANTED_BOOK);
            }
            int level = maxLevel;
            if (args.length >= 2) {
                try {
                    int requested = Integer.parseInt(args[1]);
                    if (requested < 1) throw new NumberFormatException();
                    level = EnchantLevels.clamp(requested, maxLevel);
                    if (level != requested) sender.sendMessage(ChatColor.YELLOW + "Nível limitado a " + level + " pelo máximo configurado/vanilla.");
                }
                catch (NumberFormatException ex) { sender.sendMessage(ChatColor.RED + "Nível inválido."); return true; }
            }
            if (args[0].equalsIgnoreCase("all")) {
                int applied = 0;
                for (Enchantment enchantment : vanillaEnchantments()) {
                    if (addEnchant(item, enchantment, level)) applied++;
                }
                player.getInventory().setItemInMainHand(item);
                sender.sendMessage(ChatColor.GREEN + "Aplicados " + applied + " encantamentos vanilla no nível " + level + ".");
                return true;
            }
            NamespacedKey key = NamespacedKey.fromString(args[0].toLowerCase(Locale.ROOT));
            Enchantment enchantment = key == null ? null : Registry.ENCHANTMENT.get(key);
            if (enchantment == null || !key.getNamespace().equals(NamespacedKey.MINECRAFT)) {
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
                List<String> options = new ArrayList<>(List.of("all", "list", "reload", "mesa"));
                for (Enchantment enchantment : vanillaEnchantments()) options.add(enchantment.getKey().toString());
                String prefix = args[0].toLowerCase(Locale.ROOT);
                options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(prefix));
                options.sort(String.CASE_INSENSITIVE_ORDER);
                return options;
            }
            if (args.length == 2 && !args[0].equalsIgnoreCase("mesa") && !args[0].equalsIgnoreCase("list") && !args[0].equalsIgnoreCase("reload")) {
                return java.util.stream.IntStream.of(1, 5, 10, 100, maxLevel).distinct()
                    .filter(n -> n <= maxLevel).mapToObj(Integer::toString)
                    .filter(n -> n.startsWith(args[1])).toList();
            }
            return List.of();
        });
        getLogger().info("GojoEnchant ativado; nível máximo: " + maxLevel);
    }

    private void loadSettings() {
        int requested = getConfig().getInt("max-level", 1000);
        maxLevel = EnchantLevels.clamp(requested, EnchantLevels.VANILLA_MAX);
        tableLevel = EnchantLevels.clamp(getConfig().getInt("enchanting-table-level", 1000), maxLevel);
        allowIncompatible = getConfig().getBoolean("allow-incompatible", true);
        applyToBooks = getConfig().getBoolean("apply-to-enchanted-books", true);
        anvilCost = Math.max(1, Math.min(39, getConfig().getInt("custom-anvil-cost", 5)));
        if (requested > maxLevel) getLogger().warning("O limite real vanilla é 255; usando " + maxLevel + " em vez de " + requested + ".");
    }

    private List<Enchantment> vanillaEnchantments() {
        List<Enchantment> result = new ArrayList<>();
        for (Enchantment enchantment : Registry.ENCHANTMENT) {
            if (enchantment.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)) result.add(enchantment);
        }
        return result;
    }

    private boolean isBook(ItemStack item) {
        return item.getType() == Material.BOOK || item.getType() == Material.ENCHANTED_BOOK;
    }

    private boolean addEnchant(ItemStack item, Enchantment enchantment, int level) {
        if (isBook(item) && !applyToBooks) return false;
        level = EnchantLevels.clamp(level, maxLevel);
        if (item.getItemMeta() instanceof EnchantmentStorageMeta book) {
            book.addStoredEnchant(enchantment, level, true);
            return item.setItemMeta(book);
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        meta.addEnchant(enchantment, level, true);
        return item.setItemMeta(meta);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (event.getEnchantsToAdd().isEmpty() || (isBook(event.getItem()) && !applyToBooks)) return;
        event.getEnchantsToAdd().replaceAll((enchantment, level) ->
            enchantment.getKey().getNamespace().equals(NamespacedKey.MINECRAFT) ? tableLevel : level);
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!allowIncompatible) return;
        ItemStack first = event.getInventory().getFirstItem();
        ItemStack second = event.getInventory().getSecondItem();
        ItemStack result = event.getResult();
        if (first == null || second == null || first.getType().isAir() || second.getType().isAir()) return;
        if (isBook(first) && !applyToBooks) return;
        boolean secondIsBook = second.getType() == Material.ENCHANTED_BOOK;
        if (!secondIsBook && first.getType() != second.getType()) return;

        Map<Enchantment, Integer> enchants = new HashMap<>(getEnchantments(first));
        boolean changed = false;
        for (var entry : getEnchantments(second).entrySet()) {
            Enchantment enchantment = entry.getKey();
            if (!enchantment.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)) continue;
            // Conflicts between two enchantments are allowed, but not unrelated item types.
            if (first.getType() != Material.ENCHANTED_BOOK && !enchants.containsKey(enchantment)
                    && !enchantment.canEnchantItem(first)) continue;
            int previous = enchants.getOrDefault(enchantment, 0);
            int next = EnchantLevels.merge(previous, entry.getValue(), maxLevel);
            if (next != previous) {
                enchants.put(enchantment, next);
                changed = true;
            }
        }
        if (!changed) return;
        boolean customResult = result == null || result.getType().isAir();
        // Only create a missing result for a one-item + one-book recipe.
        // Leave vanilla repairs, material costs, and stacked inputs alone.
        if (customResult && (!secondIsBook || first.getAmount() != 1 || second.getAmount() != 1
                || first.getType() == Material.BOOK)) return;
        ItemStack combined = customResult ? first.clone() : result.clone();
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().getKey().getNamespace().equals(NamespacedKey.MINECRAFT)) {
                addEnchant(combined, entry.getKey(), entry.getValue());
            }
        }
        if (customResult) {
            event.getView().setRepairItemCountCost(1);
            event.getView().setRepairCost(anvilCost);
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
