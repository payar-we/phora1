package com.axiomstudio.phora;

import com.axiomstudio.phora.mixin.NativeImageAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class PhoraScreen extends Screen {
    private static final int W = 960, H = 540, FPS = 24;
    private static final Identifier FRAME = Identifier.of("phora", "video_frame");

    private final int offsetMillis;
    private final long openedNanos = System.nanoTime();
    private final AtomicReference<ByteBuffer> ready = new AtomicReference<>();
    private volatile boolean running;
    private NativeImageBackedTexture texture;

    public PhoraScreen(int offsetMillis) {
        super(Text.literal("Momento Phora"));
        this.offsetMillis = offsetMillis;
    }

    @Override
    protected void init() {
        if (running) return;
        running = true;
        Thread thread = new Thread(this::decode, "phora-video");
        thread.setDaemon(true);
        thread.start();
    }

    /** El video va partido en parte1, parte2, parte3 (límite de GitHub). */
    private static byte[] readVideo() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 1; ; i++) {
            try (InputStream in = PhoraScreen.class.getResourceAsStream("/assets/phora/video/parte" + i)) {
                if (in == null) return out.toByteArray();
                in.transferTo(out);
            }
        }
    }

    private void decode() {
        ByteBuffer jpeg = null;
        try {
            byte[] data = readVideo();
            List<int[]> frames = new ArrayList<>();
            int start = -1, biggest = 1;
            for (int i = 0; i + 1 < data.length; i++) {
                if ((data[i] & 0xFF) != 0xFF) continue;
                int marker = data[i + 1] & 0xFF;
                if (marker == 0xD8 && start < 0) {
                    start = i;
                } else if (marker == 0xD9 && start >= 0) {
                    frames.add(new int[]{start, i + 2 - start});
                    biggest = Math.max(biggest, i + 2 - start);
                    start = -1;
                }
            }
            if (frames.isEmpty()) return;
            jpeg = MemoryUtil.memAlloc(biggest);
            long begin = System.nanoTime() - offsetMillis * 1_000_000L;
            int last = -1;
            while (running) {
                long index = (System.nanoTime() - begin) * FPS / 1_000_000_000L;
                int current = (int) Math.min(index, frames.size() - 1);
                if (current == last) {
                    Thread.sleep(3);
                    continue;
                }
                last = current;
                jpeg.clear();
                jpeg.put(data, frames.get(current)[0], frames.get(current)[1]).flip();
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    IntBuffer w = stack.mallocInt(1), h = stack.mallocInt(1), c = stack.mallocInt(1);
                    ByteBuffer pixels = STBImage.stbi_load_from_memory(jpeg, w, h, c, 4);
                    if (pixels == null) continue;
                    if (w.get(0) != W || h.get(0) != H) {
                        STBImage.stbi_image_free(pixels);
                        continue;
                    }
                    free(ready.getAndSet(pixels));
                }
            }
        } catch (IOException e) {
            System.err.println("[Phora] No se pudo leer el video: " + e);
        } catch (InterruptedException ignored) {
        } finally {
            if (jpeg != null) MemoryUtil.memFree(jpeg);
        }
    }

    private static void free(ByteBuffer pixels) {
        if (pixels != null) STBImage.stbi_image_free(pixels);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF000000);
        ByteBuffer pixels = ready.getAndSet(null);
        if (pixels != null) {
            boolean first = texture == null;
            if (first) {
                texture = new NativeImageBackedTexture(new NativeImage(W, H, false));
                client.getTextureManager().registerTexture(FRAME, texture);
            }
            NativeImage image = texture.getImage();
            MemoryUtil.memCopy(MemoryUtil.memAddress(pixels),
                    ((NativeImageAccessor) (Object) image).phora$getPointer(), (long) W * H * 4);
            free(pixels);
            texture.bindTexture();
            image.upload(0, 0, 0, 0, 0, W, H, true, true, false, false);
            // El audio arranca con la primera imagen
            if (first && offsetMillis < 1000) {
                client.getSoundManager().play(PositionedSoundInstance.master(
                        SoundEvent.of(Identifier.of("phora", "animacion1")), 1f, 1f));
            }
        }
        if (texture != null) {
            float scale = Math.min(width / (float) W, height / (float) H);
            int dw = Math.round(W * scale), dh = Math.round(H * scale);
            context.drawTexture(FRAME, (width - dw) / 2, (height - dh) / 2, dw, dh, 0, 0, W, H, W, H);
        }
    }

    @Override
    public void tick() {
        client.getMusicTracker().stop();
        // Seguro: si el servidor no llegó a cerrarse, se libera la pantalla
        long passed = offsetMillis + (System.nanoTime() - openedNanos) / 1_000_000L;
        if (passed > PhoraMod.DURATION_MILLIS + 15_000) {
            PhoraClient.locked = false;
            client.setScreen(null);
        }
    }

    @Override
    public void removed() {
        running = false;
        free(ready.getAndSet(null));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
