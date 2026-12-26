package net.interplay.simplestoragemanager.integration;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.interplay.simplestoragemanager.SimplestoragemanagerMod;
import net.interplay.simplestoragemanager.client.gui.StorageManagerGUIScreen;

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
 * cancelada. Como REI e JEI tratam os atalhos mesmo com o overlay desativado, o viewer
 * perdedor também é bloqueado na origem do item sob o mouse (ver {@code reiShouldYield},
 * {@code jeiShouldYield} e {@code emiShouldYield}).
 *
 * <p>Todo o acesso aos viewers é reflexivo de propósito: esta classe é registrada sempre
 * no cliente, e ter um tipo compile-only de viewer numa assinatura faria o carregamento
 * falhar quando esse viewer não está instalado.
 */
@EventBusSubscriber(modid = SimplestoragemanagerMod.MODID, value = Dist.CLIENT)
public final class RecipeViewerPriority {

    private static final String MOD_EMI = "emi";
    private static final String MOD_REI = "roughlyenoughitems";
    private static final String MOD_JEI = "jei";

    private static final boolean EMI_LOADED = ModList.get().isLoaded(MOD_EMI);
    private static final boolean REI_LOADED = ModList.get().isLoaded(MOD_REI);
    private static final boolean JEI_LOADED = ModList.get().isLoaded(MOD_JEI);

    private enum Viewer {
        EMI, REI, JEI
    }


    private RecipeViewerPriority() {
    }

    /**
     * REI e JEI tratam os atalhos mesmo com o overlay desativado, então só desativar o
     * overlay do perdedor não basta: quando outro viewer é o vencedor, o provider/handler
     * do terminal responde "sem item" para o perdedor, para o atalho dele não abrir a
     * receita no lugar do vencedor.
     */
    public static boolean reiShouldYield() {
        return !ReiSupport.isEnabled()
                && ((EMI_LOADED && EmiSupport.isEnabled())
                        || (JEI_LOADED && JeiSupport.isEnabled())
                        || (EMI_LOADED && !JeiSupport.isEnabled()));
    }

    public static boolean jeiShouldYield() {
        return !JeiSupport.isEnabled() && (EMI_LOADED || REI_LOADED);
    }

    public static boolean emiShouldYield() {
        return !EmiSupport.isEnabled()
                && ((REI_LOADED && ReiSupport.isEnabled())
                        || (JEI_LOADED && JeiSupport.isEnabled()));
    }

