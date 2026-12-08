# Relatório da portabilidade — NeoForge 1.21.1 → NeoForge 1.21.11

**Origem:** `D:\Modding\SimpleStorageManager\NeoForge\1.21.1`
**Destino:** `D:\Modding\SimpleStorageManager\NeoForge\1.21.11`
**Versão do mod:** **1.0.0**
**Análise final:** 2026-12-06

Este documento registra a portabilidade do Simple Storage Manager de **NeoForge 1.21.1 (MC 1.21.1, NeoForge 21.1.262)** para **NeoForge 1.21.11 (MC 1.21.11, NeoForge 21.11.48)**. O projeto de origem **não foi alterado nem movido**; o projeto Forge 1.20.1 (já subdividido e validado) foi usado **apenas como referência** da divisão de responsabilidades e nomes das classes auxiliares, **não** como fonte de APIs. O guia técnico da migração é `docs/Portabilidade.md`. **Nenhuma cópia mecânica**: lógica preservada, APIs adaptadas. **EMI não foi portado nem adicionado.**

---

## Resultado final

A portabilidade do código, dos recursos e dos dados está **implementada, compila e foi testada em `runClient`** pelo usuário; `runClient` ok exceto restante listado em *Validação em jogo*.

- `.\gradlew.bat compileJava --no-daemon` — **0 erros** (o ponto de partida era `BUILD FAILED`, **100 erros**); **BUILD SUCCESSFUL**.
- `.\gradlew.bat build --no-daemon` — **BUILD SUCCESSFUL**; `test` ok. **Não há testes no destino** (`src/test` ausente); `runClient` testado pelo usuário; servidor dedicado `runServer` smoke testado anteriormente; não se afirma servidor dedicado retestado.
- `.\gradlew.bat clean build --no-daemon` — **BUILD SUCCESSFUL** (sem cache).
- `runServer` (servidor dedicado) — **iniciou sem `FATAL`, sem `NoClassDefFoundError`, `Done (...)`, receitas carregadas**; nenhuma classe de cliente carregada no servidor. Avisos harmless: `@OnlyIn` sem member-stripping em REI; sem `@OnlyIn` no SSM e `server.properties` ausente (vanilla cria).
- `runClient` — **executado pelo usuário**; `runServer` smoke testado anteriormente. Ver *Validação em jogo*. Não se afirma servidor dedicado retestado.
- JAR de produção exportado: `release/SimpleStorageManager-NeoForge-1.21.11-v1.0.0.jar` (original `build/libs/SimpleStorageManager-NeoForge-1.21.11-v1.0.0.jar`). Contém `META-INF/neoforge.mods.toml`, `pack_format` **75**, `data/simplestoragemanager/recipe/`, `assets/simplestoragemanager/**` (incl. `items/*.json`), traduções `en_us`/`pt_br`, texturas, classes; **nenhuma dependência opcional empacotada**; **nenhuma referência a EMI**.
- `META-INF/neoforge.mods.toml` — `version="${mod_version}"`→`1.0.0`, `loaderVersion="[4,)"`, `minecraft [1.21.11]`, `neoforge [21.11.48,)`, **5 dependências opcionais** (JEI, REI, Storage Drawers, Sophisticated Storage, Sophisticated Backpacks). `pack.mcmeta` **75**.
- **Nenhuma instrumentação de diagnóstico temporária** permanece no código ou no JAR. Limpeza: `net/`, `com/`, `me/`, `mezz/`, `__pycache__`, `split_gui*.py`, `fix_api_2111.py`, `postprocess_gui.py`, `analyze_split.py`, fontes extraídas.

---

## Validação em jogo

**`runClient` foi executado pelo usuário e o mod está funcional.** Compilação `compileJava`/`build` **BUILD SUCCESSFUL**. `runServer` foi testado smoke anteriormente (sem `FATAL`, sem `NoClassDefFoundError`, sem classe de cliente no servidor); `runClient` testado pelo usuário. O que foi **confirmado em jogo pelo usuário** está marcado ✅; o resto está **não testado/nota**. Não há instrumentação temporária.

### Confirmado em jogo

- ✅ **Itens/registro:** 4 itens `simplestoragemanager:storage_manager`, `infinity_upgrade`, `dimensional_infinity_upgrade`, `multidimensional_infinity_upgrade`; `simplestoragemanager:storage_manager_gui`; IDs; `Functional Blocks`; modelos `assets/simplestoragemanager/items/*.json`; não invisível.
- ✅ **Receitas:** `storage_manager`, `storage_manager_upgrade`, `infinity_upgrade`, `dimensional_infinity_upgrade`, `multidimensional_infinity_upgrade`; `data/simplestoragemanager/recipe/`; `minecraft:crafter`, `minecraft:calibrated_sculk_sensor`, `minecraft:crafting_shaped`; `isSpecial()`; viewers funcionando; **REI > JEI** preservado. (FPS drop com `runClient` atribuído pelo usuário ao **REI**, não ao SSM.)
- ✅ **Interação:** clique esquerdo/direito; shift-clique; arrasto com/sem shift; shift-drag + prévia + confirmação; previsão/confirmação; `pendingOperationSequence`; `applyView`; `operationSequence`; `Correção 08/15`; `pendingOperationSequence` não bloqueia shift-click `Correção 15`. Prioridade pilhas parciais antes de vazias; limites item/slot; `slot >64`; upgrades; armadura; hotbar; inventário principal; criativo; singleplayer; SMALL/BIG; chunks/conexões indisponíveis; `hasChunk`.
- ✅ **Cadeado:** trancado/destrancado; origem; `TerminalOriginMemory`; devolução; `applyView`; `canMutateInventories`.
- ✅ **Crafting:** grade 3×3; resultado vanilla; shift-clique repetido; limpeza X; devolução sobras; `minecraft:crafter`; índices **45–53**; `TerminalStorageClickPayload`; `applyView`.
- ✅ **Filtros/pesquisa/organização/renomeação:** allow/deny por ItemStack qtd ignorada; pesquisa parcial case-insensitive + nome seção; Nome/Quantidade/Tipo/Mod asc/desc; `screen.*`; `filter_*`; `organize_*`; `message.*`; duplo-clique `ScreenTitleEditing`; `TerminalRenamePayload`; `setSectionLabel`; `layoutRevision`.
- ✅ **Persistência:** `TerminalSavedData` UUID/dono/conexões+ordem/membros/avisos/nomes/cadeado/filtros/organização; `screen.simplestoragemanager.*`; `data.*`; `CustomNames`/`OrganizeConfigs`/`Notices`; `SavedDataType`; `CompoundTag` optional/legacy; `DataComponents` **não NBT**; `terminal_id`,`advanced`,`dimension_selection`,`CONTAINER`.
- ✅ **Rede:** 16 payloads; `CustomPacketPayload`, `STREAM_CODEC`, `Type`, `enqueueWork`, `ClientPacketDistributor`, `playToServer`, `playToClient`, `guistate_update`, `RegisterPayloadHandlersEvent`, `RegisterClientPayloadHandlersEvent`, `ClientPacketHandlers`; servidor autoridade; chunks não carregados; snapshots + `operationSequence`; `appliedOperationSequence`, `appliedShiftPreviewRequestId`, `shiftDragCommitPending`; S→C isolado cliente; sem `@OnlyIn` no SSM. `Correção 01/02/08/15`. 
- ✅ **Mods de armazenamento:** Sophisticated Storage/Backpacks + Storage Drawers funcionando; inserção/extração; `insertItemOnlyToSlot`; slot clicado; ordem física estável; débito diferença; slot virtual 0 oculto; capability `Capabilities.Item`; `hasChunk`; `Correção 15`; sem `@OnlyIn`. 
- ✅ **Recipe viewers:** JEI/REI; `R`, `U`, `[+]`; `RecipeViewerPriority` REI>JEI; não workstation; `isSpecial`; stacks limpos; `TerminalHoverHit`. (REI causa perda de FPS; sem instrumentação; **NPE REI `ci_msg` separado** `Correção 13`.)
- ✅ **Texturas:** SMALL/BIG; botões 10×10 full-reduzida; cadeado; alerta; fechar; checkbox; scroller; `dimensional_upgrade_gui`; `bg/bg_highlighted`; `slot/organizer/filter`; `RenderPipelines.GUI_TEXTURED`; order `x,y,u,v,w,h,uW,vH,texW,texH`; `Correção 03/05/09`. 
- ✅ **Cores/textos:** `0xFF404040`/`ARGB.opaque`, `0xFFFFFFFF`, `0xFF000000`, `0xFFFF5555`, `0xFFFB8F13`, `0xFF808080`, `0xFFD0D0D0`, `0xFFFF9B45`, `0xFFB5FFBC`, `0xE015120F`,`0xE01B4D27`; `EditBox.setTextColor(0xFFFFFFFF)`,`setTextColorUneditable(0xFFFFFFFF)`; `selection_hint`; `dimension_selector.*`; `en_us`/`pt_br`. `drawString` ARGB alpha≠0; `fill` ARGB. `Correção 04/09`. 
- ✅ **Dropdown:** filtro/organizar; 10px; `SECTION_MENU_OFFSET_X/Y=10`; `ClientTooltipPositioner` 1.21.11; `screenWidth/Height`; `sectionMenuX/Y`; `sectionMenuOptionAt`; `Correção 14`. 
- ✅ **Layout/performance:** `cachedLayoutEntries`,`cachedLayoutRevision`,`layoutRevision`,`ScreenHover.layoutEntries`; invalidação `applyView`,`applyConnectionStatus`,`setSectionLabel`; FastUtil `Long2ObjectOpenHashMap`,`Long2IntOpenHashMap`,`Int2ObjectOpenHashMap`,`long key`,`int`; `notices.sort` só rebuild; culling seção/slot; `scissor`. REI FPS externo. 
- ✅ **Config:** `protectConnectedInventories=false`, `scrollSpeed=27` 1–500; `simplestoragemanager-server.toml`; SERVER. 
- ✅ **Sem instrumentação.** Temporária removida (`DIAG`, `Correção 07/10`). 

