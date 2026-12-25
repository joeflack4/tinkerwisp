package dev.tinkerwisp.server;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.HelloPayload;
import dev.tinkerwisp.common.net.ResultPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;

/** Connects the executor to the server: lifecycle, ticks, the packets and the /wispdo command. */
public final class ServerHooks {
    private static ActionExecutor executor;
    private static WispKeeper keeper;

    private ServerHooks() {
    }

    public static ActionExecutor executor(MinecraftServer server) {
        if (executor == null) {
            executor = new ActionExecutor(server, ServerConfig.load(FabricLoader.getInstance().getConfigDir()));
        }
        return executor;
    }

    public static WispKeeper keeper(MinecraftServer server) {
        if (keeper == null) keeper = new WispKeeper(server);
        return keeper;
    }

    /** The act packet. Call on the server thread. */
    public static ResultPayload onAct(ServerPlayer player, ActPayload payload) {
        ActionExecutor executor = executor(player.server);
        if (Permissions.mayUse(player, executor.config())) keeper(player.server).summon(player);
        List<Result> results = executor.execute(player, payload.calls());
        return new ResultPayload(payload.turnId(), results.stream().map(Result::entry).toList());
    }

    /** The hello packet. Call on the server thread. */
    public static void onHello(ServerPlayer player, HelloPayload payload) {
        WispKeeper wisps = keeper(player.server);
        if (payload.op() == HelloPayload.DISMISS) wisps.dismiss(player.getUUID());
        else if (!Permissions.mayUse(player, executor(player.server).config())) return;
        else if (payload.op() == HelloPayload.COME) wisps.come(player);
        else wisps.summon(player);
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(ServerHooks::executor);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            executor(server).finishAll();
            keeper(server).removeAll();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            executor = null;
            keeper = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            executor(server).tick();
            keeper(server).tick(executor(server));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                keeper(server).dismiss(handler.getPlayer().getUUID()));

        // Fabric runs this handler on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(ActPayload.TYPE, (payload, context) ->
                context.responseSender().sendPacket(onAct(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(HelloPayload.TYPE, (payload, context) ->
                onHello(context.player(), payload));

        // Not "wisp": that name is the client's command.
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> dispatcher.register(
                Commands.literal("wispdo").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("call", StringArgumentType.greedyString())
                                .executes(context -> command(context.getSource(),
                                        StringArgumentType.getString(context, "call"))))));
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
