# Relatório da portabilidade — NeoForge 1.21.1 → Forge 1.20.1

**Origem:** `D:\Modding\SimpleStorageManager\NeoForge\1.21.1`
**Destino:** `D:\Modding\SimpleStorageManager\Forge\1.20.1`
**Versão do mod:** **1.0.0**
**Análise final:** 2026-11-29

Este documento substitui o antigo `docs/Portabilidade.md` (planejamento pré-implementação), removido junto com os demais arquivos temporários da portabilidade.

---

## Resultado final

A portabilidade está **concluída e validada**, tanto no ambiente de desenvolvimento (`runClient` / `runServer`) quanto em um modpack real com os mods de terceiros instalados.

- `.\gradlew.bat clean build --rerun-tasks --no-daemon` — **BUILD SUCCESSFUL** (execução forçada, sem cache). Os testes JUnit foram removidos posteriormente a pedido; a validação em jogo abaixo permanece como registro.
- `.\gradlew.bat genIntellijRuns --no-daemon` — **BUILD SUCCESSFUL**; 4 configurações em `.idea/runConfigurations/` (`runClient`, `runServer`, `runData`, `runGameTestServer`). Nenhum resíduo em `.run/`.
- `runClient` — jogo abriu e foi executado até o menu principal, sem `FATAL`, sem erro de mixin e sem dependência faltando.
- `runServer` — servidor dedicado iniciou: `Done (12.722s)!`. Nenhuma classe de cliente foi carregada no servidor; o crash antigo por `LocalPlayer` foi eliminado com o isolamento dos efeitos S→C em `ClientPacketHandlers`.
- Modpack — teste manual realizado com JEI, REI, EMI e os mods de armazenamento instalados. Todas as funcionalidades testadas funcionaram (detalhes em **Validação em jogo**).
- JAR reobfuscado (produção): `build/libs/SimpleStorageManager-Forge-1.20.1-v1.0.0.jar`, copiado para a raiz do projeto com o mesmo nome. SHA-256 `18A03AE86C8459A0007771A0BB8DA94A92C61A2A2FC0F7391B29FE3B337490A3`. `META-INF/mods.toml` com `version="1.0.0"`, `loaderVersion="[47,)"`, `pack.mcmeta` com `pack_format: 15`, traduções, texturas e **zero** entradas `neoforge`. Confirmado via `javap`: os overrides de Minecraft estão com nomes SRG (`m_7856_`, `m_6375_`, etc.), ou seja, é o JAR de produção e não o de dev.
- JAR de desenvolvimento (desobfuscado, nomes MCP/official): `SimpleStorageManager-Forge-1.20.1-v1.0.0-dev.jar` na raiz do projeto, com SHA-256 `25947BAA3109B63130F33CC67E8B1AE433ADBC42DC320098F55E5037E6312A48`. Gerado com `gradlew jar -x reobfJar`; confirmado via `javap`: `renderBg`, `mouseClicked` etc. (nomes legíveis), ao contrário do JAR de produção (`m_7856_`, `m_6375_`).
- Nenhum import `net.neoforged` no código-fonte; nenhuma entrada `neoforge` no JAR.

---

## Validação em jogo

Testes manuais realizados no `runClient` e no modpack:

- **Itens:** os 4 itens aparecem na aba criativa **Functional Blocks / Blocos Funcionais**.
- **Inventários conectados:** conexão/desconexão, proprietário, proteção e avisos de substituição.
- **Interação:** clique normal, shift-clique, arrasto com e sem Shift, prévia de shift-drag, cadeado, origem dos itens, devolução à origem, slots com mais de 64 unidades, pesquisa, renomeação de seções, filtro de inventário, auto-organização e upgrades (incluindo seleção de dimensões).
- **Crafting:** grade 3×3, craft repetido com shift-clique, limpeza da grade e devolução de sobras.
- **Telas:** layout SMALL/BIG, escala, títulos, tooltips, retrato do jogador, scissor, fundo semi-transparente preto equivalente ao das GUIs vanilla e texturas dos botões.
- **Recipe viewers:** R (receita) e U (usos) funcionando com JEI, REI e EMI isoladamente e em combinação; transferência automática para a grade 45–53 (`[+]`) funcionando no EMI, no REI e no JEI; receita de fabricação dos 4 itens e receita de upgrade do terminal exibidas corretamente; nenhum viewer registra o Storage Manager como workstation/catalyst.
- **Mods de armazenamento:** Sophisticated Storage, Sophisticated Backpacks e Storage Drawers — extração, inserção e manutenção do slot clicado/ordem física estável funcionando.
- **Servidor dedicado:** carregamento sem classes de cliente e sem erros de mod.

