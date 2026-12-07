package net.createmod.ponder.testmod.gametest.window;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.lwjgl.sdl.SDLHints;
import org.lwjgl.sdl.SDLStdinc;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Where the test client's window goes (test source set only, never in the mod jar).
 * <p>
 * Minecraft 26.3 opens its window through SDL3, not GLFW. By default SDL shows it centred on the primary
 * display and activates it, which takes the owner's focus while he works. In the test client the window is
 * instead created hidden, moved to the centre of the chosen display's work area and then shown without
 * activation ({@code SDL_WINDOW_ACTIVATE_WHEN_SHOWN=0}). Its size stays exactly what Minecraft asked for.
 * <p>
 * The game itself does not need OS focus: the client game test framework keeps {@code Window.focused} true,
 * drops SDL focus events and real input, and feeds simulated input straight to Minecraft's handlers, so an
 * unfocused window neither pauses the game nor changes what any check sees.
 * <p>
 * System property {@code ponder.test.window} (Gradle {@code -PtestWindow}): {@code secondary} (default; the
 * first display that is not the primary one, else the primary one), {@code primary}, or {@code default}
 * (Minecraft's own behaviour: primary display, activated).
 */
public final class TestWindowPlacement {
    private static final Logger LOGGER = LoggerFactory.getLogger("Ponder test window");

    private enum Mode { SECONDARY, PRIMARY, DEFAULT }

    private static final Mode MODE = readMode();

    /** The position {@link #position} chose, so {@link #show} can put the window back there after a resize. */
    private static int[] chosen;

    private TestWindowPlacement() {}

    private static Mode readMode() {
        String value = System.getProperty("ponder.test.window", "secondary").trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "primary" -> Mode.PRIMARY;
            case "default" -> Mode.DEFAULT;
            case "secondary", "" -> Mode.SECONDARY;
            default -> {
                LOGGER.warn("[Ponder window] Unknown ponder.test.window '{}', using secondary", value);
                yield Mode.SECONDARY;
            }
        };
    }

    /** Flags for SDL_CreateWindow: hidden, so the window never appears on the wrong display first. */
    public static long creationFlags(long flags) {
        if (MODE == Mode.DEFAULT) {
            return flags;
        }
        SDLHints.SDL_SetHintWithPriority(SDLHints.SDL_HINT_WINDOW_ACTIVATE_WHEN_SHOWN, "0", SDLHints.SDL_HINT_OVERRIDE);
        SDLHints.SDL_SetHintWithPriority(SDLHints.SDL_HINT_WINDOW_ACTIVATE_WHEN_RAISED, "0", SDLHints.SDL_HINT_OVERRIDE);
        return flags | SDLVideo.SDL_WINDOW_HIDDEN;
    }

    /**
     * Top-left corner that centres a window of the given size in the work area of the chosen display, or null to
     * keep Minecraft's own position.
     */
    public static int[] position(int width, int height) {
        if (MODE == Mode.DEFAULT) {
            return null;
        }
        int primary = SDLVideo.SDL_GetPrimaryDisplay();
        List<Integer> displays = new ArrayList<>();
        IntBuffer ids = SDLVideo.SDL_GetDisplays();
        if (ids != null) {
            try {
                for (int i = ids.position(); i < ids.limit(); i++) {
                    displays.add(ids.get(i));
                }
            } finally {
                SDLStdinc.SDL_free(ids);
            }
        }
        int target = primary;
        if (MODE == Mode.SECONDARY) {
            target = displays.stream().filter(id -> id != primary).findFirst().orElse(primary);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            StringBuilder list = new StringBuilder();
            SDL_Rect rect = SDL_Rect.malloc(stack);
            for (int id : displays) {
                if (!list.isEmpty()) {
                    list.append("; ");
                }
                list.append(id).append(" '").append(SDLVideo.SDL_GetDisplayName(id)).append("'")
                        .append(id == primary ? " primary" : "");
                if (SDLVideo.SDL_GetDisplayUsableBounds(id, rect)) {
                    list.append(" work area ").append(rect.x()).append(',').append(rect.y())
                            .append(' ').append(rect.w()).append('x').append(rect.h());
                }
            }
            if (!SDLVideo.SDL_GetDisplayUsableBounds(target, rect) && !SDLVideo.SDL_GetDisplayBounds(target, rect)) {
                LOGGER.warn("[Ponder window] No bounds for display {}; keeping Minecraft's position", target);
                return null;
            }
            int x = rect.x() + Math.max(0, (rect.w() - width) / 2);
            int y = rect.y() + Math.max(0, (rect.h() - height) / 2);
            LOGGER.info("[Ponder window] mode={} displays: {}. Target display {}{}: window {}x{} at {},{}",
                    MODE.name().toLowerCase(Locale.ROOT), list, target,
                    MODE == Mode.SECONDARY && target == primary ? " (only one display, so the primary one)" : "",
                    width, height, x, y);
            chosen = new int[] {x, y};
            return chosen;
        }
    }

    /** Shows the hidden window without activating it and logs where it ended up. */
    public static void show(long handle, int expectedWidth, int expectedHeight) {
        if (MODE == Mode.DEFAULT) {
            return;
        }
        if (!SDLVideo.SDL_ShowWindow(handle)) {
            LOGGER.warn("[Ponder window] SDL_ShowWindow failed: {}", org.lwjgl.sdl.SDLError.SDL_GetError());
        }
        SDLVideo.SDL_SyncWindow(handle);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer x = stack.mallocInt(1);
            IntBuffer y = stack.mallocInt(1);
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            SDLVideo.SDL_GetWindowSize(handle, w, h);
            if (w.get(0) != expectedWidth || h.get(0) != expectedHeight) {
                // Moving to a display with another scale makes Windows resize the window (measured: 854x480 became
                // 860x497 going from the 150 % to the 100 % display); Minecraft's size and the centred spot win.
                LOGGER.info("[Ponder window] Window became {}x{} after the move; restoring {}x{}",
                        w.get(0), h.get(0), expectedWidth, expectedHeight);
                SDLVideo.SDL_SetWindowSize(handle, expectedWidth, expectedHeight);
                if (chosen != null) {
                    SDLVideo.SDL_SetWindowPosition(handle, chosen[0], chosen[1]);
                }
                SDLVideo.SDL_SyncWindow(handle);
                SDLVideo.SDL_GetWindowSize(handle, w, h);
            }
            SDLVideo.SDL_GetWindowPosition(handle, x, y);
            long flags = SDLVideo.SDL_GetWindowFlags(handle);
            LOGGER.info("[Ponder window] Shown without activation on display {} at {},{} size {}x{}, input focus {}",
                    SDLVideo.SDL_GetDisplayForWindow(handle), x.get(0), y.get(0), w.get(0), h.get(0),
                    (flags & SDLVideo.SDL_WINDOW_INPUT_FOCUS) != 0);
        }
    }
}
