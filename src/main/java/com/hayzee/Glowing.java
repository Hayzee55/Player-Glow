package com.hayzee;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.NonNull;
import org.bukkit.event.inventory.InventoryDragEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Glowing extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final String ADMIN_PERMISSION = "glowing.*";
    private static final String GUI_PERMISSION = "glowing.gui";
    private static final String SELF_PERMISSION = "glowing.anycolor";
    private static final String PLAYER_PERMISSION = "glowing.anycolor.player";
    private static final String GUI_TITLE = "Glow Colours";
    private static final int GUI_ROWS = 5;

    private static final Map<Integer, NamedTextColor> GUI_COLORS = new LinkedHashMap<>(Map.ofEntries(
            Map.entry(10, NamedTextColor.DARK_RED),
            Map.entry(11, NamedTextColor.RED),
            Map.entry(12, NamedTextColor.GOLD),
            Map.entry(13, NamedTextColor.YELLOW),
            Map.entry(14, NamedTextColor.GREEN),
            Map.entry(15, NamedTextColor.DARK_GREEN),
            Map.entry(16, NamedTextColor.DARK_AQUA),
            Map.entry(19, NamedTextColor.AQUA),
            Map.entry(20, NamedTextColor.BLUE),
            Map.entry(21, NamedTextColor.DARK_BLUE),
            Map.entry(22, NamedTextColor.DARK_PURPLE),
            Map.entry(23, NamedTextColor.LIGHT_PURPLE),
            Map.entry(24, NamedTextColor.WHITE),
            Map.entry(25, NamedTextColor.GRAY),
            Map.entry(29, NamedTextColor.DARK_GRAY),
            Map.entry(30, NamedTextColor.BLACK)
    ));

    private static final int RAINBOW_SLOT = 32;
    private static final int CLEAR_SLOT = 33;

    private static final List<NamedTextColor> rainbowColors = List.of(
            NamedTextColor.DARK_RED,
            NamedTextColor.RED,
            NamedTextColor.GOLD,
            NamedTextColor.YELLOW,
            NamedTextColor.GREEN,
            NamedTextColor.DARK_GREEN,
            NamedTextColor.DARK_AQUA,
            NamedTextColor.AQUA,
            NamedTextColor.BLUE,
            NamedTextColor.DARK_BLUE,
            NamedTextColor.DARK_PURPLE,
            NamedTextColor.LIGHT_PURPLE
    );

    private int rainbowTask = -1;
    private int rainbowIndex = 0;
    private static final boolean KEEP_AFTER_LOGIN = true;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);

        var command = getCommand("glowing");

        if (command == null) {
            getLogger().severe("Command /glowing is missing from plugin.yml!");
            return;
        }

        command.setExecutor(this);
        command.setTabCompleter(this);
    }

    private void openGUI(Player player) {
        Inventory inv = Bukkit.createInventory(
                null,
                GUI_ROWS * 9,
                Component.text(GUI_TITLE, NamedTextColor.BLUE)
        );

        for (Map.Entry<Integer, NamedTextColor> entry : GUI_COLORS.entrySet()) {

            int slot = entry.getKey();
            NamedTextColor color = entry.getValue();

            ItemStack item = new ItemStack(Material.PAPER);
            ItemMeta meta = item.getItemMeta();

            meta.displayName(Component.text(
                    color.toString().toUpperCase(),
                    color
            ));

            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Click to select", NamedTextColor.BLUE));
            lore.add(Component.empty());

            if (getActiveColor(player).equals(color.toString())) {
                lore.add(Component.text("Selected", NamedTextColor.GREEN));
            }

            meta.lore(lore);

            item.setItemMeta(meta);
            inv.setItem(slot, item);
        }

        ItemStack rainbow = new ItemStack(Material.NETHER_STAR);
        ItemMeta rainbowMeta = rainbow.getItemMeta();

        rainbowMeta.displayName(
                Component.text("Rainbow", NamedTextColor.LIGHT_PURPLE)
        );

        rainbowMeta.lore(List.of(
                Component.text("Animated rainbow glow", NamedTextColor.BLUE),
                Component.empty(),
                Component.text("Click to select", NamedTextColor.BLUE)
        ));

        rainbow.setItemMeta(rainbowMeta);
        inv.setItem(RAINBOW_SLOT, rainbow);

        ItemStack clear = new ItemStack(Material.WATER_BUCKET);
        ItemMeta clearMeta = clear.getItemMeta();

        clearMeta.displayName(
                Component.text("Clear Glow", NamedTextColor.RED)
        );

        clearMeta.lore(List.of(
                Component.text("Remove your current glow", NamedTextColor.BLUE)
        ));

        clear.setItemMeta(clearMeta);
        inv.setItem(CLEAR_SLOT, clear);

        player.openInventory(inv);
    }

    private String getActiveColor(Player player) {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        for (Team team : scoreboard.getTeams()) {
            if (team.getEntries().contains(player.getName())
                    && team.getName().endsWith("_glow")) {

                return team.getName().replace("_glow", "");
            }
        }
        return "";
    }

    private void applyGlow(Player player, NamedTextColor color) {

        removeGlow(player);

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        String teamName = color.toString() + "_glow";

        Team team = scoreboard.getTeam(teamName);

        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);

            team.color(color);
            team.setAllowFriendlyFire(true);
        }

        team.addEntry(player.getName());
        player.setGlowing(true);
    }

    private void applyRainbow(Player player) {

        removeGlow(player);

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        Team team = scoreboard.getTeam("RAINBOW_glow");

        if (team == null) {
            team = scoreboard.registerNewTeam("RAINBOW_glow");

            team.color(rainbowColors.get(rainbowIndex));
        }

        team.addEntry(player.getName());
        player.setGlowing(true);


        if (rainbowTask == -1) {
            rainbowTask = Bukkit.getScheduler().scheduleSyncRepeatingTask(
                    this,
                    () -> {
                        rainbowIndex++;

                        if (rainbowIndex >= rainbowColors.size()) {
                            rainbowIndex = 0;
                        }

                        Team rainbowTeam =
                                scoreboard.getTeam("RAINBOW_glow");

                        if (rainbowTeam != null) {
                            rainbowTeam.color(
                                    rainbowColors.get(rainbowIndex)
                            );
                        }
                    },
                    1L,
                    10L
            );
        }
    }

    private void removeGlow(Player player) {

        Scoreboard scoreboard =
                Bukkit.getScoreboardManager().getMainScoreboard();

        List<Team> remove = new ArrayList<>();

        for (Team team : scoreboard.getTeams()) {

            if (!team.getName().endsWith("_glow")) {
                continue;
            }

            if (team.hasEntry(player.getName())) {
                team.removeEntry(player.getName());
            }

            if (team.getEntries().isEmpty()) {

                remove.add(team);

                if (team.getName().equals("RAINBOW_glow")
                        && rainbowTask != -1) {

                    Bukkit.getScheduler().cancelTask(rainbowTask);
                    rainbowTask = -1;
                    rainbowIndex = 0;
                }
            }
        }
        remove.forEach(Team::unregister);
        player.setGlowing(false);
    }

    @EventHandler
    public void inventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (!event.getView().title().equals(Component.text(GUI_TITLE, NamedTextColor.BLUE))) {
            return;
        }

        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }

        event.setCancelled(true);

        int slot = event.getRawSlot();
        boolean changed = false;

        if (GUI_COLORS.containsKey(slot)) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            applyGlow(player, GUI_COLORS.get(slot));
            changed = true;
        }

        if (slot == RAINBOW_SLOT) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            if (getActiveColor(player).equals("RAINBOW")) {
                removeGlow(player);
            } else {
                applyRainbow(player);
            }

            changed = true;
        }

        if (changed) {
            Bukkit.getScheduler().runTask(this, () -> openGUI(player));
        }
    }

    @EventHandler
    public void inventoryDrag(InventoryDragEvent event) {
        if (!event.getView().title().equals(
                Component.text(GUI_TITLE, NamedTextColor.BLUE)
        )) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        if (!KEEP_AFTER_LOGIN) {
            removeGlow(player);
            return;
        }

        Scoreboard scoreboard =
                Bukkit.getScoreboardManager().getMainScoreboard();

        for (Team team : scoreboard.getTeams()) {

            if (team.hasEntry(player.getName())
                    && team.getName().endsWith("_glow")) {

                player.setGlowing(true);
                return;
            }
        }
    }

    private boolean hasPermission(CommandSender sender, String permission) {
        return sender.isOp()
                || sender.hasPermission(ADMIN_PERMISSION)
                || sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(@NonNull CommandSender sender, @NonNull Command command, @NonNull String label, String @NonNull [] args) {

        if (args.length == 1 && args[0].equalsIgnoreCase("clear")) {

            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Only players can use this command.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (!hasPermission(player, SELF_PERMISSION)) {
                return true;
            }

            removeGlow(player);

            player.sendMessage(Component.text(
                    "Glow removed.",
                    NamedTextColor.GREEN
            ));

            return true;
        }

        // /glowing help
        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {

            sender.sendMessage(Component.text("/glowing - open menu", NamedTextColor.BLUE));
            sender.sendMessage(Component.text("/glowing <color>", NamedTextColor.BLUE));
            sender.sendMessage(Component.text("/glowing <color> <player>", NamedTextColor.BLUE));
            sender.sendMessage(Component.text("/glowing clear", NamedTextColor.BLUE));

            return true;
        }

        if (args.length == 2) {

            NamedTextColor color = NamedTextColor.NAMES.value(
                    args[0].toLowerCase()
            );

            if (color == null) {
                sender.sendMessage(Component.text(
                        "Invalid color.",
                        NamedTextColor.RED
                ));
                return true;
            }

            Player target = Bukkit.getPlayer(args[1]);

            if (target == null) {
                sender.sendMessage(Component.text(
                        "Player is not online.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (!hasPermission(sender, PLAYER_PERMISSION)) {
                return true;
            }

            applyGlow(target, color);

            sender.sendMessage(
                    Component.text("Applied ", NamedTextColor.GREEN)
                            .append(Component.text(
                                    args[0].toUpperCase(),
                                    color
                            ))
                            .append(Component.text(
                                    " glow to " + target.getName(),
                                    NamedTextColor.GREEN
                            ))
            );

            return true;
        }

        // /glowing <color>
        if (args.length == 1) {

            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Only players can use this.",
                        NamedTextColor.RED
                ));
                return true;
            }

            NamedTextColor color = NamedTextColor.NAMES.value(
                    args[0].toLowerCase()
            );

            if (color == null) {
                sender.sendMessage(Component.text(
                        "Invalid color.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (!hasPermission(player, SELF_PERMISSION)) {
                return true;
            }

            applyGlow(player, color);

            player.sendMessage(
                    Component.text("Glow set to ", NamedTextColor.GREEN)
                            .append(Component.text(
                                    args[0].toUpperCase(),
                                    color
                            ))
            );

            return true;
        }

        // /glowing
        if (args.length == 0) {

            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Only players can use this.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (!hasPermission(player, GUI_PERMISSION)) {
                return true;
            }

            openGUI(player);

            return true;
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(
            @NonNull CommandSender sender,
            @NonNull Command command,
            @NonNull String alias,
            String[] args
    ) {
        List<String> list = new ArrayList<>();

        if (args.length == 1) {

            for (NamedTextColor color : GUI_COLORS.values()) {
                list.add(color.toString().toLowerCase());
            }

            list.add("clear");
            list.add("help");
        }

        if (args.length == 2) {

            for (Player player : Bukkit.getOnlinePlayers()) {
                list.add(player.getName());
            }
        }

        return list;
    }
}