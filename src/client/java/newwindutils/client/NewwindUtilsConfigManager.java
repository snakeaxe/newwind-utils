package newwindutils.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import java.nio.file.Files;
import java.nio.file.Path;

public class NewwindUtilsConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("newwindutils-config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("newwindutils.json");

    private static NewwindUtilsConfig config;
    private static final ExecutorService WRITES = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Newwind settings writer");
        thread.setDaemon(true);
        return thread;
    });

    static {
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            WRITES.shutdown();
            try {
                if (!WRITES.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS))
                    LOGGER.warn("Settings writes still pending at shutdown");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    public static NewwindUtilsConfig get() {
        if (config == null) {
            load();
        }
        return config;
    }

    public static void load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                    config = GSON.fromJson(reader, NewwindUtilsConfig.class);
                    if (config == null) throw new java.io.IOException("Empty settings file");
                    config.clamp();
                }
            }
        } catch (Exception e) {
            JsonFiles.preserve(CONFIG_PATH);
            config = null;
            LOGGER.error("[NewWindUtils] Failed to load config, using defaults", e);
        }

        if (config == null) {
            config = new NewwindUtilsConfig();
        }

        // Migrate only the previous built-in placement. Custom positions are retained.
        if (config.selfHudX == 450 && config.selfHudY == 380) {
            config.selfHudX = -1;
            config.selfHudY = 10;
        }

        config.clamp();
        save();
    }

    public static void save() {
        saveAsync();
    }

    static CompletableFuture<Boolean> saveAsync() {
        if (config == null) {
            config = new NewwindUtilsConfig();
        }

        config.clamp();

        try {
            String snapshot = GSON.toJson(config);
            return CompletableFuture.supplyAsync(() -> {
                try {
                    JsonFiles.write(CONFIG_PATH, snapshot);
                    return true;
                } catch (Exception e) {
                    LOGGER.error("Failed to save settings", e);
                    return false;
                }
            }, WRITES);
        } catch (Exception e) {
            LOGGER.error("[NewWindUtils] Failed to save config", e);
            return CompletableFuture.completedFuture(false);
        }
    }

    public static void resetToDefaults() {
        var previous = get();
        config = new NewwindUtilsConfig();
        config.customItems = new java.util.ArrayList<>(previous.customItems);
        config.auctionReminders.addAll(previous.auctionReminders);
        config.dailyReadyAt.putAll(previous.dailyReadyAt);
        config.worldClocks.putAll(previous.worldClocks);
        config.areaSeen.putAll(previous.areaSeen);
        config.wardrobeSets.addAll(previous.wardrobeSets);
        config.wardrobeSelected = previous.wardrobeSelected;
        save();
    }
}
