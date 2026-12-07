package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.*;

import java.util.List;

public final class ScoreboardManager {

    private final SMPCorePlugin plugin;
    private BukkitTask task;

    public ScoreboardManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        startTask();
    }

    private void startTask() {
        long interval = Math.max(10L, plugin.getConfig().getLong("scoreboard.update-interval-ticks", 20L));
        task = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updatePlayer(player);
                    updateTablist(player);
                }
            }
        }.runTaskTimer(plugin, 20L, interval);
    }

    public void shutdown() {
        if (task != null) task.cancel();
    }

    public void updatePlayer(Player player) {
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true)) return;
        if (!plugin.getSettingsManager().get(player.getUniqueId()).showScoreboard) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            return;
        }

        Scoreboard board = player.getScoreboard();
        if (board.equals(Bukkit.getScoreboardManager().getMainScoreboard())) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(board);
        }

        Objective obj = board.getObjective("smp_board");
        if (obj == null) {
            String title = plugin.getConfig().getString("scoreboard.title", ColorUtil.DEV_SIGNATURE);
            obj = board.registerNewObjective("smp_board", Criteria.DUMMY, ColorUtil.component(title));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        } else {
            obj.displayName(ColorUtil.component(plugin.getConfig().getString("scoreboard.title", ColorUtil.DEV_SIGNATURE)));
        }

        // Hide the red sidebar numbers using Paper API NumberFormat.blank()
        obj.numberFormat(NumberFormat.blank());

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        String balance = NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(player.getUniqueId()));
        int ping = player.getPing();
        int online = Bukkit.getOnlinePlayers().size();
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        String teamName = team != null ? team.getName() : "None";
        String homes = plugin.getHomeManager().getHomesCount(player.getUniqueId()) + "/" + rank.getHomesLimit();
        String ramText = getRamString();

        // English-only sidebar lines to prevent Arabic RTL rendering issues
        String[] lines = new String[]{
                "&8&m----------------",
                "&bPlayer: &f" + player.getName(),
                "&bRank: " + ColorUtil.strip(rank.getDisplayName()),
                "&bBalance: &a" + balance,
                "&bTeam: &f" + teamName,
                "&bHomes: &f" + homes,
                "&bPing: &e" + ping + "ms",
                "&bOnline: &f" + online,
                "&bRAM: &f" + ramText,
                "&8&m---------------- "
        };

        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        int score = lines.length;
        for (int i = 0; i < lines.length; i++) {
            String teamKey = "line_" + i;
            org.bukkit.scoreboard.Team sbTeam = board.getTeam(teamKey);
            if (sbTeam == null) {
                sbTeam = board.registerNewTeam(teamKey);
            }
            String entry = "\u00A7" + Integer.toHexString(i % 16) + "\u00A7r";
            if (!sbTeam.hasEntry(entry)) {
                sbTeam.addEntry(entry);
            }
            sbTeam.prefix(ColorUtil.component(lines[i]));
            obj.getScore(entry).setScore(score--);
        }
    }

    public void updateTablist(Player player) {
        if (!plugin.getConfig().getBoolean("tablist.enabled", true)) return;

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        String teamName = team != null ? team.getName() : "None";
        int online = Bukkit.getOnlinePlayers().size();
        int ping = player.getPing();
        String ram = getRamString();

        List<String> headerLines = plugin.getConfig().getStringList("tablist.header");
        List<String> footerLines = plugin.getConfig().getStringList("tablist.footer");

        Component header = buildLines(headerLines, rank, teamName, online, ping, ram);
        Component footer = buildLines(footerLines, rank, teamName, online, ping, ram);

        player.sendPlayerListHeaderAndFooter(header, footer);
        player.playerListName(ColorUtil.component(rank.getPillPrefix() + rank.getTabColor() + player.getName()));
    }

    private String getRamString() {
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        return usedMb + "MB / " + maxMb + "MB";
    }

    private Component buildLines(List<String> rawLines, RankManager.Rank rank, String teamName, int online, int ping, String ram) {
        Component result = Component.empty();
        for (int i = 0; i < rawLines.size(); i++) {
            String line = rawLines.get(i)
                    .replace("%online%", String.valueOf(online))
                    .replace("%ping%", String.valueOf(ping))
                    .replace("%rank%", ColorUtil.strip(rank.getDisplayName()))
                    .replace("%team%", teamName)
                    .replace("%ram%", ram);
            result = result.append(ColorUtil.component(line));
            if (i < rawLines.size() - 1) {
                result = result.append(Component.newline());
            }
        }
        return result;
    }
}
