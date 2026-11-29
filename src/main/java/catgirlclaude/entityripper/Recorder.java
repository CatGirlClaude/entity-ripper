package catgirlclaude.entityripper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class Recorder {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeSpecialFloatingPointValues().create();

    private static boolean active = false;
    private static Path sessionDir;
    private static int captures = 0;
    private static int intervalTicks = 0; // 0 = manual only
    private static int tickCounter = 0;
    private static final JsonArray index = new JsonArray();

    private Recorder() {}

    public static boolean isActive() { return active; }
    public static int captures() { return captures; }
    public static Path sessionDir() { return sessionDir; }
    public static Path root() { return FabricLoader.getInstance().getGameDir().resolve(".entityripper"); }

    public static void start(int intervalSeconds) throws Exception {
        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
        sessionDir = root().resolve("session_" + ts);
        Files.createDirectories(sessionDir);
        captures = 0;
        tickCounter = 0;
        intervalTicks = Math.max(0, intervalSeconds) * 20;
        while (index.size() > 0) index.remove(0);
        active = true;
    }

    public static void stop() {
        active = false;
        writeIndex();
    }

    public static int intervalSeconds() { return intervalTicks / 20; }

    /** Called every client tick; handles auto-snapshots. */
    public static void tick(Minecraft mc) {
        if (!active || intervalTicks <= 0 || mc.level == null) return;
        if (++tickCounter >= intervalTicks) {
            tickCounter = 0;
            try { snapshot(mc); } catch (Exception e) { System.err.println("[EntityRipper] " + e); }
        }
    }

    /** Takes one snapshot. Auto-starts a session if none is active. Returns a human summary. */
    public static String snapshot(Minecraft mc) throws Exception {
        ClientLevel level = mc.level;
        if (level == null) throw new IllegalStateException("Not in a world.");
        if (sessionDir == null || !active) {
            if (!active && sessionDir == null) start(0);
        }
        Files.createDirectories(sessionDir);

        JsonArray entities = new JsonArray();
        int excluded = 0;
        for (Entity e : level.entitiesForRendering()) {
            String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
            if (Config.isExcluded(typeId)) { excluded++; continue; }
            entities.add(describe(e, typeId, level));
        }

        JsonObject root = new JsonObject();
        root.addProperty("capturedAt", LocalDateTime.now().toString());
        root.addProperty("dimension", dimension(level));
        root.addProperty("gameTime", level.getGameTime());
        if (mc.player != null) {
            JsonObject p = new JsonObject();
            p.addProperty("x", mc.player.getX());
            p.addProperty("y", mc.player.getY());
            p.addProperty("z", mc.player.getZ());
            root.add("viewerPosition", p);
        }
        JsonArray ex = new JsonArray();
        Config.excluded().forEach(ex::add);
        root.add("excludedTypes", ex);
        root.addProperty("excludedCount", excluded);
        root.addProperty("entityCount", entities.size());
        root.add("entities", entities);

        captures++;
        String file = String.format("snapshot_%03d.json", captures);
        Files.writeString(sessionDir.resolve(file), GSON.toJson(root));

        JsonObject idx = new JsonObject();
        idx.addProperty("file", file);
        idx.addProperty("capturedAt", root.get("capturedAt").getAsString());
        idx.addProperty("dimension", dimension(level));
        idx.addProperty("entityCount", entities.size());
        index.add(idx);
        writeIndex();

        return "Snapshot #" + captures + ": " + entities.size() + " entities (" + excluded + " excluded) -> " + file;
    }

    private static void writeIndex() {
        if (sessionDir == null) return;
        try {
            JsonObject o = new JsonObject();
            o.addProperty("captureCount", captures);
            o.add("snapshots", index);
            Files.writeString(sessionDir.resolve("index.json"), GSON.toJson(o));
        } catch (Exception e) {
            System.err.println("[EntityRipper] index write failed: " + e);
        }
    }

    private static String dimension(ClientLevel level) {
        // ResourceKey#toString looks like "ResourceKey[minecraft:dimension / minecraft:overworld]"
        String s = level.dimension().toString();
        int slash = s.lastIndexOf("/ ");
        int end = s.lastIndexOf(']');
        return (slash >= 0 && end > slash) ? s.substring(slash + 2, end) : s;
    }

    private static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static JsonObject stackJson(ItemStack stack) {
        JsonObject o = new JsonObject();
        o.addProperty("item", itemId(stack));
        o.addProperty("count", stack.getCount());
        o.addProperty("displayName", stack.getHoverName().getString());
        return o;
    }

    private static JsonObject describe(Entity e, String typeId, ClientLevel level) {
        JsonObject o = new JsonObject();
        o.addProperty("type", typeId);
        o.addProperty("uuid", e.getUUID().toString());
        o.addProperty("networkId", e.getId());
        o.addProperty("name", e.getName().getString());
        if (e.getCustomName() != null) o.addProperty("customName", e.getCustomName().getString());

        JsonObject pos = new JsonObject();
        pos.addProperty("x", e.getX());
        pos.addProperty("y", e.getY());
        pos.addProperty("z", e.getZ());
        o.add("position", pos);
        o.addProperty("yaw", e.getYRot());
        o.addProperty("pitch", e.getXRot());

        Vec3 v = e.getDeltaMovement();
        JsonObject vel = new JsonObject();
        vel.addProperty("x", v.x);
        vel.addProperty("y", v.y);
        vel.addProperty("z", v.z);
        o.add("velocity", vel);

        o.addProperty("onGround", e.onGround());
        o.addProperty("invisible", e.isInvisible());
        o.addProperty("glowing", e.isCurrentlyGlowing());
        o.addProperty("ticksExisted", e.tickCount);

        JsonArray tags = new JsonArray();
        e.getTags().forEach(tags::add);
        o.add("tags", tags);

        if (e.getVehicle() != null) o.addProperty("vehicle", e.getVehicle().getUUID().toString());
        JsonArray passengers = new JsonArray();
        e.getPassengers().forEach(p -> passengers.add(p.getUUID().toString()));
        o.add("passengers", passengers);

        if (e instanceof LivingEntity le) {
            o.addProperty("health", le.getHealth());
            o.addProperty("maxHealth", le.getMaxHealth());
            o.add("mainHand", stackJson(le.getMainHandItem()));
            o.add("offHand", stackJson(le.getOffhandItem()));
        }
        if (e instanceof ItemEntity ie) {
            o.add("itemStack", stackJson(ie.getItem()));
        }

        if (Config.includeNbt()) {
            try {
                TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                e.saveWithoutId(out);
                o.addProperty("nbtSnbt", out.buildResult().toString());
            } catch (Throwable t) {
                o.addProperty("nbtError", String.valueOf(t));
            }
        }
        return o;
    }
}