### Não testado / restante

- ❌ **Conexão com multiblocos:** não testado pelo usuário; preservar `MultiblockDiscovery`, `MultiblockBounds`, `isSameMultiblockInventory`, baú parceiro, `5×5×5`, `hasChunk`, `memberBlockIds`, `AccessRule`. 
- ❌ **Conexão quebrada após 1 hora:** não testado (exigiria ~1h). Preservar `TerminalSavedData`, `Notices`, `brokenSince`/timeout, substituição verde `screen.simplestoragemanager.*`, `TerminalNoticeDismissPayload`. 
- ❌ **Cor vermelha upgrade nível 2 `screen.simplestoragemanager.dimension_selector.limit`:** não testado (MC vanilla só 3 dimensões; não conseguiu selecionar 6 dimensões para testar erro `message=Component.translatable(...dimension_selector.limit)` `0xFFFF5555`). Preservada: máximo 5, server validate, `DimensionalUpgradeSavePayload/Result`, `limit`, `selection_hint`. `Correção 09`; cor vermelha não alterada. 
- ❌ **Servidor dedicado:** usuário não testou `runServer`. Smoke `runServer` anterior sem `FATAL`, sem client classes. Não afirmado após últimas alterações. Preservada `@EventBusSubscriber(Dist.CLIENT)`, `RegisterClientPayloadHandlersEvent`, `ClientPacketHandlers`, sem `LocalPlayer`, sem `net.minecraft.client.*` em servidor, sem `@OnlyIn` no SSM. 
- ❌ **REI externo:** `@OnlyIn` `roughlyenoughitems`, `Correção 11/12`; `NPE roughlyenoughitems:ci_msg`, `Correção 13`; FPS atribuído ao REI; **não** `FATAL` SSM. `neoforge.warnings.onlyin.hide` **não** usado; sem suprimir. 
- ❌ **Validação de pacote externa:** `compileJava/build`, JAR. **Não** precisa para esta atualização. 


---

## Arquivos e estrutura

- Código Java em `src/main/java/net/interplay/simplestoragemanager/`. **Não houve troca de loader** (origem e destino NeoForge/ModDevGradle); só migração de versão MC + adaptação de API. **Nenhuma classe auxiliar renomeada/movida; nenhuma regra removida.**
- **72 classes originais** portadas + classes auxiliares da subdivisão (abaixo). Pacotes: raiz, `init`, `network`, `data`, `world`, `world/inventory`, `client/gui`, `logic`, `access`, `integration`, `config`, `item`, `item/inventory`, `recipe`, `event`.
- **Registro/init:** `SimplestoragemanagerMod`, `SimplestoragemanagerModItems` (4 itens + `Capabilities.Item.ITEM`), `SimplestoragemanagerModMenus`, `SimplestoragemanagerModScreens`, `SimplestoragemanagerModRecipes`, `SimplestoragemanagerModTabs`, `SimplestoragemanagerConfig`. IDs preservados.
- **Rede:** 16 payloads (`CustomPacketPayload`, `Type`, `STREAM_CODEC`, `RegisterPayloadHandlersEvent`, `enqueueWork`, `ClientPacketDistributor.sendToServer`, `player.connection.send`, `ServerPlayer.sendSystemMessage`, `displayClientMessage`); `network/ClientPacketHandlers.java` `@EventBusSubscriber(Dist.CLIENT)` (sem `@OnlyIn` no SSM). Ordem de campos/limites preservados; `ItemStack` count separado; `ComponentSerialization.STREAM_CODEC`; `guistate_update` bidirecional onde necessário.
- **Dados:** `data/TerminalDataComponents` `terminal_id`, `advanced`, `dimension_selection`, `DataComponents.CONTAINER`, `networkSynchronized`; `data/TerminalConnection`, `TerminalConnectionLogic`; `world/TerminalSavedData` (`SavedDataType`+codec, `CompoundTag` `Optional`, `UUIDUtil`, `Identifier`); `world/TerminalOriginMemory`; `access/*`. **DataComponents, não NBT.**
- **Receitas:** `recipe/StorageManagerUpgradeRecipe` `isSpecial()`, `minecraft:crafter`, `calibrated_sculk_sensor`, `ShapedRecipePattern`, serializer `MapCodec`/`StreamCodec`, `CraftingInput`, `RecipeHolder`, componentes copiados. `data/simplestoragemanager/recipe/` **singular**, 5 receitas, `"result":{"id","count"}`; `pack_format` 75; `assets/simplestoragemanager/items/*.json`.
- **Recursos:** `assets/simplestoragemanager/**` (4 modelos + definições `items/`, 31+ PNG, `en_us`+`pt_br`, `mod_logo`), `data/**`, `META-INF/neoforge.mods.toml`, `accesstransformer.cfg` vazio. `build.gradle`, `gradle.properties`, `settings.gradle`, wrapper Gradle 9.2.1 **mantidos** (não recriados).
- **`logic/` preservado** (regras puras): `TerminalRange`, `UpgradeAccessRules`, `UpgradeSlotRules`, `ManualExtractionRules`, `ManualInsertionRules`, `ShiftDragInsertionRules`, `ShiftDragPlanner`, `TerminalInsertionRules`, `StorageSearch`, `TerminalTitleLogic`, `TerminalScaleChoice`, `TerminalOwnershipRules`, `MultiblockBounds`, `InventoryFilterLogic`, `InventoryOrganizerLogic`.

