package net.gojocraft.gojoenchant;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntSupplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.persistence.PersistentDataType;

final class MagicTable implements Listener {
    private static final int[] SLOTS = {
        10, 11, 12, 13, 14, 15, 16,
        19, 20, 21, 22, 23, 24, 25,
        28, 29, 30, 31, 32, 33, 34,
        37, 38, 39, 40, 41, 42, 43
    };

    private final GojoEnchant plugin;
    private final IntSupplier tableLevel;
    private final NamespacedKey tableKey;
    private final NamespacedKey bookKey;
    private final NamespacedKey shelfKey;
    private final NamespacedKey displayKey;
    private final ArcaneTableVisuals visuals;

    MagicTable(GojoEnchant plugin, IntSupplier tableLevel) {
        this.plugin = plugin;
        this.tableLevel = tableLevel;
        tableKey = new NamespacedKey(plugin, "arcane_table");
        bookKey = new NamespacedKey(plugin, "arcane_book");
        shelfKey = new NamespacedKey(plugin, "arcane_shelf");
        displayKey = new NamespacedKey(plugin, "arcane_shelf_display");
        visuals = new ArcaneTableVisuals(plugin, tableKey);
    }

    private void registerGive(String name, boolean book) {
        var cmd = java.util.Objects.requireNonNull(plugin.getCommand(name));
        cmd.setTabCompleter((sender, command, alias, args) -> List.of());
        cmd.setExecutor((sender, command, alias, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Use este comando dentro do jogo.");
                return true;
            }
            int amount = 1;
            if (args.length > 1 || (args.length == 1 && !args[0].matches("[1-9]|[1-5][0-9]|6[0-4]"))) {
                player.sendMessage("Use /" + alias + " [1-64]");
                return true;
            }
            if (args.length == 1) amount = Integer.parseInt(args[0]);
            ItemStack item = book ? bookItem() : shelfItem();
            int space = 0;
            for (ItemStack slot : player.getInventory().getStorageContents()) {
                if (slot == null || slot.getType().isAir()) space += item.getMaxStackSize();
                else if (item.isSimilar(slot)) space += item.getMaxStackSize() - slot.getAmount();
            }
            if (space < amount) {
                player.sendMessage("Abra espaço no inventário e tente novamente.");
                return true;
            }
            item.setAmount(amount);
            player.getInventory().addItem(item);
            player.sendMessage("Você recebeu " + amount + " × " + (book ? "Livro Arcano" : "Estante Arcana"));
            return true;
        });
    }

    private BedrockMine bedrock;

    void register() {
        bedrock = new BedrockMine(plugin);
        registerGive("livroarcano", true);
        registerGive("estantearcana", false);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        visuals.register();
        Bukkit.removeRecipe(tableKey);
        Bukkit.removeRecipe(bookKey);
        Bukkit.removeRecipe(shelfKey);

        ShapedRecipe table = new ShapedRecipe(tableKey, tableItem());
        table.shape("LNL", "OEO", "OOO");
        table.setIngredient('L', Material.LAPIS_LAZULI);
        table.setIngredient('N', Material.NETHERITE_INGOT);
        table.setIngredient('O', Material.OBSIDIAN);
        table.setIngredient('E', Material.ENCHANTING_TABLE);
        registerRecipe(table);

        ShapedRecipe book = new ShapedRecipe(bookKey, bookItem());
        book.shape(" L ", "PBP", " L ");
        book.setIngredient('L', Material.LAPIS_LAZULI);
        book.setIngredient('P', Material.PAPER);
        book.setIngredient('B', Material.BOOK);
        registerRecipe(book);

        ShapedRecipe shelf = new ShapedRecipe(shelfKey, shelfItem());
        shelf.shape("PPP", "BAB", "PPP");
        shelf.setIngredient('P', Material.DARK_OAK_PLANKS);
        shelf.setIngredient('B', Material.BOOK);
        shelf.setIngredient('A', Material.AMETHYST_SHARD);
        registerRecipe(shelf);
        var recipes = List.of(table, book, shelf);
        plugin.getCommand("receitasarcanas").setExecutor((sender, command, alias, args) -> {
            if (sender instanceof Player player) {
                unlockRecipes(player);
                player.openInventory(new RecipeGuide(recipes).getInventory());
            } else {
                sender.sendMessage("Abra o guia dentro do jogo.");
            }
            return true;
        });
        Bukkit.getOnlinePlayers().forEach(this::unlockRecipes);
    }

    private void registerRecipe(ShapedRecipe recipe) {
        if (!Bukkit.addRecipe(recipe)) {
            plugin.getLogger().warning("Falha ao registrar a receita " + recipe.getKey());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) unlockRecipes(player);
        });
    }

    void unlockRecipes(Player player) {
        player.discoverRecipes(List.of(tableKey, bookKey, shelfKey));
    }

    private Component label(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private ItemStack icon(Material material, Component name, Component... lore) {
        ItemStack item = new ItemStack(material);
        var meta = item.getItemMeta();
        meta.displayName(name.decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(lore));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack marked(ItemStack item, NamespacedKey key) {
        var meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    ItemStack tableItem() {
        ItemStack item = marked(icon(Material.CHISELED_BOOKSHELF,
            label("✦ Mesa Arcana ✦", NamedTextColor.LIGHT_PURPLE),
            label("Coloque e clique para abrir o grimório.", NamedTextColor.GRAY),
            label("Utiliza Livros Arcanos.", NamedTextColor.AQUA)), tableKey);
        var meta = item.getItemMeta();
        meta.setItemModel(tableKey);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack bookItem() {
        ItemStack book = marked(icon(Material.BOOK,
            label("✦ Livro Arcano", NamedTextColor.LIGHT_PURPLE),
            label("Um livro em branco imbuído de magia.", NamedTextColor.GRAY),
            label("Use-o na Mesa Arcana.", NamedTextColor.AQUA)), bookKey);
        var meta = book.getItemMeta();
        meta.setItemModel(bookKey);
        book.setItemMeta(meta);
        return book;
    }

    private ItemStack shelfItem() {
        ItemStack item = marked(icon(Material.CHISELED_BOOKSHELF,
            label("✦ Estante Arcana", NamedTextColor.LIGHT_PURPLE),
            label("Coloque a dois blocos da Mesa Arcana.", NamedTextColor.GRAY),
            label("Aumenta o nível de encantamento.", NamedTextColor.AQUA)), shelfKey);
        var meta = item.getItemMeta();
        meta.setItemModel(shelfKey);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isShelf(Block block) {
        return block != null && block.getType() == Material.CHISELED_BOOKSHELF
            && block.getState() instanceof TileState tile
            && tile.getPersistentDataContainer().has(shelfKey, PersistentDataType.BYTE);
    }

    private Location center(Block block) {
        return block.getLocation().add(.5, .5, .5);
    }

    private boolean isDisplay(ItemDisplay display) {
        return display.getPersistentDataContainer().has(displayKey, PersistentDataType.BYTE);
    }

    private void removeDisplay(Block block) {
        for (var entity : block.getWorld().getNearbyEntities(center(block), .49, .49, .49)) {
            if (entity instanceof ItemDisplay display && isDisplay(display)) display.remove();
        }
    }

    private void showShelf(Block block) {
        removeDisplay(block);
        float yaw = block.getBlockData() instanceof Directional directional
            ? switch (directional.getFacing()) {
                case SOUTH -> 180f;
                case EAST -> 90f;
                case WEST -> -90f;
                default -> 0f;
            } : 0f;
        block.getWorld().spawn(center(block), ItemDisplay.class, display -> {
            display.setItemStack(shelfItem());
            display.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15));
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setRotation(yaw, 0f);
            display.setPersistent(true);
            display.getPersistentDataContainer().set(displayKey, PersistentDataType.BYTE, (byte) 1);
        });
    }

    private int shelfCount(Location table) {
        Block block = table.getBlock();
        int max = Math.max(0, Math.min(32, plugin.getConfig().getInt("magic-table.max-shelves", 15)));
        if (max == 0) return 0;
        int count = 0;
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                Block shelf = block.getRelative(dx, dy, dz);
                if (!shelf.getWorld().isChunkLoaded(shelf.getX() >> 4, shelf.getZ() >> 4)) continue;
                if (!isShelf(shelf)) continue;
                if (!block.getRelative(dx / 2, dy, dz / 2).getType().isAir()) continue;
                if (++count >= max) return count;
            }
        }
        return count;
    }

    private int maxArcaneLevel(int shelves) {
        return ShelfLevels.calculate(plugin.getConfig().getInt("magic-table.base-level", 30),
            plugin.getConfig().getInt("magic-table.level-per-shelf", 15), shelves, tableLevel.getAsInt());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreakShelf(BlockBreakEvent event) {
        Block block = event.getBlock();
        boolean shelf = isShelf(block);
        if (!shelf && !isTable(block)) return;
        boolean drop = event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE;
        event.setDropItems(false);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (isShelf(block) || isTable(block)) return;
            if (shelf) removeDisplay(block);
            else visuals.remove(block);
            if (drop) block.getWorld().dropItemNaturally(center(block), shelf ? shelfItem() : tableItem());
        });
    }

    private void cleanAfterDestruction(Block block) {
        boolean shelf = isShelf(block);
        if (!shelf && !isTable(block)) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (shelf && !isShelf(block)) removeDisplay(block);
            if (!shelf && !isTable(block)) visuals.remove(block);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShelfBurn(BlockBurnEvent event) { cleanAfterDestruction(event.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplosion(EntityExplodeEvent event) { event.blockList().forEach(this::cleanAfterDestruction); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplosion(BlockExplodeEvent event) { event.blockList().forEach(this::cleanAfterDestruction); }

    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (var entity : event.getEntities()) {
            if (entity instanceof ItemDisplay display && isDisplay(display) && !isShelf(display.getLocation().getBlock())) {
                display.remove();
            }
        }
    }

    private boolean hasMark(ItemStack item, Material material, NamespacedKey key) {
        return item != null && item.getType() == material && item.hasItemMeta()
            && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    private boolean isTable(Block block) {
        return visuals.isTable(block);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        boolean shelf = hasMark(event.getItemInHand(), Material.CHISELED_BOOKSHELF, shelfKey);
        boolean table = hasMark(event.getItemInHand(), Material.ENCHANTING_TABLE, tableKey)
            || hasMark(event.getItemInHand(), Material.CHISELED_BOOKSHELF, tableKey);
        if (!shelf && !table) return;
        Block block = event.getBlockPlaced();
        if (block.getState() instanceof TileState tile) {
            tile.getPersistentDataContainer().set(shelf ? shelfKey : tableKey, PersistentDataType.BYTE, (byte) 1);
            tile.update(true, false);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (shelf && isShelf(block)) showShelf(block);
                if (table && isTable(block)) visuals.ensure(block);
            });
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!(event.getBlockState() instanceof TileState tile)
                || tile.getType() != Material.ENCHANTING_TABLE
                || !tile.getPersistentDataContainer().has(tableKey, PersistentDataType.BYTE)) return;
        for (var drop : event.getItems()) {
            if (drop.getItemStack().getType() == Material.ENCHANTING_TABLE) {
                drop.setItemStack(tableItem());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND) {
            if (isShelf(event.getClickedBlock()) || isTable(event.getClickedBlock())) event.setCancelled(true);
            return;
        }
        if (isShelf(event.getClickedBlock())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(label("✦ Estante Arcana — coloque perto da Mesa Arcana.", NamedTextColor.LIGHT_PURPLE));
            return;
        }
        if (!isTable(event.getClickedBlock())) return;
        event.setCancelled(true);
        visuals.ensure(event.getClickedBlock());
        Player player = event.getPlayer();
        if (!plugin.getConfig().getBoolean("magic-table.enabled", true)) {
            player.sendMessage(label("A Mesa Arcana está desativada.", NamedTextColor.RED));
            return;
        }
        Menu menu = new Menu(event.getClickedBlock().getLocation(), enchantments());
        render(menu);
        player.openInventory(menu.inventory);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMoveItem(InventoryMoveItemEvent event) {
        if (protectedInventory(event.getSource()) || protectedInventory(event.getDestination())) event.setCancelled(true);
    }

    private boolean protectedInventory(Inventory inventory) {
        return inventory.getHolder() instanceof TileState tile
            && (tile.getPersistentDataContainer().has(tableKey, PersistentDataType.BYTE)
                || tile.getPersistentDataContainer().has(shelfKey, PersistentDataType.BYTE));
    }

    private List<Enchantment> enchantments() {
        List<Enchantment> list = new ArrayList<>();
        for (Enchantment enchantment : Registry.ENCHANTMENT) {
            if (enchantment.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)) list.add(enchantment);
        }
        list.sort(Comparator.comparing(e -> e.getKey().getKey()));
        return list;
    }

    private int cost() {
        return Math.max(0, Math.min(100, plugin.getConfig().getInt("magic-table.xp-cost", 5)));
    }

    private int pages(Menu menu) {
        return Math.max(1, (menu.enchantments.size() + SLOTS.length - 1) / SLOTS.length);
    }

    private void render(Menu menu) {
        menu.shelves = shelfCount(menu.location);
        menu.level = maxArcaneLevel(menu.shelves);
        Inventory inv = menu.inventory;
        inv.clear();
        ItemStack dark = icon(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "));
        ItemStack violet = icon(Material.PURPLE_STAINED_GLASS_PANE, Component.text(" "));
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, i / 9 == 0 || i / 9 == 5 ? violet : dark);
        inv.setItem(4, icon(Material.AMETHYST_SHARD, label("✦ Grimório Arcano", NamedTextColor.LIGHT_PURPLE),
            label("Escolha um encantamento.", NamedTextColor.WHITE),
            label("1 Livro Arcano + " + cost() + " níveis de XP", NamedTextColor.AQUA),
            label("Estantes Arcanas ativas: " + menu.shelves, NamedTextColor.LIGHT_PURPLE),
            label("Nível do encantamento: " + menu.level, NamedTextColor.GOLD),
            label("Página " + (menu.page + 1) + "/" + pages(menu), NamedTextColor.GRAY)));
        for (int i = 0; i < SLOTS.length; i++) {
            int index = menu.page * SLOTS.length + i;
            if (index >= menu.enchantments.size()) {
                inv.setItem(SLOTS[i], null);
                continue;
            }
            Enchantment enchantment = menu.enchantments.get(index);
            var name = Component.translatable("enchantment.minecraft." + enchantment.getKey().getKey())
                .color(NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false);
            inv.setItem(SLOTS[i], icon(Material.ENCHANTED_BOOK, name,
                label("Nível " + menu.level, NamedTextColor.GOLD),
                label("Clique para encantar um Livro Arcano.", NamedTextColor.GREEN)));
        }
        if (menu.page > 0) inv.setItem(45, icon(Material.ARROW, label("Página anterior", NamedTextColor.AQUA)));
        if (menu.page + 1 < pages(menu)) inv.setItem(53, icon(Material.ARROW, label("Próxima página", NamedTextColor.AQUA)));
        inv.setItem(47, icon(Material.BEDROCK, label("Quebra-Bedrock I", NamedTextColor.LIGHT_PURPLE),
            label("Segure uma picareta e clique para aplicar.", NamedTextColor.GREEN),
            label("Minas normal e VIP • 1 bedrock", NamedTextColor.AQUA),
            label("1 Livro Arcano + " + cost() + " níveis de XP", NamedTextColor.GOLD)));
        inv.setItem(49, icon(Material.BARRIER, label("Fechar", NamedTextColor.RED)));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        var holder = event.getView().getTopInventory().getHolder();
        if (holder instanceof Menu || holder instanceof RecipeGuide) event.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof RecipeGuide guide) {
            event.setCancelled(true);
            if (event.getClick() == ClickType.LEFT) {
                int slot = event.getRawSlot();
                if (slot == 38 || slot == 40 || slot == 42) guide.render((slot - 38) / 2);
            }
            return;
        }
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClick() != ClickType.LEFT) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= menu.inventory.getSize()) return;
        if (!player.getWorld().equals(menu.location.getWorld()) || !isTable(menu.location.getBlock())
                || player.getLocation().distanceSquared(menu.location.clone().add(0.5, 0.5, 0.5)) > 36
                || !plugin.getConfig().getBoolean("magic-table.enabled", true)) {
            close(player, menu);
            return;
        }
        int currentShelves = shelfCount(menu.location);
        if (currentShelves != menu.shelves || maxArcaneLevel(currentShelves) != menu.level) {
            render(menu);
            player.sendMessage(label("O poder da mesa mudou. Escolha novamente.", NamedTextColor.YELLOW));
            return;
        }
        if (slot == 47) {
            exchange(player, null, 1);
            return;
        }
        if (slot == 49) {
            close(player, menu);
            return;
        }
        if (slot == 45 && menu.page > 0) {
            menu.page--;
            render(menu);
            return;
        }
        if (slot == 53 && menu.page + 1 < pages(menu)) {
            menu.page++;
            render(menu);
            return;
        }
        for (int i = 0; i < SLOTS.length; i++) {
            if (slot != SLOTS[i]) continue;
            int index = menu.page * SLOTS.length + i;
            if (index < menu.enchantments.size()) exchange(player, menu.enchantments.get(index), menu.level);
            return;
        }
    }

    private void close(Player player, Menu menu) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() == menu) player.closeInventory();
        });
    }

    private void exchange(Player player, Enchantment enchantment, int level) {
        int bookSlot = -1;
        ItemStack[] storage = player.getInventory().getStorageContents();
        for (int i = 0; i < storage.length; i++) {
            if (hasMark(storage[i], Material.BOOK, bookKey)) {
                bookSlot = i;
                break;
            }
        }
        if (bookSlot == -1) {
            player.sendMessage(label("Você precisa fabricar um Livro Arcano primeiro.", NamedTextColor.RED));
            return;
        }
        if (enchantment == null) {
            bedrock.apply(player, cost(), bookSlot);
            return;
        }
        int xp = cost();
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        if (!creative && player.getLevel() < xp) {
            player.sendMessage(label("Você precisa de " + xp + " níveis de XP.", NamedTextColor.RED));
            return;
        }
        // Create the reward first, then consume exactly one real book.
        ItemStack reward = new ItemStack(Material.ENCHANTED_BOOK);
        if (!(reward.getItemMeta() instanceof EnchantmentStorageMeta meta)) return;
        if (!meta.addStoredEnchant(enchantment, level, true) || !reward.setItemMeta(meta)) return;
        ItemStack book = storage[bookSlot].clone();
        if (book.getAmount() == 1) player.getInventory().setItem(bookSlot, null);
        else {
            book.setAmount(book.getAmount() - 1);
            player.getInventory().setItem(bookSlot, book);
        }
        if (!creative) player.giveExpLevels(-xp);
        for (ItemStack leftover : player.getInventory().addItem(reward).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), leftover);
        }
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1.15f);
        player.sendMessage(label("✦ Livro encantado! Nível " + level + ".", NamedTextColor.LIGHT_PURPLE));
    }

    // Render the actual registered patterns so the guide stays in sync with crafting.
    private final class RecipeGuide implements InventoryHolder {
        private final Inventory inventory;
        private final List<ShapedRecipe> recipes;

        RecipeGuide(List<ShapedRecipe> recipes) {
            this.recipes = recipes;
            inventory = Bukkit.createInventory(this, 45, label("Receitas Arcanas", NamedTextColor.DARK_PURPLE));
            render(0);
        }

        void render(int index) {
            var recipe = recipes.get(index);
            var shape = recipe.getShape();
            var items = recipe.getIngredientMap();
            inventory.clear();
            var border = icon(Material.BLACK_STAINED_GLASS_PANE, Component.empty());
            for (int i = 0; i < 45; i++) inventory.setItem(i, border);
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    char key = shape[y].charAt(x);
                    inventory.setItem(10 + 9 * y + x, key == ' ' ? null : items.get(key));
                }
            }
            inventory.setItem(23, icon(Material.CRAFTING_TABLE,
                label("Use uma bancada de trabalho", NamedTextColor.GOLD),
                label("Clique em um item abaixo para ver sua receita.", NamedTextColor.GRAY)));
            inventory.setItem(25, recipe.getResult());
            for (int i = 0; i < recipes.size(); i++) {
                inventory.setItem(38 + i * 2, recipes.get(i).getResult());
            }
            var highlight = icon(Material.MAGENTA_STAINED_GLASS_PANE, Component.empty());
            inventory.setItem(37 + index * 2, highlight);
            inventory.setItem(39 + index * 2, highlight);
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    private final class Menu implements InventoryHolder {
        private final Location location;
        private final List<Enchantment> enchantments;
        private final Inventory inventory;
        private int page;
        private int shelves;
        private int level;

        private Menu(Location location, List<Enchantment> enchantments) {
            this.location = location;
            this.enchantments = List.copyOf(enchantments);
            inventory = Bukkit.createInventory(this, 54, label("✦ MESA ARCANA • GOJO", NamedTextColor.LIGHT_PURPLE));
        }

        @Override public Inventory getInventory() {
            return inventory;
        }
    }
}
