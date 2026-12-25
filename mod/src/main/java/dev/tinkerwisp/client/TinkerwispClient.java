package dev.tinkerwisp.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.tinkerwisp.client.chat.Conversation;
import dev.tinkerwisp.client.chat.Outcome;
import dev.tinkerwisp.client.chat.Trigger;
import dev.tinkerwisp.client.relay.ClientSettings;
import dev.tinkerwisp.client.relay.RelayClient;
import dev.tinkerwisp.client.render.WispModel;
import dev.tinkerwisp.client.render.WispRenderer;
import dev.tinkerwisp.common.entity.ModEntities;
import dev.tinkerwisp.common.net.ResultPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

/** Chat, the /wisp command, the relay and the helper's look. */
public final class TinkerwispClient implements ClientModInitializer {
    private Conversation conversation;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(WispModel.LAYER, WispModel::createLayer);
        EntityRendererRegistry.register(ModEntities.WISP, WispRenderer::new);

        ClientSettings settings = ClientSettings.load(FabricLoader.getInstance().getConfigDir());
        // With no usable address there is no relay, and the rules do everything.
        RelayClient relay = RelayClient.allowed(settings.relayUrl())
                .map(uri -> new RelayClient(uri, new MojangJoiner(), () -> Minecraft.getInstance().getUser().getName()))
                .orElse(null);
        GameAdapter game = new GameAdapter();
        conversation = new Conversation(game, game, relay, new Conversation.Settings() {
            @Override
            public Boolean online() {
                return settings.online();
            }

            @Override
            public boolean online(boolean value) {
                return settings.online(value);
            }
        }, GameAdapter::place, System::currentTimeMillis, task -> Minecraft.getInstance().execute(task));

        // A message to Wisp never reaches the server's chat.
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            var said = Trigger.addressed(message);
            said.ifPresent(conversation::chat);
            return said.isEmpty();
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
                literal("wisp")
                        .executes(context -> {
                            conversation.command("");
                            return 1;
                        })
                        .then(argument("text", StringArgumentType.greedyString())
                                .suggests((context, builder) -> {
                                    for (String word : new String[] {"help", "left", "online", "come", "dismiss"}) {
                                        if (word.startsWith(builder.getRemainingLowerCase())) builder.suggest(word);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> {
                                    conversation.command(StringArgumentType.getString(context, "text"));
                                    return 1;
                                }))));
        ClientPlayNetworking.registerGlobalReceiver(ResultPayload.TYPE, (payload, context) ->
                conversation.results(payload.turnId(), payload.results().stream()
                        .map(e -> new Outcome(e.ok(), e.code(), e.key(), e.args())).toList()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> conversation.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> conversation.reset());
    }
}