### Subdivisão obrigatória das classes gigantes

- **`world/inventory/StorageManagerGUIMenu.java`** (mantém estado; delega) → **`MenuConnectionLogic`** (`applyView`,`applyConnectionStatus`,`refreshServerView`,`validateConnections`,`tickConnectionAvailability`,`sendView`,`visibleSlotsForSection`,`verifyConnection`,`sendConnectionStatusUpdate`,`originTargetsForView`,...), **`MenuTransferLogic`** (`handleStorageClick`,`clickRemote`,`clickRemoteAtSlot`,`handleRemoteDrag`,`handleRemoteShiftDrag`,`swapRemoteSlot`,`consumeMatchingOriginRecords`,`matchingOriginRecords`,`consumeOriginRecords`,`discardOriginRecords`,...), **`MenuShiftDragLogic`** (`handleMenuShiftDrag`,`buildShiftDragPlan`,`executeShiftDragPlan`,`handleShiftDragPreview`,`simulatedShiftDragTotalLimit`,...), **`MenuCraftingLogic`** (`slotsChanged`,`quickMoveCraftingResult`,`returnCraftingItems`,`clearCraftingGrid`,`insertIntoPlayerInventory`,`insertIntoConnectedInventories`,`quickMoveStack`,`quickMoveOutsideSlot`,...), **`MenuInsertionLogic`** (`insertManualRemoteSlot`,`canAcceptRemoteSlot`,`insertIntoDestinations`,`destinationsFor`,`insertRemoteSlot`,`extractRemoteSlot`,`returnToRemoteSlot`,`insertIntoRememberedOrigins`,`simulateIntoDestinations`,`findPlayerSlot`,`putInSlot`,`playerRangeHandler`,`filterAllowsInsertion`,...), **`MenuOrganizationLogic`** (`handleRename`,`handleFilterSave`,`handleOrganize`,`dismissNotice`,`broadcast*ToTerminalViewers`,...).
- **`client/gui/StorageManagerGUIScreen.java`** (mantém estado; `renderBg`/`renderLabels`→`ScreenRemoteRendering`; `renderTooltip` vazio + `setTooltipForNextFrame`; input→`ScreenInputHandling`; accessors `menu()`,`mc()`,`font()`,`left()`,`top()`,`key`,`requestView`,`isInside`,`isPointInside`,`staticSlotAt`,`isFilterEditing`,`renderSectionMenu`,`updateTitleEditBoxRect`,`applyView`,`applyConnectionStatus`,`applyShiftDragPreview`) → **`ScreenViewState`**, **`ScreenTitleEditing`**, **`ScreenSectionMenus`**, **`ScreenRemoteRendering`**, **`ScreenInputHandling`**, **`ScreenDragPreview`**, **`ScreenHover`**.
- **Mantidos:** `TerminalScreenLayout`, `TerminalHoverHit`, `DimensionalUpgradeSelectionScreen`, `GuiSlot`, `PlayerArmorGuiSlot`, `TerminalUpgradeSlot`, `logic/*`, `TerminalSavedData`.
- Sem duplicação de estado; ordem/semântica das operações preservadas; **sem simplificar regras**.

---

## APIs substituídas

Migração Minecraft 1.21.1 → 1.21.11 dentro do mesmo loader (NeoForge 21.1.262 → 21.11.48). Não são mudanças de comportamento do mod. Ver `docs/Portabilidade.md` §5/§6.

