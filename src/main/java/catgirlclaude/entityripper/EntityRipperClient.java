package catgirlclaude.entityripper;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class EntityRipperClient implements ClientModInitializer {

    private static final SuggestionProvider<FabricClientCommandSource> ENTITY_TYPES = (ctx, builder) ->
        SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), builder);

    private static final SuggestionProvider<FabricClientCommandSource> EXCLUDED = (ctx, builder) ->
        SharedSuggestionProvider.suggest(Config.excluded(), builder);

    @Override
    public void onInitializeClient() {
        Config.load();
        ClientTickEvents.END_CLIENT_TICK.register(Recorder::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> register(dispatcher));
    }

    private static void msg(FabricClientCommandSource src, String s) {
        src.sendFeedback(Component.literal("[EntityRipper] " + s));
    }

    private static void register(CommandDispatcher<FabricClientCommandSource> d) {
        d.register(literal("entityripper")
            .then(literal("snapshot").executes(ctx -> {
                try {
                    msg(ctx.getSource(), Recorder.snapshot(Minecraft.getInstance()));
                } catch (Exception e) {
                    msg(ctx.getSource(), "Failed: " + e.getMessage());
                }
                return 1;
            }))
            .then(literal("start")
                .executes(ctx -> startSession(ctx.getSource(), 0))
                .then(argument("intervalSeconds", IntegerArgumentType.integer(1, 3600))
                    .executes(ctx -> startSession(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "intervalSeconds")))))
            .then(literal("stop").executes(ctx -> {
                if (!Recorder.isActive()) {
                    msg(ctx.getSource(), "Not currently recording.");
                    return 1;
                }
                Recorder.stop();
                msg(ctx.getSource(), "Stopped. " + Recorder.captures() + " snapshot(s) saved.");
                return 1;
            }))
            .then(literal("status").executes(ctx -> {
                if (Recorder.isActive()) {
                    msg(ctx.getSource(), "Recording to " + Recorder.sessionDir() + " — " + Recorder.captures()
                        + " snapshot(s), auto-interval: "
                        + (Recorder.intervalSeconds() == 0 ? "off" : Recorder.intervalSeconds() + "s"));
                } else {
                    msg(ctx.getSource(), "Not recording. Output folder: " + Recorder.root());
                }
                return 1;
            }))
            .then(literal("exclude")
                .then(literal("add").then(argument("type", StringArgumentType.greedyString())
                    .suggests(ENTITY_TYPES)
                    .executes(ctx -> {
                        String id = Config.normalize(StringArgumentType.getString(ctx, "type"));
                        msg(ctx.getSource(), Config.exclude(id) ? "Excluded " + id : id + " was already excluded");
                        return 1;
                    })))
                .then(literal("remove").then(argument("type", StringArgumentType.greedyString())
                    .suggests(EXCLUDED)
                    .executes(ctx -> {
                        String id = Config.normalize(StringArgumentType.getString(ctx, "type"));
                        msg(ctx.getSource(), Config.unexclude(id) ? "No longer excluding " + id : id + " wasn't excluded");
                        return 1;
                    })))
                .then(literal("list").executes(ctx -> {
                    var list = Config.excluded();
                    msg(ctx.getSource(), list.isEmpty() ? "Exclude list is empty." : "Excluded: " + String.join(", ", list));
                    return 1;
                }))
                .then(literal("clear").executes(ctx -> {
                    Config.clearExcluded();
                    msg(ctx.getSource(), "Exclude list cleared.");
                    return 1;
                })))
            .then(literal("nbt").then(argument("enabled", BoolArgumentType.bool()).executes(ctx -> {
                boolean v = BoolArgumentType.getBool(ctx, "enabled");
                Config.setIncludeNbt(v);
                msg(ctx.getSource(), "Full NBT/SNBT output " + (v ? "enabled" : "disabled"));
                return 1;
            })))
        );
    }

    private static int startSession(FabricClientCommandSource src, int interval) {
        try {
            Recorder.start(interval);
            msg(src, "Recording to " + Recorder.sessionDir()
                + (interval > 0 ? " (auto-snapshot every " + interval + "s)" : " — use /entityripper snapshot"));
        } catch (Exception e) {
            msg(src, "Failed to start: " + e.getMessage());
        }
        return 1;
    }
}
