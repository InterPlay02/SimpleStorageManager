package net.interplay.simplestoragemanager.integration;

import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

import java.lang.reflect.Method;

/**
 * Priority rule for the two recipe viewers supported by the terminal:
 *
 * <pre>
 *     REI  &gt;  JEI
 * </pre>
 *
 * <p>When both are installed, only the highest-priority one is allowed to exist while
 * {@link StorageManagerGUIScreen} is open: the lower-priority overlay (search bar, ingredient
 * list, favorites and their shortcuts) is temporarily disabled and restored when the terminal
 * closes. With a single viewer installed nothing is changed.</p>
 *
 * <p>The winner's own visibility switch is never overridden: if the player has disabled REI's
 * overlay, JEI is still suppressed, so no overlay is shown at all — exactly as if only REI were
 * installed.</p>
 *
 * <p>All access to REI/JEI is done reflectively on purpose: this class is registered as a
 * {@code @EventBusSubscriber}, and NeoForge reflects over its methods at startup. Having a
 * compile-only viewer type in a method signature would make class loading fail when that
 * viewer is not installed (e.g. in the development run).</p>
 */
@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class RecipeViewerPriority {

    private static final String MOD_REI = "roughlyenoughitems";
    private static final String MOD_JEI = "jei";

    private enum Viewer { NONE, JEI, REI }

    private static final boolean REI_LOADED = ModList.get().isLoaded(MOD_REI);
    private static final boolean JEI_LOADED = ModList.get().isLoaded(MOD_JEI);

    private static final Viewer ACTIVE =
            REI_LOADED ? Viewer.REI : JEI_LOADED ? Viewer.JEI : Viewer.NONE;

    private static boolean suppressing;
    private static boolean jeiSuppressed;

    private static Boolean savedJeiEnabled;

    private RecipeViewerPriority() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof StorageManagerGUIScreen) {
            if (ACTIVE != Viewer.NONE) {
                restore();
                apply();
            }
        }
    }

    @SubscribeEvent
    public static void onScreenClosing(ScreenEvent.Closing event) {
        if (event.getScreen() instanceof StorageManagerGUIScreen) {
            restore();
        }
    }

    /**
     * Cancels only the key that would re-enable the suppressed JEI overlay, and only while the
     * terminal screen is open. Recipe/uses/favorite keys must NOT be cancelled here: they are
     * shared by both viewers and cancelling the event would also block REI's shortcuts.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!suppressing || !(event.getScreen() instanceof StorageManagerGUIScreen)) {
            return;
        }
        if (jeiSuppressed) {
            InputConstants.Key key = InputConstants.getKey(event.getKeyEvent());
            if (JeiSupport.matchesToggleKey(key)) {
                event.setCanceled(true);
            }
        }
    }

    private static void apply() {
        if (ACTIVE == Viewer.REI && JEI_LOADED) {
            savedJeiEnabled = JeiSupport.isEnabled();
            JeiSupport.setEnabled(false);
            jeiSuppressed = true;
        }
        suppressing = true;
    }

    private static void restore() {
        if (!suppressing) {
            return;
        }
        if (savedJeiEnabled != null) {
            JeiSupport.setEnabled(savedJeiEnabled);
        }
        savedJeiEnabled = null;
        jeiSuppressed = false;
        suppressing = false;
    }

    /**
     * JEI 27.x has no public overlay switch; its internal toggle state is used instead. The
     * class/method names below were verified against jei-1.21.11-neoforge 27.48.0.106:
     * {@code mezz.jei.common.Internal.getClientToggleState()},
     * {@code IClientToggleState.isOverlayEnabled()/setOverlayEnabled(boolean)} and
     * {@code Internal.getKeyMappings().getToggleOverlay().isActiveAndMatches(Key)}.
     */
    private static final class JeiSupport {
        private static Object toggleState() throws Exception {
            return Class.forName("mezz.jei.common.Internal")
                    .getMethod("getClientToggleState").invoke(null);
        }

        static boolean isEnabled() {
            try {
                Object state = toggleState();
                return (Boolean) state.getClass().getMethod("isOverlayEnabled").invoke(state);
            } catch (Throwable t) {
                return false;
            }
        }

        static void setEnabled(boolean value) {
            try {
                Object state = toggleState();
                state.getClass().getMethod("setOverlayEnabled", boolean.class).invoke(state, value);
            } catch (Throwable t) {
                SimplestoragemanagerMod.LOGGER.debug("Could not toggle JEI overlay", t);
            }
        }

        /** Only the key that would switch JEI's overlay back on. */
        static boolean matchesToggleKey(InputConstants.Key key) {
            try {
                Class<?> internal = Class.forName("mezz.jei.common.Internal");
                Object mappings = internal.getMethod("getKeyMappings").invoke(null);
                Object toggle = mappings.getClass().getMethod("getToggleOverlay").invoke(mappings);
                Method matches = toggle.getClass().getMethod(
                        "isActiveAndMatches", InputConstants.Key.class);
                return (Boolean) matches.invoke(toggle, key);
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