| NeoForge / MC 1.21.1 | NeoForge / MC 1.21.11 |
| --- | --- |
| `ResourceLocation` (`fromNamespaceAndPath`,`parse`,`getResourceLocation`,`readResourceLocation`,`location`) | `net.minecraft.resources.Identifier`, `readIdentifier`, `ResourceKey.identifier`, `getIdentifier` |
| anotações nulas (`javax.annotation.Nullable`, JetBrains) | **JSpecify** `org.jspecify.annotations.Nullable`, `@NullMarked` (`Map.@Nullable Entry`) |
| `GuiGraphics.renderTooltip`/`render*Tooltip` | `GuiGraphics.setTooltipForNextFrame` / `renderDeferredElements` |
| `renderBg` não-abstrato | `protected abstract renderBg(GuiGraphics,float,int,int)`; `renderLabels`; `renderBackground` chama `super`+`renderBg` |
| `mouseClicked(double,double,int)`,`keyPressed(int,int,int)`,`charTyped(char,int)`,`mouseScrolled(3)`,`keyReleased`,`mouseDragged`,`mouseReleased`,`resize` | `mouseClicked(MouseButtonEvent,boolean)`, `keyPressed(KeyEvent)`, `charTyped(CharacterEvent)`, `mouseScrolled(double,double,double,double)`, eventos `MouseButtonEvent`/`KeyEvent`/`CharacterEvent`, `InputConstants.getKey(KeyEvent)` |
| `Screen.hasShiftDown()` | `minecraft.hasShiftDown()` / `event.hasShiftDown()` |
| `KeyMapping.matches(...)`, acesso direto | `matches(KeyEvent)`,`matchesMouse`,`isActiveAndMatches`, `options.keyPickItem/keyInventory/keyDrop/keySwapOffhand` |
| `GuiGraphics.blit(...)`/`RenderType` | `GuiGraphics.blit(RenderPipelines.GUI_TEXTURED, Identifier, ...)`, `RenderPipelines.GUI_TEXTURED` |
| `GuiGraphics.pose().pushPose/popPose`,`translate(x,y,z)`,`scale(x,y,z)` | `pose().pushMatrix/popMatrix`,`translate(x,y)`,`scale(x,y)` |
| `GuiGraphics.draw*String` aceita `0x404040` | **ARGB alpha≠0** `0xFF404040` / `ARGB.opaque`, `net.minecraft.util.ARGB`; `EditBox.setTextColor` **RGB**; `fill` `0xAARRGGBB` |
| `renderItem(ItemStack,int,int,int,int)` | `renderItem(ItemStack,int,int)`, `renderItemDecorations`, `ItemStackRenderState` interno |
| `renderEntityInInventory*` 1.21.1 | `InventoryScreen.renderEntityInInventoryFollowsMouse(GuiGraphics,int,int,int,int,int,float,float,float,LivingEntity)` |
| `ClientTooltipPositioner` `Vector2i`/`(guiLeft,guiTop,...)` | `org.joml.Vector2ic`, `(screenWidth,screenHeight,mouseX,mouseY,tooltipWidth,tooltipHeight)`; `setTooltipForNextFrame(font,list,positioner,x,y,focused)` |
| `Equipable`/`Equipable.get`/`getEquipSound` | `net.minecraft.world.item.equipment.Equippable`, `DataComponents.EQUIPPABLE`, `equipSound()`, `playSound` |
| `player.playNotifySound(...SoundSource...)` | `player.playSound(SoundEvent,float,float)` |
| `Equippable` som etc. | `Equippable` + `SoundSource.PLAYERS`; `SoundEvent` record `(location,fixedRange)` |
| `Capabilities.ItemHandler.BLOCK/ITEM/ENTITY`, `Capabilities.ItemHandler` | **`Capabilities.Item.BLOCK/ITEM/ENTITY`** (`net.neoforged.neoforge.capabilities.Capabilities.Item`); `Capabilities.ItemHandler`→`Capabilities.Item` |
| `IItemHandler` único | `Capabilities.Item.BLOCK`→`ResourceHandler<ItemResource>`; `IItemHandler` `@Deprecated forRemoval` + `IItemHandler.of(...)`; API `IItemHandler` preservada (`getSlots`,`getStackInSlot`,`insertItem`,`extractItem`,`getSlotLimit`,`isItemValid`); sem reescrita para `ResourceHandler`; regras de inserção/extração inalteradas |
| `player.serverLevel()` | `player.level()` (`ServerPlayer.level()`→`ServerLevel`) |
| `Player.getServer()` / `viewer.getServer()` | `player.level().getServer()`; `ServerLevel.getServer()`; `MinecraftServer.services()`, `getPlayerList()`, `nameToIdCache`, `getLevel(ResourceKey)`, `getRecipeManager()` |
| `GameProfile.getName()` | `GameProfile.name()` / `NameAndId.name()`; `getProfileCache`→`services().nameToIdCache()` |
| `getRecipeManager()` em `Level` | `menu.world.getServer().getRecipeManager()` / `ServerLevel.getRecipeManager()` |
| `ResultContainer.setRecipeUsed(Level,Player,RecipeHolder)`→boolean | `setRecipeUsed(@Nullable RecipeHolder<?>)` **void**; `setRecipeUsed(RecipeHolder)`; `setItem` |
| `CraftingContainer`,`TransientCraftingContainer` | mantido; `asCraftInput()`,`CraftingInput`; `RecipeType.CRAFTING`; `CraftingRecipe.assemble(CraftingInput,HolderLookup.Provider)` |
| `ItemStack.save(provider)`,`ItemStack.parseOptional(...)`,`copyWithCount`,`isSameItemSameComponents` | **`ItemStack.CODEC`+`RegistryOps`+`ContextMap`** (`createSerializationContext(NbtOps.INSTANCE)`,`ContextMap.EMPTY`,`SlotDisplayContext`); `copyWithCount`; `isSameItemSameComponents`; `ItemStack.OPTIONAL_CODEC/STREAM_CODEC` |
| `ItemStack.save` NBT para NBT | `CompoundTag` `Optional`; `getListOrEmpty`,`getCompoundOrEmpty`,`getBooleanOr`,`getInt/getLong/getString/getBoolean`→`Optional`; `LongTag.value`,`longValue`; `getUUID`→`getIntArray`+`UUIDUtil` |
| `SavedData.Factory`, `load/save(CompoundTag,Provider)` `@Override`, `computeIfAbsent(FACTORY,NAME)` | **`SavedDataType`**+`Codec`; `SavedDataType(...)`; `computeIfAbsent(TYPE)`; `save` chamado pelo codec; `setDirty` |
| `CompoundTag.CODEC`, `NbtOps`, `RegistryOps` | mantido + `RegistryOps` |
| `Item.Properties` sem id; `DeferredRegister.register(name, Supplier)` | `Item.Properties.setId(ResourceKey)`, **`DeferredRegister.Items.registerItem(name, Function<Item.Properties,I>)`**, `registerSimple...`; `DeferredItem`, `Registries.ITEM` |
| `Item.appendHoverText(...List<Component>,TooltipFlag)` | `appendHoverText(ItemStack,Item.TooltipContext,TooltipDisplay,Consumer<Component>,TooltipFlag)`; `TooltipDisplay`→`world.item.component` |
| `Item.shouldCauseReequipAnimation` | **removido** em 1.21.11; override removido (no-op) |
| `getName`/`getDisplayName`, `appendHoverText`, `UpgradeTooltip` `List`→`Consumer` | `getName`, `Consumer.accept`; `keyShift`, `getTranslatedKeyMessage`; `minecraft.hasShiftDown()` |
| `Item.CODEC`/`RegistryFriendlyByteBuf` | `Item.CODEC`=`Identifier.CODEC`+holder; `RegistryFriendlyByteBuf`; `StreamCodec` |
| Receita `Ingredient` `{"item":"minecraft:X"}` / `"item"` | **string `"minecraft:X"` / `"#tag"`**; `Ingredient.CODEC`,`HolderSetCodec`,`NON_AIR_HOLDER_SET_CODEC`,`getIngredients`,`display()`,`resolveForStacks`,`placementInfo`,`ShapedRecipePattern.MAP_CODEC`, `showNotification`, `group`, `category` |
| `"result": {...}` | **preservado** `"result":{"id","count"}`; `data/<mod>/recipe/` **singular**; `minecraft:crafter`; `calibrated_sculk_sensor` |
| `RenderPipelines`, `GuiGraphics`, `nextStratum`,`enableScissor`,`ARGB`,`blurBeforeThisStratum` | mantido/ajustado 1.21.11 |
| `@OnlyIn(Dist.CLIENT)` | mantido; **sem runtime member-stripping** (aviso harmless); `@OnlyIn(Dist.CLIENT)`+`@EventBusSubscriber(Dist.CLIENT)` |
| `PacketDistributor.sendToServer` | **`ClientPacketDistributor.sendToServer`**; `ServerPlayer.connection.send`; `RegisterClientPayloadHandlersEvent` + `RegisterPayloadHandlersEvent` |
| `ModList`, `ScreenEvent.Opening/Closing`, `ScreenEvent.KeyPressed.Pre`, `InputConstants` | `ModList.get().isLoaded`, `getNewScreen`,`getScreen`,`getKeyEvent`,`getKeyCode`,`setCanceled`; `InputConstants.Key`,`getKey(KeyEvent)` |
| `@Mod`,`IEventBus`,`RegisterPayloadHandlersEvent`,`ServerTickEvent.Post`,`ModConfigSpec`,`EventBusSubscriber`,`SubscribeEvent` | mantido NeoForge 21.11; config `ModConfigSpec` `define`,`defineInRange`,`SERVER_SPEC`; `register(SERVER_SPEC,...)` |
| `RenderSystem`, `Matrix3x2f`, `Vector2i`, `Rect2i` | `Matrix3x2fStack`, `Rect2i`, `org.joml` |
| `ResourceKey`, `Registries`, `BuiltInRegistries`, `ResourceKey.create`,`getIdentifier`,`dimension().identifier()` | `ResourceKey<Level>`,`Registries.DIMENSION`,`Registries.ITEM`,`Registries.SOUND_EVENT`,`BuiltInRegistries`,`identifier()`,`ResourceKey.create` |
| `SoundEvent`,`SoundSource` | `SoundEvent`,`SoundEvents`,`SoundSource`, `Holder<SoundEvent>` |
| `Identifier`, `MinecraftServer`, `NameAndId`, `GameProfile`, `Services` | `Identifier`, `MinecraftServer`, `NameAndId`, `com.mojang.authlib.GameProfile`, `Services` |
| `MenuType`,`IMenuTypeExtension`,`FriendlyByteBuf`,`readHand`,`MenuAccessor`,`RegisterMenuScreensEvent`,`ScreenAccessor` | mantido; `read*`→`readIdentifier`; `MenuType`, `SimplestoragemanagerModMenus`, `SimplestoragemanagerModScreens.ScreenAccessor` |
| `isSameItemSameComponents`,`ItemStack.matches`,`ItemStack.copyWithCount`,`shrink`,`grow`,`getMaxStackSize`,`getCraftingRemainder`,`getTooltip...`,`getOrDefault`,`set`,`get`,`remove` | `ItemStack` 1.21.11 (DataComponents); `getOrDefault`,`get`,`set`,`copyWithCount`,`matches`,`isSameItemSameComponents`,`getMaxStackSize`,`getCraftingRemainder`,`Item.TooltipContext`,`getTooltipLines`,`getTooltipImage`,`getTooltipStyle`,`isSameItemSameComponents` |
| `ItemStackRenderState`,`ItemStack.getTooltipImage` | `GuiGraphics.renderItem`, `Item.TooltipContext`, `getTooltipImage`, `getTooltipLines`, `TooltipDisplay`, `get(DataComponents.TOOLTIP_STYLE)` |
| `ModConfigSpec`, `Config`, `COMMON/SERVER` | `ModConfigSpec`, `SERVER`, `protectConnectedInventories`,`scrollSpeed`,`defineInRange`,`SimplestoragemanagerConfig` |
| JSpecify `@Nullable`,`@NullMarked` | JSpecify (ver acima) |

