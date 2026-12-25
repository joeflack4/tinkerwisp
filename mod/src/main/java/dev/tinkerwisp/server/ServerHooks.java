package dev.tinkerwisp.server;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.ResultPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;

/** Connects the executor to the server: lifecycle, ticks, the packet and the /wisp command. */
public final class ServerHooks {
    private static ActionExecutor executor;

    private ServerHooks() {
    }

    public static ActionExecutor executor(MinecraftServer server) {
        if (executor == null) {
            executor = new ActionExecutor(server, ServerConfig.load(FabricLoader.getInstance().getConfigDir()));
        }
        return executor;
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(ServerHooks::executor);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> executor(server).finishAll());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> executor = null);
        ServerTickEvents.END_SERVER_TICK.register(server -> executor(server).tick());

        // Fabric runs this handler on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(ActPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            List<Result> results = executor(player.server).execute(player, payload.calls());
            context.responseSender().sendPacket(new ResultPayload(payload.turnId(),
                    results.stream().map(Result::entry).toList()));
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal("wisp").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("do")
                                .then(Commands.argument("call", StringArgumentType.greedyString())
                                        .executes(context -> command(context.getSource(),
                                                StringArgumentType.getString(context, "call")))))));
    }

    private static int command(CommandSourceStack source, String line)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        Optional<Call> call = CallValidator.parse(line);
        List<Result> results = call.map(c -> executor(player.server).execute(player, List.of(c)))
                .orElseGet(() -> List.of(Result.fail("bad_call")));
        int done = 0;
        for (Result result : results) {
            if (result.ok()) {
                done++;
                source.sendSuccess(result::message, false);
            } else {
                source.sendFailure(result.message());
            }
        }
        return done;
    }
}
