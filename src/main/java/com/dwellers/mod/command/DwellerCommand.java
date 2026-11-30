package com.dwellers.mod.command;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.entity.FranciscoDwellerEntity;
import com.dwellers.mod.entity.HorrorDirector;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;
import java.util.List;

@Mod.EventBusSubscriber(modid = DwellersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class DwellerCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("thedwellers")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("force")
                        .then(Commands.argument("dweller", ResourceLocationArgument.id())
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> forceSpawn(ctx, ResourceLocationArgument.getId(ctx, "dweller"),
                                                EntityArgument.getPlayers(ctx, "targets"))))))
                .then(Commands.literal("tension")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("value", FloatArgumentType.floatArg(0, 1))
                                        .executes(ctx -> setTension(ctx, EntityArgument.getPlayers(ctx, "targets"),
                                                FloatArgumentType.getFloat(ctx, "value"))))))
                .then(Commands.literal("cooldown")
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(0, 48000))
                                .executes(ctx -> setCooldown(ctx, IntegerArgumentType.getInteger(ctx, "ticks")))))
                .then(Commands.literal("boss")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> forceBoss(ctx, EntityArgument.getPlayers(ctx, "targets")))))
                .then(Commands.literal("status")
                        .executes(DwellerCommand::status))
                .then(Commands.literal("debug")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> debug(ctx, EntityArgument.getPlayers(ctx, "targets")))))
        );
    }

    private static int forceSpawn(CommandContext<CommandSourceStack> ctx, ResourceLocation dwellerId,
                                   Collection<ServerPlayer> targets) {
        HorrorDirector.DwellerType type;
        String path = dwellerId.getPath().replace("_dweller", "");

        // Only accept ids from this mod: a substring match would happily accept
        // unrelated ids from other namespaces that happen to contain a name.
        if (!DwellersMod.MOD_ID.equals(dwellerId.getNamespace())) {
            ctx.getSource().sendFailure(Component.literal("Expected a dweller id in the " + DwellersMod.MOD_ID + " namespace"));
            return 0;
        }

        if (path.equals("francisco")) type = HorrorDirector.DwellerType.FRANCISCO;
        else if (path.equals("kauan")) type = HorrorDirector.DwellerType.KAUAN;
        else if (path.equals("enzo")) type = HorrorDirector.DwellerType.ENZO;
        else {
            ctx.getSource().sendFailure(Component.literal("Unknown dweller: " + dwellerId
                    + " (expected francisco, kauan or enzo)"));
            return 0;
        }

        ServerLevel level = ctx.getSource().getLevel();
        HorrorDirector director = HorrorDirector.get(level);

        for (ServerPlayer player : targets) {
            director.forceEvent(player, type);
            ctx.getSource().sendSuccess(
                    () -> Component.literal("Forcing " + type.name().toLowerCase() + " for " + player.getName().getString()),
                    true);
        }
        return targets.size();
    }

    private static int setTension(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, float value) {
        ServerLevel level = ctx.getSource().getLevel();
        HorrorDirector director = HorrorDirector.get(level);

        for (ServerPlayer player : targets) {
            director.setPlayerTension(player, value);
        }
        ctx.getSource().sendSuccess(
                () -> Component.literal("Set tension to " + value + " for " + targets.size() + " player(s)"),
                true);
        return targets.size();
    }

    private static int setCooldown(CommandContext<CommandSourceStack> ctx, int ticks) {
        ServerLevel level = ctx.getSource().getLevel();
        HorrorDirector.get(level).setGlobalCooldown(ticks);
        ctx.getSource().sendSuccess(
                () -> Component.literal("Global cooldown set to " + ticks + " ticks"),
                true);
        return 1;
    }

    private static int forceBoss(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        ServerLevel level = ctx.getSource().getLevel();
        int count = 0;

        for (ServerPlayer player : targets) {
            List<FranciscoDwellerEntity> franciscoList = level.getEntitiesOfClass(
                    FranciscoDwellerEntity.class,
                    player.getBoundingBox().inflate(48),
                    e -> !e.isBossActive() && e.isAlive()
            );

            if (franciscoList.isEmpty()) {
                ctx.getSource().sendFailure(Component.literal("No nearby Francisco Dweller found for " + player.getName().getString()));
                continue;
            }

            FranciscoDwellerEntity francisco = franciscoList.get(0);
            francisco.setTarget(player);
            francisco.forceTransform();
            ctx.getSource().sendSuccess(
                    () -> Component.literal("Forcing boss transformation for " + player.getName().getString()),
                    true);
            count++;
        }
        return count;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        HorrorDirector director = HorrorDirector.get(level);

        ctx.getSource().sendSuccess(() -> Component.literal("=== Horror Director Status ==="), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Enabled: " + ModConfig.DIRECTOR.enabled.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Global Cooldown: " + director.getGlobalCooldown() + " ticks"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Pending Signals: " + director.getPendingSignalCount()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Tick Counter: " + director.getTickCounter()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Boss Phase Enabled: " + ModConfig.FRANCISCO_BOSS.enabled.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Cooldown Range: " + ModConfig.DIRECTOR.minGlobalCooldown.get()
                + "-" + ModConfig.DIRECTOR.maxGlobalCooldown.get() + " ticks"), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Spawn Weights - Francisco: " + ModConfig.FRANCISCO.spawnWeight.get()
                + ", Kauan: " + ModConfig.KAUAN.spawnWeight.get() + ", Enzo: " + ModConfig.ENZO.spawnWeight.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Allowed Dimensions: " + ModConfig.DIRECTOR.allowedDimensions.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Forbidden Biome Tags: " + ModConfig.DIRECTOR.forbiddenBiomeTags.get()), false);
        ctx.getSource().sendSuccess(() -> Component.literal("  Accessibility - Reduced Darkness: " + ModConfig.ACCESSIBILITY.reducedDarkness.get()
                + ", Sound Scale: " + String.format("%.1f", (double)ModConfig.ACCESSIBILITY.horrorSoundScale.get())
                + ", Reduced Boss Fog: " + ModConfig.ACCESSIBILITY.reducedBossFog.get()), false);

        // Per-player session info
        var summaries = director.getSessionSummaries();
        if (!summaries.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("--- Player Sessions (" + summaries.size() + ") ---"), false);
            for (var s : summaries) {
                ctx.getSource().sendSuccess(() -> Component.literal("  " + s.playerName() + ":")
                        .append(Component.literal(" tension=" + String.format("%.2f", s.tension())))
                        .append(Component.literal(", dread=" + String.format("%.2f", s.dreadPressure())))
                        .append(Component.literal(", lastEvent=" + s.ticksSinceEvent() + "t ago"))
                        .append(Component.literal(", spawned=" + s.spawnedDwellers()))
                        .append(Component.literal(", stage=" + s.stage()))
                        .append(Component.literal(", next=" + s.likelyNext())), false);
            }
        } else {
            ctx.getSource().sendSuccess(() -> Component.literal("  No active player sessions"), false);
        }

        return 1;
    }

    private static int debug(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        ServerLevel level = ctx.getSource().getLevel();
        HorrorDirector director = HorrorDirector.get(level);

        for (ServerPlayer player : targets) {
            float tension = director.getPlayerTension(player);
            float dread = director.getPlayerDreadPressure(player);
            int ticksSince = director.getPlayerTicksSinceEvent(player);
            int active = director.getPlayerActiveDwellers(player);
            String stage = director.getPlayerEncounterStage(player).name();
            var likelyDweller = director.getLikelyNextDweller(player);
            String likely = likelyDweller != null ? likelyDweller.name().toLowerCase() : "none";
            int pending = director.getPendingSignalCount();

            ctx.getSource().sendSuccess(() -> Component.literal("--- Debug: " + player.getName().getString() + " ---"), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Tension: " + String.format("%.3f", tension)), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Dread Pressure: " + String.format("%.3f", dread)), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Ticks Since Last Event: " + ticksSince), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Active Dwellers Nearby: " + active), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Pending Signals: " + pending), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Encounter Stage: " + stage), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Likely Next Dweller: " + likely), false);
            ctx.getSource().sendSuccess(() -> Component.literal("  Global Cooldown: " + director.getGlobalCooldown() + " ticks"), false);
        }

        return targets.size();
    }
}
