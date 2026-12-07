package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;

public final class ClearLagManager {

    private final SMPCorePlugin plugin;
    private BukkitTask task;
    private int secondsRemaining;

    public ClearLagManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        start();
    }

    public void start() {
        if (!plugin.getConfig().getBoolean("clearlag.enabled", true)) return;
        int interval = Math.max(30, plugin.getConfig().getInt("clearlag.interval-seconds", 300));
        secondsRemaining = interval;
        Set<Integer> warns = new HashSet<>(plugin.getConfig().getIntegerList("clearlag.warn-at-seconds"));

        task = new BukkitRunnable() {
            @Override
            public void run() {
                if (secondsRemaining <= 0) {
                    int cleared = clearGroundItems();
                    Bukkit.broadcast(ColorUtil.component(ColorUtil.PREFIX + "&bتم تنظيف الأرض تلقائياً وإزالة &e" + cleared + " &bغرضاً ملقى."));
                    secondsRemaining = interval;
                    return;
                }
                if (warns.contains(secondsRemaining)) {
                    Bukkit.broadcast(ColorUtil.component(ColorUtil.PREFIX + "&eسيتم تنظيف الأغراض الملقاة على الأرض خلال &c" + secondsRemaining + " &eثانية!"));
                }
                secondsRemaining--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    public int clearGroundItems() {
        int count = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item && item.customName() == null) {
                    item.remove();
                    count++;
                }
            }
        }
        return count;
    }

    public void shutdown() {
        if (task != null) task.cancel();
    }
}
