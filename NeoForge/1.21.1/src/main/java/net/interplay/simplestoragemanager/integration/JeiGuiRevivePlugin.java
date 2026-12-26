package net.interplay.simplestoragemanager.integration;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.category.extensions.vanilla.brewing.IExtendableBrewingRecipeCategory;
import mezz.jei.api.recipe.category.extensions.vanilla.cooking.IExtendableCookingRecipeCategory;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.IExtendableCraftingRecipeCategory;
import mezz.jei.api.recipe.category.extensions.vanilla.smithing.IExtendableSmithingRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IRuntimeRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.common.Internal;
import mezz.jei.gui.plugins.JeiGuiPlugin;
import mezz.jei.library.plugins.vanilla.VanillaPlugin;
import mezz.jei.neoforge.plugins.neoforge.NeoForgeGuiPlugin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * Registra a GUI do JEI quando o EMI esta instalado.
 *
 * <p>O EMI (camada JEMI) coloca um mixin no carregador de plugins do JEI e pula o registro
 * dos plugins de GUI do proprio JEI ({@code jei:gui} e {@code jei:neoforge_gui}), para assumir
 * o lugar dele como interface. Com isso o overlay do JEI nunca e inicializado: a tecla de
 * ativar nao faz nada e R/U nunca abrem no JEI. O EMI tambem pula os plugins JEI de mods que
 * ele ja trata via JEMI, incluindo o SSM, entao este plugin usa um namespace proprio no UID
 * para nao ser pulado.
 *
 * <p>Aqui deixamos o EMI fazer o corte dele e, nas fases normais de registro do JEI,
 * registramos os plugins de GUI do JEI nos lugar deles: {@link JeiGuiPlugin} para os screen
 * handlers e {@link NeoForgeGuiPlugin} para iniciar o overlay, a lista de ingredientes e as
 * teclas. Sem EMI instalado isto nao faz nada, porque o JEI ja registra a propria GUI e
 * registrar de novo duplicaria overlay e teclas.
 *
 * <p>O overlay do JEI comeca desativado, para nao desenhar por cima do EMI/REI. Quem decide
 * qual recipe viewer fica com o overlay ativado e o jogador; a regra de prioridade do
 * terminal continua valendo no atalho de receita.
 */
@JeiPlugin
public class JeiGuiRevivePlugin implements IModPlugin {

    private NeoForgeGuiPlugin guiPlugin;
    private VanillaPlugin vanillaPlugin;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("simplestoragemanager_jei_gui", "revive");
    }

    private static boolean emiLoaded() {
        return ModList.get().isLoaded("emi");
    }

    // O plugin JEI do terminal tambem e pulado pelo EMI, entao as fases dele sao
    // delegadas aqui; sem isso o JEI revivido nao mostraria upgrade/duplicacao nem
    // reconheceria o item sob o mouse na tela do terminal.
    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        if (!emiLoaded()) return;
        new JeiTerminalIntegration().registerVanillaCategoryExtensions(registration);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        if (!emiLoaded()) return;
        vanilla(registration.getJeiHelpers()).registerRecipeTransferHandlers(registration);
        new JeiTerminalIntegration().registerRecipeTransferHandlers(registration);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        if (!emiLoaded()) return;
        new JeiGuiPlugin().registerGuiHandlers(registration);
        vanilla(registration.getJeiHelpers()).registerGuiHandlers(registration);
        new JeiTerminalIntegration().registerGuiHandlers(registration); 
    }

    /**
     * O EMI tambem pula registerRecipes/registerRecipeCatalysts/registerAdvanced do plugin
     * vanilla do JEI, entao o JEI revivido tinha overlay mas quase nenhuma receita. Prepara
     * uma instancia propria do VanillaPlugin (categorias descartaveis, sem registrar de novo)
     * so para delegar essas fases.
     */
    private VanillaPlugin vanilla(IJeiHelpers jeiHelpers) {
        if (vanillaPlugin == null) {
            vanillaPlugin = new VanillaPlugin();
            vanillaPlugin.registerCategories(new IRecipeCategoryRegistration() {
                @Override
                public IJeiHelpers getJeiHelpers() {
                    return jeiHelpers;
                }

                @Override
                public void addRecipeCategories(IRecipeCategory<?>... recipeCategories) {
                }
            });
            IVanillaCategoryExtensionRegistration dummyExtensions = new IVanillaCategoryExtensionRegistration() {
                @Override
                public IJeiHelpers getJeiHelpers() {
                    return jeiHelpers;
                }

                @Override
                public IExtendableCraftingRecipeCategory getCraftingCategory() {
                    return vanillaPlugin.getCraftingCategory().orElseThrow();
                }

                @Override
                public IExtendableSmithingRecipeCategory getSmithingCategory() {
                    return vanillaPlugin.getSmithingCategory().orElseThrow();
                }

                @Override
                public IExtendableBrewingRecipeCategory getBrewingCategory() {
                    return new IExtendableBrewingRecipeCategory() {
                        @Override
                        public <R> void addExtension(Class<? extends R> recipeClass,
                                mezz.jei.api.recipe.category.extensions.vanilla.brewing.IBrewingCategoryExtension<R> extension) {
                        }
                    };
                }

                @Override
                public IExtendableCookingRecipeCategory getSmeltingCategory() {
                    return vanillaPlugin.getSmeltingCategory().orElseThrow();
                }

                @Override
                public IExtendableCookingRecipeCategory getBlastingCategory() {
                    return vanillaPlugin.getBlastingCategory().orElseThrow();
                }

                @Override
                public IExtendableCookingRecipeCategory getSmokingCategory() {
                    return vanillaPlugin.getSmokingCategory().orElseThrow();
                }

                @Override
                public IExtendableCookingRecipeCategory getCampfireCookingCategory() {
                    return vanillaPlugin.getCampfireCookingCategory().orElseThrow();
                }
            };
            vanillaPlugin.registerVanillaCategoryExtensions(dummyExtensions);
            // Sem as extensoes do SSM na categoria descartavel, upgrade/duplicacao caem em
            // "nao tratadas" no registerRecipes vanilla e somem do JEI.
            new JeiTerminalIntegration().registerVanillaCategoryExtensions(dummyExtensions);
        }
        return vanillaPlugin;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (!emiLoaded()) return;
        vanilla(registration.getJeiHelpers()).registerRecipes(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (!emiLoaded()) return;
        vanilla(registration.getJeiHelpers()).registerRecipeCatalysts(registration);
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        if (!emiLoaded()) return;
        vanilla(registration.getJeiHelpers()).registerAdvanced(registration);
    }

    @Override
    public void registerRuntime(IRuntimeRegistration registration) {
        if (!emiLoaded()) return;
        guiPlugin = new NeoForgeGuiPlugin();
        guiPlugin.registerRuntime(registration);
        // Nao desenhar por cima do EMI/REI: o jogador ativa o overlay do JEI se quiser.
        Internal.getClientToggleState().setOverlayEnabled(false);
    }

    @Override
    public void onRuntimeUnavailable() {
        if (guiPlugin != null) {
            guiPlugin.onRuntimeUnavailable();
            guiPlugin = null;
        }
    }
}