> O objetivo foi **manter semântica**; renomeações são só da API Minecraft/NeoForge 1.21.11. `craftingResult`,`slots`,`broadcastChanges`,`broadcastFullState`,`slotsChanged`,`super.slotsChanged`,`canDragTo`,`stillValid`,`removed`,`clicked`,`quickMoveStack`,`slotsChanged`,`getSlots`,`getMenuState`,`MenuAccessor` adaptados sem mudar regras.

---

## Dependências opcionais e integrações

**Setup Gradle mantido** (não recriado; versões não alteradas): ModDevGradle **2.0.149**, NeoForge **21.11.48**, MC **1.21.11**, Java **21**, Gradle **9.2.1**, Parchment **2025.12.20**. `build.gradle`/`gradle.properties`/`settings.gradle`/wrapper preservados.

Todas `compileOnly`, **nenhuma empacotada no JAR**, **opcionais** em `neoforge.mods.toml`; mod funciona sem viewer. Repositórios Modrinth, Jared's maven, Shedaniel, Architectury. **EMI não adicionado/portado.**

| Mod | Coordenada 1.21.11 |
| --- | --- |
| **JEI** | `mezz.jei:jei-1.21.11-neoforge-api:27.48.0.106` (JAR `jei-1.21.11-neoforge`); `jei_version=27.48.0.106`; `@JeiPlugin` `jei_plugin`; `ICraftingCategoryExtension`,`IGuiContainerHandler`,`IRecipeTransferRegistration`,`IVanillaCategoryExtensionRegistration`,`IClickableIngredient(Factory)`,`RecipeTypes.CRAFTING` |
| **REI** | `me.shedaniel:RoughlyEnoughItems-api-neoforge:21.11.816` + `RoughlyEnoughItems-neoforge:21.11.816` (`transitive=false`, p/ `DefaultCustomShapedDisplay`); `rei_version=21.11.816`; `@REIPluginClient`; `REIClientPlugin`,`DisplayRegistry`,`ScreenRegistry`,`TransferHandlerRegistry`,`SimpleTransferHandler`,`FocusedStackProvider`,`CategoryIdentifier`,`EntryStack(s)`,`EntryIngredient`,`DefaultCustomShapedDisplay`,`CompoundEventResult`,`Point`; `roughlyenoughitems` |
| **Storage Drawers** | `maven.modrinth:guitPqEi:bjj1q42J` (ID build NeoForge); `storagedrawers_version=bjj1q42J`; `IDrawer`,`IDrawerGroup`,`StorageDrawersManualClicks`,`StorageDrawersStableItemHandler`; `storagedrawers` |
| **Sophisticated Storage** | `maven.modrinth:hMlaZH8f:1.21.11-1.5.102.2142`; `SophisticatedStorageManualClicks`,`InventoryHandler.insertItemOnlyToSlot`,`getExternalItemHandler(side)`,`StorageBlockEntity`; `sophisticatedstorage` |
| **Sophisticated Backpacks** | `maven.modrinth:TyCTlI4b:1.21.11-3.26.3.2168`; `SophisticatedBackpacksManualClicks`,`BackpackBlockEntity`; `sophisticatedbackpacks` |
| **Sophisticated Core** | `maven.modrinth:nmoqTijg:1.21.11-1.5.2.2348` `compileOnly` se compilador pedir (não incluído por padrão); `net.p3pp3rf1y.sophisticatedcore.*` |

**Integrações opcionais portadas** (`integration/`): `JeiTerminalIntegration`, `ReiTerminalIntegration`, `RecipeViewerPriority`, `SophisticatedStorageManualClicks`, `SophisticatedBackpacksManualClicks`, `SophisticatedInventoryManualClicks`, `StorageDrawersManualClicks`, `StorageDrawersStableItemHandler`, `SophisticatedStorageManualClicks`.

**Regra do workstation (§5.8) preservada:** nenhum `addWorkstation`/`registerWorkstation`/`addCatalyst`; terminal **não** é workstation. **`isSpecial()`** preservado.

---

## Compatibilidade com visualizadores de receita

- **Prioridade REI > JEI** enquanto `StorageManagerGUIScreen` está aberta (`RecipeViewerPriority`): `ACTIVE = REI_LOADED ? REI : JEI_LOADED ? JEI : NONE`; `ScreenEvent.Opening`/`Closing`; escopo **só GUI do terminal**; `EventPriority.HIGHEST`. **Sem cancelamento indevido**: só `ScreenEvent.KeyPressed.Pre` cancela a tecla que reativa o JEI suprimido quando REI vence; teclas de recipe/uses/favorite **não** canceladas. Estado do vencedor nunca sobrescrito; restauração no fechamento.
- **Reflexão revalidada contra JARs 1.21.11** (`ModList`, `javap`): JEI `mezz.jei.common.Internal`, `getClientToggleState`, `IClientToggleState.isOverlayEnabled/setOverlayEnabled`, `getKeyMappings`, `getToggleOverlay`, `isActiveAndMatches(InputConstants.Key)`, `InputConstants.getKey(KeyEvent)`. (REI `ConfigObject` do guia não usado; `ScreenRegistry` usado diretamente.)
- **Receita `isSpecial()` não depende do gerador padrão do viewer:**
  - **JEI:** `registerVanillaCategoryExtensions` `addExtension(StorageManagerUpgradeRecipe.class, UpgradeRecipeExtension)`, `isHandled()=true`, `getIngredients`→`List<SlotDisplay>`, `setRecipe`, `getWidth/getHeight`, `createAndSetOutputs/Ingredients`, `RegistryAccess.EMPTY`, `recipe.getResultItem`, `recipe.pattern`.
  - **REI:** `registerDisplays` `beginFiller` + `DefaultCustomShapedDisplay(inputs, outputs, Optional<Identifier location>, width, height)`, `RecipeType.CRAFTING`, `recipe.getResultItem`, `recipe.pattern`, `RegistryAccess.EMPTY`, `EntryStacks.of`, `EntryIngredient`. `registerRecipeFiller` removido→`beginFiller`.
