package cn.bamgdam.rankboard;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/** Rate-limited asynchronous cache for vanilla JSON statistic files. */
final class StatReader {
    private static final Map<UUID, StatSnapshot> CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> SOURCE_MODIFIED = new ConcurrentHashMap<>();
    private static final Set<String> FOOD_ITEMS = ConcurrentHashMap.newKeySet();
    private static final Set<String> BLOCK_ITEMS = ConcurrentHashMap.newKeySet();
    private static final Set<String> BLOCK_IDS = ConcurrentHashMap.newKeySet();
    private static final Set<String> REDSTONE_COMPONENT_ITEMS = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger PROCESSED = new AtomicInteger();
    private static final AtomicInteger TOTAL = new AtomicInteger();
    private static final AtomicLong GENERATION = new AtomicLong();
    private static final AtomicLong PERIOD_DATA_REVISION = new AtomicLong();
    private static volatile List<Item> counterItems = List.of();
    private static volatile List<Block> counterBlocks = List.of();
    private static volatile List<Item> foodCounterItems = List.of();
    private static volatile List<Item> blockCounterItems = List.of();
    private static volatile List<Item> redstoneCounterItems = List.of();
    private static final int PERSISTENT_CACHE_SCHEMA = 4;
    private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "RankBoard-HistoryLoader");
        thread.setDaemon(true);
        return thread;
    });
    private static final long CACHE_SAVE_COALESCE_MILLIS = 1000L;
    private static final Object SAVE_REQUEST_LOCK = new Object();
    private static final Object CACHE_WRITE_LOCK = new Object();
    private static final ScheduledExecutorService CACHE_WRITER = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "RankBoard-CacheWriter");
        thread.setDaemon(true);
        return thread;
    });
    private static ScheduledFuture<?> pendingSave;
    private static MinecraftServer pendingSaveServer;
    private static long saveTicket;
    private static volatile Future<?> warmupTask;
    private static volatile boolean ready;
    private static volatile boolean persistentCacheLoaded;
    private static volatile boolean loadedFromPersistentCacheOnly;

    private StatReader() { }

    static void initialize(MinecraftServer server) {
        PERIOD_DATA_REVISION.incrementAndGet();
        Future<?> oldTask = warmupTask;
        if (oldTask != null) oldTask.cancel(true);
        warmupTask = null;
        ready = false;
        loadedFromPersistentCacheOnly = false;
        PROCESSED.set(0); TOTAL.set(0); CACHE.clear(); SOURCE_MODIFIED.clear(); prepareItemSets();
        persistentCacheLoaded = loadPersistentCache(server);
        if (!persistentCacheLoaded) { startWarmup(server); return; }
        ready = true;
        loadedFromPersistentCacheOnly = true;
        TOTAL.set(CACHE.size()); PROCESSED.set(CACHE.size());
        RankBoardMod.LOGGER.info("Loaded persistent history cache: {} player files; skipping startup stat scan", CACHE.size());
    }

    static void startWarmup(MinecraftServer server) {
        PERIOD_DATA_REVISION.incrementAndGet();
        long generation = GENERATION.incrementAndGet();
        Future<?> oldTask = warmupTask;
        if (oldTask != null) oldTask.cancel(true);
        ready = false;
        PROCESSED.set(0);
        TOTAL.set(0);
        CACHE.clear();
        SOURCE_MODIFIED.clear();
        prepareItemSets();
        persistentCacheLoaded = loadPersistentCache(server);
        // Persisted values are preview-only until every source file is verified.
        int filesPerSecond = RankBoardConfig.get().historyFilesPerSecond;
        warmupTask = LOADER.submit(() -> warmup(server, generation, filesPerSecond));
    }

    static void stopWarmup() {
        GENERATION.incrementAndGet();
        Future<?> task = warmupTask;
        if (task != null) task.cancel(true);
        warmupTask = null;
        ready = false;
        persistentCacheLoaded = false;
    }

    static void capturePlayer(MinecraftServer server, ServerPlayer player) {
        StatSnapshot snapshot = fromPlayer(player);
        UUID uuid = player.getUUID();
        CACHE.put(uuid, snapshot);
        Path path = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(uuid + ".json");
        SOURCE_MODIFIED.put(uuid, modifiedTime(path));
        savePersistentCache(server);
        WebDashboard.invalidateRankings();
    }

    static void reloadPlayer(MinecraftServer server, UUID uuid) {
        long generation = GENERATION.get();
        LOADER.submit(() -> {
            try { Thread.sleep(1000); } catch (InterruptedException exception) { Thread.currentThread().interrupt(); return; }
            if (generation != GENERATION.get()) return;
            Map<UUID, String> names = readKnownNames(server);
            Path path = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(uuid + ".json");
            long modified = modifiedTime(path);
            // Keep the disconnect-time in-memory snapshot until the vanilla file
            // actually advances; an unchanged file is older than the captured value.
            if (modified == SOURCE_MODIFIED.getOrDefault(uuid, -1L)) return;
            readSnapshot(path, names).ifPresent(snapshot -> {
                CACHE.put(uuid, snapshot);
                SOURCE_MODIFIED.put(uuid, modified);
                savePersistentCache(server);
                WebDashboard.invalidateRankings();
            });
        });
    }

    static Map<UUID, StatSnapshot> cacheSnapshot() {
        return new HashMap<>(CACHE);
    }

    static Future<?> submitComparison(Runnable task) {
        return LOADER.submit(task);
    }

    static Map<UUID, String> knownNamesForComparison(MinecraftServer server) {
        return readKnownNames(server);
    }

    static java.util.Optional<StatSnapshot> readComparisonSnapshot(Path path, Map<UUID, String> names) {
        return readSnapshot(path, names);
    }

    static UUID uuidFromStatPathOrNull(Path path) {
        return uuidFromPathOrNull(path);
    }

    static StatFileVersion statFileVersion(Path path) {
        if (!Files.isRegularFile(path)) return new StatFileVersion(-1L, -1L);
        try {
            return new StatFileVersion(Files.getLastModifiedTime(path).toMillis(), Files.size(path));
        } catch (IOException exception) {
            return new StatFileVersion(-1L, -1L);
        }
    }

    static boolean applyComparison(MinecraftServer server, Map<UUID, StatSnapshot> expectedCache,
                                   Map<UUID, StatSnapshot> latestSnapshots,
                                   Map<UUID, StatFileVersion> sourceVersions) {
        if (!ready || isChecking() || latestSnapshots.isEmpty()) return false;
        for (Map.Entry<UUID, StatSnapshot> entry : latestSnapshots.entrySet()) {
            UUID uuid = entry.getKey();
            if (!java.util.Objects.equals(expectedCache.get(uuid), CACHE.get(uuid))) return false;

            Path path = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(uuid + ".json");
            ServerPlayer online = server.getPlayerList().getPlayer(uuid);
            if (online != null) {
                if (!fromPlayer(online).equals(entry.getValue())) return false;
            } else if (!java.util.Objects.equals(sourceVersions.get(uuid), statFileVersion(path))) {
                return false;
            }
        }

        for (Map.Entry<UUID, StatSnapshot> entry : latestSnapshots.entrySet()) {
            UUID uuid = entry.getKey();
            CACHE.put(uuid, entry.getValue());
            SOURCE_MODIFIED.put(uuid, statFileVersion(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)
                    .resolve(uuid + ".json")).modifiedMillis());
        }
        savePersistentCache(server);
        WebDashboard.invalidateRankings();
        return true;
    }

    static long periodDataRevision() { return PERIOD_DATA_REVISION.get(); }
    static List<Item> counterItems() { return counterItems; }
    static List<Block> counterBlocks() { return counterBlocks; }
    static List<Item> foodCounterItems() { return foodCounterItems; }
    static List<Item> blockCounterItems() { return blockCounterItems; }
    static List<Item> redstoneCounterItems() { return redstoneCounterItems; }

    static void updateName(UUID uuid, String name) {
        CACHE.computeIfPresent(uuid, (ignored, snapshot) -> new StatSnapshot(uuid, name, snapshot.values()));
    }

    static boolean isReady() { return ready; }
    static boolean isPersistentCacheLoaded() { return persistentCacheLoaded; }
    static boolean isLoadedFromPersistentCacheOnly() { return loadedFromPersistentCacheOnly; }
    static boolean isChecking() { return warmupTask != null && !warmupTask.isDone(); }
    static int processed() { return PROCESSED.get(); }
    static int totalFiles() { return TOTAL.get(); }
    static String progress() { return processed() + "/" + totalFiles(); }
    static long lastOnline(MinecraftServer server, UUID uuid) {
        if (server.getPlayerList().getPlayer(uuid) != null) return System.currentTimeMillis();
        return SOURCE_MODIFIED.getOrDefault(uuid, -1L);
    }

    static List<StatSnapshot> readAll(MinecraftServer server) { return readAll(server, null); }

    static List<StatSnapshot> readAll(MinecraftServer server, RankBoardMod.Metric onlyMetric) {
        Map<UUID, StatSnapshot> snapshots = new HashMap<>(CACHE);
        if (RankBoardConfig.get().modWhitelistEnabled) {
            snapshots.entrySet().removeIf(entry -> !RankBoardWhitelist.matches(server,
                    entry.getKey(), entry.getValue().name()));
        }
        // Live handlers are already in memory and are always newer than files on disk.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (RankBoardConfig.get().modWhitelistEnabled
                    && !RankBoardWhitelist.matches(server, player.getUUID(), player.getName().getString())) continue;
            snapshots.put(player.getUUID(), fromPlayer(player, onlyMetric));
        }
        LeaderboardState state = LeaderboardState.get(server);
        List<StatSnapshot> results = new ArrayList<>(snapshots.size());
        for (StatSnapshot snapshot : snapshots.values()) {
            results.add(onlyMetric == null ? state.applyCustomMetrics(snapshot)
                    : state.applyCustomMetric(snapshot, onlyMetric));
        }
        return results;
    }

    private static void warmup(MinecraftServer server, long generation, int filesPerSecond) {
        ExecutorService scanPool = null;
        try {
            Map<UUID, String> names = readKnownNames(server);
            Set<UUID> whitelist = readWhitelistNames(server).keySet();
            Set<UUID> modWhitelist = RankBoardConfig.get().modWhitelistEnabled
                    ? RankBoardWhitelist.allowedUuids(names) : Set.of();
            Path directory = server.getWorldPath(LevelResource.PLAYER_STATS_DIR);
            List<Path> files;
            try (Stream<Path> stream = Files.isDirectory(directory) ? Files.list(directory) : Stream.empty()) {
            files = stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .filter(path -> uuidFromPathOrNull(path) != null)
                    .filter(path -> !RankBoardConfig.get().modWhitelistEnabled
                            || modWhitelist.contains(uuidFromPath(path))).toList();
            }
            files = new ArrayList<>(files);
            files.sort(Comparator.comparing((Path path) -> !whitelist.contains(uuidFromPath(path))).thenComparing(Path::toString));
            TOTAL.set(files.size());
            long delayMillis = Math.max(1, 1000L / filesPerSecond);
            int scanThreads = resolvedScanThreads();
            RankBoardMod.LOGGER.info(
                    "Checking history cache: {} files at up to {} files/second per thread using {} threads "
                            + "({} files/second total, persistent cache: {})",
                    files.size(), filesPerSecond, scanThreads, effectiveScanRate(),
                    persistentCacheLoaded ? "loaded" : "not found");
            Set<UUID> present = ConcurrentHashMap.newKeySet();
            List<Future<?>> scans = new ArrayList<>(files.size());
            scanPool = Executors.newFixedThreadPool(scanThreads, runnable -> {
                Thread thread = new Thread(runnable, "RankBoard-HistoryScanner");
                thread.setDaemon(true);
                return thread;
            });
            for (Path file : files) {
                if (generation != GENERATION.get() || Thread.currentThread().isInterrupted()) return;
                scans.add(scanPool.submit(() -> {
                    if (generation != GENERATION.get() || Thread.currentThread().isInterrupted()) return;
                    UUID uuid = uuidFromPath(file);
                    present.add(uuid);
                    try {
                        long modified = modifiedTime(file);
                        if (!CACHE.containsKey(uuid) || SOURCE_MODIFIED.getOrDefault(uuid, -1L) != modified) {
                            readSnapshot(file, names).ifPresent(snapshot -> {
                                CACHE.put(snapshot.uuid(), snapshot);
                                SOURCE_MODIFIED.put(snapshot.uuid(), modified);
                            });
                        }
                    } finally {
                        if (generation == GENERATION.get()) PROCESSED.incrementAndGet();
                    }
                    if (generation == GENERATION.get() && !Thread.currentThread().isInterrupted()) {
                        try {
                            Thread.sleep(delayMillis);
                        } catch (InterruptedException exception) {
                            Thread.currentThread().interrupt();
                        }
                    }
                }));
            }
            for (Future<?> scan : scans) scan.get();
            if (generation != GENERATION.get()) return;
            CACHE.keySet().removeIf(uuid -> !present.contains(uuid));
            SOURCE_MODIFIED.keySet().removeIf(uuid -> !present.contains(uuid));
            ready = true;
            persistentCacheLoaded = true;
            savePersistentCache(server);
            RankBoardMod.LOGGER.info("History cache ready: {} player files loaded", CACHE.size());
            server.execute(() -> {
                LeaderboardState.get(server).rollPeriods(server);
                BoardService.restoreGlobal(server);
                for (var player : server.getPlayerList().getPlayers()) BoardService.restore(player);
                BoardService.refreshAll(server);
                WebDashboard.invalidateRankings();
            });
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (Exception exception) {
            RankBoardMod.LOGGER.error("History cache warmup failed at {}", progress(), exception);
        } finally {
            if (scanPool != null) scanPool.shutdownNow();
        }
    }

    static int resolvedScanThreads() {
        int processorLimit = Math.max(1, Runtime.getRuntime().availableProcessors() / 2);
        int configured = RankBoardConfig.get().historyScanThreads;
        return configured <= 0 ? processorLimit : Math.min(configured, processorLimit);
    }

    static long effectiveScanRate() {
        return (long) RankBoardConfig.get().historyFilesPerSecond * resolvedScanThreads();
    }

    private static boolean loadPersistentCache(MinecraftServer server) {
        Path path = persistentCachePath(server);
        Path legacy = legacyPersistentCachePath(server);
        boolean migrated = false;
        if (!Files.isRegularFile(path) && Files.isRegularFile(legacy)) {
            try {
                Files.createDirectories(path.getParent());
                Path temporary = path.resolveSibling(path.getFileName() + ".migration.tmp");
                Files.copy(legacy, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                try {
                    Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                    Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                migrated = true;
            } catch (IOException exception) {
                RankBoardMod.LOGGER.warn("Could not migrate legacy history cache {} to {}", legacy, path, exception);
                return false;
            }
        }
        if (!Files.isRegularFile(path)) return false;
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (!root.has("schema") || root.get("schema").getAsInt() != PERSISTENT_CACHE_SCHEMA
                    || !root.has("complete") || !root.get("complete").getAsBoolean()) {
                rollbackMigratedCache(path, migrated);
                return false;
            }
            Map<UUID, String> knownNames = readKnownNames(server);
            for (JsonElement element : root.getAsJsonArray("players")) {
                if (!element.isJsonObject()) continue;
                JsonObject entry = element.getAsJsonObject();
                UUID uuid = UUID.fromString(entry.get("uuid").getAsString());
                String name = knownNames.getOrDefault(uuid, entry.get("name").getAsString());
                if (RankBoardConfig.get().modWhitelistEnabled
                        && !RankBoardWhitelist.matches(server, uuid, name)) continue;
                Map<RankBoardMod.Metric, Long> values = new EnumMap<>(RankBoardMod.Metric.class);
                JsonObject storedValues = entry.getAsJsonObject("values");
                for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) {
                    JsonElement value = storedValues.get(metric.command);
                    values.put(metric, value == null ? 0L : value.getAsLong());
                }
                CACHE.put(uuid, new StatSnapshot(uuid, name, values));
                SOURCE_MODIFIED.put(uuid, entry.get("modified").getAsLong());
            }
            if (CACHE.isEmpty() && root.getAsJsonArray("players").size() > 0) {
                rollbackMigratedCache(path, migrated);
                return false;
            }
            if (migrated) {
                try {
                    Files.deleteIfExists(legacy);
                } catch (IOException exception) {
                    RankBoardMod.LOGGER.warn("Could not delete migrated legacy history cache {}", legacy, exception);
                }
            }
            RankBoardMod.LOGGER.info("Loaded persistent history cache: {} player files", CACHE.size());
            return true;
        } catch (Exception exception) {
            CACHE.clear();
            SOURCE_MODIFIED.clear();
            rollbackMigratedCache(path, migrated);
            RankBoardMod.LOGGER.warn("Could not load persistent history cache {}; rebuilding it", path, exception);
            return false;
        }
    }

    private static void rollbackMigratedCache(Path path, boolean migrated) {
        if (!migrated) return;
        try { Files.deleteIfExists(path); }
        catch (IOException exception) { RankBoardMod.LOGGER.warn("Could not remove invalid migrated cache {}", path, exception); }
    }

    private static void savePersistentCache(MinecraftServer server) {
        if (!ready) return;
        synchronized (SAVE_REQUEST_LOCK) {
            if (pendingSave != null && !pendingSave.isDone() && pendingSaveServer == server) return;
            if (pendingSave != null) pendingSave.cancel(false);
            pendingSaveServer = server;
            long ticket = ++saveTicket;
            long generation = GENERATION.get();
            pendingSave = CACHE_WRITER.schedule(() -> {
                synchronized (SAVE_REQUEST_LOCK) {
                    if (ticket != saveTicket) return;
                    pendingSave = null;
                    pendingSaveServer = null;
                }
                writePersistentCache(server, generation);
            }, CACHE_SAVE_COALESCE_MILLIS, TimeUnit.MILLISECONDS);
        }
    }

    /** Finish the last complete cache before a server is stopped or replaced. */
    static void flushPersistentCache(MinecraftServer server) {
        synchronized (SAVE_REQUEST_LOCK) {
            ++saveTicket;
            if (pendingSave != null) pendingSave.cancel(false);
            pendingSave = null;
            pendingSaveServer = null;
        }
        if (ready) for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            StatSnapshot snapshot = fromPlayer(player);
            CACHE.put(snapshot.uuid(), snapshot);
            SOURCE_MODIFIED.put(snapshot.uuid(), modifiedTime(server.getWorldPath(LevelResource.PLAYER_STATS_DIR)
                    .resolve(snapshot.uuid() + ".json")));
        }
        writePersistentCache(server, GENERATION.get());
    }

    private static void writePersistentCache(MinecraftServer server, long generation) {
        synchronized (CACHE_WRITE_LOCK) {
            if (!ready || generation != GENERATION.get()) return;
            writePersistentCacheLocked(server, generation);
        }
    }

    private static void writePersistentCacheLocked(MinecraftServer server, long generation) {
        Path path = persistentCachePath(server);
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("schema", PERSISTENT_CACHE_SCHEMA);
            root.addProperty("complete", true);
            com.google.gson.JsonArray players = new com.google.gson.JsonArray();
            CACHE.values().stream().sorted(Comparator.comparing(snapshot -> snapshot.uuid().toString())).forEach(snapshot -> {
                JsonObject entry = new JsonObject();
                entry.addProperty("uuid", snapshot.uuid().toString());
                entry.addProperty("name", snapshot.name());
                entry.addProperty("modified", SOURCE_MODIFIED.getOrDefault(snapshot.uuid(), -1L));
                JsonObject values = new JsonObject();
                for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) {
                    values.addProperty(metric.command, snapshot.value(metric));
                }
                entry.add("values", values);
                players.add(entry);
            });
            root.add("players", players);
            try (var writer = Files.newBufferedWriter(temporary)) { writer.write(root.toString()); }
            if (!ready || generation != GENERATION.get()) {
                Files.deleteIfExists(temporary);
                return;
            }
            try {
                Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            RankBoardMod.LOGGER.warn("Could not save persistent history cache {}", path, exception);
        }
    }

    private static Path persistentCachePath(MinecraftServer server) {
        return RankBoardConfig.configDirectory(server).resolve("rankboard-history-cache.json");
    }

    private static Path legacyPersistentCachePath(MinecraftServer server) {
        return server.getServerDirectory().resolve("rankboard-history-cache.json");
    }

    private static long modifiedTime(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException exception) { return -1L; }
    }

    private static java.util.Optional<StatSnapshot> readSnapshot(Path path, Map<UUID, String> names) {
        if (!Files.isRegularFile(path)) return java.util.Optional.empty();
        try {
            UUID uuid = uuidFromPath(path);
            try (Reader reader = Files.newBufferedReader(path)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject stats = root.has("stats") ? root.getAsJsonObject("stats") : new JsonObject();
                String name = names.getOrDefault(uuid, "unknown_" + uuid.toString().substring(0, 8));
                return java.util.Optional.of(new StatSnapshot(uuid, name, readValues(stats)));
            }
        } catch (IllegalArgumentException | IOException | IllegalStateException exception) {
            RankBoardMod.LOGGER.debug("Skipping unreadable statistic file {}", path, exception);
            return java.util.Optional.empty();
        }
    }

    static Map<UUID, String> readWhitelistNames(MinecraftServer server) {
        return readProfileNames(server.getServerDirectory().resolve("whitelist.json"));
    }

    private static Map<UUID, String> readKnownNames(MinecraftServer server) {
        Map<UUID, String> names = readProfileNames(server.getServerDirectory().resolve("usercache.json"));
        names.putAll(readWhitelistNames(server));
        return names;
    }

    private static Map<UUID, String> readProfileNames(Path path) {
        Map<UUID, String> names = new HashMap<>();
        if (!Files.isRegularFile(path)) return names;
        try (Reader reader = Files.newBufferedReader(path)) {
            for (JsonElement element : JsonParser.parseReader(reader).getAsJsonArray()) {
                if (!element.isJsonObject()) continue;
                JsonObject entry = element.getAsJsonObject();
                names.put(UUID.fromString(entry.get("uuid").getAsString()), entry.get("name").getAsString());
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException | NullPointerException ignored) { }
        return names;
    }

    private static UUID uuidFromPath(Path path) {
        String fileName = path.getFileName().toString();
        return UUID.fromString(fileName.substring(0, fileName.length() - 5));
    }

    private static UUID uuidFromPathOrNull(Path path) {
        try { return uuidFromPath(path); }
        catch (IllegalArgumentException exception) { return null; }
    }

    static synchronized void ensureItemSetsReady() {
        if (LiveStatIndex.generation() == 0) prepareItemSets();
    }

    private static synchronized void prepareItemSets() {
        FOOD_ITEMS.clear();
        BLOCK_ITEMS.clear();
        BLOCK_IDS.clear();
        REDSTONE_COMPONENT_ITEMS.clear();
        counterBlocks = BuiltInRegistries.BLOCK.stream().toList();
        counterItems = BuiltInRegistries.ITEM.stream().toList();
        List<Item> food = new ArrayList<>();
        List<Item> placed = new ArrayList<>();
        List<Item> redstone = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            BLOCK_IDS.add(RegistryKeyCompat.id(BuiltInRegistries.BLOCK, block));
        }
        for (Item item : BuiltInRegistries.ITEM) {
            String id = RegistryKeyCompat.id(BuiltInRegistries.ITEM, item);
            if (ComponentLookupCompat.has(item.components(), DataComponents.FOOD)) { FOOD_ITEMS.add(id); food.add(item); }
            if (item instanceof BlockItem) { BLOCK_ITEMS.add(id); placed.add(item); }
            if (RankBoardMod.isRedstoneComponent(item)) { REDSTONE_COMPONENT_ITEMS.add(id); redstone.add(item); }
        }
        foodCounterItems = List.copyOf(food);
        blockCounterItems = List.copyOf(placed);
        redstoneCounterItems = List.copyOf(redstone);
        LiveStatIndex.rebuild(counterBlocks, counterItems, foodCounterItems, blockCounterItems, redstoneCounterItems);
    }

    static StatSnapshot fromPlayer(ServerPlayer player) { return fromPlayer(player, null); }

    static StatSnapshot fromPlayer(ServerPlayer player, RankBoardMod.Metric onlyMetric) {
        Map<RankBoardMod.Metric, Long> values = new EnumMap<>(RankBoardMod.Metric.class);
        if (onlyMetric != null) {
            values.put(onlyMetric, LeaderboardReadScope.read(player, onlyMetric));
        } else {
            for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) {
                try { values.put(metric, LeaderboardReadScope.read(player, metric)); }
                catch (RuntimeException exception) {
                    RankBoardMod.LOGGER.warn("Failed to read live {} statistic for {}", metric.command,
                            player.getName().getString(), exception);
                    values.put(metric, 0L);
                }
            }
        }
        return new StatSnapshot(player.getUUID(), player.getName().getString(), values);
    }

    private static Map<RankBoardMod.Metric, Long> readValues(JsonObject stats) {
        Map<RankBoardMod.Metric, Long> values = new EnumMap<>(RankBoardMod.Metric.class);
        for (RankBoardMod.Metric metric : RankBoardMod.Metric.values()) values.put(metric, readValue(stats, metric));
        return values;
    }

    private static long readValue(JsonObject stats, RankBoardMod.Metric metric) {
        return switch (metric) {
            case FOOD -> sumMatching(stats, "minecraft:used", FOOD_ITEMS);
            case PLACED -> sumMatching(stats, "minecraft:used", BLOCK_ITEMS);
            case MINED -> sumMatching(stats, "minecraft:mined", BLOCK_IDS);
            case JUMPS -> stat(stats, "minecraft:custom", "minecraft:jump");
            case BREEDING -> stat(stats, "minecraft:custom", "minecraft:animals_bred");
            case BEDROCK_BROKEN, AFK_TIME -> 0L;
            case KILLS -> stat(stats, "minecraft:custom", "minecraft:mob_kills") + stat(stats, "minecraft:custom", "minecraft:player_kills");
            case PVP_KILLS -> stat(stats, "minecraft:custom", "minecraft:player_kills");
            case DEATHS -> stat(stats, "minecraft:custom", "minecraft:deaths");
            case TRADES -> stat(stats, "minecraft:custom", "minecraft:traded_with_villager");
            case PLAY_TIME -> stat(stats, "minecraft:custom", "minecraft:play_time");
            case ELYTRA_DISTANCE -> stat(stats, "minecraft:custom", "minecraft:aviate_one_cm");
            case FISHING -> stat(stats, "minecraft:custom", "minecraft:fish_caught");
            case DAMAGE_TAKEN -> stat(stats, "minecraft:custom", "minecraft:damage_taken");
            case DAMAGE_DEALT -> stat(stats, "minecraft:custom", "minecraft:damage_dealt");
            case DROPPED -> sum(stats, "minecraft:dropped");
            case PICKED_UP -> sum(stats, "minecraft:picked_up");
            case CRAFTED -> sum(stats, "minecraft:crafted");
            case REDSTONE_PLACED -> sumMatching(stats, "minecraft:used", REDSTONE_COMPONENT_ITEMS);
        };
    }

    private static long sum(JsonObject stats, String group) {
        long result = 0;
        for (Map.Entry<String, JsonElement> entry : object(stats, group).entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) result += value.getAsLong();
        }
        return result;
    }

    private static long sumMatching(JsonObject stats, String group, Set<String> acceptedIds) {
        long result = 0;
        for (Map.Entry<String, JsonElement> entry : object(stats, group).entrySet()) {
            if (acceptedIds.contains(entry.getKey())) result += entry.getValue().getAsLong();
        }
        return result;
    }

    private static long stat(JsonObject stats, String group, String key) {
        JsonElement value = object(stats, group).get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : 0;
    }

    private static JsonObject object(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
    }
}

record StatFileVersion(long modifiedMillis, long size) { }

record StatSnapshot(UUID uuid, String name, Map<RankBoardMod.Metric, Long> values) {
    long value(RankBoardMod.Metric metric) { return values.getOrDefault(metric, 0L); }
    static StatSnapshot fromPlayer(ServerPlayer player) { return StatReader.fromPlayer(player); }
}
