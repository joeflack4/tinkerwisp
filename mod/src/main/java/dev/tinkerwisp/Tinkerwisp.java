package dev.tinkerwisp;

import dev.tinkerwisp.common.catalogue.Catalogue;
import dev.tinkerwisp.common.entity.ModEntities;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.HelloPayload;
import dev.tinkerwisp.common.net.ResultPayload;
import dev.tinkerwisp.server.ServerHooks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Tinkerwisp implements ModInitializer {
    public static final String MOD_ID = "tinkerwisp";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        Catalogue.get(); // fail at start-up, not at the first request
        ModEntities.register();
        PayloadTypeRegistry.playC2S().register(ActPayload.TYPE, ActPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(HelloPayload.TYPE, HelloPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ResultPayload.TYPE, ResultPayload.CODEC);
        ServerHooks.register();
    }
}
