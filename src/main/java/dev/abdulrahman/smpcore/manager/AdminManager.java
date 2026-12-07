package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class AdminManager {

    private final SMPCorePlugin plugin;
    private final Set<UUID> frozenPlayers = new HashSet<>();
    private final Set<UUID> vanishedAdmins = new HashSet<>();

    public AdminManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isFrozen(UUID uuid) {
        return frozenPlayers.contains(uuid);
    }

    public boolean isVanished(UUID uuid) {
        return vanishedAdmins.contains(uuid);
    }

    public boolean toggleFreeze(Player admin, Player target) {
        UUID id = target.getUniqueId();
        if (frozenPlayers.remove(id)) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم فك تجميدك بواسطة الإدارة."));
            target.showTitle(Title.title(
                    ColorUtil.component("&a&lتم فك التجميد"),
                    ColorUtil.component("&7يمكنك التحرك الآن"),
                    Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(300))
            ));
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم فك تجميد اللاعب &b" + target.getName()));
            return false;
        } else {
            frozenPlayers.add(id);
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&c&lتم تجميدك بواسطة الإدارة! لا تغادر السيرفر."));
            target.showTitle(Title.title(
                    ColorUtil.component("&c&lتم تجميدك!"),
                    ColorUtil.component("&7انتظر تعليمات الإدارة"),
                    Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofMillis(300))
            ));
            target.playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.9f, 0.8f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&bتم تجميد اللاعب &f" + target.getName()));
            return true;
        }
    }

    public boolean toggleVanish(Player admin) {
        UUID id = admin.getUniqueId();
        if (vanishedAdmins.remove(id)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showPlayer(plugin, admin);
            }
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم إيقاف وضع الاختفاء التام (أصبحت مرئياً)."));
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.0f);
            return false;
        } else {
            vanishedAdmins.add(id);
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(admin) && !plugin.isAdminOrOwner(other)) {
                    other.hidePlayer(plugin, admin);
                }
            }
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تفعيل وضع الاختفاء التام (Vanish ON)."));
            admin.playSound(admin.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
            return true;
        }
    }

    public void handleJoinVisibility(Player joining) {
        for (UUID vanishedId : vanishedAdmins) {
            Player admin = Bukkit.getPlayer(vanishedId);
            if (admin != null && admin.isOnline() && !joining.equals(admin) && !plugin.isAdminOrOwner(joining)) {
                joining.hidePlayer(plugin, admin);
            }
        }
    }

    public void cleanupOnQuit(UUID uuid) {
        vanishedAdmins.remove(uuid);
    }
}
