package net.interplay.simplestoragemanager.integration;

import com.anthonyhilyard.iceberg.events.client.RenderTooltipEvents;
import com.anthonyhilyard.iceberg.util.ITooltipAccess;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Compatibilidade com o Legendary Tooltips (1.6.0.1+) no Fabric.
 *
 * <p>Como o Legendary Tooltips detecta e desenha a borda: ele registra handlers nos
 * eventos de tooltip do Iceberg (biblioteca da qual ele depende). O Iceberg, ao
 * renderizar uma tooltip, só dispara esses eventos se houver um ItemStack associado à
 * tooltip — o do slot sob o mouse ou o associado via
 * {@link ITooltipAccess#setIcebergTooltipStack}. Com o stack, o evento COLOREXT define
 * as cores e o POSTEXT desenha a borda (TooltipDecor.drawBorder) e a sombra por cima da
 * tooltip já renderizada. Sem stack associado, nenhum evento dispara e a tooltip sai
 * sem borda — é o caso dos botões e do menu de seção desta tela, que não são itens.
 *
 * <p>O problema de só associar o stack do terminal: antes de disparar os eventos, o
 * Iceberg coleta as linhas do item associado e troca o texto da tooltip por elas
 * (nome do terminal + upgrade em todos os botões). A coleta passa pelo evento GATHER
 * do Iceberg, então aqui registramos um handler GATHER próprio que, quando a tooltip é
 * uma das nossas (botão/menu), devolve as linhas originais no lugar das do item. O
 * stack continua associado, então COLOREXT/POSTEXT disparam e a borda é desenhada
 * normalmente, com o texto certo.
 *
 * <p>O handler é registrado preguiçosamente no primeiro uso, ou seja, depois do
 * registro do Legendary Tooltips (feito na inicialização do cliente dele): assim o
 * handler dele roda primeiro sobre as linhas do item e o nosso substitui o resultado
 * pelas linhas do botão/menu, sem modelo/padding de item vazando para o menu.
 *
 * <p>Tudo é opcional: sem o Iceberg instalado, cai no caminho padrão de componentes do
 * Minecraft e a tooltip renderiza como antes. Sem o Legendary Tooltips, o texto
 * continua correto e só não há borda para desenhar.
 */
public final class LegendaryTooltipsCompat {
    private static boolean gatherHandlerRegistered;
    private static List<Component> pendingLines;

    private LegendaryTooltipsCompat() {
    }

    /**
     * Registra uma tooltip que não é de item (botão, cadeado, menu de seção) já com o
     * stack do terminal associado, para o Legendary Tooltips desenhar a borda sem trocar
     * o texto. Equivale ao {@code setComponentTooltipForNextFrame(font, lines, x, y, stack)}
     * da versão NeoForge 1.21.11, cujo overload com ItemStack não existe no Fabric.
     */
    public static void setCustomTooltip(GuiGraphics graphics, Font font, List<Component> lines,
                                        int mouseX, int mouseY, ItemStack terminalStack) {
        graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        if (!FabricLoader.getInstance().isModLoaded("iceberg")) {
            return;
        }
        registerGatherHandler();
        pendingLines = lines;
        ((ITooltipAccess) graphics).setIcebergTooltipStack(terminalStack);
    }

    private static void registerGatherHandler() {
        if (gatherHandlerRegistered) {
            return;
        }
        gatherHandlerRegistered = true;
        RenderTooltipEvents.GATHER.register((itemStack, screenWidth, screenHeight, tooltipElements, maxWidth, index) -> {
            if (pendingLines == null) {
                return new RenderTooltipEvents.GatherResult(InteractionResult.PASS, maxWidth, tooltipElements);
            }
            List<Either<FormattedText, TooltipComponent>> elements = new ArrayList<>(pendingLines.size());
            for (Component line : pendingLines) {
                elements.add(Either.left(line));
            }
            pendingLines = null;
            return new RenderTooltipEvents.GatherResult(InteractionResult.PASS, maxWidth, elements);
        });
    }
}
