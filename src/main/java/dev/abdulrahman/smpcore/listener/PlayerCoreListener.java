package dev.abdulrahman.smpcore.listener;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.SpawnerGui;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.SpawnerManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class PlayerCoreListener implements Listener {

    private final SMPCorePlugin plugin;

    public PlayerCoreListener(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getEconomyManager().createAccount(player.getUniqueId());
        plugin.getSettingsManager().applyNightVision(player);
        plugin.getScoreboardManager().updatePlayer(player);
        plugin.getScoreboardManager().updateTablist(player);
        plugin.getAdminManager().handleJoinVisibility(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getHomeManager().cancelPendingTeleport(player.getUniqueId());
        plugin.getAdminManager().cleanupOnQuit(player.getUniqueId());
        var session = plugin.getTradeManager().getSession(player.getUniqueId());
        if (session != null) {
            plugin.getTradeManager().cancelSession(session, "&cتم إلغاء المقايضة لانقطاع اتصال أحد اللاعبين.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrozenMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAdminManager().isFrozen(player.getUniqueId())) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to.getX() != from.getX() || to.getZ() != from.getZ() || to.getY() > from.getY()) {
            Location locked = from.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrozenCommand(PlayerCommandPreprocessEvent event) {
        if (plugin.getAdminManager().isFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت مجمد حالياً ولا يمكنك استخدام الأوامر."));
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null) {
            plugin.getBountyManager().claimBounty(victim, killer);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onTeamPvP(EntityDamageByEntityEvent event) {
        // Friendly Fire is explicitly ENABLED between team members: never cancel team PvP damage.
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (plugin.getTeamManager().isTeamChatToggled(player.getUniqueId())) {
            event.setCancelled(true);
            String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getTeamManager().sendTeamChat(player, plain));
            return;
        }

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        event.renderer((source, sourceDisplayName, message, viewer) ->
                ColorUtil.component(rank.getPillPrefix() + rank.getTabColor() + source.getName() + " &8» &f")
                        .append(message)
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawnerPlace(BlockPlaceEvent event) {
        if (plugin.getAdminManager().isFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getBlockPlaced().getType() != Material.SPAWNER) return;
        ItemStack item = event.getItemInHand();
        EntityType type = plugin.getSpawnerManager().readSpawnerType(item);
        int stack = plugin.getSpawnerManager().readSpawnerStack(item);

        Block against = event.getBlockAgainst();
        if (against.getType() == Material.SPAWNER) {
            SpawnerManager.SmartSpawnerData existing = plugin.getSpawnerManager().getSpawner(against.getLocation());
            if (existing != null && existing.getEntityType() == type) {
                event.setCancelled(true);
                plugin.getSpawnerManager().tryStackWithHand(event.getPlayer(), against, item);
                return;
            }
        }

        Block block = event.getBlockPlaced();
        if (block.getState() instanceof CreatureSpawner cs) {
            cs.setSpawnedType(type);
            cs.update();
        }
        plugin.getSpawnerManager().registerOrStack(block, type, stack);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawnerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SPAWNER) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();

        SpawnerManager.SmartSpawnerData data = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (data == null && block.getState() instanceof CreatureSpawner cs) {
            EntityType type = cs.getSpawnedType() != null ? cs.getSpawnedType() : EntityType.ZOMBIE;
            data = plugin.getSpawnerManager().registerOrStack(block, type, 1);
        }

        if (hand.getType() == Material.SPAWNER) {
            event.setCancelled(true);
            plugin.getSpawnerManager().tryStackWithHand(player, block, hand);
            return;
        }

        if (data != null) {
            event.setCancelled(true);
            new SpawnerGui(plugin).open(player, data, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawnerBreak(BlockBreakEvent event) {
        if (plugin.getAdminManager().isFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        if (block.getType() != Material.SPAWNER) return;

        SpawnerManager.SmartSpawnerData data = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (data == null) return;

        event.setDropItems(false);
        event.setExpToDrop(0);
        ItemStack drop = plugin.getSpawnerManager().breakSpawner(block);
        if (drop != null) {
            block.getWorld().dropItemNaturally(block.getLocation(), drop);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        if (event.getSpawner() == null) return;
        if (plugin.getSpawnerManager().getSpawner(event.getSpawner().getLocation()) != null) {
            event.setCancelled(true);
        }
    }
}