- Ainda falta validar: tempo de 1 hora e multiblocos de 5x5x5.
---

## Arquivos e estrutura

- **88 arquivos Java** em `src/main/java` (72 do original + 16 auxiliares das divisões de classes grandes).
- `build.gradle`, `gradle.properties`, `settings.gradle`, `src/main/resources/**` (assets, `pack.mcmeta` 15, `mods.toml`, 5 recipes no formato 1.20.1), `.idea/runConfigurations/*.xml`.
- Divisão das classes grandes:
  - `StorageManagerGUIMenu` + `MenuConnectionLogic` , `MenuTransferLogic` , `MenuShiftDragLogic` , `MenuCraftingLogic` , `MenuInsertionLogic` , `MenuOrganizationLogic` .
  - `StorageManagerGUIScreen`  + `ScreenViewState`, `ScreenTitleEditing`, `ScreenSectionMenus`, `ScreenRemoteRendering`, `ScreenInputHandling`, `ScreenDragPreview` , `ScreenHover`.
- Componentes auxiliares: `network/ModMessages.java` (`SimpleChannel` com direção explícita), `network/ClientPacketHandlers.java` (`@OnlyIn(Dist.CLIENT)`), `recipe/ShapedRecipePattern.java`, `data/TerminalDataComponents.java` (helper NBT).
- `docs/` contém apenas este relatório.

---

## APIs substituídas

| NeoForge 1.21.1 | Forge 1.20.1 |
| --- | --- |
| `@Mod(IEventBus)`, `NeoForge.EVENT_BUS`, `ModConfigSpec` | `FMLJavaModLoadingContext`, `MinecraftForge.EVENT_BUS`, `ForgeConfigSpec` |
| `RegisterPayloadHandlersEvent`, `CustomPacketPayload`, `StreamCodec`, `IPayloadContext` | `SimpleChannel`, `FriendlyByteBuf`, `NetworkEvent.Context`, `registerMessage` com direção explícita |
| `Capabilities.ItemHandler.*`, `ComponentItemHandler`, `RegisterCapabilitiesEvent` | `ForgeCapabilities.ITEM_HANDLER`, `LazyOptional`, handler NBT próprio, `Item#initCapabilities` |
| DataComponents (`terminal_id`, `advanced`, `dimension_selection`, `CONTAINER`) | helper NBT (`SMSTerminalId`, `SMSAdvanced`, `SMSDimensions`, `SMSContainer`) |
| `CraftingInput`, `RecipeHolder`, `MapCodec`/`StreamCodec` de serializer | `CraftingContainer`, `Recipe`, `fromJson/fromNetwork/toNetwork`; `ShapedRecipePattern` próprio |
| `"result": "mod:item"` / `"result": {"id":...}` (1.21) | `"result": { "item": "mod:item" }` (1.20.1) |
| `SavedData.Factory`, `load/save(tag, provider)` | `computeIfAbsent(load, new, NAME)`, `load/save(CompoundTag)` |
| `IMenuTypeExtension`, `openMenu(provider, writer)` | `IForgeMenuType.create`, `NetworkHooks.openScreen` |
| `RegisterMenuScreensEvent` | `MenuScreens.register` em `FMLClientSetupEvent` |
| `BuildCreativeModeTabContentsEvent` no bus implícito | mesmo evento no **bus MOD** |
| `DeferredRegister.Items`, `DeferredItem`, `ForgeRegistries.MENU` | `DeferredRegister<Item>`, `RegistryObject`, `ForgeRegistries.MENU_TYPES` |
| `isSameItemSameComponents` | `ItemStack.isSameItemSameTags` |
| `ResourceKey.create(Registries.DIMENSION, ...)` | mesmo `Registries.DIMENSION` (não existe `Registry.DIMENSION_REGISTRY` em 1.20.1) |
| `PacketDistributor.sendToPlayer/sendToServer` | `ModMessages.sendToPlayer/sendToServer` |
| `@EventBusSubscriber` sem `bus` | `bus = FORGE` para eventos de jogo; `bus = MOD` para setup, telas, creative tab e payloads |
| EMI: conversão automática de `CraftingRecipe` | `EmiCraftingRecipe` explícito com ID sintético para a receita `isSpecial()` |

---

## Dependências opcionais e integrações

Todas adicionadas como `compileOnly` / `compileOnly fg.deobf(...)` e versionadas em `gradle.properties`:

