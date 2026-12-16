package com.hayzee;

import java.util.UUID;

public interface GlowingStorage {
    String load(UUID uuid) throws Exception;
    void save(UUID uuid, String choice) throws Exception;
    void delete(UUID uuid) throws Exception;
    boolean importsOldTeams();
    void close();
}