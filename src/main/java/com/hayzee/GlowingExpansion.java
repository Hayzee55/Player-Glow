package com.hayzee;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.OfflinePlayer;
import org.jspecify.annotations.NonNull;
import java.util.Map;

public class GlowingExpansion extends PlaceholderExpansion {

    private static final Map<NamedTextColor, String> COLOR_CODES = Map.ofEntries(
            Map.entry(NamedTextColor.DARK_RED, "&4"),
            Map.entry(NamedTextColor.RED, "&c"),
            Map.entry(NamedTextColor.GOLD, "&6"),
            Map.entry(NamedTextColor.YELLOW, "&e"),
            Map.entry(NamedTextColor.GREEN, "&a"),
            Map.entry(NamedTextColor.DARK_GREEN, "&2"),
            Map.entry(NamedTextColor.DARK_AQUA, "&3"),
            Map.entry(NamedTextColor.AQUA, "&b"),
            Map.entry(NamedTextColor.BLUE, "&9"),
            Map.entry(NamedTextColor.DARK_BLUE, "&1"),
            Map.entry(NamedTextColor.DARK_PURPLE, "&5"),
            Map.entry(NamedTextColor.LIGHT_PURPLE, "&d"),
            Map.entry(NamedTextColor.WHITE, "&f"),
            Map.entry(NamedTextColor.GRAY, "&7"),
            Map.entry(NamedTextColor.DARK_GRAY, "&8"),
            Map.entry(NamedTextColor.BLACK, "&0")
    );

    private final Glowing plugin;

    public GlowingExpansion(Glowing plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NonNull String getIdentifier() {
        return "glowing";
    }

    @Override
    public @NonNull String getAuthor() {
        return "Hayzee";
    }

    @Override
    public @NonNull String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NonNull String params) {
        if (player == null || !params.equalsIgnoreCase("color")) {
            return null;
        }

        NamedTextColor color = plugin.getCurrentColor(player.getUniqueId());
        return color == null ? "" : COLOR_CODES.get(color);
    }
}