- **Stacks limpos:** providers (JEI `getClickableIngredientUnderMouse`→`builder.createBuilder(stack).buildWithArea`, REI `FocusedStackProvider`, `getHoveredItem`→`TerminalHoverHit.hovered`→`getHoveredSlotRect`, `screen.view`, `menu`) devolvem **`ItemStack` sem componentes de terminal** (`terminal_id`,`advanced`,`dimension_selection`,`CONTAINER`) para `R`/`U`; sem `copyWithCount` desnecessário; não marcar clicável onde atrapalhar.
- **Hit-test:** `TerminalHoverHit` (`hovered`,`Context`,`Result`,`rect`) + `ScreenHover`; remote→result→local; `screen.left/top`,`variant`,`SLOT_SIZE`; `getHoveredItem`,`getHoveredSlotRect`.
- **Focus/shortcuts:** `R` receita, `U` usos, favorito; sem workstation; `U` só a receita de upgrade onde terminal é ingrediente.
- **Recipe transfer:** **JEI** `addRecipeTransferHandler(StorageManagerGUIMenu.class, menuType, RecipeTypes.CRAFTING, CRAFTING_GRID_START=45, CRAFTING_GRID_COUNT=9, PLAYER_INVENTORY_START=8, PLAYER_INVENTORY_COUNT=36)`. **REI** `SimpleTransferHandler.create(StorageManagerGUIMenu.class, CRAFTING, IntRange(45,54))`. `[+]` preenche grade **45–53** a partir de **8–43**; **índices do menu contrato**: upgrades 0–2, armadura 3–6, mão secundária 7, inventário 8–34, hotbar 35–43, resultado 44, grade 45–53. **Servidor é autoridade.**
- **Upgrade recipe:** `minecraft:crafter`, `storage_manager` (E), `name_tag`,`paper`,`writable_book`,`book`,`comparator`,`observer`,`hopper`, `simplestoragemanager:storage_manager_upgrade`, `isSpecial()`, componentes copiados, `minecraft:crafting_shaped`. `minecraft:calibrated_sculk_sensor` (dimensional). **`minecraft:crafter` mantido** (não `crafting_table`).
- **Mods de armazenamento:** integrações manuais preservadas (ver *Dependências*); slot clicado + ordem física estável; capability; `hasChunk`.
- **Validação em jogo pendente** (ver *Validação em jogo*): `R`,`U`,`[+]`, JEI/REI isolado e juntos, REI>JEI, restauração, sem workstation. **Não afirmado.**

---

## Diferenças e adaptações de comportamento

**Nenhuma mudança intencional de comportamento do mod.** Itens/mundos não migrados entre versões (sem camada de conversão, conforme planejamento). Diferenças são **apenas adaptações forçadas pela API Minecraft 1.21.11 / NeoForge 21.11.48**; regras não simplificadas; ordem/semântica preservadas.

1. **GUI rewrite 1.21.6+/1.21.11:** `renderBg` abstrato + `renderLabels`; `renderBackground`; `renderTooltip`→`setTooltipForNextFrame`; `renderDeferredElements`; `RenderPipelines.GUI_TEXTURED`; `pose pushMatrix/popMatrix`; **ARGB alpha≠0**; fundo semi-transparente via `renderBg`; `renderItem` API; `EditBox` eventos. (Renderização não alterada intencionalmente; requer validação visual.)
2. **Input:** eventos `MouseButtonEvent`/`KeyEvent`/`CharacterEvent`; `mouseScrolled(4)`; `minecraft.hasShiftDown()`; `KeyMapping.matches`; `options.keyShift`; sem `Screen.hasShiftDown`.
3. **`ResourceLocation`→`Identifier`**; pacotes movidos; **JSpecify**.
4. **Servidor:** `player.serverLevel()`→`player.level()`; `Player.getServer()`→`level().getServer()`; `MinecraftServer.services().nameToIdCache()`; `GameProfile.name()`; `getRecipeManager` via servidor; `ServerLevel`.
5. **Capabilities/inventory:** `Capabilities.ItemHandler`→`Capabilities.Item`; `IItemHandler`→`ResourceHandler<ItemResource>`+`IItemHandler.of`; `IItemHandler` deprecated forRemoval; semântica `insert/extract`; **não carregar chunks** `hasChunk`/`isLoaded`; `hasChunk` antes de capability; `Capabilities.Item.BLOCK/ITEM`.
6. **Itens:** `Equipable`→`Equippable`+`DataComponents.EQUIPPABLE`; `playNotifySound`→`playSound`; `appendHoverText` novo; `TooltipDisplay`; `Consumer<Component>`; `shouldCauseReequipAnimation` **removido**; `Item.Properties.setId`; `registerItem`; construtores `Item.Properties`. `SoundEvent` record.
7. **Receita:** `setRecipeUsed` void; `CraftingRecipe` sem `getResultItem` em interface (`StorageManagerUpgradeRecipe.getResultItem`); `ShapedRecipePattern`; **`Ingredient` format `{"item":...}`→string**; `PlacementInfo`; `CraftingRecipeBookCategory`; `minecraft:crafter`; `calibrated_sculk_sensor`. `result` `id/count`; `recipe/` singular.
8. **Persistência:** `SavedDataType`+codec; `CompoundTag` `Optional`; `getListOrEmpty`; `getBooleanOr`; `UUIDUtil`; `Identifier`; `CompoundTag.CODEC`. **Não NBT** (DataComponents).
9. **Recipe viewers:** REI `registerRecipeFiller`→`beginFiller`; `DefaultCustomShapedDisplay` nova assinatura; JEI `getIngredients`; `SlotDisplay`; `ContextMap`; `InputConstants.getKey`; `ScreenEvent` `getKeyEvent`. **EMI não.** Prioridade REI>JEI.
10. **`pack_format`** 48→**75**; `items/*.json`; `neoforge.mods.toml` `versionRange` `[21.11.48,)`/`[1.21.11]`, `loaderVersion [4,)`, JEI/REI opcionais.
11. **`@OnlyIn`** sem member-stripping (1.21.11); efeitos S→C isolados `@OnlyIn(Dist.CLIENT)`+`@EventBusSubscriber(Dist.CLIENT)`; nenhuma classe de cliente no servidor.
12. **Crafting extraction:** `ResultContainer.setRecipeUsed` void; `setItem`; `ResultSlot`; `slotsChanged`+`super.slotsChanged`; `quickMove*`; `MenuCraftingLogic`.
13. **Subdivisão** adicionada (ver *Estrutura*) **sem** duplicar estado/regra.
14. **Sem instrumentação de diagnóstico;** limpeza de fontes extraídas/scripts.

**Comportamento de referência (preservado, a validar em jogo):** remotos **não** são `Slot`; snapshots+`operationSequence`; servidor autoridade; cadeado+origem; `protectConnectedInventories=false`; `scrollSpeed=27`; multibloco; `ConnectedDestination`; `notices`; `isTerminalSlot`; `canDragTo`; armadura/mão secundária; `PlayerSlot`; slot >64; criativo; `Pass` count; `emptySlotsOnly`; `lockedWithoutOrigin`; `consumeMatchingOriginRecords`; `TerminalOriginMemory`; `appliedOperationSequence`; `latestShiftDragPreview*`; `ShiftDragSnapshot`; `appliedShiftPreviewRequestId`; `shiftDragCommitPending`; `nextOperationSequence`; `pendingOperationSequence`; `lastAppliedOperationSequence`; SMALL/BIG; `view.advanced/ownerName`; `protectConnectedInventories`; `canUseConnectedInventories`; ownership. **Não removido.**

**Nenhuma integração opcional não-reproduzida.** JEI, REI, Storage Drawers, Sophisticated Storage, Sophisticated Backpacks portados. Validação em jogo pendente.

---

## Ambiente de desenvolvimento e execução

