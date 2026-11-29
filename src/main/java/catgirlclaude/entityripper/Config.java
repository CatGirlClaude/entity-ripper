package catgirlclaude.entityripper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/entityripper.json — the exclude list lives here. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class Data {
        List<String> excludedEntityTypes = new ArrayList<>();
        boolean includeNbt = true;
    }

    private static Data data = new Data();

    private Config() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("entityripper.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                Data d = GSON.fromJson(Files.readString(path()), Data.class);
                if (d != null) {
                    if (d.excludedEntityTypes == null) d.excludedEntityTypes = new ArrayList<>();
                    data = d;
                }
            } else {
                save();
            }
        } catch (Exception e) {
            System.err.println("[EntityRipper] Failed to load config: " + e);
        }
    }

    public static void save() {
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), GSON.toJson(data));
        } catch (Exception e) {
            System.err.println("[EntityRipper] Failed to save config: " + e);
        }
    }

    public static String normalize(String id) {
        id = id.trim().toLowerCase();
        return id.contains(":") ? id : "minecraft:" + id;
    }

    public static boolean isExcluded(String typeId) { return data.excludedEntityTypes.contains(typeId); }
    public static List<String> excluded() { return List.copyOf(data.excludedEntityTypes); }

    public static boolean exclude(String id) {
        if (id == null || id.trim().isEmpty()) return false;
        id = normalize(id);
        if (data.excludedEntityTypes.contains(id)) return false;
        data.excludedEntityTypes.add(id);
        save();
        return true;
    }

    public static boolean unexclude(String id) {
        boolean removed = data.excludedEntityTypes.remove(normalize(id));
        if (removed) save();
        return removed;
    }

    public static void clearExcluded() { data.excludedEntityTypes.clear(); save(); }

    public static boolean includeNbt() { return data.includeNbt; }
    public static void setIncludeNbt(boolean v) { data.includeNbt = v; save(); }
}
