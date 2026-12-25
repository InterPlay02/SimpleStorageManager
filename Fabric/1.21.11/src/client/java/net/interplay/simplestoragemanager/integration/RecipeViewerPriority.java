package net.interplay.simplestoragemanager.integration;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Prioridade dos visualizadores de receita, só na GUI do terminal. A regra é avaliada
 * exclusivamente no momento em que um atalho de receita/usos/favorito é apertado com o
 * terminal aberto (mesmo comportamento da versão Forge 1.20.1):
 *
 * <pre>
 *     EMI  &gt;  REI  &gt;  JEI
 * </pre>
 *
 * <ul>
 *   <li>Um overlay ativado: deixa como está — é esse viewer que mostra a receita.</li>
 *   <li>Mais de um ativado: mantém o de maior prioridade e desativa os outros.</li>
 *   <li>Nenhum ativado: ativa o viewer instalado de maior prioridade.</li>
 * </ul>
 *
 * <p>Nenhuma outra tela é tocada, nenhum estado é salvo/restaurado e nenhuma tecla é
 * cancelada. (Nesta versão ainda não há EMI para o Fabric 1.21.11; ele entra na regra
 * para quando for portado, como no Forge.)
 *
 * <p>Todo o acesso aos viewers é reflexivo de propósito: esta classe é registrada sempre
 * no cliente, e ter um tipo compile-only de viewer numa assinatura faria o carregamento
 * falhar quando esse viewer não está instalado.
 */
public final class RecipeViewerPriority {

    private static final String MOD_EMI = "emi";
    private static final String MOD_REI = "roughlyenoughitems";
    private static final String MOD_JEI = "jei";

    private enum Viewer {
        EMI, REI, JEI
    }

    private static boolean registered;

    /** Telas que já receberam o hook de teclado, sem duplicar no resize. */
    private static final Set<Screen> HOOKED = Collections.newSetFromMap(new WeakHashMap<>());

    private RecipeViewerPriority() {
    }

    private static boolean isLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    /** Registra os hooks de tela uma única vez, no entrypoint do cliente. */
    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof StorageManagerGUIScreen) || !HOOKED.add(screen)) {
                return;
            }
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                if (isShortcutKey(event)) {
                    enforce();
                }
                return true;
            });
        });
    }

    /**
     * O REI trata os atalhos de receita/usos/favorito mesmo com o overlay dele desativado
     * (o handler de tecla dele não confere {@code isOverlayVisible}), então só desativar o
     * overlay não basta para o JEI/EMI vencer: quando outro viewer está com o overlay
     * ativado e o do REI não, o focused-stack provider do terminal responde "sem item"
     * para o REI e o atalho dele não abre nada, deixando o viewer vencedor abrir.
     */
    public static boolean reiShouldYield() {
        return !ReiSupport.isEnabled()
                && ((isLoaded(MOD_EMI) && EmiSupport.isEnabled())
                        || (isLoaded(MOD_JEI) && JeiSupport.isEnabled()));
    }

    /**
     * O JEI também trata os atalhos mesmo com o overlay dele desativado. Quando o overlay
     * do JEI está desativado e há outro viewer instalado (que é o vencedor: overlay dele
     * ativado, ou nenhum ativado e ele ganha pela prioridade), o GUI handler do terminal
     * responde "sem item" para o JEI, para o atalho dele não abrir a receita no lugar do
     * viewer vencedor.
     */
    public static boolean jeiShouldYield() {
        return !JeiSupport.isEnabled() && (isLoaded(MOD_EMI) || isLoaded(MOD_REI));
    }

    private static void enforce() {
        boolean emiLoaded = isLoaded(MOD_EMI);
        boolean reiLoaded = isLoaded(MOD_REI);
        boolean jeiLoaded = isLoaded(MOD_JEI);

        boolean emi = emiLoaded && EmiSupport.isEnabled();
        boolean rei = reiLoaded && ReiSupport.isEnabled();
        boolean jei = jeiLoaded && JeiSupport.isEnabled();

        int enabledCount = (emi ? 1 : 0) + (rei ? 1 : 0) + (jei ? 1 : 0);
        if (enabledCount == 1) {
            return;
        }

        Viewer winner;
        if (enabledCount == 0) {
            winner = emiLoaded ? Viewer.EMI : reiLoaded ? Viewer.REI : jeiLoaded ? Viewer.JEI : null;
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

    private static boolean isShortcutKey(KeyEvent event) {
        return (isLoaded(MOD_EMI) && EmiSupport.matchesShortcut(event.key(), event.scancode()))
                || (isLoaded(MOD_REI) && ReiSupport.matchesShortcut(event.key(), event.scancode()))
                || (isLoaded(MOD_JEI) && JeiSupport.matchesShortcut(event));
    }

    private static void setEnabled(Viewer viewer, boolean enabled) {
        switch (viewer) {
            case EMI -> EmiSupport.setEnabled(enabled);
            case REI -> ReiSupport.setEnabled(enabled);
            case JEI -> JeiSupport.setEnabled(enabled);
        }
    }

    /** EMI: a flag do overlay e os atalhos são campos públicos estáticos em EmiConfig. */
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
            return matchesBind("viewRecipes", keyCode, scanCode)
                    || matchesBind("viewUses", keyCode, scanCode)
                    || matchesBind("favorite", keyCode, scanCode);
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
            return matchesBind("getRecipeKeybind", keyCode, scanCode)
                    || matchesBind("getUsageKeybind", keyCode, scanCode)
                    || matchesBind("getFavoriteKeyCode", keyCode, scanCode);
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

    /** JEI has no public overlay switch; its internal toggle state is used instead. */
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

        static boolean matchesShortcut(KeyEvent event) {
            return matchesBind("getShowRecipe", event)
                    || matchesBind("getShowUses", event)
                    || matchesBind("getBookmark", event);
        }

        private static boolean matchesBind(String method, KeyEvent event) {
            try {
                Object mappings = Class.forName("mezz.jei.common.Internal")
                        .getMethod("getKeyMappings").invoke(null);
                InputConstants.Key key = InputConstants.getKey(event);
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
