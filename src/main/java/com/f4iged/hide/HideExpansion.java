package com.f4iged.hide;

import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class HideExpansion extends PlaceholderExpansion {

    private final HidePlugin plugin;

    public HideExpansion(HidePlugin plugin) { this.plugin = plugin; }

    @Override public String getIdentifier() { return "hide"; }
    @Override public String getAuthor() { return "ITzReal4iGED"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        if (!(offline instanceof Player p)) return "";
        boolean hidden = plugin.isHidden(p);

        switch (params) {
            case "name":
                return hidden ? "§7§k?????" : p.getName();
            case "rank":
                return hidden ? "§7§k???" : PlaceholderAPI.setPlaceholders(p, "%luckperms_prefix%");
            default:
                return null;
        }
    }
}