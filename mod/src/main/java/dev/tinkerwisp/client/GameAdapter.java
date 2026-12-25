package dev.tinkerwisp.client;

import dev.tinkerwisp.client.chat.Conversation;
import dev.tinkerwisp.client.chat.WispOp;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.net.ActPayload;
import dev.tinkerwisp.common.net.HelloPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** Connects the conversation to the running game. */
final class GameAdapter implements Conversation.Ui, Conversation.Server {
    private static final int CONSENT_LINES = 6;

    private static void show(Component line, boolean aboveHotbar) {
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(line, aboveHotbar);
    }

    private static void fromWisp(Component text) {
        show(Component.literal("<Wisp> ").withStyle(ChatFormatting.AQUA)
                .append(Component.empty().withStyle(ChatFormatting.WHITE).append(text)), false);
    }

    @Override
    public void own(String text) {
        String name = Minecraft.getInstance().getUser().getName();
        show(Component.literal("<" + name + "> wisp, " + text).withStyle(ChatFormatting.GRAY), false);
    }

    @Override
    public void say(String key, Object... args) {
        fromWisp(Component.translatable(key, args));
    }

    @Override
    public void reply(String text) {
        fromWisp(Component.literal(text));
    }

    @Override
    public void askConsent() {
        for (int i = 1; i <= CONSENT_LINES; i++) say("tinkerwisp.consent." + i);
        show(button("tinkerwisp.consent.button_yes", "/wisp online yes", ChatFormatting.GREEN)
                .append("   ")
                .append(button("tinkerwisp.consent.button_no", "/wisp online no", ChatFormatting.YELLOW)), false);
    }

    private static MutableComponent button(String key, String command, ChatFormatting colour) {
        return Component.translatable(key).withStyle(style -> style.withColor(colour).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    @Override
    public void hint(String key) {
        show(Component.translatable(key), true);
    }

    @Override
    public boolean hasMod() {
        return Minecraft.getInstance().getConnection() != null && ClientPlayNetworking.canSend(ActPayload.TYPE);
    }

    @Override
    public void wisp(WispOp op) {
        ClientPlayNetworking.send(new HelloPayload(switch (op) {
            case HELLO -> HelloPayload.HELLO;
            case COME -> HelloPayload.COME;
            case DISMISS -> HelloPayload.DISMISS;
        }));
    }

    @Override
    public void act(String requestId, List<Call> calls) {
        ClientPlayNetworking.send(new ActPayload(requestId, calls));
    }

    /** Fixed words only: nothing anyone typed. */
    static String place() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return "";
        String time = level.getDayTime() % 24000 < 13000 ? "Daytime." : "Night.";
        String weather = level.isThundering() ? "Thunderstorm." : level.isRaining() ? "Raining." : "Clear weather.";
        return time + " " + weather;
    }
}
