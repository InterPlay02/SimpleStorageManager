package net.interplay.simplestoragemanager.integration;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

/**
 * Recipe-viewer priority for the terminal GUI only. The rule is evaluated exclusively when a
 * recipe/uses/favourite shortcut is pressed while the terminal is open:
 *
 * <pre>
 *     EMI  &gt;  REI  &gt;  JEI
 * </pre>
 *
 * <ul>
 *   <li>One overlay enabled: leave it alone — that viewer shows the recipe.</li>
 *   <li>More than one enabled: keep the highest-priority one, hide the others.</li>
 *   <li>None enabled: enable the highest-priority installed viewer.</li>
 * </ul>
 *
 * <p>No other screen is touched, no state is captured or restored, no key is cancelled.</p>
 */
@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.FORGE)
public final class RecipeViewerPriority {

    private static final String MOD_EMI = "emi";
    private static final String MOD_REI = "roughlyenoughitems";
    private static final String MOD_JEI = "jei";

    private enum Viewer {
        EMI, REI, JEI
    }

    private static final boolean EMI_LOADED = ModList.get().isLoaded(MOD_EMI);
    private static final boolean REI_LOADED = ModList.get().isLoaded(MOD_REI);
    private static final boolean JEI_LOADED = ModList.get().isLoaded(MOD_JEI);

