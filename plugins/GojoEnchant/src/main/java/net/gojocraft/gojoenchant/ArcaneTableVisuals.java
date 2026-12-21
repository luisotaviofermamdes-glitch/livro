package net.gojocraft.gojoenchant;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Persistent 3D displays, with an animated tome anchored to the placed table. */
final class ArcaneTableVisuals implements Listener {
    private static final byte BODY = 1;
    private static final byte TOME = 2;
    private static final int FRAME_TICKS = 4;
    private final GojoEnchant plugin;
    private final NamespacedKey tableKey;
    private final NamespacedKey tomeModel;
    private final NamespacedKey visualKey;
    private final Map<UUID, ItemDisplay> animated = new HashMap<>();
    private int frame;

    ArcaneTableVisuals(GojoEnchant plugin, NamespacedKey tableKey) {
        this.plugin = plugin;
        this.tableKey = tableKey;
        tomeModel = new NamespacedKey(plugin, "arcane_tome");
        visualKey = new NamespacedKey(plugin, "arcane_table_visual");
    }

    void register() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (var world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) reconcileLater(chunk);
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::animate, FRAME_TICKS, FRAME_TICKS);
    }

    boolean isTable(Block block) {
        return block != null && (block.getType() == Material.CHISELED_BOOKSHELF
            || block.getType() == Material.ENCHANTING_TABLE)
            && block.getState() instanceof TileState tile
            && tile.getPersistentDataContainer().has(tableKey, PersistentDataType.BYTE);
    }

    private Location center(Block block) {
        return block.getLocation().add(.5, .5, .5);
    }

    private byte kind(ItemDisplay display) {
        return display.getPersistentDataContainer().getOrDefault(visualKey, PersistentDataType.BYTE, (byte) 0);
    }

    private ItemStack model(Material material, NamespacedKey model) {
        ItemStack item = new ItemStack(material);
        var meta = item.getItemMeta();
        meta.setItemModel(model);
        item.setItemMeta(meta);
        return item;
    }

    private ItemDisplay spawn(Block block, byte type) {
        return block.getWorld().spawn(center(block), ItemDisplay.class, display -> {
            display.setPersistent(true);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setItemStack(type == BODY ? model(Material.CHISELED_BOOKSHELF, tableKey)
                : model(Material.BOOK, tomeModel));
            display.getPersistentDataContainer().set(visualKey, PersistentDataType.BYTE, type);
            display.setViewRange(1.0f);
            if (type == TOME) {
                display.setInterpolationDuration(FRAME_TICKS);
                display.setInterpolationDelay(0);
                setPose(display);
            }
        });
    }

    void ensure(Block block) {
        if (!isTable(block)) return;
        // The bookshelf carrier has no native animated book. Migrate only marked legacy tables.
        // Ordinary enchanting tables are never modified.
        if (block.getType() == Material.ENCHANTING_TABLE) {
            block.setType(Material.CHISELED_BOOKSHELF, false);
            if (!(block.getState() instanceof TileState tile)) return;
            tile.getPersistentDataContainer().set(tableKey, PersistentDataType.BYTE, (byte) 1);
            tile.update(true, false);
        }
        ItemDisplay body = null;
        ItemDisplay tome = null;
        for (var entity : block.getWorld().getNearbyEntities(center(block), .25, .25, .25)) {
            if (!(entity instanceof ItemDisplay display)) continue;
            byte marker = kind(display);
            if (marker == BODY && body == null) body = display;
            else if (marker == TOME && tome == null) tome = display;
            else if (marker == BODY || marker == TOME) {
                animated.remove(display.getUniqueId());
                display.remove();
            }
        }
        if (body == null) body = spawn(block, BODY);
        if (tome == null) tome = spawn(block, TOME);
        // Both displays sample light inside the opaque bookshelf, even above it.
        var light = new org.bukkit.entity.Display.Brightness(15, 15);
        body.setBrightness(light);
        tome.setBrightness(light);
        animated.put(tome.getUniqueId(), tome);
    }

    void remove(Block block) {
        for (var entity : block.getWorld().getNearbyEntities(center(block), .25, .25, .25)) {
            if (entity instanceof ItemDisplay display && kind(display) != 0) {
                animated.remove(display.getUniqueId());
                display.remove();
            }
        }
    }

    private void setPose(ItemDisplay display) {
        double spin = 2 * Math.PI * frame / 120.0;
        double bob = Math.sin(2 * Math.PI * frame / 60.0);
        display.setTransformation(new Transformation(
            new Vector3f(0, 0.96f + (float) bob * .09f, 0),
            new Quaternionf().rotationY((float) spin).rotateX(.10f),
            new Vector3f(.83f, .83f, .83f),
            new Quaternionf()));
        display.setInterpolationDelay(0);
    }

    private void animate() {
        frame = (frame + FRAME_TICKS) % 120;
        var iterator = animated.values().iterator();
        while (iterator.hasNext()) {
            ItemDisplay display = iterator.next();
            if (!display.isValid()) {
                iterator.remove();
                continue;
            }
            if (!isTable(display.getLocation().getBlock())) {
                display.remove();
                iterator.remove();
                continue;
            }
            setPose(display);
        }
    }

    private void reconcileLater(Chunk chunk) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!chunk.isLoaded()) return;
            for (var state : chunk.getTileEntities()) {
                if (isTable(state.getBlock())) ensure(state.getBlock());
            }
        }, 2L);
    }

    @EventHandler public void onChunkLoad(ChunkLoadEvent event) {
        reconcileLater(event.getChunk());
    }

    @EventHandler public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (var entity : event.getEntities()) {
            if (!(entity instanceof ItemDisplay display) || kind(display) == 0) continue;
            if (!isTable(display.getLocation().getBlock())) display.remove();
            else if (kind(display) == TOME) animated.put(display.getUniqueId(), display);
        }
        reconcileLater(event.getChunk());
    }

    @EventHandler public void onEntitiesUnload(EntitiesUnloadEvent event) {
        for (var entity : event.getEntities()) animated.remove(entity.getUniqueId());
    }
}
