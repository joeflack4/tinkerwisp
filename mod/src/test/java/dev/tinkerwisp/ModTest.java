package dev.tinkerwisp;

import dev.tinkerwisp.client.render.WispModel;
import dev.tinkerwisp.common.net.HelloPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ModTest {
    private static Path classes() throws URISyntaxException {
        URL url = ModTest.class.getResource("/dev/tinkerwisp/Tinkerwisp.class");
        return Path.of(url.toURI()).getParent();
    }

    /** A dedicated server has no client classes, so nothing it loads may name one. */
    @Test
    void serverAndCommonCodeNameNoClientClass() throws Exception {
        Path root = classes();
        try (Stream<Path> files = Files.walk(root)) {
            List<Path> bad = files.filter(p -> p.toString().endsWith(".class"))
                    .filter(p -> !root.relativize(p).startsWith("client"))
                    .filter(p -> {
                        try {
                            String bytes = Files.readString(p, StandardCharsets.ISO_8859_1);
                            return bytes.contains("net/minecraft/client/") || bytes.contains("dev/tinkerwisp/client/")
                                    || bytes.contains("com/mojang/blaze3d/");
                        } catch (IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    }).toList();
            assertEquals(List.of(), bad);
        }
    }

    @Test
    void everyLineTheClientSaysHasWords() throws IOException {
        String lang;
        try (InputStream in = ModTest.class.getResourceAsStream("/assets/tinkerwisp/lang/en_us.json")) {
            lang = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Pattern key = Pattern.compile("\"(tinkerwisp\\.(chat|consent|relay|rules)\\.[a-z_]+)\"");
        Pattern call = Pattern.compile("(chat|help|thanks|clarify)\\(\"(hello|help|thanks|clarify)\"\\)");
        try (Stream<Path> files = Files.walk(Path.of(System.getProperty("tinkerwisp.sources")))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = key.matcher(Files.readString(file));
                while (m.find()) assertTrue(lang.contains("\"" + m.group(1) + "\""), m.group(1));
                Matcher rule = call.matcher(Files.readString(file));
                while (rule.find()) assertTrue(lang.contains("\"tinkerwisp.rules." + rule.group(2) + "\""));
            }
        }
        for (int i = 1; i <= 6; i++) assertTrue(lang.contains("\"tinkerwisp.consent." + i + "\""));
    }

    @Test
    void theModelBakesAndTheTextureFitsIt() throws IOException {
        var root = WispModel.createLayer().bakeRoot();
        for (String part : new String[] {"body", "left_wing", "right_wing", "tail", "glow"}) {
            assertNotNull(root.getChild(part));
        }
        try (InputStream in = ModTest.class.getResourceAsStream("/assets/tinkerwisp/textures/entity/wisp.png")) {
            var image = javax.imageio.ImageIO.read(in);
            assertEquals(64, image.getWidth());
            assertEquals(64, image.getHeight());
        }
    }

    @Test
    void helloPacket() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        HelloPayload.CODEC.encode(buf, new HelloPayload(HelloPayload.COME));
        assertEquals(HelloPayload.COME, HelloPayload.CODEC.decode(buf).op());
        buf.writeByte(9);
        assertThrows(RuntimeException.class, () -> HelloPayload.CODEC.decode(buf));
    }
}
