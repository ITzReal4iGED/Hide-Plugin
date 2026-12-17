package com.f4iged.hide;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class HidePlugin extends JavaPlugin implements CommandExecutor, Listener {

    private static final String HIDE_PERMISSION = "4iged.hide";
    private static final String SEE_PERMISSION = "4iged.hide.see";
    private static final String RELOAD_PERMISSION = "4iged.hide.reload";

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private static final Component HIDDEN_NAME = Component.text("?????", NamedTextColor.GRAY)
            .decorate(TextDecoration.OBFUSCATED);

    private final Set<UUID> hiddenPlayers = ConcurrentHashMap.newKeySet();
    private volatile String currentLang = "en";
    private volatile Map<String, String> activeMessages = Map.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadLanguageConfig();

        if (getCommand("hide") != null) {
            getCommand("hide").setExecutor(this);
        }
        getServer().getPluginManager().registerEvents(this, this);

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new HideExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        if (isTabEnabled()) {
            getLogger().info("TAB detected - using TAB integration for nametag and tablist.");
        } else {
            getLogger().info("TAB not found - using built-in Paper/Scoreboard disguise mode.");
        }

        getLogger().info("Hide Plugin by ITzReal4iGED enabled (Language: " + currentLang + ").");
    }

    @Override
    public void onDisable() {
        for (UUID id : new HashSet<>(hiddenPlayers)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                resetPlayer(p, false);
            }
        }
        hiddenPlayers.clear();
    }

    private void loadLanguageConfig() {
        reloadConfig();
        String rawLang = getConfig().getString("language", "en").trim().toLowerCase(Locale.ROOT);
        String lang = (rawLang.equals("ar") || rawLang.equals("arabic")) ? "ar" : "en";

        Map<String, String> loaded = new HashMap<>(getDefaultMessages(lang));
        ConfigurationSection section = getConfig().getConfigurationSection("messages." + lang);
        if (section != null) {
            for (String key : section.getKeys(false)) {
                String value = section.getString(key);
                if (value != null) {
                    loaded.put(key, value);
                }
            }
        }

        this.currentLang = lang;
        this.activeMessages = Map.copyOf(loaded);
    }

    private Map<String, String> getDefaultMessages(String lang) {
        if ("ar".equals(lang)) {
            return Map.of(
                    "only-players", "&cهذا الأمر مخصص للاعبين فقط.",
                    "no-permission", "&cليس لديك صلاحية لاستخدام هذا الأمر!",
                    "hide-enabled", "&eتم تفعيل وضع الإخفاء! اسمك ورتبتك وسكنك مخفيين الآن.",
                    "hide-disabled", "&aتم إلغاء وضع الإخفاء. تم استعادة اسمك ورتبتك وسكنك الأصلي.",
                    "watch-enabled", "&8[&eHide-Watch&8] &7اللاعب &f{player} &7فعّل وضع الإخفاء.",
                    "watch-disabled", "&8[&aHide-Watch&8] &7اللاعب &f{player} &7ألغى وضع الإخفاء.",
                    "watch-join-list", "&8[&eHide-Watch&8] &7المخفيين حالياً: &f{players}",
                    "chat-staff-prefix", "&e[مخفي: &c{player}&e] ",
                    "config-reloaded", "&aتم إعادة تحميل الإعدادات بنجاح! اللغة الحالية: &f{lang}"
            );
        }
        return Map.of(
                "only-players", "&cThis command can only be used by players.",
                "no-permission", "&cYou don't have permission to use this command!",
                "hide-enabled", "&eDisguise mode enabled! Your name, rank, and skin are now hidden.",
                "hide-disabled", "&aDisguise mode disabled. Your original name, rank, and skin have been restored.",
                "watch-enabled", "&8[&eHide-Watch&8] &7Player &f{player} &7enabled disguise mode.",
                "watch-disabled", "&8[&aHide-Watch&8] &7Player &f{player} &7disabled disguise mode.",
                "watch-join-list", "&8[&eHide-Watch&8] &7Currently hidden: &f{players}",
                "chat-staff-prefix", "&e[Hidden: &c{player}&e] ",
                "config-reloaded", "&aConfiguration reloaded! Language: &f{lang}"
        );
    }

    private Component msg(String key) {
        return msg(key, Map.of());
    }

    private Component msg(String key, Map<String, String> placeholders) {
        String raw = activeMessages.getOrDefault(key, key);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            raw = raw.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return LEGACY.deserialize(raw);
    }

    private boolean isTabEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("TAB");
    }

    public boolean isHidden(Player p) {
        return hiddenPlayers.contains(p.getUniqueId());
    }

    public boolean canSeeHidden(CommandSender sender) {
        return sender.hasPermission(SEE_PERMISSION) || sender.isOp();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission(RELOAD_PERMISSION) && !sender.isOp()) {
                sender.sendMessage(msg("no-permission"));
                return true;
            }
            loadLanguageConfig();
            sender.sendMessage(msg("config-reloaded", Map.of("lang", currentLang)));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(msg("only-players"));
            return true;
        }
        if (!player.hasPermission(HIDE_PERMISSION)) {
            player.sendMessage(msg("no-permission"));
            return true;
        }

        UUID uuid = player.getUniqueId();
        if (hiddenPlayers.remove(uuid)) {
            resetPlayer(player, true);
            player.sendMessage(msg("hide-disabled"));
        } else {
            hiddenPlayers.add(uuid);
            applyDisguise(player);
            player.sendMessage(msg("hide-enabled"));
        }
        return true;
    }

    private void applyDisguise(Player player) {
        String name = player.getName();

        player.displayName(HIDDEN_NAME);
        player.playerListName(HIDDEN_NAME);

        if (isTabEnabled()) {
            cmd("tab player " + name + " customtabname &7&k?????");
            cmd("tab player " + name + " tabprefix &7&k");
            cmd("tab nametag hide " + name);
        } else {
            Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
            Team team = board.getTeam("hide_team");
            if (team == null) {
                team = board.registerNewTeam("hide_team");
            }
            team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
            team.addEntry(name);
        }

        if (Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            cmd("skin set MHF_Steve " + name);
        }

        Component alert = msg("watch-enabled", Map.of("player", name));
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (canSeeHidden(online) && !online.getUniqueId().equals(player.getUniqueId())) {
                online.sendMessage(alert);
            }
        }
    }

    private void resetPlayer(Player player, boolean notifyStaff) {
        String name = player.getName();

        player.displayName(null);
        player.playerListName(null);

        if (isTabEnabled()) {
            cmd("tab player " + name + " customtabname");
            cmd("tab player " + name + " tabprefix");
            cmd("tab nametag show " + name);
        }

        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("hide_team");
        if (team != null && team.hasEntry(name)) {
            team.removeEntry(name);
        }

        if (Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            cmd("skin clear " + name);
        }

        if (notifyStaff) {
            Component alert = msg("watch-disabled", Map.of("player", name));
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (canSeeHidden(online) && !online.getUniqueId().equals(player.getUniqueId())) {
                    online.sendMessage(alert);
                }
            }
        }
    }

    private void cmd(String command) {
        boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        getLogger().info("[" + (ok ? "OK" : "FAILED") + "] " + command);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChat(AsyncChatEvent event) {
        Player senderPlayer = event.getPlayer();
        if (!isHidden(senderPlayer)) return;

        String playerName = senderPlayer.getName();
        Component staffPrefix = msg("chat-staff-prefix", Map.of("player", playerName));

        event.renderer((source, sourceDisplayName, message, viewer) -> {
            Component formattedMessage = message.colorIfAbsent(NamedTextColor.WHITE);
            boolean canSee = (viewer instanceof Player p) && canSeeHidden(p);

            if (canSee) {
                return Component.text()
                        .append(staffPrefix)
                        .append(formattedMessage)
                        .build();
            }

            return Component.text()
                    .append(HIDDEN_NAME)
                    .append(Component.text(": ", NamedTextColor.GRAY))
                    .append(formattedMessage)
                    .build();
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player joiner = event.getPlayer();
        if (canSeeHidden(joiner) && !hiddenPlayers.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (UUID id : hiddenPlayers) {
                Player hidden = Bukkit.getPlayer(id);
                if (hidden != null) {
                    if (names.length() > 0) names.append(", ");
                    names.append(hidden.getName());
                }
            }
            if (names.length() > 0) {
                joiner.sendMessage(msg("watch-join-list", Map.of("players", names.toString())));
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (hiddenPlayers.remove(event.getPlayer().getUniqueId())) {
            resetPlayer(event.getPlayer(), true);
        }
    }
}
