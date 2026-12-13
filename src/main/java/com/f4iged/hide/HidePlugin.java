package com.f4iged.hide;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class HidePlugin extends JavaPlugin implements CommandExecutor, Listener {

    private static final String HIDE_PERMISSION = "4iged.hide";
    private static final String SEE_PERMISSION = "4iged.hide.see";

    private final Set<UUID> hiddenPlayers = new HashSet<>();

    private static final Component HIDDEN_NAME = Component.text("?????", NamedTextColor.GRAY)
            .decorate(TextDecoration.OBFUSCATED);

    @Override
    public void onEnable() {
        if (getCommand("hide") != null) {
            getCommand("hide").setExecutor(this);
        }
        getServer().getPluginManager().registerEvents(this, this);

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new HideExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        getLogger().info("Hide Plugin by ITzReal4iGED enabled (1.20.4 - 26.3 compatibility).");
    }

    @Override
    public void onDisable() {
        for (UUID id : new HashSet<>(hiddenPlayers)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) resetPlayer(p);
        }
    }

    public boolean isHidden(Player p) {
        return hiddenPlayers.contains(p.getUniqueId());
    }

    public boolean canSeeHidden(CommandSender sender) {
        return sender.hasPermission(SEE_PERMISSION) || sender.isOp();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (!player.hasPermission(HIDE_PERMISSION)) {
            player.sendMessage("§cYou don't have permission to use this command!");
            return true;
        }

        UUID uuid = player.getUniqueId();
        if (hiddenPlayers.remove(uuid)) {
            resetPlayer(player);
            player.sendMessage("§aDisguise mode disabled. Your original name, rank, and skin have been restored.");
        } else {
            hiddenPlayers.add(uuid);
            applyDisguise(player);
            player.sendMessage("§eDisguise mode enabled! Your name, rank, and skin are now hidden.");
        }
        return true;
    }

    private void applyDisguise(Player player) {
        String name = player.getName();

        player.displayName(HIDDEN_NAME);
        player.playerListName(HIDDEN_NAME);

        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            cmd("tab player " + name + " customtabname &7&k?????");
            cmd("tab player " + name + " tabprefix &7&k");
            cmd("tab nametag hide " + name);
        }

        Scoreboard board = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = board.getTeam("hide_team");
        if (team == null) team = board.registerNewTeam("hide_team");
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        team.addEntry(name);

        if (Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            cmd("skin set MHF_Steve " + name);
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (canSeeHidden(online) && !online.getUniqueId().equals(player.getUniqueId())) {
                online.sendMessage("§8[§eHide-Watch§8] §7اللاعب §f" + name + " §7فعّل وضع الإخفاء.");
            }
        }
    }

    private void resetPlayer(Player player) {
        String name = player.getName();

        player.displayName(Component.text(name));
        player.playerListName(Component.text(name));

        if (Bukkit.getPluginManager().isPluginEnabled("TAB")) {
            cmd("tab player " + name + " customtabname");
            cmd("tab player " + name + " tabprefix");
            cmd("tab nametag show " + name);
        }

        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam("hide_team");
        if (team != null) team.removeEntry(name);

        if (Bukkit.getPluginManager().isPluginEnabled("SkinsRestorer")) {
            cmd("skin clear " + name);
        }

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (canSeeHidden(online) && !online.getUniqueId().equals(player.getUniqueId())) {
                online.sendMessage("§8[§aHide-Watch§8] §7اللاعب §f" + name + " §7ألغى وضع الإخفاء.");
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

    event.renderer((source, sourceDisplayName, message, viewer) -> {
        Component formattedMessage = message.colorIfAbsent(NamedTextColor.WHITE);
        boolean canSee = (viewer instanceof Player p) && canSeeHidden(p);

        if (canSee) {
            return Component.text()
                    .append(Component.text("[Hidden: ", NamedTextColor.YELLOW))
                    .append(Component.text(senderPlayer.getName(), NamedTextColor.RED))
                    .append(Component.text("] ", NamedTextColor.YELLOW))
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
                joiner.sendMessage("§8[§eHide-Watch§8] §7المخفيين حالياً: §f" + names);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (hiddenPlayers.remove(event.getPlayer().getUniqueId())) {
            resetPlayer(event.getPlayer());
        }
    }
}