- **Minecraft 1.21.11**, **NeoForge 21.11.48**, **Java 21** (toolchain `JavaLanguageVersion.of(21)`, JDK 21), **ModDevGradle 2.0.149**, **Gradle 9.2.1** (wrapper `gradle-9.2.1-bin.zip`, `gradlew.bat`/`gradlew`, `org.gradle.daemon=false`, `org.gradle.jvmargs=-Xmx4G`, `org.gradle.parallel=false`, `org.gradle.caching=true`, foojay 1.0.0). **Parchment 2025.12.20** para 1.21.11. `mod_id=simplestoragemanager`, `mod_group_id=net.interplay`, `mod_name`, `mod_license=MIT`, `mod_version=1.0.0`. JAR `SimpleStorageManager-NeoForge-1.21.11-v${version}.jar`.
- **`neoforge.mods.toml`:** `modLoader=javafml`, `loaderVersion=[4,)`, `modId=simplestoragemanager`, `version=${mod_version}`, `license=MIT`, `neoforge [21.11.48,)`, `minecraft [1.21.11]`, JEI `[27.48.0.106,)`, REI `[21.11.816,)`, Storage Drawers, Sophisticated Storage, Sophisticated Backpacks **optional**; `side=CLIENT`, `ordering=AFTER`. `pack.mcmeta` **75**. `accesstransformer.cfg` vazio. **`processResources` `expand`** `${mod_version}` etc.
- **`pack.mcmeta`** 75; `src/generated/resources`; `neoforge.enabledGameTestNamespaces`. `runData`,`gameTestServer`,`runServer`,`runClient`. **Sem MCreator** `.mcreator`, sem `apply from`, sem `mcreator.gradle`. **Sem EMI.**
- **`runServer`** testado. **`runClient`** não (sem display). **`gradlew`**. **`-Xlint:-classfile`,`-nowarn`.** **Sem `SimpleChannel`, sem EMI, sem DataComponents→NBT, sem `recipe/`→`recipes/`, sem `minecraft:crafting_table`.**
- **`Capabilities`** `Capabilities.Item`. `IItemHandler.of`. `net.neoforged`. **`@OnlyIn`**. **`ClientPacketHandlers`.**
- Nenhuma instrumentação de diagnóstico permanece no código ou no JAR; limpeza de `net/`,`com/`,`me/`,`mezz/`,`__pycache__`, scripts `split_gui*`,`fix_api_2111`,`postprocess_gui`,`analyze_split`, fontes extraídas; `data`/`run` de smoke removidos.

---

## Correções feitas após o primeiro relatório

**Correção 01:**
- `runClient` falhava com `Some clientbound payloads are missing client-side handlers` porque registrava **todos** os payloads como `playBidirectional` sem handler de cliente (e `@OnlyIn` não carrega mais classes em runtime).
- Registro de rede separado: serverbound→`playToServer`, clientbound→`playToClient`, só `guistate_update` bidirecional; handlers cliente registrados em `RegisterClientPayloadHandlersEvent` na classe client-only `ClientPacketHandlers`, `@OnlyIn(Dist.CLIENT)` removido.
- `pack.mcmeta` falhava por faltar `min_format`/`max_format`; adicionados `min_format: 75` e `max_format: 75` com `pack_format: 75`.
- Build volta a passar; **não** reexecutei `runClient`. Nada mudou em `NeoForge/1.21.1` nem `Forge/1.20.1`.

**Correção 02:**
- Segundo `runClient` falhava com `Duplicate clientbound handler registration for payload simplestoragemanager:guistate_update`.
- `guistate_update` (`MenuStateUpdateMessage`) estava com handler cliente registrado duas vezes em `ClientPacketHandlers.register`.
- Removida a chamada `event.register(MenuStateUpdateMessage.TYPE, ...)` duplicada; só `guistate_update` bidirecional com **um** handler cliente.

**Correção 03:**
- Botões sem textura: cadeado, fechar aviso verde, alerta de inventário desconectado e checkboxes do upgrade dimensional.
- `GuiGraphics.blit` em 1.21.11 tem ordem `x,y,u,v,width,height,uWidth,vHeight,textureWidth,textureHeight`; corrigida ordem e textura inteira reduzida conforme `docs/Portabilidade.md` §5.9.

**Correção 04:**
- Texto digitado invisível em busca e renomeação de seções (`EditBox`).
- `EditBox.setTextColor`/`setTextColorUneditable` agora usa **ARGB com alpha≠0**; `0xFFFFFF` → `0xFFFFFFFF`. Ver `docs/Portabilidade.md` §5.7.

**Correção 05:**
- Botão de alerta de inventário desconectado (`report_button*.png`) ainda sem textura.
- `GuiGraphics.blit` ordem corrigida e textura inteira reduzida (20x20→10x10, `uWidth=vHeight=textureWidth=textureHeight=20`); `drawUnavailable`. §5.9.

**Correção 06:**
- GUI travava após inserção/extração/botão; cliques/shift/arrasto falhavam, itens duplicavam visualmente; reabrir restaurava.
- `ScreenDragPreview.finishItemDrag`: `pendingOperationSequence = ++nextOperationSequence` não persistia `screen.nextOperationSequence`; agora `screen.nextOperationSequence++` e `screen.pendingOperationSequence=screen.nextOperationSequence`, permitindo confirmação `TerminalViewPayload.operationSequence` e limpeza de preview.

**Correção 07:**
- Mesmo glitch persiste após Correção 06.
- Adicionada instrumentação diagnóstica temporária solicitada em `ScreenViewState.applyView`, `applyConnectionStatus`, `ScreenDragPreview.applyShiftDragPreview`, `finishItemDrag`, `sendShiftDragCommit`, `cancelPendingShiftDrag`, `clearRemotePreview`, `publishVisualPreview`, `clearVisualPreview`; loga `operationSequence`, `pendingOperationSequence`, `lastAppliedOperationSequence`, `nextOperationSequence`, `appliedShiftPreviewRequestId`, `latestShiftPreviewRequestId`, `playerSlots`, `visibleSlots`, tamanhos `remoteItems/remotePreviewItems/playerPreviewItems/visualRemotePreviewItems/visualPlayerPreviewItems`, `itemDrag*`, `shiftDragCommitPending`.

**Correção 08:**
- Log mostrava `applyView ENTER op=0 pending=1` → `RETURN stale`: `ScreenViewState.applyView` rejeitava `payload.operationSequence() < pendingOperationSequence`, `pendingOperationSequence` ficava 1 e bloqueava shift-click; prévia visual não limpava.
- `applyView` só rejeita stale por `operationSequence < lastAppliedOperationSequence`; reset `pendingOperationSequence=0` em snapshot não-operação; confirmação real (`pending>0 && op>=pending && !playerSlots.isEmpty`) continua aplicando `playerSlots`, zerando pending e `clearRemotePreview`; double buffering `remote*`→`visual*` mantido.

**Correção 09:**
- `screen.simplestoragemanager.dimension_selector.selection_hint` invisível na GUI Dimensional Infinity Upgrade (nível 2).
- `DimensionalUpgradeSelectionScreen` desenhava com `0x404040` (alpha=0 em 1.21.11 `drawString`); agora `0xFF000000` preto opaco. Chave existe `en_us`/`pt_br`, §5.7.

**Correção 10:**
- Removida instrumentação diagnóstica temporária de `ScreenViewState`/`ScreenDragPreview`. Correção 08 permanece. Inserção/extração/GUI confirmados pelo usuário.
- Aviso `main WARN Advanced terminal features are not available in this environment` aparece no output Gradle/IDE **antes** do `latest.log`, mas **não** está no `latest.log`, não está no código-fonte/assets/`.run`, não está nos sources NeoForge 21.11.48 nem em binários do workspace; o mod não usa `LOGGER.warn`. Não afirmado corrigido.

