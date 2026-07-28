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
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.jspecify.annotations.NonNull;
import org.bukkit.event.inventory.InventoryDragEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public class Glowing extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {

    private static final String ADMIN_PERMISSION = "glowing.*";
    private static final String GUI_PERMISSION = "glowing.gui";
    private static final String RELOAD_PERMISSION = "glowing.reload";
    private static final String SELF_PERMISSION = "glowing.anycolor";
    private static final String PLAYER_PERMISSION = "glowing.anycolor.player";
    private static final String GUI_TITLE = "Glow Colors";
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

    private static final int PATTERN_SLOT = 32;
    private static final int CLEAR_SLOT = 33;

    private record Pattern(String teamId, String displayName, Material item, List<NamedTextColor> colors) {}
    private final Map<String, Pattern> patterns = new LinkedHashMap<>();
    private final Map<String, Integer> patternIndexes = new HashMap<>();

    private static final String PATTERNS_GUI_TITLE = "Glow Patterns";
    private static final Component PATTERNS_GUI_TITLE_COMPONENT = Component.text(PATTERNS_GUI_TITLE, NamedTextColor.BLUE);
    private static final int PATTERNS_GUI_ROWS = 5;

    private static final List<Integer> PATTERN_GRID_SLOTS = List.of(
            1, 2, 3, 4, 5, 6, 7,
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    );

    private static final int PATTERNS_PER_PAGE = PATTERN_GRID_SLOTS.size();
    private static final int PATTERN_BACK_SLOT = 27;
    private static final int PATTERN_CLEAR_SLOT = 31;
    private static final int PATTERN_NEXT_PAGE_SLOT = 35;

    private static class MainGUIHolder implements InventoryHolder {
        private Inventory inventory;

        public void setInventory(@NonNull Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NonNull Inventory getInventory() {
            return inventory;
        }
    }

    private static class PatternsGUIHolder implements InventoryHolder {
        private final int page;
        private Inventory inventory;

        public PatternsGUIHolder(int page) {
            this.page = page;
        }

        public int page() {
            return page;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NonNull Inventory getInventory() {
            return inventory;
        }
    }

    private BukkitTask patternTask = null;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        loadPatterns();

        var command = getCommand("glowing");

        if (command == null) {
            getLogger().severe("Command /glowing is missing from plugin.yml!");
            return;
        }

        command.setExecutor(this);
        command.setTabCompleter(this);
        startPatternTask();
    }

    private void loadPatterns() {
        File file = new File(getDataFolder(), "patterns.yml");

        if (!file.exists()) {
            saveResource("patterns.yml", false);
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = config.getConfigurationSection("patterns");

        if (section == null) {
            getLogger().warning("patterns.yml has no 'patterns' section - no patterns loaded.");
            return;
        }

        for (String rawId : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(rawId);

            if (entry == null) {
                continue;
            }

            String id = rawId.toLowerCase();
            String displayName = entry.getString("display-name", rawId);
            Material item = Material.matchMaterial(entry.getString("item", "PAPER"));

            if (item == null) {
                getLogger().warning("Pattern '" + rawId + "' has an invalid item, skipping.");
                continue;
            }

            List<NamedTextColor> colors = new ArrayList<>();
            for (String colorName : entry.getStringList("colors")) {
                NamedTextColor color = NamedTextColor.NAMES.value(colorName.toLowerCase());

                if (color == null) {
                    getLogger().warning("Pattern '" + rawId + "' has an unknown color '" + colorName + "', skipping that color.");
                    continue;
                }

                colors.add(color);
            }

            if (colors.isEmpty()) {
                getLogger().warning("Pattern '" + rawId + "' has no valid colors, skipping.");
                continue;
            }

            patterns.put(id, new Pattern(id, displayName, item, colors));
            patternIndexes.put(id, 0);
        }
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
        MainGUIHolder holder = new MainGUIHolder();

        Inventory inv = Bukkit.createInventory(
                holder,
                GUI_ROWS * 9,
                GUI_TITLE_COMPONENT
        );

        holder.setInventory(inv);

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

        ItemStack patternsButton = new ItemStack(Material.NETHER_STAR);
        ItemMeta patternsMeta = patternsButton.getItemMeta();
        patternsMeta.displayName(Component.text("Patterns", NamedTextColor.LIGHT_PURPLE));
        patternsMeta.lore(List.of(
                Component.text("Animated multi-color glows", NamedTextColor.BLUE),
                Component.empty(),
                Component.text("Click to browse", NamedTextColor.BLUE)
        ));

        patternsButton.setItemMeta(patternsMeta);
        inv.setItem(PATTERN_SLOT, patternsButton);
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

    private void openPatternsGUI(Player player, int page) {
        List<Pattern> patternList = new ArrayList<>(patterns.values());
        int totalPages = Math.max(1, (int) Math.ceil(patternList.size() / (double) PATTERNS_PER_PAGE));
        int clampedPage = Math.max(0, Math.min(page, totalPages - 1));

        PatternsGUIHolder holder = new PatternsGUIHolder(clampedPage);

        Inventory inv = Bukkit.createInventory(
                holder,
                PATTERNS_GUI_ROWS * 9,
                PATTERNS_GUI_TITLE_COMPONENT
        );

        holder.setInventory(inv);

        String activeColor = getActiveColor(player);
        int start = clampedPage * PATTERNS_PER_PAGE;
        int end = Math.min(start + PATTERNS_PER_PAGE, patternList.size());

        for (int i = start; i < end; i++) {
            Pattern pattern = patternList.get(i);
            int slot = PATTERN_GRID_SLOTS.get(i - start);
            boolean selected = activeColor.equals(pattern.teamId());
            boolean animated = pattern.colors().size() > 1;

            List<Component> lore = animated
                    ? List.of(
                    Component.text("Animated glow", NamedTextColor.BLUE),
                    Component.empty(),
                    Component.text("Click to select", NamedTextColor.BLUE))
                    : List.of(Component.text("Click to select", NamedTextColor.BLUE), Component.empty());

            ItemStack item = buildGlowItem(
                    pattern.item(),
                    patternText(pattern),
                    lore,
                    selected,
                    animated
            );
            inv.setItem(slot, item);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.displayName(Component.text("Back", NamedTextColor.RED));
        back.setItemMeta(backMeta);
        inv.setItem(PATTERN_BACK_SLOT, back);

        ItemStack clear = new ItemStack(Material.WATER_BUCKET);
        ItemMeta clearMeta = clear.getItemMeta();
        clearMeta.displayName(Component.text("Clear Glow", NamedTextColor.RED));
        clearMeta.lore(List.of(Component.text("Remove your current glow", NamedTextColor.BLUE)));
        clear.setItemMeta(clearMeta);
        inv.setItem(PATTERN_CLEAR_SLOT, clear);

        if (clampedPage + 1 < totalPages) {
            ItemStack next = new ItemStack(Material.ARROW);
            ItemMeta nextMeta = next.getItemMeta();
            nextMeta.displayName(Component.text("Next Page", NamedTextColor.GREEN));
            next.setItemMeta(nextMeta);
            inv.setItem(PATTERN_NEXT_PAGE_SLOT, next);
        }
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

    private Component patternText(Pattern pattern) {
        Component component = Component.empty();
        String text = pattern.displayName();
        List<NamedTextColor> colors = pattern.colors();

        for (int i = 0; i < text.length(); i++) {
            component = component.append(
                    Component.text(
                            String.valueOf(text.charAt(i)),
                            colors.get(i % colors.size())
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

    private void applyPattern(Player player, Pattern pattern) {

        removeGlow(player);
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = pattern.teamId() + "_glow";
        Team team = scoreboard.getTeam(teamName);

        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }

        int index = patternIndexes.getOrDefault(pattern.teamId(), 0);
        team.color(pattern.colors().get(index));
        team.setAllowFriendlyFire(true);
        team.addEntry(player.getName());
        player.setGlowing(true);

        if (pattern.colors().size() > 1) {
            startPatternTask();
        }
    }

    private void startPatternTask() {
        if (patternTask != null) {
            return;
        }

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        boolean anyActive = false;

        for (Pattern pattern : patterns.values()) {
            if (pattern.colors().size() <= 1) {
                continue;
            }

            Team team = scoreboard.getTeam(pattern.teamId() + "_glow");
            if (team != null && !team.getEntries().isEmpty()) {
                anyActive = true;
                break;
            }
        }

        if (!anyActive) {
            return;
        }

        patternTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Pattern pattern : patterns.values()) {
                if (pattern.colors().size() <= 1) {
                    continue;
                }

                Team team = scoreboard.getTeam(pattern.teamId() + "_glow");
                if (team == null || team.getEntries().isEmpty()) {
                    continue;
                }

                int index = patternIndexes.getOrDefault(pattern.teamId(), 0) + 1;
                if (index >= pattern.colors().size()) {
                    index = 0;
                }
                patternIndexes.put(pattern.teamId(), index);
                team.color(pattern.colors().get(index));
            }
        }, 1L, 10L);
    }

    private void stopPatternTaskIfIdle() {
        if (patternTask == null) {
            return;
        }

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        for (Pattern pattern : patterns.values()) {
            if (pattern.colors().size() <= 1) {
                continue;
            }

            Team team = scoreboard.getTeam(pattern.teamId() + "_glow");
            if (team != null && !team.getEntries().isEmpty()) {
                return;
            }
        }
        patternTask.cancel();
        patternTask = null;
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
            }
        }
        remove.forEach(Team::unregister);
        player.setGlowing(false);
        stopPatternTaskIfIdle();
    }

    @EventHandler
    public void inventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        InventoryHolder holder = event.getView().getTopInventory().getHolder();

        if (holder instanceof MainGUIHolder) {
            handleMainGUIClick(event, player);
        } else if (holder instanceof PatternsGUIHolder patternsHolder) {
            handlePatternsGUIClick(event, player, patternsHolder.page());
        }
    }

    private void handleMainGUIClick(InventoryClickEvent event, Player player) {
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

        if (slot == PATTERN_SLOT) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            Bukkit.getScheduler().runTask(this, () -> openPatternsGUI(player, 0));
            return;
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

    private void handlePatternsGUIClick(InventoryClickEvent event, Player player, int page) {
        if (event.getRawSlot() >= event.getView().getTopInventory().getSize()) {
            return;
        }

        event.setCancelled(true);
        int slot = event.getRawSlot();

        if (slot == PATTERN_BACK_SLOT) {
            Bukkit.getScheduler().runTask(this, () -> openGUI(player));
            return;
        }

        if (slot == PATTERN_NEXT_PAGE_SLOT) {
            Bukkit.getScheduler().runTask(this, () -> openPatternsGUI(player, page + 1));
            return;
        }

        if (slot == PATTERN_CLEAR_SLOT) {
            if (!hasPermission(player, SELF_PERMISSION)) {
                return;
            }

            removeGlow(player);
            Bukkit.getScheduler().runTask(this, () -> openPatternsGUI(player, page));
            return;
        }

        int gridIndex = PATTERN_GRID_SLOTS.indexOf(slot);
        if (gridIndex == -1) {
            return;
        }

        List<Pattern> patternList = new ArrayList<>(patterns.values());
        int patternIndex = page * PATTERNS_PER_PAGE + gridIndex;

        if (patternIndex >= patternList.size()) {
            return;
        }

        if (!hasPermission(player, SELF_PERMISSION)) {
            return;
        }

        Pattern pattern = patternList.get(patternIndex);

        if (getActiveColor(player).equals(pattern.teamId())) {
            removeGlow(player);
        } else {
            applyPattern(player, pattern);
        }

        Bukkit.getScheduler().runTask(this, () -> openPatternsGUI(player, page));
    }

    @EventHandler
    public void inventoryDrag(InventoryDragEvent event) {
        InventoryHolder holder = event.getView().getTopInventory().getHolder();

        if (holder instanceof MainGUIHolder || holder instanceof PatternsGUIHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void join(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();

        for (Team team : scoreboard.getTeams()) {

            if (team.hasEntry(player.getName())
                    && team.getName().endsWith("_glow")) {

                player.setGlowing(true);

                String id = team.getName().replace("_glow", "").toLowerCase();
                Pattern pattern = patterns.get(id);

                if (pattern != null && pattern.colors().size() > 1) {
                    startPatternTask();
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

        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {

            if (!hasPermission(sender, RELOAD_PERMISSION)) {
                sender.sendMessage(Component.text(
                        "You do not have permission.",
                        NamedTextColor.RED
                ));
                return true;
            }

            if (patternTask != null) {
                patternTask.cancel();
                patternTask = null;
            }

            patterns.clear();
            patternIndexes.clear();
            loadPatterns();
            startPatternTask();

            sender.sendMessage(Component.text(
                    "Glowing patterns reloaded.",
                    NamedTextColor.GREEN
            ));

            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("help")) {

            sender.sendMessage(Component.text("/glowing - open menu", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing <color|pattern>", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing <color|pattern> <player>", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing clear", NamedTextColor.WHITE));
            sender.sendMessage(Component.text("/glowing reload", NamedTextColor.WHITE));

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

            Pattern pattern = patterns.get(args[0].toLowerCase());

            if (pattern != null) {
                applyPattern(target, pattern);

                sender.sendMessage(
                        Component.text("Applied ", NamedTextColor.GREEN)
                                .append(patternText(pattern))
                                .append(Component.text(
                                        " glow to " + target.getName(),
                                        NamedTextColor.GREEN
                                ))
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

            Pattern pattern = patterns.get(args[0].toLowerCase());

            if (pattern != null) {
                applyPattern(player, pattern);

                player.sendMessage(
                        Component.text("Glow set to ", NamedTextColor.GREEN)
                                .append(patternText(pattern))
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

            for (Pattern pattern : patterns.values()) {
                list.add(pattern.teamId());
            }

            list.add("clear");
            list.add("reload");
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
        if (patternTask != null) {
            patternTask.cancel();
            patternTask = null;
        }
    }
}