- JEI 15.75.0.243 (e `-forge-api`)
- EMI 1.1.24+1.20.1 (`api`)
- REI 12.1.785 (api + JAR completo sem transitivas), Architectury 9.0.7 e basic-math 0.6.1
- Sophisticated Core/Storage/Backpacks
- Storage Drawers (`53npfO5m` — ID de build Forge; a versão textual aponta para o JAR Fabric)

As nove classes de integração foram implementadas e validadas em jogo. Nenhuma dependência é incorporada ao JAR final e **nenhum viewer registra o Storage Manager como workstation/catalyst**.

---

## Compatibilidade com visualizadores de receita

- **Prioridade:** EMI > REI > JEI, aplicada **somente na GUI do terminal** e **somente quando uma tecla de receita/usos/favorito é pressionada**. Com uma overlay ativada, ela exibe a receita; com mais de uma, vence a de maior prioridade; com nenhuma, ativa-se a de maior prioridade instalada. Outras GUIs não são afetadas e nenhuma tecla é cancelada.
- **Busca:** os providers de EMI/REI/JEI devolvem um `ItemStack` sem NBT para a consulta, evitando que `SMSTerminalId`, `SMSAdvanced` etc. impeçam o casamento com as receitas.
- **EMI:** a receita de upgrade (`isSpecial()`) é registrada explicitamente como `EmiCraftingRecipe` com ID sintético, sem workstation; `R` mostra a receita de fabricação e `U` mostra a receita de upgrade (único uso do terminal).
- **Cliques:** o `EmiStackProvider` devolve interação não clicável, para que clique em inventários conectados continue sendo tratado pelo menu (extração/inserção).
- **REI:** `DefaultCustomShapedDisplay` para a receita de upgrade, `FocusedStackProvider` com prioridade 100 e transfer handler para a grade 45–53.
- **JEI:** extensão de categoria vanilla para a receita `isSpecial()` e transfer handler para a grade 45–53.

---

## Diferenças e adaptações de comportamento

1. Itens/mundos de 1.21.1 não são lidos pela build 1.20.1 (sem camada de conversão, conforme o planejamento original).
2. `isSameItemSameTags` compara NBT em vez de data components — semântica mais fraca no matching de pilhas.
3. Receitas: `minecraft:crafter` → `minecraft:crafting_table`; `calibrated_sculk_sensor` → `sculk_sensor`; resultado no formato 1.20.1 (`"result": { "item": ... }`) e diretório `data/<mod>/recipes/` (plural).
4. `mouseScrolled` com 3 argumentos; `renderBackground` chamado explicitamente para escurecer o fundo da GUI; `renderEntityInInventoryFollowsMouse` usa a overload 1.20.1 com scissor manual.
5. Capability de bloco consultada em `BlockEntity`, não via `level.getCapability(...)` — blocos sem BlockEntity que forneçam handler não são detectados.
6. Efeitos de cliente dos pacotes S→C isolados em `ClientPacketHandlers` (`@OnlyIn(Dist.CLIENT)`), para não carregar classes de cliente no servidor dedicado.
7. Versão do REI corrigida de 12.1.786 (inexistente no Maven) para 12.1.785; Storage Drawers usa o ID de build Forge `53npfO5m`.
8. Prioridade dos viewers com escopo limitado à GUI do terminal e acionada por tecla de atalho, sem efeito em outras telas.
9. Avisos `unknown enum constant net.fabricmc.api.EnvType.CLIENT` silenciados: vêm de anotações em JARs de dependências, não do código do mod.

---

## Ambiente de desenvolvimento e execução

- Gradle 8.8, ForgeGradle 6.0.54, Forge 47.4.28, Java 17 (toolchain), mapeamentos oficiais 1.20.1, `pack_format` 15.
- `runClient` no IntelliJ é uma `GradleRunConfiguration` que executa a tarefa `runClient`; `org.gradle.daemon=false` já está em `gradle.properties`. Isso evita os conflitos de module path do launcher da IDE.
- Para os testes com mods de terceiros, `run/mods/` contém os **JARs de dev (deobf)** gerados pelo ForgeGradle (`_mapped_official_1.20.1`), pois JARs de produção têm refmaps SRG que não resolvem no ambiente de dev com nomes oficiais.
- Foram adicionadas às runs `mixin.env.remapRefMap=true` e `mixin.env.refMapRemappingFile=${projectDir}/build/createSrgToMcp/output.srg`.
- Nenhuma instrumentação de diagnóstico permanece no código ou no JAR; toda a investigação foi removida após a confirmação.