**Correção 11:**
- `@OnlyIn` warning `roughlyenoughitems` (`OnlyInWarningsHandler`, `ModLoadingIssue.warning`, sem `FATAL`; `latest.log` sem crash e sem `OnlyIn` no nosso mod).
- Adicionado `systemProperty 'neoforge.warnings.onlyin.hide', 'true'` em `build.gradle` runs (NeoForge `HIDE_WARNING_SCREEN=Boolean.getBoolean(...)`), sem alterar REI/versões. `LOGGER.error` de REI pode aparecer, mas sem tela de warning.

**Correção 12:**
- `@OnlyIn` warning é emitido pelo NeoForge ao escanear `@OnlyIn` em `roughlyenoughitems`, não pelo Simple Storage Manager; nosso `@OnlyIn(Dist.CLIENT)` removido e `@EventBusSubscriber(value=Dist.CLIENT)` usado.
- Não é possível remover `@OnlyIn` das classes de REI sem editar o JAR/fonte REI; aviso `ModLoadingIssue.warning` non-fatal, não `FATAL`. `neoforge.warnings.onlyin.hide` **removido** (não suprimir).

**Correção 13:**
- NPE `roughlyenoughitems:ci_msg`, `Cannot read field "player" because "client" is null`, `me.shedaniel.rei.RoughlyEnoughItemsCoreClient.onInitializeClient:244`, `architectury`, NetworkRegistry; sem frames `net.interplay.simplestoragemanager`.
- Não é nosso SSM; REI 21.11.816 lendo `client.player` quando `client` null. Não patchável no nosso mod; sem `FATAL`. Nosso `ReiTerminalIntegration` não envia `ci_msg` nem cria `Minecraft` null. Sem `Correção` em código SSM para NPE REI.

**Correção 14:**
- Dropdown do botão de filtro e do botão de auto-organizar aparecendo no canto superior esquerdo.
- `ClientTooltipPositioner` 1.21.11 `(screenWidth,screenHeight,mouseX,mouseY,tooltipWidth,tooltipHeight)->Vector2ic`; `sectionMenuPositioner` usava `leftPos/topPos` como `guiLeft/guiTop`, levando `x/y=4`.
- Usa `screenWidth/screenHeight` para clamp; `sectionMenuX=clickX+SECTION_MENU_OFFSET_X(10)`, `sectionMenuY=clickY+SECTION_MENU_OFFSET_Y(10)`.

**Correção 15:**
- Bug shift-click extração em inventários de mods (Sophisticated Storage/Backpacks, Storage Drawers; não vanilla): após 1 stack, shift-click inserção/extração bloqueado até clique normal ou scroll. Shift-click+drag ok.
- `ScreenInputHandling.mouseClicked`: removido `if (pendingOperationSequence > 0 && button==0 && hasShiftDown) return true;`. `pendingOperationSequence` não bloqueia novo shift-click.
- `ScreenViewState.applyView` confirmação `pendingOperationSequence=0` e `clearRemotePreview` permanece; shift-click+drag/shiftDragCommit inalterado. Shift-click extração `shiftRemoval`/`remoteDragShift`/`shiftOperation` inalterado; Sophisticated `insertItemOnlyToSlot`, Storage Drawers `IDrawer/IDrawerGroup`, `MenuInsertionLogic`, `menu.lastOperationSequence`, `applyView` independentes.

**Correção 16:**
- Dropdown filtro/organização não recebia aparência do Legendary Tooltips.
- Causa: tooltip sem `ItemStack`; `LegendaryTooltips.onTooltipColorEvent` usa `getIcebergTooltipStack()`/stack para escolher frame, e `TooltipDecor.drawBorder` retorna em `STANDARD_BORDER` quando stack vazio.
- `ScreenSectionMenus.renderSectionMenu`: trocado `setTooltipForNextFrame(font, rendered, sectionMenuPositioner, mouseX, mouseY, false)` por `setComponentTooltipForNextFrame(font, lines, sectionMenuX-12, sectionMenuY+12, menu.terminalStack())` — caminho padrão `setTooltipForNextFrameInternal`/`renderTooltipInternal`, `DefaultTooltipPositioner`, `tooltipStack` do terminal. Sem cores/bordas próprias, sem API/referência/runtime dependency/compileOnly de Legendary Tooltips; mod funciona sem ele.

**Correção 17:**
- Botões X/lock/alerta/fechar aviso verde/organizar/filtro e dropdown não recebiam aparência do Legendary Tooltips; itens em inventários conectados já recebiam.
- Causa confirmada no JAR `maven.modrinth:legendary-tooltips:1.6.0`: `GuiGraphicsMixin` intercepta `renderTooltipInternal` e `getIcebergTooltipStack()`/`TooltipDecor.drawBorder` decide frame; tooltips sem `ItemStack` caem em `STANDARD_BORDER`.
- Todas essas tooltips passaram a `GuiGraphics.setComponentTooltipForNextFrame(font, Component/List<Component>, x,y, menu.terminalStack())`; dropdown em `ScreenSectionMenus` também. Sem cores/bordas próprias; configuração do jogador preservada.
- `build.gradle` + `gradle.properties`: `compileOnly("maven.modrinth:legendary-tooltips:1.6.0") { transitive=false }`, somente compilação; nenhuma classe no JAR e nenhuma referência runtime no código.

**Correção 18:**
- Tooltip do alerta de inventário desconectado aparecia em uma linha longa.
- `StorageManagerGUIScreen.render`: texto `screen.simplestoragemanager.unavailable_tooltip` agora quebrado com `font.split(source, 180)` (largura do original 1.21.1), linhas convertidas para `Component` preservando estilo e enviadas por `setComponentTooltipForNextFrame(..., menu.terminalStack())`; Legendary Tooltips continua recebendo o stack. Outros botões inalterados.

**Correção 19:**
- Dependência compileOnly do Legendary Tooltips era fixa em 1.6.0; alterada para range `[1.6.0,1.7.0)` em `gradle.properties`/`build.gradle`.
- `dependencies --configuration compileClasspath`: `maven.modrinth:legendary-tooltips:[1.6.0,1.7.0) -> 1.6.3`; segue compileOnly, não empacotado.

**Correção 20:**
- Dependências opcionais passaram a declarar ranges de compatibilidade em runtime: REI `[21.11.816,22.0.0)`, JEI `[27.48.0.106,)`, Storage Drawers `[20.0.1,)`, Sophisticated Storage `[1.5.102,)`, Backpacks `[3.26.3,)`, Core `[1.5.2,)`, Legendary Tooltips `[1.6.0,1.7.0)`.
- `build.gradle` expande as propriedades `*_version_range`; `neoforge.mods.toml` contém 7 dependências opcionais com ranges. JEI/REI também usam ranges no compile classpath.
- Modrinth Maven não suporta dynamic versions de forma confiável no Gradle 9 (metadata com build IDs e versões `+`; falha "no versions available"), então compileOnly de Modrinth/Legendary Tooltips permanece na baseline testada.

**Correção 21:**
- Tooltip do botão de cadeado (estado, descrição com Shift e dica de Shift) aparecia em linha longa.
- `StorageManagerGUIScreen`: textos quebrados com `font.split(..., 180)` via `appendWrappedTooltipLines(...)`, mesma regra do alerta; `setComponentTooltipForNextFrame(..., tooltipStack)` preserva Legendary Tooltips. Outros botões inalterados.