    private static Viewer enforce() {
        boolean emi = EMI_LOADED && EmiSupport.isEnabled();
        boolean rei = REI_LOADED && ReiSupport.isEnabled();
        boolean jei = JEI_LOADED && JeiSupport.isEnabled();

        int enabledCount = (emi ? 1 : 0) + (rei ? 1 : 0) + (jei ? 1 : 0);
        if (enabledCount == 1) {
            return emi ? Viewer.EMI : rei ? Viewer.REI : Viewer.JEI;
        }

        Viewer winner;
        if (enabledCount == 0) {
            winner = EMI_LOADED ? Viewer.EMI : REI_LOADED ? Viewer.REI : JEI_LOADED ? Viewer.JEI : null;
        } else {
            winner = emi ? Viewer.EMI : rei ? Viewer.REI : Viewer.JEI;
        }
        if (winner == null) {
            return null;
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
        return winner;
    }

    private static boolean isShortcutKey(int keyCode, int scanCode, InputConstants.Key key) {
        return (EMI_LOADED && EmiSupport.matchesShortcut(keyCode, scanCode))
                || (REI_LOADED && ReiSupport.matchesShortcut(keyCode, scanCode))
                || (JEI_LOADED && JeiSupport.matchesShortcut(key));
    }

    private static void setEnabled(Viewer viewer, boolean enabled) {
        switch (viewer) {
            case EMI -> EmiSupport.setEnabled(enabled);
            case REI -> ReiSupport.setEnabled(enabled);
            case JEI -> JeiSupport.setEnabled(enabled);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof StorageManagerGUIScreen screen)) {
            return;
        }
        InputConstants.Key key = InputConstants.getKey(event.getKeyCode(), event.getScanCode());
        if (!isShortcutKey(event.getKeyCode(), event.getScanCode(), key)) {
            return;
        }
        Viewer winner = enforce(); 
        // Com o JEI vencedor, REI/EMI ainda consomem a tecla antes do handler do JEI
        // (o REI mesmo bloqueado no "sem item"), e nada abre. Entao abrimos a receita
        // do JEI aqui e cancelamos a tecla para os outros nao roubarem.
        if (winner == Viewer.JEI && JeiSupport.handleShortcut(screen, key)) {
            event.setCanceled(true);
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

        static boolean matchesShortcut(InputConstants.Key key) {
            return matchesBind("getShowRecipe", key)
                    || matchesBind("getShowUses", key)
                    || matchesBind("getBookmark", key);
        }

        /** Abre receita/usos/favorito do JEI para o item sob o mouse no terminal. */
        static boolean handleShortcut(StorageManagerGUIScreen screen, InputConstants.Key key) {
            boolean recipe = matchesBind("getShowRecipe", key);
            boolean uses = !recipe && matchesBind("getShowUses", key);
            boolean bookmark = !recipe && !uses && matchesBind("getBookmark", key);
            if (!recipe && !uses && !bookmark) {
                return false;
            }
            Minecraft minecraft = Minecraft.getInstance();
            double mouseX = minecraft.mouseHandler.xpos()
                    * minecraft.getWindow().getGuiScaledWidth() / minecraft.getWindow().getWidth();
            double mouseY = minecraft.mouseHandler.ypos()
                    * minecraft.getWindow().getGuiScaledHeight() / minecraft.getWindow().getHeight();
            ItemStack stack = screen.getHoveredItem(mouseX, mouseY);
            if (stack.isEmpty()) {
                return false;
            }
            try {
                Object runtime = Class.forName("mezz.jei.common.Internal")
                        .getMethod("getJeiRuntime").invoke(null);
                if (runtime == null) {
                    return false;
                }
                Object itemType = Class.forName("mezz.jei.api.constants.VanillaTypes")
                        .getField("ITEM_STACK").get(null);
                if (bookmark) {
                    Object ingredientManager = runtime.getClass().getMethod("getIngredientManager").invoke(runtime);
                    Object typed = ingredientManager.getClass()
                            .getMethod("createTypedIngredient", Class.forName("mezz.jei.api.ingredients.IIngredientType"), Object.class)
                            .invoke(ingredientManager, itemType, stack);
                    java.util.Optional<?> optional = (java.util.Optional<?>) typed;
                    if (optional.isEmpty()) {
                        return false;
                    }
                    Object bookmarks = runtime.getClass().getMethod("getBookmarkManager").invoke(runtime);
                    Class<?> typedClass = Class.forName("mezz.jei.api.ingredients.ITypedIngredient");
                    boolean contains = (Boolean) bookmarks.getClass()
                            .getMethod("contains", typedClass).invoke(bookmarks, optional.get());
                    bookmarks.getClass().getMethod(contains ? "remove" : "add", typedClass)
                            .invoke(bookmarks, optional.get());
                    return true;
                }
                Object helpers = runtime.getClass().getMethod("getJeiHelpers").invoke(runtime);
                Object focusFactory = helpers.getClass().getMethod("getFocusFactory").invoke(helpers);
                Class<?> roleClass = Class.forName("mezz.jei.api.recipe.RecipeIngredientRole");
                Object role = Enum.valueOf((Class<Enum>) roleClass, recipe ? "OUTPUT" : "INPUT");
                Object focus = focusFactory.getClass().getMethod("createFocus", roleClass,
                                Class.forName("mezz.jei.api.ingredients.IIngredientType"), Object.class)
                        .invoke(focusFactory, role, itemType, stack);
                Object recipesGui = runtime.getClass().getMethod("getRecipesGui").invoke(runtime);
                recipesGui.getClass().getMethod("show", java.util.List.class)
                        .invoke(recipesGui, java.util.List.of(focus));
                return true;
            } catch (Throwable t) {
                SimplestoragemanagerMod.LOGGER.debug("Could not open JEI recipe from terminal", t);
                return false;
            }
        }

        private static boolean matchesBind(String method, InputConstants.Key key) {
            try {
                Object mappings = Class.forName("mezz.jei.common.Internal")
                        .getMethod("getKeyMappings").invoke(null);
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
