package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class AdminCoreGui {

    private final SMPCorePlugin plugin;

    public AdminCoreGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player admin, int page, boolean recordHistory) {
        if (!plugin.isAdminOrOwner(admin)) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية الوصول للوحة الإدارة."));
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&cلوحة الإدارة والتفتيش"), holder);

        // Search player by name via Anvil GUI
        inv.setItem(4, new ItemBuilder(Material.ANVIL)
                .name("&b&lبحث عن لاعب بالاسم (Search Player)")
                .lore("&7اضغط لكتابة اسم اللاعب وفتح ملف التفتيش الخاص به")
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&cبحث عن لاعب",
                "",
                "اكتب اسم اللاعب المتصل",
                name -> {
                    Player target = Bukkit.getPlayerExact(name);
                    if (target == null) {
                        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب &f" + name + " &cغير متصل حالياً."));
                        openMain(admin, page, false);
                    } else {
                        openPlayerInspector(admin, target, true);
                    }
                },
                () -> openMain(admin, page, false)
        ));

        // Online player heads (slots 10..34 avoiding borders)
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        int perPage = 21;
        int totalPages = Math.max(1, (int) Math.ceil(online.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(online.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            Player target = online.get(i);
            RankManager.Rank r = plugin.getRankManager().getRank(target.getUniqueId());
            double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
            boolean frozen = plugin.getAdminManager().isFrozen(target.getUniqueId());

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name((frozen ? "&c[مجمد] " : "&b") + target.getName())
                    .lore(
                            "&7الرتبة: " + r.getPillPrefix(),
                            "&7الرصيد: &a" + NumberUtil.formatMoney(bal),
                            "&7البينغ: &e" + target.getPing() + "ms",
                            "",
                            "&eاضغط لفتح ملف التفتيش الكامل"
                    )
                    .build());
            holder.getClickHandlers().put(slot, e -> openPlayerInspector(admin, target, true));
            slot++;
        }

        // Bottom server control buttons (Row 4)
        boolean vanished = plugin.getAdminManager().isVanished(admin.getUniqueId());
        inv.setItem(38, new ItemBuilder(vanished ? Material.ENDER_EYE : Material.GRAY_DYE)
                .name(vanished ? "&a&lالاختفاء التام: مفعل (Vanish ON)" : "&7&lالاختفاء التام: معطل (Vanish OFF)")
                .lore("&7اضغط للتبديل بين الاختفاء والظهور")
                .glow(vanished)
                .build());
        holder.getClickHandlers().put(38, e -> {
            plugin.getAdminManager().toggleVanish(admin);
            openMain(admin, safePage, false);
        });

        GameMode gm = admin.getGameMode();
        inv.setItem(39, new ItemBuilder(Material.GRASS_BLOCK)
                .name("&b&lتغيير وضع اللعب (Gamemode)")
                .lore("&7الوضع الحالي: &e" + gm.name(), "&7اضغط للتبديل (Survival / Creative / Spectator)")
                .build());
        holder.getClickHandlers().put(39, e -> {
            GameMode next = switch (admin.getGameMode()) {
                case SURVIVAL -> GameMode.CREATIVE;
                case CREATIVE -> GameMode.SPECTATOR;
                default -> GameMode.SURVIVAL;
            };
            admin.setGameMode(next);
            admin.playSound(admin.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تغيير وضع اللعب إلى &e" + next.name()));
            openMain(admin, safePage, false);
        });

        inv.setItem(41, new ItemBuilder(Material.BLAZE_POWDER)
                .name("&6&lتنظيف الأرض (Force ClearLag)")
                .lore("&7اضغط لحذف جميع الأغراض الملقاة على الأرض فوراً")
                .build());
        holder.getClickHandlers().put(41, e -> {
            int cleared = plugin.getClearLagManager().clearGroundItems();
            Bukkit.broadcast(ColorUtil.component(ColorUtil.PREFIX + "&bتم تنظيف الأرض بواسطة الإدارة وإزالة &e" + cleared + " &bغرضاً."));
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
        });

        inv.setItem(42, new ItemBuilder(Material.REPEATER)
                .name("&a&lإعادة تحميل الإضافة (Reload)")
                .lore("&7إعادة قراءة config.yml و ranks.yml و shops.yml")
                .build());
        holder.getClickHandlers().put(42, e -> {
            plugin.reloadCoreConfigs();
            admin.playSound(admin.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتمت إعادة تحميل الإعدادات بنجاح!"));
        });

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> openMain(admin, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> openMain(admin, safePage + 1, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openMain(admin, safePage, false), recordHistory);
    }

    public void openPlayerInspector(Player admin, Player target, boolean recordHistory) {
        if (!target.isOnline()) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب لم يعد متصلاً."));
            openMain(admin, 0, false);
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&cملف التفتيش &7| &b" + target.getName()), holder);

        RankManager.Rank rank = plugin.getRankManager().getRank(target.getUniqueId());
        double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(target.getUniqueId());
        String teamName = team != null ? team.getName() : "لا يوجد";
        int homesCount = plugin.getHomeManager().getHomesCount(target.getUniqueId());
        Location loc = target.getLocation();
        String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "world";
        String ip = target.getAddress() != null && target.getAddress().getAddress() != null
                ? target.getAddress().getAddress().getHostAddress()
                : "N/A";
        boolean frozen = plugin.getAdminManager().isFrozen(target.getUniqueId());

        // Full Player Info Book/Head Card (slot 4)
        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&b&lبطاقة معلومات: &f" + target.getName())
                .lore(
                        "&7الرصيد: &a" + NumberUtil.formatMoney(bal),
                        "&7الرتبة: " + rank.getPillPrefix(),
                        "&7التيم: &b" + teamName,
                        "&7المنازل: &e" + homesCount + "/" + rank.getHomesLimit(),
                        "&7الإحداثيات: &f" + worldName + " (" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")",
                        "&7الصحة والجوع: &c" + Math.round(target.getHealth()) + "/20 ❤ &8| &6" + target.getFoodLevel() + "/20 \uD83C\uDF56",
                        "&7البينغ: &e" + target.getPing() + "ms",
                        "&7عنوان IP: &f" + ip,
                        "&7التجميد: " + (frozen ? "&cمجمد" : "&aغير مجمد")
                )
                .build());

        // Open & Edit Inventory
        inv.setItem(19, new ItemBuilder(Material.CHEST)
                .name("&b&lفحص وتعديل الحقيبة (Open & Edit Inventory)")
                .lore("&7يفتح حقيبة اللاعب الحية لتعديلها أو حذف الأغراض المخالفة")
                .build());
        holder.getClickHandlers().put(19, e -> {
            if (!target.isOnline()) return;
            admin.openInventory(target.getInventory());
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&bتم فتح حقيبة اللاعب &f" + target.getName() + "&b."));
        });

        // Open & Edit EnderChest
        inv.setItem(20, new ItemBuilder(Material.ENDER_CHEST)
                .name("&5&lفحص وتعديل صندوق الإندر (Open & Edit EnderChest)")
                .lore("&7يفتح صندوق الإندر الخاص باللاعب لتفتيشه أو تعديله")
                .build());
        holder.getClickHandlers().put(20, e -> {
            if (!target.isOnline()) return;
            admin.openInventory(target.getEnderChest());
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&dتم فتح صندوق الإندر للاعب &f" + target.getName() + "&d."));
        });

        // Clear Inventory (with confirmation GUI)
        inv.setItem(21, new ItemBuilder(Material.TNT)
                .name("&c&lمسح حقيبة اللاعب بالكامل (Clear Inventory)")
                .lore("&7يفتح شاشة تأكيد قبل مسح الحقيبة")
                .build());
        holder.getClickHandlers().put(21, e -> openClearConfirm(admin, target, true));

        // Teleport To
        inv.setItem(23, new ItemBuilder(Material.ENDER_PEARL)
                .name("&b&lالانتقال إليه (Teleport To)")
                .lore("&7الانتقال فوراً إلى موقع &b" + target.getName())
                .build());
        holder.getClickHandlers().put(23, e -> {
            admin.closeInventory();
            admin.teleport(target.getLocation());
            admin.playSound(admin.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك إلى &b" + target.getName()));
        });

        // Teleport Here
        inv.setItem(24, new ItemBuilder(Material.FEATHER)
                .name("&3&lسحبه إليك (Teleport Here)")
                .lore("&7سحب &b" + target.getName() + " &7إلى موقعك الحالي")
                .build());
        holder.getClickHandlers().put(24, e -> {
            target.teleport(admin.getLocation());
            target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم سحب &b" + target.getName() + " &aإليك."));
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم سحبك بواسطة الإدارة."));
        });

        // Freeze / Unfreeze
        inv.setItem(25, new ItemBuilder(Material.PACKED_ICE)
                .name(frozen ? "&a&lفك تجميد اللاعب (Unfreeze)" : "&b&lتجميد اللاعب (Freeze)")
                .lore("&7الحالة الحالية: " + (frozen ? "&cمجمد" : "&aحر"), "&eاضغط للتبديل")
                .glow(frozen)
                .build());
        holder.getClickHandlers().put(25, e -> {
            plugin.getAdminManager().toggleFreeze(admin, target);
            openPlayerInspector(admin, target, false);
        });

        // Heal & Feed
        inv.setItem(30, new ItemBuilder(Material.GOLDEN_APPLE)
                .name("&a&lشفاؤه وإطعامه (Heal & Feed)")
                .lore("&7استعادة صحة وجوع اللاعب بالكامل")
                .build());
        holder.getClickHandlers().put(30, e -> {
            var attr = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            double maxHp = attr != null ? attr.getValue() : 20.0;
            target.setHealth(maxHp);
            target.setFoodLevel(20);
            target.setSaturation(20.0f);
            target.setFireTicks(0);
            target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.4f);
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم شفاء وإطعام &b" + target.getName() + "&a."));
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم شفاؤك وإطعامك بواسطة الإدارة."));
            openPlayerInspector(admin, target, false);
        });

        // Kick
        inv.setItem(32, new ItemBuilder(Material.BARRIER)
                .name("&c&lطرد اللاعب (Kick)")
                .lore("&7اضغط لكتابة سبب الطرد بالسندان وطرده")
                .build());
        holder.getClickHandlers().put(32, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&cسبب الطرد",
                "مخالفة القوانين",
                "اكتب سبب الطرد",
                reason -> {
                    if (target.isOnline()) {
                        String msg = reason.isEmpty() ? "تم طردك بواسطة الإدارة" : reason;
                        target.kick(ColorUtil.component(ColorUtil.DEV_SIGNATURE + "\n&c" + msg));
                        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم طرد &f" + target.getName() + " &7(" + msg + ")"));
                    }
                    openMain(admin, 0, false);
                },
                () -> openPlayerInspector(admin, target, false)
        ));

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openPlayerInspector(admin, target, false), recordHistory);
    }

    private void openClearConfirm(Player admin, Player target, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&cتأكيد مسح الحقيبة"), holder);

        inv.setItem(11, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lتأكيد مسح حقيبة " + target.getName())
                .lore("&cتحذير: سيتم حذف جميع أغراض الحقيبة فوراً!")
                .glow(true)
                .build());
        holder.getClickHandlers().put(11, e -> {
            if (target.isOnline()) {
                target.getInventory().clear();
                target.playSound(target.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.9f, 0.8f);
                target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم مسح حقيبتك بواسطة الإدارة."));
                admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم مسح حقيبة &b" + target.getName() + " &aبالكامل."));
            }
            openPlayerInspector(admin, target, false);
        });

        inv.setItem(13, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&f" + target.getName())
                .lore("&7هل أنت متأكد من مسح الحقيبة؟")
                .build());

        inv.setItem(15, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lإلغاء (Cancel)")
                .lore("&7الرجوع بدون مسح")
                .build());
        holder.getClickHandlers().put(15, e -> openPlayerInspector(admin, target, false));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openClearConfirm(admin, target, false), recordHistory);
    }
}
