package com.hayzee;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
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
    private static final Component GUI_TITLE_COMPONENT = Component.text(GUI_TITLE, NamedTextColor.BLUE);
    private static final int GUI_ROWS = 5;

    private record GlowColor(NamedTextColor color, TextColor displayColor, String teamId, String displayName) {}
    private static final Map<Integer, GlowColor> GUI_COLORS = new LinkedHashMap<>();
    static {
        GUI_COLORS.put(10, new GlowColor(NamedTextColor.DARK_RED, NamedTextColor.DARK_RED, "dred", "Dark Red"));
        GUI_COLORS.put(11, new GlowColor(NamedTextColor.RED, NamedTextColor.RED, "red", "Red"));
        GUI_COLORS.put(12, new GlowColor(NamedTextColor.GOLD, NamedTextColor.GOLD, "gold", "Gold"));
        GUI_COLORS.put(13, new GlowColor(NamedTextColor.YELLOW, NamedTextColor.YELLOW, "ylw", "Yellow"));
        GUI_COLORS.put(14, new GlowColor(NamedTextColor.GREEN, NamedTextColor.GREEN, "grn", "Green"));
        GUI_COLORS.put(15, new GlowColor(NamedTextColor.DARK_GREEN, NamedTextColor.DARK_GREEN, "dgrn", "Dark Green"));
        GUI_COLORS.put(16, new GlowColor(NamedTextColor.DARK_AQUA, NamedTextColor.DARK_AQUA, "cyan", "Cyan"));
        GUI_COLORS.put(19, new GlowColor(NamedTextColor.AQUA, NamedTextColor.AQUA, "aqua", "Aqua"));
        GUI_COLORS.put(20, new GlowColor(NamedTextColor.BLUE, NamedTextColor.BLUE, "blue", "Blue"));
        GUI_COLORS.put(21, new GlowColor(NamedTextColor.DARK_BLUE, NamedTextColor.DARK_BLUE, "dblu", "Dark Blue"));
        GUI_COLORS.put(22, new GlowColor(NamedTextColor.DARK_PURPLE, NamedTextColor.DARK_PURPLE, "purp", "Purple"));
        GUI_COLORS.put(23, new GlowColor(NamedTextColor.LIGHT_PURPLE, NamedTextColor.LIGHT_PURPLE, "pink", "Pink"));
        GUI_COLORS.put(24, new GlowColor(NamedTextColor.WHITE, NamedTextColor.WHITE, "wite", "White"));
        GUI_COLORS.put(25, new GlowColor(NamedTextColor.GRAY, TextColor.color(0xBFBFBF), "gray", "Gray"));
        GUI_COLORS.put(29, new GlowColor(NamedTextColor.DARK_GRAY, TextColor.color(0x808080), "dgry", "Dark Gray"));
        GUI_COLORS.put(30, new GlowColor(NamedTextColor.BLACK, TextColor.color(0x404040), "blak", "Black"));
    }

    private static final int RAINBOW_SLOT = 32;
    private static final int CLEAR_SLOT = 33;

    private static final List<NamedTextColor> RAINBOW_COLORS = List.of(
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

    private BukkitTask rainbowTask = null;
    private int rainbowIndex = 0;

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
        startRainbowTask();
    }

    private ItemStack buildGlowItem(Material material, Component displayName, List<Component> baseLore, boolean selected, boolean blankLineBeforeSelected) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.displayName(displayName);

        List<Component> lore = new ArrayList<>(baseLore);

        if (selected) {
            if (blankLineBeforeSelected) {
                lore.add(Component.empty());
            }
            lore.add(Component.text("Selected", NamedTextColor.GREEN));
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void openGUI(Player player) {
        Inventory inv = Bukkit.createInventory(
                null,
                GUI_ROWS * 9,
                GUI_TITLE_COMPONENT
        );

        String activeColor = getActiveColor(player);
        for (Map.Entry<Integer, GlowColor> entry : GUI_COLORS.entrySet()) {
            int slot = entry.getKey();
            GlowColor glow = entry.getValue();
            boolean selected = activeColor.equals(glow.teamId());

            ItemStack item = buildGlowItem(
                    Material.PAPER,
                    Component.text(glow.displayName(), glow.displayColor()),
                    List.of(Component.text("Click to select", NamedTextColor.BLUE), Component.empty()),
                    selected,
                    false
            );
            inv.setItem(slot, item);
        }

        boolean rainbowSelected = activeColor.equalsIgnoreCase("RAINBOW");

        ItemStack rainbow = buildGlowItem(
                Material.NETHER_STAR,
                rainbowText("Rainbow"),
                List.of(
                        Component.text("Animated rainbow glow", NamedTextColor.BLUE),
                        Component.empty(),
                        Component.text("Click to select", NamedTextColor.BLUE)
                ),
                rainbowSelected, true
        );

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

    private Component rainbowText(String text) {
        Component component = Component.empty();

        for (int i = 0; i < text.length(); i++) {
            component = component.append(
                    Component.text(
                            String.valueOf(text.charAt(i)),
                            RAINBOW_COLORS.get(i % RAINBOW_COLORS.size())
                    )
            );
        }

        return component;
    }

    private GlowColor getGlowColor(String input) {
        for (GlowColor glow : GUI_COLORS.values()) {
            if (glow.color().toString().equalsIgnoreCase(input)
                    || glow.teamId().equalsIgnoreCase(input)) {
                return glow;
            }
        }
        return null;
    }

    private void applyGlow(Player player, GlowColor glow) {

        removeGlow(player);
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = glow.teamId() + "_glow";
        Team team = scoreboard.getTeam(teamName);

        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }

        team.color(glow.color());
        team.setAllowFriendlyFire(true);
        team.addEntry(player.getName());
        player.setGlowing(true);
    }

    private void applyRainbow(Player player) {

        removeGlow(player);
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam("RAINBOW_glow");

        if (team == null) {
            team = scoreboard.registerNewTeam("RAINBOW_glow");
        }

        team.color(RAINBOW_COLORS.get(rainbowIndex));
        team.setAllowFriendlyFire(true);
        team.addEntry(player.getName());
        player.setGlowing(true);
        startRainbowTask();
    }

    private void startRainbowTask() {
        if (rainbowTask != null) {
            return;
        }

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam("RAINBOW_glow");

        if (team == null || team.getEntries().isEmpty()) {
            return;
        }

        rainbowTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            rainbowIndex++;

            if (rainbowIndex >= RAINBOW_COLORS.size()) {
                rainbowIndex = 0;
            }

            Team rainbowTeam = scoreboard.getTeam("RAINBOW_glow");

            if (rainbowTeam != null) {
                rainbowTeam.color(RAINBOW_COLORS.get(rainbowIndex));
            }
        }, 1L, 10L);
    }

    private void removeGlow(Player player) {

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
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

                if (team.getName().equals("RAINBOW_glow") && rainbowTask != null) {
                    rainbowTask.cancel();
                    rainbowTask = null;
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

        if (!event.getView().title().equals(GUI_TITLE_COMPONENT)) {
            return;
        }

        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }

        event.setCancelled(true);
        int slot = event.getRawSlot();
        boolean changed = false;

        GlowColor glow = GUI_COLORS.get(slot);

        if (glow != null) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            if (getActiveColor(player).equals(glow.teamId())) {
                removeGlow(player);
            } else {
                applyGlow(player, glow);
            }
            changed = true;
        }

        if (slot == RAINBOW_SLOT) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            if (getActiveColor(player).equalsIgnoreCase("RAINBOW")) {
                removeGlow(player);
            } else {
                applyRainbow(player);
            }
            changed = true;
        }

        if (slot == CLEAR_SLOT) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            removeGlow(player);
            changed = true;
        }

        if (changed) {
            Bukkit.getScheduler().runTask(this, () -> openGUI(player));
        }
    }

    @EventHandler
    public void inventoryDrag(InventoryDragEvent event) {
        if (!event.getView().title().equals(GUI_TITLE_COMPONENT)) {
            return;
        }
        event.setCancelled(true);
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        for (Team team : scoreboard.getTeams()) {

            if (team.hasEntry(player.getName())
                    && team.getName().endsWith("_glow")) {

                player.setGlowing(true);

                if (team.getName().equals("RAINBOW_glow")) {
                    startRainbowTask();
                }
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

        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {

            sender.sendMessage(Component.text("/glowing - open menu", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing <color|rainbow>", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing <color|rainbow> <player>", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing clear", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing clear <player>", NamedTextColor.WHITE));

            return true;
        }

        if (args.length == 2) {

            if (!hasPermission(sender, PLAYER_PERMISSION)) {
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

            if (args[0].equalsIgnoreCase("clear")) {
                removeGlow(target);

                sender.sendMessage(Component.text(
                        "Cleared glow for " + target.getName(),
                        NamedTextColor.GREEN
                ));

                return true;
            }

            if (args[0].equalsIgnoreCase("rainbow")) {
                applyRainbow(target);

                sender.sendMessage(Component.text(
                        "Applied rainbow glow to " + target.getName(),
                        NamedTextColor.GREEN
                ));

                return true;
            }

            GlowColor glow = getGlowColor(args[0]);

            if (glow == null) {
                sender.sendMessage(Component.text(
                        "Invalid color.",
                        NamedTextColor.RED
                ));
                return true;
            }

            applyGlow(target, glow);

            sender.sendMessage(
                    Component.text("Applied ", NamedTextColor.GREEN)
                            .append(Component.text(glow.displayName(), glow.displayColor()))
                            .append(Component.text(
                                    " glow to " + target.getName(),
                                    NamedTextColor.GREEN
                            ))
            );

            return true;
        }

        if (args.length == 1) {

            if (!(sender instanceof Player player)) {
                sender.sendMessage(Component.text(
                        "Only players can use this.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (!hasPermission(player, SELF_PERMISSION)) {
                return true;
            }

            if (args[0].equalsIgnoreCase("rainbow")) {
                applyRainbow(player);

                player.sendMessage(
                        Component.text("Glow set to ", NamedTextColor.GREEN)
                                .append(rainbowText("Rainbow"))
                );
                return true;
            }

            GlowColor glow = getGlowColor(args[0]);

            if (glow == null) {
                sender.sendMessage(Component.text(
                        "Invalid color.",
                        NamedTextColor.RED
                ));
                return true;
            }

            applyGlow(player, glow);

            player.sendMessage(
                    Component.text("Glow set to ", NamedTextColor.GREEN)
                            .append(Component.text(
                                    glow.displayName(),
                                    glow.displayColor()
                            ))
            );
            return true;
        }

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

            for (GlowColor glow : GUI_COLORS.values()) {
                list.add(glow.color().toString().toLowerCase());
            }

            list.add("rainbow");
            list.add("clear");
            list.add("help");

            return list.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .toList();
        }

        if (args.length == 2) {

            for (Player player : Bukkit.getOnlinePlayers()) {
                list.add(player.getName());
            }

            return list.stream()
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .toList();
        }
        return list;
    }

    @Override
    public void onDisable() {
        if (rainbowTask != null) {
            rainbowTask.cancel();
            rainbowTask = null;
        }
    }
}