    private RecipeViewerPriority() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof StorageManagerGUIScreen)) {
            return;
        }
        if (!isShortcutKey(event.getKeyCode(), event.getScanCode())) {
            return;
        }
        enforce();
    }

    private static void enforce() {
        boolean emi = EMI_LOADED && EmiSupport.isEnabled();
        boolean rei = REI_LOADED && ReiSupport.isEnabled();
        boolean jei = JEI_LOADED && JeiSupport.isEnabled();

        int enabledCount = (emi ? 1 : 0) + (rei ? 1 : 0) + (jei ? 1 : 0);
        if (enabledCount == 1) {
            return;
        }

        Viewer winner;
        if (enabledCount == 0) {
            winner = EMI_LOADED ? Viewer.EMI : REI_LOADED ? Viewer.REI : JEI_LOADED ? Viewer.JEI : null;
        } else {
            winner = emi ? Viewer.EMI : rei ? Viewer.REI : Viewer.JEI;
        }
        if (winner == null) {
            return;
        }

        for (Viewer viewer : Viewer.values()) {
            boolean enabled = switch (viewer) {
                case EMI -> emi;
                case REI -> rei;
                case JEI -> jei;
            };
            if (viewer != winner && enabled) {
                setEnabled(viewer, false);
            } else if (viewer == winner && !enabled) {
                setEnabled(viewer, true);
            }
        }
    }

    private static boolean isShortcutKey(int keyCode, int scanCode) {
        return (EMI_LOADED && EmiSupport.matchesShortcut(keyCode, scanCode))
                || (REI_LOADED && ReiSupport.matchesShortcut(keyCode, scanCode))
                || (JEI_LOADED && JeiSupport.matchesShortcut(keyCode, scanCode));
    }

    private static void setEnabled(Viewer viewer, boolean enabled) {
        switch (viewer) {
            case EMI -> EmiSupport.setEnabled(enabled);
            case REI -> ReiSupport.setEnabled(enabled);
            case JEI -> JeiSupport.setEnabled(enabled);
        }
    }

    /** EMI 1.1.x: overlay flag and binds are public static fields in EmiConfig. */
    private static final class EmiSupport {
        private static Class<?> config() throws Exception {
            return Class.forName("dev.emi.emi.config.EmiConfig");
        }

        static boolean isEnabled() {
            try {
                return config().getField("enabled").getBoolean(null);
            } catch (Throwable t) {
                return false;
            }
        }

        static void setEnabled(boolean value) {
            try {
                config().getField("enabled").setBoolean(null, value);
            } catch (Throwable t) {
                SimplestoragemanagerMod.LOGGER.debug("Could not toggle EMI overlay", t);
            }
        }

        static boolean matchesShortcut(int keyCode, int scanCode) {
            return matchesRecipeKey(keyCode, scanCode) || matchesUsesKey(keyCode, scanCode)
                    || matchesBind("favorite", keyCode, scanCode);
        }

        static boolean matchesRecipeKey(int keyCode, int scanCode) {
            return matchesBind("viewRecipes", keyCode, scanCode);
        }

        static boolean matchesUsesKey(int keyCode, int scanCode) {
            return matchesBind("viewUses", keyCode, scanCode);
        }

        private static boolean matchesBind(String field, int keyCode, int scanCode) {
            try {
                Object bind = config().getField(field).get(null);
                return bind != null && (Boolean) bind.getClass()
                        .getMethod("matchesKey", int.class, int.class)
                        .invoke(bind, keyCode, scanCode);
            } catch (Throwable t) {
                return false;
            }
        }
    }

    /** All REI calls are reflection so REI can be absent at runtime. */
    private static final class ReiSupport {
        private static Object config() throws Exception {
            return Class.forName("me.shedaniel.rei.api.client.config.ConfigObject")
                    .getMethod("getInstance").invoke(null);
        }

        static boolean isEnabled() {
            try {
                Object cfg = config();
                return (Boolean) cfg.getClass().getMethod("isOverlayVisible").invoke(cfg);
            } catch (Throwable t) {
                return false;
            }
        }

        static void setEnabled(boolean value) {
            try {
                Object cfg = config();
                cfg.getClass().getMethod("setOverlayVisible", boolean.class).invoke(cfg, value);
            } catch (Throwable t) {
                SimplestoragemanagerMod.LOGGER.debug("Could not toggle REI overlay", t);
            }
        }

        static boolean matchesShortcut(int keyCode, int scanCode) {
            return matchesRecipeKey(keyCode, scanCode) || matchesUsesKey(keyCode, scanCode)
                    || matchesBind("getFavoriteKeyCode", keyCode, scanCode);
        }

        static boolean matchesRecipeKey(int keyCode, int scanCode) {
            return matchesBind("getRecipeKeybind", keyCode, scanCode);
        }

        static boolean matchesUsesKey(int keyCode, int scanCode) {
            return matchesBind("getUsageKeybind", keyCode, scanCode);
        }

        private static boolean matchesBind(String method, int keyCode, int scanCode) {
            try {
                Object cfg = config();
                Object keybind = cfg.getClass().getMethod(method).invoke(cfg);
                return keybind != null && (Boolean) keybind.getClass()
                        .getMethod("matchesKey", int.class, int.class)
                        .invoke(keybind, keyCode, scanCode);
            } catch (Throwable t) {
                return false;
            }
        }
    }

    /** JEI 15.x has no public overlay switch; its internal toggle state is used instead. */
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

        static boolean matchesShortcut(int keyCode, int scanCode) {
            return matchesRecipeKey(keyCode, scanCode) || matchesUsesKey(keyCode, scanCode)
                    || matchesBind("getBookmark", keyCode, scanCode);
        }

        static boolean matchesRecipeKey(int keyCode, int scanCode) {
            return matchesBind("getShowRecipe", keyCode, scanCode);
        }

        static boolean matchesUsesKey(int keyCode, int scanCode) {
            return matchesBind("getShowUses", keyCode, scanCode);
        }

        private static boolean matchesBind(String method, int keyCode, int scanCode) {
            try {
                Object mappings = Class.forName("mezz.jei.common.Internal")
                        .getMethod("getKeyMappings").invoke(null);
                InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
                Object bind = mappings.getClass().getMethod(method).invoke(mappings);
                return bind != null && (Boolean) bind.getClass()
                        .getMethod("isActiveAndMatchesAllowingExtraModifiers", InputConstants.Key.class)
                        .invoke(bind, key);
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
