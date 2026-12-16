package com.hayzee;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public class YamlStorage implements GlowingStorage {

    private static final int WRITE_SECONDS = 3;
    private final Path file;
    private final Logger logger;
    private final Map<UUID, String> saved = new ConcurrentHashMap<>();
    private final AtomicBoolean changed = new AtomicBoolean(false);
    private final ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor();

    public YamlStorage(Path file, Logger logger) throws IOException, InvalidConfigurationException {
        this.file = file;
        this.logger = logger;
        readFile();
        writer.scheduleWithFixedDelay(this::writeFile, WRITE_SECONDS, WRITE_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public String load(UUID uuid) {
        return saved.get(uuid);
    }

    @Override
    public void save(UUID uuid, String choice) {
        saved.put(uuid, choice);
        changed.set(true);
    }

    @Override
    public void delete(UUID uuid) {
        saved.remove(uuid);
        changed.set(true);
    }

    @Override
    public boolean importsOldTeams() {
        return true;
    }

    @Override
    public void close() {
        writer.shutdown();

        try {
            if (!writer.awaitTermination(5, TimeUnit.SECONDS)) {
                logger.warning("data.yml was still being written during shutdown.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        writeFile();
    }

    private void readFile() throws IOException, InvalidConfigurationException {
        if (!Files.exists(file)) {
            return;
        }

        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file.toFile());
        ConfigurationSection players = yaml.getConfigurationSection("players");

        if (players == null) {
            return;
        }

        for (String key : players.getKeys(false)) {
            String choice = players.getString(key);

            if (choice == null) {
                continue;
            }

            try {
                saved.put(UUID.fromString(key), choice);
            } catch (IllegalArgumentException e) {
                logger.warning("Skipping invalid player id in data.yml: " + key);
            }
        }
    }

    private synchronized void writeFile() {
        if (!changed.getAndSet(false)) {
            return;
        }

        try {
            YamlConfiguration yaml = new YamlConfiguration();
            saved.forEach((uuid, choice) -> yaml.set("players." + uuid, choice));

            Files.createDirectories(file.getParent());
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(temp, yaml.saveToString());
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            changed.set(true);
            logger.log(Level.SEVERE, "Could not save data.yml, will try again.", e);
        }
    }
}