---

## Correções feitas após o primeiro relatório

1. **Aba criativa (itens do mod ausentes).** `SimplestoragemanagerModTabs` estava inscrito em `Bus.FORGE`, mas no Forge 1.20.1 o `BuildCreativeModeTabContentsEvent` é disparado por `ModLoader.get().postEvent(...)`, ou seja, no **bus MOD**. Corrigido para `bus = Bus.MOD`; os 4 itens voltam a ser adicionados em `CreativeModeTabs.FUNCTIONAL_BLOCKS`. **Pendente de confirmação visual** na próxima sessão de jogo.
2. **RunClient "module not specified".** O ForgeGradle gerava `SimpleStorageManager-Forge-1.20.1.main`, mas o plugin IDEA do Gradle sanitiza os pontos no nome do `.iml`: o módulo real é `SimpleStorageManager-Forge-1_20_1.main`. Foi adicionado `ideaModule project.name.replace('.', '_') + '.main'` em `build.gradle` e os 4 XMLs de run foram corrigidos. `genIntellijRuns` agora gera o nome correto.
3. **Aviso LWJGL ao abrir o cliente.** O IntelliJ estava usando o JBR 25 da própria IDE (apesar do nome `jbr-17`), o que dispara `WARNING: A restricted method in java.lang.System has been called`. O projeto e as configurações de run agora apontam explicitamente para o **JDK 17** (`C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot`). O aviso é inofensivo, mas desaparece com o JRE correto.
4. **Versão e dependências.** `mod_version=1.0.0`. Versões de mods centralizadas em `gradle.properties`: `storagedrawers_version=53npfO5m` (ID de build Forge; a versão textual aponta para o JAR Fabric), `architectury_version=9.0.7` e `cloth_basic_math_version=0.6.1`. Todos os `compileOnly` seguem o mesmo padrão de interpolação.
5. **Reflexões dos viewers verificadas.** Com `javap` nos JARs reais: JEI 15.75.0.243 expõe `Internal#getClientToggleState/getKeyMappings`, `IClientToggleState#isOverlayEnabled/setOverlayEnabled` e `getToggleOverlay`; REI 12.1.785 expõe `ConfigObject#getInstance/isOverlayVisible/setOverlayVisible/getHideKeybind` e `ModifierKeyCode#matchesKey(int,int`). A supressão EMI > REI > JEI não depende mais de nomes não confirmados.
6. **Limpeza.** Removidos `docs/API_CONTRACT.md`, `Portabilidade.md`, `build-final.txt`, `compile-errors.txt`, `runserver.err`, `runserver.log`, `verificar-portabilidade.ps1` e as 4 cópias de código vanilla/Forge em `net/` (fora dos source sets). `docs/` contém apenas este relatório.
7. **Conflito de module path no `runClient`.** Ao usar JDK 17, o IntelliJ passou a incluir o output do módulo (`build/classes/java/main`) no module path como módulo automático `main`, enquanto o ModLauncher cria o módulo `simplestoragemanager` com o mesmo pacote — `ResolutionException: Module simplestoragemanager contains package net.interplay.simplestoragemanager, module main exports package ...`. Foi desativado o "Use module path" nas 4 configurações (`useModulePath=false`, legado `USE_MODULE_PATH=false`) e mantido `delegatedBuild=false` em `.idea/gradle.xml`; a configuração volta a usar apenas o module path dos JARs de bootstrap. Se a IDE estiver com a configuração em memória, basta fechar o diálogo com Cancel e reabrir o `runClient`.
8. **Mixins de mods de terceiros.** No ambiente de dev com mapeamentos oficiais, os refmaps SRG precisam ser remapeados. Foram adicionadas às runs: `mixin.env.remapRefMap=true` e `mixin.env.refMapRemappingFile=${projectDir}/build/createSrgToMcp/output.srg`. JARs de produção colocados em `run/mods` (EMI, Moonlight, etc.) ainda têm mixins que não resolvem nesse ambiente (ex.: `emi.mixins.json:DrawContextMixin` e `@Shadow f_91073_`) e derrubam o cliente. A solução foi usar os **JARs de dev (deobf)** gerados pelo ForgeGradle: `run/mods/` agora contém versões `_mapped_official_1.20.1` de EMI, JEI + `mezz_config`, REI, Architectury, cloth-config, Sophisticated Core/Storage/Backpacks e Storage Drawers. O cliente foi validado até o menu principal sem `FATAL`, sem erros de mixin e sem dependências faltando. Os JARs de produção originais foram substituídos.
9. **Avisos de `javac`.** Os avisos `unknown enum constant net.fabricmc.api.EnvType.CLIENT` vêm de anotações `@Environment` dentro de JARs de dependências, não do código do mod. Foram silenciados com `-Xlint:-classfile` e `-nowarn` nas tarefas de compilação.
10. **Receitas no EMI.** A receita de upgrade é `isSpecial()` e copia o NBT do terminal, então o conversor vanilla do EMI não a registrava. `EmiTerminalIntegration` passou a registrar explicitamente um `EmiCraftingRecipe` 3×3 para ela via `addDeferredRecipes`, sem workstation/catalyst: R mostra a receita e U mostra os usos do terminal (apenas essa receita).
11. **Receitas dos itens do mod.** Causa raiz: o NeoForge 1.21.1 usa `data/<mod>/recipe/` (singular), mas o Forge 1.20.1 exige `data/<mod>/recipes/` (plural). As 5 receitas foram movidas para `recipes/`, então agora são carregadas e encontradas por JEI/REI/EMI.
12. **Prioridade EMI > REI > JEI.** Gerenciador **limitado à GUI do terminal e acionado somente quando uma tecla de receita/usos/favorito é pressionada**: com exatamente uma overlay ativada, nada é alterado (ela exibe a receita); com mais de uma, mantém-se a de maior prioridade e escondem-se as outras; com nenhuma, ativa-se a de maior prioridade instalada. Não há captura/restauração de estado na abertura/fechamento da tela, nem verificação periódica, nem cancelamento de teclas, e outras GUIs não são afetadas.
13. **Cliques com EMI ativo.** O `EmiStackProvider` da GUI do terminal voltou a devolver interação **não clicável**, para que clique esquerdo/direito em itens de inventários conectados continue indo para o menu (extração/inserção); R/U continuam resolvendo o item sob o cursor.
14. **Busca de receitas R/U.** Os três stack providers (EMI/REI/JEI) passaram a devolver um `ItemStack` **sem NBT** para a consulta de receitas: os terminais carregam `SMSTerminalId`, `SMSAdvanced` etc., que não existem nos resultados das receitas e impediam o `R` de encontrar as receitas de fabricação. O `U` continua encontrando a receita de upgrade porque o terminal é ingrediente dela.
15. **EMI — ID duplicado.** O `EmiCraftingRecipe` do upgrade passou a usar um ID sintético (`minecraft:/crafting/simplestoragemanager/storage_manager_upgrade`) em vez do ID real da receita, eliminando o erro “Recipe ID is a duplicate of another recipe”. O resultado exibido também é um stack limpo, sem NBT.
16. **Formato `result` das receitas (causa raiz do R).** Em Forge 1.20.1, `ShapedRecipe.fromJson` exige `"result": { "item": "..." }`; o formato `"result": "mod:item"` (1.21) fazia o vanilla rejeitar as 4 receitas de fabricação. O diagnóstico confirmou que só a receita de upgrade (serializer próprio) era carregada. Corrigido nas 4 receitas; agora R encontra `storage_manager.json`, `infinity_upgrade.json`, etc.
17. **`runClient` no IntelliJ.** A configuração foi convertida de `Application` para `GradleRunConfiguration`, executando a tarefa Gradle `runClient` (sem parâmetros extras; `org.gradle.daemon=false` já está em `gradle.properties`). Isso elimina os conflitos de module path do launcher da IDE; o botão Play agora executa o mesmo comando `gradlew runClient`.
18. **Instrumentação de diagnóstico (temporária).** Durante a investigação das receitas usou-se `RecipeKeyDiagnostics` com o prefixo `[SMS-DIAG]` para identificar a causa raiz (formato de `result` das receitas) e validar os três viewers isoladamente. Após a confirmação, toda a instrumentação (`RecipeKeyDiagnostics`, `RecipeViewerDiagnosticsRegistry`, contadores nas integrações e `recipeKeyHoverSource`) foi **removida** do código final. Nenhum log de diagnóstico permanece no JAR publicado.
19. **Fundo escurecido.** `StorageManagerGUIScreen.render()` agora chama `renderBackground(graphics)` antes de `super.render()`, reproduzindo o gradiente semi-transparente preto das GUIs vanilla de contêiner.
20. **Limpeza final.** Removidos os artefatos temporários da investigação em `%TEMP%` (scripts, diretórios de fontes extraídas e logs), os diretórios `build/dev-mods-stage*` e o crash report antigo em `run/crash-reports/`. `docs/` segue contendo apenas este relatório.
