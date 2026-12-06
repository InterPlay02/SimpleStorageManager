# Portabilidade — Simple Storage Manager

**De:** NeoForge 1.21.1 (Minecraft 1.21.1, NeoForge 21.1.262, Java 21, ModDevGradle 2.0.141)
**Para:** NeoForge 1.21.11 (Minecraft 1.21.11, NeoForge 21.11.48, Java 21, ModDevGradle 2.0.149)
**Data da análise:** 2026-12-05
**Status:** análise do projeto e **preparação inicial do ambiente concluída**. **A portabilidade do código Java ainda NÃO foi realizada.**

---

## 1. Objetivo e escopo

Este documento é o guia de trabalho para a portabilidade do Simple Storage Manager do NeoForge 1.21.1 para o NeoForge 1.21.11. Nesta etapa:

- **Ainda não** foram copiadas ou reescritas as 72 classes Java do projeto original para o projeto de destino.
- **Ainda não** foram adaptados algoritmos, menu, telas, payloads, integrações, recipes, assets nem comportamento do mod.
- Foram **analisados**: `D:\Modding\SimpleStorageManager\Forge\1.20.1\docs\Portabilidade.md`, `D:\Modding\SimpleStorageManager\Forge\1.20.1\docs\RELATORIO_PORTABILIDADE.md`, `D:\Modding\SimpleStorageManager\NeoForge\1.21.1\docs\resumo.md`, o projeto original `D:\Modding\SimpleStorageManager\NeoForge\1.21.1` e o projeto de destino `D:\Modding\SimpleStorageManager\NeoForge\1.21.11`.
- Foi **preparado/validado** apenas o ambiente Gradle do projeto-alvo: `build.gradle`, `gradle.properties`, `gradle-wrapper.properties`, `META-INF/neoforge.mods.toml`, wrapper executável e configuração de run. A versão do mod passou a ser **1.0.0**.

Diferentemente da portabilidade anterior, **não há troca de loader**: origem e destino são NeoForge/ModDevGradle. A migração é de versão do Minecraft dentro da mesma linha de loader. Isso concentra todo o esforço nas mudanças de API do Minecraft entre 1.21.1 e 1.21.11.

Categorias usadas neste documento:

- **[PRESERVAR]** — lógica própria do mod; deve sobreviver com o mesmo significado, alterando no máximo a API ao redor.
- **[ADAPTAR]** — API do Minecraft/NeoForge ou de terceiros que mudou entre 1.21.1 e 1.21.11.
- **[VERIFICAR]** — ponto cuja forma exata precisa ser conferida por compilação, `javap`/fontes da versão 1.21.11 ou teste em jogo. Não presumir.

> **Regra derivada do relatório da portabilidade anterior:** nada do que era específico do Forge 1.20.1 deve ser trazido para cá. Em particular: não converter DataComponents em NBT, não renomear `recipe/` para `recipes/`, não trocar `minecraft:crafter` por `minecraft:crafting_table`, não usar `SimpleChannel` e não adicionar EMI (fora do escopo desta versão).

---

## 2. Resumo dos projetos analisados

### 2.1 Projeto original (NeoForge 1.21.1)

**Caminho:** `D:\Modding\SimpleStorageManager\NeoForge\1.21.1`

| Arquivo | Conteúdo relevante |
| --- | --- |
| `build.gradle` | ModDevGradle **2.0.141**; NeoForge **21.1.262** (literal); toolchain **Java 21**; JAR `SimpleStorageManager-NeoForge-1.21.1-v${version}.jar`; `processResources` expande `${mod_version}`; `apply from: 'mcreator.gradle'` (vazio); `resolutionStrategy.force` no ID de build do Storage Drawers (`px0CCB06`). |
| `gradle.properties` | `mod_version=1.2.1`; ranges de Sophisticated Core/Storage/Backpacks, Storage Drawers, EMI, JEI e REI, todos limitados à linha 1.21.1. |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle **9.9.0**. |
| `settings.gradle` | foojay resolver 1.0.0; sem `rootProject.name`. |
| `src/main/resources/META-INF/neoforge.mods.toml` | `loaderVersion="[4,)"`; `versionRange="[21.1.262,21.2)"`; minecraft `[1.21.1]`; EMI e REI como `type="optional"`; JEI **não** declarado como dependência opcional. |
| `src/main/resources/pack.mcmeta` | `pack_format: 48`. |
| `META-INF/accesstransformer.cfg` | Somente comentários — nenhum AT customizado. |

Fontes: **72 arquivos Java** em `src/main/java/net/interplay/simplestoragemanager/`.

| Pacote | Arquivos |
| --- | --- |
| raiz | `SimplestoragemanagerMod.java` (82) |
| `init/` | `ModItems`, `ModMenus`, `ModRecipes`, `ModScreens`, `ModTabs` — os três últimos regen­erados pelo MCreator |
| `network/` | 16 payloads, incluindo `TerminalViewPayload` (255) e `TerminalShiftDragPreviewPayload` (145) |
| `data/` | `TerminalDataComponents`, `TerminalConnection`, `TerminalConnectionLogic` |
| `world/` | `TerminalSavedData` (480), `TerminalOriginMemory`; `world/inventory/` — `StorageManagerGUIMenu` (**2842**), `GuiSlot`, `PlayerArmorGuiSlot`, `TerminalUpgradeSlot` |
| `client/gui/` | `StorageManagerGUIScreen` (**2149**), `DimensionalUpgradeSelectionScreen` (279), `TerminalScreenLayout`, `TerminalHoverHit` |
| `logic/` | 15 classes puras (inserção, extração, drag, alcance, upgrades, busca, filtro, organização, propriedade, escala, títulos) |
| `access/` | `InventoryAdapter`, `MultiblockDiscovery`, `AccessRule`, `ConnectionStatus` |
| `integration/` | 9 classes: JEI, REI, EMI, `RecipeViewerPriority` e 5 de Sophisticated/Storage Drawers |
| `config/`, `item/`, `item/inventory/`, `recipe/`, `event/` | config SERVER, 4 itens + tooltip + capability, receita de upgrade, eventos |

Apenas **dois** arquivos passam de 500 linhas: `StorageManagerGUIMenu.java` (2842 físicas / 2638 não vazias) e `StorageManagerGUIScreen.java` (2149 / 2026). Juntos são ~99% da lógica de interação e são o foco da subdivisão de classes (§5.5).

Recursos: `assets/simplestoragemanager/lang/{en_us,pt_br}.json`, 4 modelos de item (`parent: item/generated`), 31 PNGs, `data/simplestoragemanager/recipe/` com 5 receitas. A receita de upgrade usa `minecraft:crafter` (ainda existente em 1.21.11) e as demais usam `"result": { "id": ..., "count": ... }` (formato correto para 1.21.11).

Dependências `compileOnly` originais (nenhuma incorporada ao JAR): Sophisticated Core `nmoqTijg`, Sophisticated Storage `hMlaZH8f`, Sophisticated Backpacks `TyCTlI4b`, Storage Drawers `guitPqEi` (ancorado no build NeoForge `px0CCB06`), EMI `dev.emi:emi-neoforge:api`, JEI `mezz.jei:jei-1.21.1-neoforge`, REI `RoughlyEnoughItems-api-neoforge` + JAR completo sem transitivas. Repositórios: Modrinth, Sleeping Town, TerraformersMC, Jared's maven, Shedaniel.

### 2.2 Projeto de destino (NeoForge 1.21.11)

**Caminho:** `D:\Modding\SimpleStorageManager\NeoForge\1.21.11`

Estado **inicial** (antes desta análise): esqueleto idêntico aos esqueletos de 1.21.8, 26.1, 26.2 e 26.3 — 6 arquivos, **15 `TODO`s**, nenhum `.java`, nenhum asset, nenhum wrapper executável, nenhuma documentação. `build.gradle` com plugin `net.neoforged.moddev version 'TODO'`, `version = 'TODO'`, JUnit `TODO`; `gradle.properties` só com `minecraft_version=TODO`, `neo_version=TODO`, `loader_version=TODO`, `mappings_version=TODO`; `distributionUrl=TODO`; `neoforge.mods.toml` com `version="TODO"`, `loaderVersion="[TODO,)"` e faixas `TODO`. Havia ainda um resíduo `.run/Minecraft Client (NeoForge 21.1.262).run.xml`, copiado do projeto 1.21.1 (e idêntico ao de todas as outras pastas).

Estado **após a preparação inicial** (o que foi alterado agora):

| Arquivo | Ação | Detalhe |
| --- | --- | --- |
| `build.gradle` | **Substituído** | ModDevGradle 2.0.149, NeoForge 21.11.48, Java 21, Parchment 2025.12.20, runs client/server/gameTestServer/data, `processResources` com `expand`, JAR `SimpleStorageManager-NeoForge-1.21.11-v${version}.jar`, repositórios Modrinth/Jared's/Shedaniel/Architectury e as **5 compatibilidades em `compileOnly`**. |
| `gradle.properties` | **Substituído** | Todos os `TODO`s removidos; `mod_version=1.0.0`; versões reais de Minecraft/NeoForge/Parchment e dos 5 mods; Core apenas como referência (comentário). |
| `src/main/resources/META-INF/neoforge.mods.toml` | **Substituído** | Placeholders `${...}` expandidos no build; `version` = 1.0.0; faixas `neoforge [21.11.48,)` e `minecraft [1.21.11]`; cinco dependências opcionais (JEI, REI, Storage Drawers, Sophisticated Storage, Sophisticated Backpacks). |
| `gradle/wrapper/gradle-wrapper.properties` | **Ajustado** | `distributionUrl=https\://services.gradle.org/distributions/gradle-9.2.1-bin.zip` (MDK oficial 1.21.11). |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` | **Copiados** do projeto 1.21.1 | Eram ausentes; são scripts/JAR genéricos do Gradle e apenas baixam a distribuição configurada. |
| `.run/Minecraft Client (NeoForge 21.1.262).run.xml` | **Renomeado e ajustado** | Agora `.run/Minecraft Client (NeoForge 21.11.48).run.xml`, com o nome interno atualizado. |
| `settings.gradle` | **Mantido** | Já tem `rootProject.name = 'SimpleStorageManager-NeoForge-1.21.11'` e foojay 1.0.0. |
| `docs/Portabilidade.md` | **Criado** | Este documento. |
| `src/main/java/**`, `pack.mcmeta`, assets, data | **Ainda ausentes** | Entram na etapa de implementação, não nesta preparação. |

---

## 3. Setup Gradle e ambiente

### 3.1 Fonte de verdade

- MDK oficial **NeoForge 1.21.11 / ModDevGradle**: plugin `net.neoforged.moddev` **2.0.149**, NeoForge **21.11.48**, Java **21**, Gradle **9.2.1**, Parchment **2025.12.20**, `pack_format` de recursos **75** (tabela oficial de formatos; o original usava 48).
- Documentação NeoForge 1.21.11: <https://docs.neoforged.net/docs/1.21.11/gettingstarted/> e <https://docs.neoforged.net/docs/1.21.11/gettingstarted/modfiles/>.
- Primers de migração (Mojang/NeoForge): 1.21.2, 1.21.4, 1.21.5, 1.21.6, 1.21.9, 1.21.10 e 1.21.11 — **obrigatório consultar antes de cada adaptação de API**.
- Notas de lançamento do NeoForge 21.11: <https://neoforged.net/news/21.11release/>.
- Índice de mapeamentos MCP para localizar equivalentes de nomes entre versões: <https://mcp.thiakil.com/>.

### 3.2 Versões exatas configuradas

| Item | Valor |
| --- | --- |
| Minecraft | **1.21.11** (`minecraft_version=1.21.11`, faixa `[1.21.11]`) |
| NeoForge | **21.11.48** (`neo_version=21.11.48`, faixa `[21.11.48,)`) |
| Loader | **`[4,)`** (`loader_version_range`) |
| ModDevGradle | **2.0.149** (faixa não usada; fixado como no MDK) |
| Gradle wrapper | **9.2.1** (`gradle-9.2.1-bin.zip`) |
| foojay resolver convention | **1.0.0** |
| Java / toolchain | **21** (`JavaLanguageVersion.of(21)`) |
| Parchment | **2025.12.20** para **1.21.11** |
| Mod version | **1.0.0** (conforme solicitado) |
| `mod_group_id` | `net.interplay` |
| Nome do JAR | `SimpleStorageManager-NeoForge-1.21.11-v${version}.jar` |

### 3.3 Repositórios e dependências

Repositórios no `build.gradle`: Modrinth, Jared's maven (JEI), Shedaniel (REI), Architectury (transitivas do REI). Foram **removidos** Sleeping Town e TerraformersMC (este último só era necessário para o EMI, fora de escopo).

**Compatibilidades desta versão — somente as cinco abaixo, todas `compileOnly`:**

| Mod | Coordenada 1.21.11 | Observação |
| --- | --- | --- |
| JEI | `mezz.jei:jei-1.21.11-neoforge-api:27.48.0.106` | API separada para 1.21.11; o JAR completo é `jei-1.21.11-neoforge`. |
| REI | `me.shedaniel:RoughlyEnoughItems-api-neoforge:21.11.816` + `me.shedaniel:RoughlyEnoughItems-neoforge:21.11.816` (`transitive=false`) | O JAR completo é necessário para `DefaultCustomShapedDisplay`. |
| Storage Drawers | `maven.modrinth:guitPqEi:bjj1q42J` | **ID de build NeoForge**. A versão textual `1.21.11-20.0.1` também publica um JAR **Fabric** (`R50iQgTX`); usar o ID evita tipos ofuscados/errados. |
| Sophisticated Storage | `maven.modrinth:hMlaZH8f:1.21.11-1.5.102.2142` | Publicado para 1.21.11/NeoForge. |
| Sophisticated Backpacks | `maven.modrinth:TyCTlI4b:1.21.11-3.26.3.2168` | Publicado para 1.21.11/NeoForge. |

**Atenção — Sophisticated Core:** é dependência **obrigatória** dos dois mods Sophisticated e o Maven da Modrinth **não** declara transitivas. A versão de referência `1.21.11-1.5.2.2348` ficou registrada em `gradle.properties` apenas como comentário, para respeitar a restrição de incluir no `build.gradle` somente os cinco mods pedidos. Se `compileJava` acusar classes `net.p3pp3rf1y.sophisticatedcore.*` ausentes, adicionar explicitamente:

```groovy
compileOnly "maven.modrinth:nmoqTijg:${sophisticated_core_version}"
```

e recompilar. A mesma regra vale para transitivas do REI (Architectury/Cloth) caso o compilador as exija.

**EMI não entra nesta versão.** Consequentemente, `EmiTerminalIntegration.java` **não** deve ser portado e `RecipeViewerPriority.java` precisa ser reescrito para a relação **REI > JEI** (ver §5.6).

### 3.4 Validação Gradle pendente

Com JDK 21 no `PATH`/`JAVA_HOME`, executar no diretório de destino:

1. `.\gradlew.bat --version` — confirmar Gradle 9.2.1 e JVM 21.
2. `.\gradlew.bat tasks --all --no-daemon` — confirmar que o ModDevGradle 2.0.149 resolve e que `runClient`, `runServer`, `runData`, `compileJava`, `build`, `jar` existem.
3. `.\gradlew.bat dependencies --configuration compileClasspath --no-daemon` — confirmar as sete coordenadas de compileOnly (REI aparece duas vezes) e a resolução do NeoForge 21.11.48.
4. `.\gradlew.bat build --no-daemon` — nesta etapa ainda deve dar `compileJava NO-SOURCE`; serve apenas para validar o esqueleto, `processResources` e a expansão de `neoforge.mods.toml`/`pack.mcmeta` (quando este existir).

Não executar a validação com Java 17: o toolchain é 21 e o ModDevGradle 2.x exige JDK 21 para configurar o projeto.

---

## 4. Inventário do que permanece ([PRESERVAR])

A arquitetura desejada está descrita em `D:\Modding\SimpleStorageManager\NeoForge\1.21.1\docs\resumo.md`. O núcleo abaixo é **do mod**, não do loader, e deve ser transferido com o mesmo significado:

### 4.1 Regras e algoritmos puros

| Arquivo(s) | Conteúdo a preservar |
| --- | --- |
| `logic/TerminalRange.java`, `UpgradeAccessRules.java`, `UpgradeSlotRules.java` | Raio de 500 blocos a partir do centro, nível efetivo (nível 2 vazio não conta), limite de 5 dimensões, posição/dependência dos upgrades. |
| `logic/ManualExtractionRules.java`, `ManualInsertionRules.java`, `ShiftDragInsertionRules.java`, `ShiftDragPlanner.java`, `TerminalInsertionRules.java` | Extração direita `min(ceil(n/2), max(1, limiteItem/2))`, prioridade de pilhas parciais sobre vazias, plano de arrasto com/sem Shift, limites de item e de slot. |
| `logic/StorageSearch.java`, `TerminalTitleLogic.java`, `TerminalScaleChoice.java`, `TerminalOwnershipRules.java`, `MultiblockBounds.java` | Busca parcial case-insensitive inclusive por nome de seção, animação de título, tabela SMALL/BIG, autorização por UUID, limite 5×5×5. |
| `logic/InventoryFilterLogic.java`, `logic/InventoryOrganizerLogic.java` | Permitir/Negar por ItemStack (ignorando quantidade) e ordenação Nome/Quantidade/Tipo/Mod, com persistência por conexão. |
| `data/TerminalConnection.java`, `TerminalConnectionLogic.java`, `access/AccessRule.java`, `access/ConnectionStatus.java` | UUID/ordem/membros/avisos, timeout de 1 hora para membro quebrado, estados de disponibilidade. |
| `client/gui/TerminalScreenLayout.java`, `client/gui/TerminalHoverHit.java` | Coordenadas SMALL/BIG e hit-test compartilhado (remoto → resultado → slots locais, sempre com `Result`). Classes puras, sem APIs do loader. |
| `world/TerminalOriginMemory.java` | FIFO de origem em memória de sessão (jogador, terminal, item, conexão, slot, quantidade); sem handlers em cache, sem NBT, descartada em logout/parada do servidor. |

### 4.2 Comportamento do mod (contrato funcional)

Preservar integralmente, sem reimplementar:

- Inventários conectados **nunca** são `Slot` do menu; são snapshots (`TerminalViewPayload`) com número de sequência; snapshots antigos são ignorados e a confirmação é única.
- Servidor é a autoridade: cliente envia intenção (clique, drag, cadeado, limpar grade, renomear, filtro, organizar, busca, rolagem); o servidor valida e decide.
- Cadeado e memória de origem: devolução prioritária à origem revalidada (chunk, alcance, dimensão, bloco), pilhas parciais antes de vazias; cadeado destrancado mantém o comportamento padrão.
- Nenhum chunk é carregado para verificar conexões: `hasChunk()` antes de acessar capabilities/blocos.
- Multi bloco: não-baú por identidade de referência do `IItemHandler`; baú pelo parceiro do estado do bloco; 5×5×5.
- Integrações manuais preservam o **slot clicado** e a **ordem física estável** (Sophisticated via `insertItemOnlyToSlot`; Storage Drawers via `IDrawer`/`IDrawerGroup`, débito medido pela diferença de contagem; slot virtual 0 nunca aparece).
- Guias de escala, tooltips manuais, scissor, dropdowns de filtro/organização, edição de título por duplo clique e avisos verdes/indisponíveis.
- Índices de slots do menu são um **contrato com os viewers**: upgrades 0–2, armadura 3–6, mão secundária 7, inventário principal 8–34, hotbar 35–43, resultado 44, grade de crafting 45–53.

### 4.3 Recursos e recipes

- Copiar `assets/**` (2 idiomas, 4 modelos, 31 texturas) e `data/**`.
- **Manter** `data/simplestoragemanager/recipe/` (singular) e o formato `"result": { "id": "...", "count": 1 }`. Foram exatamente esses dois pontos que quebraram no Forge 1.20.1; **não** aplicar aqui a correção daquele projeto.
- **Manter** `minecraft:crafter` na receita de upgrade e `calibrated_sculk_sensor` na receita dimensional — ambos existem em 1.21.11.
- **Atualizar** `pack.mcmeta` de `pack_format: 48` para **75** quando os assets forem copiados.
- `accesstransformer.cfg` permanece vazio; nenhum AT novo foi necessário até agora.

---

## 5. Inventário do que precisa ser [ADAPTAR] / [VERIFICAR]

### 5.1 Bootstrap, registros e configuração

| Classe | O que fazer | Risco |
| --- | --- | --- |
| `SimplestoragemanagerMod.java` | Mantém `@Mod(IEventBus)`, `ModConfigSpec`, `RegisterPayloadHandlersEvent` e `ServerTickEvent.Post` — todos continuam válidos no NeoForge 21.11. Verificar assinatura do evento de tick e se `playBidirectional` continua adequado para os 16 payloads. | Alto — nada carrega se o barramento/registro mudou |
| `config/SimplestoragemanagerConfig.java` | Preservar `protectConnectedInventories=false` e `scrollSpeed=27` (1–500). Conferir API de registro de config no 21.11. | Baixo |
| `init/SimplestoragemanagerModItems.java` | `DeferredRegister.Items`, `DeferredItem` e `RegisterCapabilitiesEvent.registerItem(...)` continuam sendo a API NeoForge; verificar assinaturas. | Médio |
| `init/SimplestoragemanagerModMenus.java`, `ModScreens.java`, `ModTabs.java` | **Atenção:** são regenerados pelo MCreator. Revisar depois de qualquer geração. Verificar construtor de `MenuType` (`IMenuTypeExtension.create`), extra-data da mão e `RegisterMenuScreensEvent`; creative tab em `CreativeModeTabs.FUNCTIONAL_BLOCKS`. | Alto |
| `init/SimplestoragemanagerModRecipes.java` | `DeferredRegister<RecipeSerializer<?>>`; verificar assinaturas de `codec()`/`streamCodec()`. | Médio |

**Erro a evitar (do relatório anterior):** no Forge, o `BuildCreativeModeTabContentsEvent` estava no bus errado e os itens desapareceram da aba criativa. No NeoForge o bus é escolhido pelo tipo do evento, mas ainda assim **validar em jogo** que os 4 itens aparecem em *Functional Blocks*.

### 5.2 Mudanças de API entre 1.21.1 e 1.21.11 (maior risco)

| Mudança | Onde impacta | Ação |
| --- | --- | --- |
| **`ResourceLocation` → `Identifier`** (renome geral em 1.21.11) | Todos os payloads, `TerminalDataComponents`, `TerminalSavedData`, `Menu`, `InventoryOrganizerLogic`, `DimensionalUpgradeSelectionScreen`, integrações | Substituir tipo, imports e nomes de métodos (`readResourceLocation`→`readIdentifier`, `ResourceKey#location`→`identifier`, `getResourceLocation`→`getIdentifier`). Mecânico, mas **atinge prakticamente todo o projeto**. |
| Pacotes movidos (`net.minecraft.util.*`, `advancements.critereon`→`criterion`, subpacotes de `entity`/`model`) | Imports em várias classes | Reimportar; usar o primer 1.21.11 como índice. |
| **JSpecify** (`org.jspecify.annotations.Nullable`, `@NullMarked`) | Anotações `@Nullable` existentes | Trocar `javax.annotation.Nullable`/JetBrains por JSpecify; atenção a `@Nullable Map.Entry` (deve ser `Map.@Nullable Entry`) e arrays. |
| `RenderType` movido/reestruturado e GUI rewrite (1.21.6) | `StorageManagerGUIScreen`, `DimensionalUpgradeSelectionScreen` | Conferir assinaturas reais de `GuiGraphics.blit/drawString/fill/renderTooltip/enableScissor`, `renderEntityInInventory*`, `pose` (`Matrix3x2fStack`) contra as fontes 1.21.11. Não presumir overloads 1.21.1. |
| **`draw*String` exige ARGB com alpha ≠ 0** (1.21.6+) | Todos os textos e tooltips | Ver §5.7. |
| `render*Tooltip` → `set*TooltipForNextFrame` / `renderDeferredTooltip` | Tooltips manuais e de widgets | Adaptar a nova ordem de renderização; verificar que os tooltips continuam aparecendo sobre slots remotos e botões. |
| `renderItem(ItemStack,int,int,int,int)` removido; itens usam `ItemStackRenderState` | Renderização de itens na GUI | Ajustar para as API atuais de `GuiGraphics`. |
| `Equippable` de interface para componente de dados; som de equipar via `DataComponents.EQUIPPABLE` | `playArmorEquipSound` no menu, `PlayerArmorGuiSlot` | Substituir `Equipable.get(stack)/getEquipSound()` por leitura do componente; validar som após confirmação do servidor. |
| Modelos de item em `assets/<mod>/items/*.json` (desde 1.21.4) | 4 modelos atuais (`models/item/*.json`, `item/generated`) | Criar as definições de item em `assets/simplestoragemanager/items/` apontando para os modelos existentes, se necessário; **verificar visualmente** os 4 itens no jogo (risco de item invisível). |
| `CustomPacketPayload`/`StreamCodec` | 16 payloads | API ainda vigente; verificar `ComponentSerialization.STREAM_CODEC`, codec de `ItemStack` com contagem separada e construtores de `Type` com `Identifier`. |
| Capabilities (`Capabilities.ItemHandler.BLOCK/ITEM`) | `InventoryAdapter`, `MultiblockDiscovery`, integrações | Verificar assinaturas e a resolução em `BlockEntity`; manter a regra de **não carregar chunks**. |
| `SavedData.Factory`, `load/save(tag, HolderLookup.Provider)` | `TerminalSavedData` | Verificar assinaturas 1.21.11 e migração de IDs legados de conexão. |
| `CraftingInput`, `RecipeHolder`, `isSpecial()` | `StorageManagerUpgradeRecipe`, viewers, menu | Verificar serializers e o loop de craft repetido; manter JSON no formato novo (§4.3). |
| `options.guiScale()`, `keyShift`, `keyPickItem`, `ScreenEvent` | Tela e `RecipeViewerPriority` | Verificar acessores e eventos atualizados. |

**Estratégia recomendada (oficial):** para cada erro de compilação, procurar um uso vanilla do mesmo método no 1.21.1 e comparar com o 1.21.11. Isso reduz drasticamente o risco de "adivinhar" assinaturas.

### 5.3 Rede — 16 payloads

O padrão do original (`CustomPacketPayload`, `Type`, `STREAM_CODEC`, `RegisterPayloadHandlersEvent`, `context.enqueueWork`) é o mesmo do destino; o que muda é a versão das APIs. Pontos obrigatórios:

- Manter a **ordem dos campos** e os limites de validação (por exemplo 256/8192 em `MenuStateUpdateMessage`).
- Manter a serialização de `ItemStack` com **contagem separada do codec vanilla** para suportar slots com mais de 64 itens.
- Revisar a direção de cada payload. No original todos eram registrados com `playBidirectional`; o relatório anterior mostrou que direção implícita é fonte de erro. Preferir `playToServer`/`playToClient` explícitos quando a API 21.11 permitir, mantendo `guistate_update` como única exceção bidirecional, se ainda necessário.
- **Isolar os efeitos S→C em classe cliente** (`@OnlyIn(Dist.CLIENT)`), como `network/ClientPacketHandlers.java` no projeto Forge. Erro real encontrado anteriormente: `LocalPlayer` carregado em servidor dedicado derrubava o `runServer`.
- Preservar defesas autoritativas: `ServerPlayer`, `player.containerMenu instanceof StorageManagerGUIMenu`, limites de strings e listas.

### 5.4 DataComponents e capability do terminal

A migração anterior **converteu** componentes em NBT porque o Forge 1.20.1 não tinha `DataComponents`. Aqui **não fazer isso**: ambos os projetos usam o mesmo sistema.

- Preservar `terminal_id`, `advanced`, `dimension_selection` (com `networkSynchronized`) e `DataComponents.CONTAINER` com os 3 upgrades.
- [VERIFICAR] `ComponentItemHandler`, `MutableDataComponentHolder`, `ItemStack.parseOptional`, `copyWithCount`, `isSameItemSameComponents` e a leitura/escrita em `StorageManagerItem`, `StorageManagerUpgradeRecipe`, `TerminalInteractionEvents`, `TerminalInventoryCapability`, `TerminalDataComponents`, menu e `DimensionalUpgradeSavePayload`.
- Não implementar camada de migração de saves; apenas manter a reparação interna de IDs de conexão legados em `TerminalSavedData`.

### 5.5 Menu, tela e **divisão de classes obrigatória**

**É necessário fazer uma análise no projeto original do NeoForge e fazer uma subdivisão também no projeto de destino.** No projeto original as classes `StorageManagerGUIMenu` (2842 linhas físicas) e `StorageManagerGUIScreen` (2149 linhas físicas) tinham mais de 2 mil linhas e por isso foram subdivididas no projeto Forge 1.20.1. O mesmo deve ser feito aqui, **mantendo os mesmos nomes das classes criadas no Forge 1.20.1**:

- `StorageManagerGUIMenu` foi subdividida em `MenuConnectionLogic`, `MenuTransferLogic`, `MenuShiftDragLogic`, `MenuCraftingLogic`, `MenuInsertionLogic` e `MenuOrganizationLogic`.
- `StorageManagerGUIScreen` foi subdividida em `ScreenViewState`, `ScreenTitleEditing`, `ScreenSectionMenus`, `ScreenRemoteRendering`, `ScreenInputHandling`, `ScreenDragPreview` e `ScreenHover`.

A subdivisão deve ser feita **por responsabilidade**, sem alterar comportamento. Mapeamento sugerido a partir da análise do original:

| Classe auxiliar | Blocos do original que ela recebe |
| --- | --- |
| `MenuConnectionLogic` | `applyView`, `applyConnectionStatus`, `refreshServerView`, `validateConnections`, `tickConnectionAvailability`, `sendView`, `visibleSlotsForSection` |
| `MenuTransferLogic` | `handleStorageClick`, `clickRemote`, `moveRemoteToPlayer`, `simulatePlayerInsertion`, `insertIntoRememberedOrigins`, `filterAllowsInsertion` |
| `MenuShiftDragLogic` | `handleMenuShiftDrag`, `buildShiftDragPlan`, `ShiftDragPlanner`/`ShiftDragSnapshot`, `executeShiftDragPlan`, `simulatedShiftDragTotalLimit`, `handleShiftDragPreview` |
| `MenuCraftingLogic` | `slotsChanged`, `quickMoveCraftingResult`, `returnCraftingItems`, `clearCraftingGrid`, `insertIntoPlayerInventory`, `insertIntoConnectedInventories` |
| `MenuInsertionLogic` | `insertManualRemoteSlot`, `canAcceptRemoteSlot`, `insertIntoDestinations`, `findPlayerSlot`, `putInSlot`, `playerRangeHandler` |
| `MenuOrganizationLogic` | `handleRename`, `handleFilterSave`, `handleOrganize`, broadcasts e `dismissNotice` |
| `ScreenViewState` | mapas fastutil de snapshots, limites e IDs de conexão, `applyView`, `applyConnectionStatus`, reconciliação por `operationSequence` |
| `ScreenTitleEditing` | `startTitleEdit`, `confirmTitleEdit`, `cancelTitleEdit`, `updateTitleEditBoxRect`, `animatedTitleOffset`, `drawClippedTitle` |
| `ScreenSectionMenus` | dropdowns de organização/filtro, `renderSectionMenu`, `handleSectionMenuClick`, `saveFilter` |
| `ScreenRemoteRendering` | `renderBg`, `drawRemoteSections`, `drawUnavailable`, `drawReplacementNotice`, `renderLabels` |
| `ScreenInputHandling` | `mouseClicked`, `mouseDragged`, `mouseReleased`, `mouseScrolled`, `keyPressed`, `charTyped`, `resize` |
| `ScreenDragPreview` | `beginRemoteDrag`, `beginStaticDrag`, `updateCombinedPreview`, `updateShiftPreview`, `finishItemDrag`, `sendShiftDragCommit` |
| `ScreenHover` | delegação para `TerminalHoverHit` (`getHoveredItem`, `getHoveredSlotRect`, `hoverContext`) |

`TerminalScreenLayout`, `TerminalHoverHit`, `DimensionalUpgradeSelectionScreen` e as classes de `logic/` continuam como estão (salvo adaptações de API).

Além disso, aplicar a lição do relatório: **isolar efeitos de cliente dos pacotes S→C** em `network/ClientPacketHandlers.java` (`@OnlyIn(Dist.CLIENT)`), para não carregar classes de cliente no servidor dedicado.

### 5.6 Integrações — JEI, REI, Sophisticated Storage/Backpacks e Storage Drawers

| Classe | Ação |
| --- | --- |
| `JeiTerminalIntegration` | Recompilar contra JEI 27.48.x (1.21.11). Preservar: grade 45–53 como destino do `[+]`, 36 slots do jogador como fonte, `IGuiContainerHandler` via `TerminalHoverHit`, extensão de categoria vanilla para a receita `isSpecial()` com `isHandled() = true`. |
| `ReiTerminalIntegration` | Recompilar contra REI 21.11.816. Preservar `SimpleTransferHandler`, `FocusedStackProvider` (prioridade 100), `registerRecipeFiller` + `DefaultCustomShapedDisplay` (JAR completo do REI). |
| `EmiTerminalIntegration` | **NÃO portar** (EMI fora do escopo). Remover imports/referências e ajustar `RecipeViewerPriority`. |
| `RecipeViewerPriority` | Reescrever para **REI > JEI** enquanto a GUI do terminal estiver aberta, acionado somente por tecla de receita/usos/favorito; revalidar por reflexão os nomes internos de JEI (`mezz.jei.common.Internal`, `IClientToggleState`) e REI (`ConfigObject`) no JAR 1.21.11; nenhuma tecla deve ser cancelada globalmente. |
| `Sophisticated*ManualClicks` | Recompilar contra as versões 1.21.11; verificar `InventoryHandler.insertItemOnlyToSlot`, `getExternalItemHandler(side)` e resolução de `BackpackBlockEntity`/`StorageBlockEntity`; ver §3.3 sobre o Core. |
| `StorageDrawersManualClicks`, `StorageDrawersStableItemHandler` | Recompilar contra o **JAR NeoForge** `bjj1q42J`; verificar `IDrawerGroup`/`IDrawer` e a ordem física estável; débito medido pela diferença de contagem. |

Erros do relatório que **não** devem se repetir aqui:

- Viewers devolvendo `ItemStack` **com NBT** na consulta R/U: os terminais carregam `terminal_id`/`advanced` e isso impediu o `R` de encontrar as receitas de fabricação. Os três providers devem devolver um stack **limpo**.
- `EmiCraftingRecipe` com ID real duplicado: problema específico do EMI; como o EMI saiu do escopo, apenas registrar que, se um viewer novo for adicionado no futuro, usar ID sintético para a receita `isSpecial()`.
- Prioridade dos viewers capturando/restaurando estado na abertura/fechamento da tela e bloqueando teclas: implementação final deve ser limitada à GUI do terminal e acionada por tecla, sem cancelamento indevido.

### 5.7 Cuidado A — cores e transparência dos textos

No original (1.21.1) o vanilla normalizava literais de 6 dígitos (`0x404040`) para ARGB com alpha `FF`. **Em 1.21.6+ isso mudou**: `GuiGraphics.draw*String` exige um valor **ARGB com alpha diferente de zero**; um literal `0x404040` tem alpha `0` e o texto **simplesmente não aparece**.

Literais a revisar (estavam em `StorageManagerGUIScreen`, `DimensionalUpgradeSelectionScreen`, `UpgradeTooltip` e nos 3 `*UpgradeItem`):

- `0x404040` (título, marca `MkII`, nome do dono, dica da GUI dimensional) → `0xFF404040` ou `ARGB.opaque(0x404040)`.
- `0xFFFFFFFF`, `0xFFfb8f13`, `0xFF808080`, `0xFFD0D0D0`, `0xFFFF9B45`, `0xFFB5FFBC`, `0xFFFF5555` — já têm alpha; confirmar que continuam válidos.
- `0xE015120F`, `0xE01B4D27` — fundos translúcidos; `GuiGraphics.fill` usa ARGB (`0xAARRGGBB`); não devem ficar opacos nem invisíveis.
- `EditBox.setTextColor(0xFFFFFF)` recebe RGB, não ARGB — **não** alterar para 8 dígitos sem conferir a assinatura.

Validação obrigatória em jogo: título principal, `MkII`, nome do dono em escala 0,5, dica da GUI dimensional, mensagem de erro vermelha, títulos de seção, aviso laranja, aviso verde, opções dos dropdowns e textos dos `EditBox`. Nenhum texto pode ficar invisível e nenhum fundo pode ficar opaco.

### 5.8 Cuidado B — JEI/REI e a regra do workstation

- O Storage Manager **não pode** ser registrado como workstation da categoria de crafting. Se fosse, o atalho 'usos' (U) sobre o item mostraria todas as receitas de crafting do modpack, em vez da receita de upgrade.**

Aplicação prática:

- **Nenhum** `addWorkstation`, `registerWorkstation`, `addCatalyst` ou equivalente em JEI/REI (e nem no EMI, que está fora de escopo). Essa ausência foi deliberada no original (`JeiTerminalIntegration`, `ReiTerminalIntegration`) e deve ser preservada.
- A receita de upgrade é `isSpecial()` de propósito (o resultado copia o terminal de entrada para preservar componentes/filtros/cadeado). O gerador padrão do JEI descarta receitas `isSpecial()`, por isso é necessária a extensão de categoria vanilla com `isHandled() = true`; no REI, é necessário `registerRecipeFiller` + `DefaultCustomShapedDisplay`.
- Os providers de stack devem devolver item sem NBT para que `R`/`U` encontrem as receitas.
- Validação em jogo: com cada viewer instalado isoladamente e com ambos, `U` sobre o Storage Manager mostra **apenas** a receita de upgrade (3×3 com o terminal no centro → terminal avançado); `R` mostra a receita de fabricação; `[+]` preenche 45–53 a partir de 8–43.

### 5.9 Cuidado C — texturas dos botões

Dimensões reais dos PNGs em `assets/simplestoragemanager/textures/screens/` (copiar sem redimensionar os arquivos):

| Textura | Dimensão | Uso |
| --- | --- | --- |
| `checkbox*.png`, `unlocked_button*.png`, `locked_button*.png`, `report_button*.png` | 20×20 | checkboxes, cadeado, alerta |
| `bg.png`, `bg_highlighted.png` | 225×20 | linhas da lista dimensional |
| `dimensional_upgrade_gui.png` | 256×256 | fundo da GUI dimensional |
| `cross_button*.png` | 14×14 | X (limpar crafting) e X do aviso verde |
| `organizer.png`, `filter.png`, `slot.png` | 18×18 | botões e slots vazios |
| `scroller*.png` | 12×15 | barras de rolagem |
| `storage_manager_gui*.png` | 216×230 / 216×342 | fundos SMALL/BIG |

Regra visual: botões de **10×10 pixels** usam a **textura inteira reduzida para 10×10**, nunca um recorte 10×10 da imagem original (`u=0, v=0, uWidth=20/18, vHeight=20/18, textureWidth=20/18, textureHeight=20/18`). O X principal é desenhado em **8×8 a partir de uma imagem 14×14** — alterar `textureWidth/Height` para 14 mantendo `uWidth=8` recortaria o canto e violaria a regra. Verificar também amostragem nearest-neighbor e o novo caminho de renderização 1.21.11, que ordena elementos por scissor/pipeline/textura.

### 5.10 Erros do `RELATORIO_PORTABILIDADE.md` e como evitá-los nesta portagem

| Erro encontrado na portagem anterior | Mitigação aqui |
| --- | --- |
| Aba criativa vazia por evento no bus errado | Confirmar o barramento de `BuildCreativeModeTabContentsEvent` no NeoForge 21.11 e validar os 4 itens em jogo (§5.1). |
| `runClient` "module not specified" no IntelliJ (module path/iml sanitizado) | Usar as runs geradas pelo ModDevGradle (`ideSyncTask`/`genIntellijRuns`); se o problema reaparecer, revisar `ideaModule` e `useModulePath` nas configurações, sem copiar cegamente a solução do ForgeGradle. |
| Aviso LWJGL por JBR da IDE | Configurar IntelliJ para usar JDK 21 explícito. |
| Mixins de terceiros com refmaps SRG no ambiente de desenvolvimento | No ModDevGradle, usar JARs de dev/deobf quando disponíveis; se houver crash de mixin em `runClient`, substituir os JARs de produção em `run/mods`. |
| Receitas não carregadas (`recipe/` vs `recipes/`; formato `result`) | **Não** aplicar a correção do Forge. Manter `recipe/` e `"result": {"id", "count"}` (§4.3). |
| `R` não encontrava receitas por NBT no stack dos viewers | Providers devem devolver stack limpo (§5.6). |
| EMI não registrava a receita `isSpecial()`; ID duplicado | EMI fora de escopo; registrar apenas o cuidado genérico com IDs sintéticos (§5.6). |
| Prioridade dos viewers com escopo/cancelamento errados | `RecipeViewerPriority` limitado à GUI do terminal e a teclas de atalho; sem captura/restauração global (§5.6). |
| `LocalPlayer` carregado no servidor dedicado | Isolar efeitos S→C em `ClientPacketHandlers` com `@OnlyIn(Dist.CLIENT)` (§5.3). |
| Capability de bloco consultada fora do `BlockEntity` | Manter consulta no `BlockEntity` e `hasChunk()` sem carregar chunks (§4.2). |
| Fundo da GUI sem gradiente escuro | Chamar o equivalente a `renderBackground(graphics)` no `render()` da tela, conforme a API 1.21.11. |
| Textos invisíveis por alpha zero | Converter literais de 6 dígitos para ARGB opaco e validar visualmente (§5.7). |
| Texturas distorcidas / recorte errado dos botões | Seguir a regra da textura inteira reduzida (§5.9). |
| Versão inexistente no Maven (REI 12.1.786) e JAR Fabric confundido com Forge | Usar as coordenadas fixadas em §3.3 e o ID de build NeoForge do Storage Drawers; confirmar `dependencies --configuration compileClasspath`. |
| Instrumentação de diagnóstico deixada no código | Qualquer diagnóstico temporário deve ser removido antes do build final. |
| Prazo de 1 hora para membro quebrado nunca validado | Incluir na matriz de validação final. |
| Divergência de versão entre `build.gradle`, `gradle.properties` e `.mcreator` | Não trazer o `.mcreator` para o destino; `gradle.properties` é a única fonte de versão (1.0.0). |

---

## 6. Tabela de métodos/componentes que precisam ser alterados

> Somente itens que **realmente exigem** substituição ou adaptação. O que pode permanecer (§4) não aparece aqui.

| Classe/arquivo original | Responsabilidade | Adaptação prevista | Risco |
| --- | --- | --- | --- |
| `build.gradle`, `gradle.properties`, `neoforge.mods.toml`, `gradle-wrapper.properties` | Infraestrutura | **Já preparado** nesta etapa (§3). Validar com Gradle 9.2.1/JDK 21. | Alto |
| `pack.mcmeta` | Formato de recursos | 48 → **75** na etapa de assets. | Médio |
| `*.java` (todos) | `ResourceLocation` e imports | Renomear para `Identifier`, reimportar pacotes movidos, trocar anotações nulas para JSpecify. | **Alto** |
| `SimplestoragemanagerMod.java` | Bootstrap/registro de payloads | Revalidar `RegisterPayloadHandlersEvent`, `ServerTickEvent.Post`, direções dos payloads. | Alto |
| `init/ModMenus`, `ModScreens`, `ModTabs` | Menu/tela/aba criativa gerados pelo MCreator | Revisar após geração; conferir `MenuType`, extra-data da mão, creative tab. | Alto |
| `data/TerminalDataComponents.java` | 3 componentes | **Manter** DataComponents; verificar codecs e `networkSynchronized`; `Identifier` nos IDs. | Alto |
| `item/inventory/StorageManagerInventoryCapability.java` | 3 slots de upgrade | Verificar `ComponentItemHandler`/`MutableDataComponentHolder`, capability registration e `ItemTossEvent`. | Alto |
| 16 `network/*.java` | Payloads | `Identifier`, `StreamCodec`/codecs atuais, `context.enqueueWork`, efeitos S→C isolados. | Alto |
| `world/inventory/StorageManagerGUIMenu.java` | Menu 2842 linhas | Dividir em 6 auxiliares com os nomes exatos (§5.5); adaptar crafting/equipar/capability. | **Alto** |
| `client/gui/StorageManagerGUIScreen.java` | Tela 2149 linhas | Dividir em 7 auxiliares com os nomes exatos (§5.5); GUI rewrite, ARGB, tooltips, texturas. | **Alto** |
| `DimensionalUpgradeSelectionScreen.java` | GUI de dimensões | Render/som/EditBox e `Identifier`; fundo escuro; botões 5 px acima. | Médio |
| `recipe/StorageManagerUpgradeRecipe.java` | Receita `isSpecial()` | Verificar `CraftingInput`/serializer; copiar componentes do terminal; **sem mudanças de JSON**. | Alto |
| `world/TerminalSavedData.java` | Persistência | `load/save(tag, provider)`, `Identifier`, reparação de IDs legados. | Médio |
| `logic/InventoryOrganizerLogic.java` | Tags/ordenação | `ResourceLocation.parse` → `Identifier`; tags 1.21.11. | Baixo/Médio |
| `access/InventoryAdapter.java`, `MultiblockDiscovery.java` | Capabilities | Verificar API de capability; `hasChunk()` sem carregar chunks. | Alto |
| `integration/*` (5 ativas + priority) | JEI/REI/Sophisticated/Drawers | Recompilar com as versões de §3.3; refatorar prioridade para REI > JEI; remover EMI. | Alto |
| `assets/simplestoragemanager/models/item/*.json` | Modelos | Criar `assets/simplestoragemanager/items/*.json` se o jogo não resolver os modelos antigos. | Médio |

---

## 7. Checklist para portabilidade

### Fundação (P0)

- [x] Analisar `Portabilidade.md`, `RELATORIO_PORTABILIDADE.md`, `resumo.md`, projeto original e projeto de destino.
- [x] Substituir os 15 `TODO`s do esqueleto; versão do mod = **1.0.0**.
- [x] Configurar ModDevGradle 2.0.149, NeoForge 21.11.48, Java 21, Gradle 9.2.1, Parchment 2025.12.20.
- [x] Adicionar exatamente as cinco compatibilidades `compileOnly` (JEI, REI, Storage Drawers, Sophisticated Storage, Sophisticated Backpacks).
- [x] Declarar as cinco dependências opcionais em `neoforge.mods.toml`.
- [x] Copiar wrapper executável e atualizar a run config residual.
- [ ] Executar `gradlew --version`, `tasks`, `dependencies --configuration compileClasspath` e `build` (esperado `compileJava NO-SOURCE` nesta etapa).
- [ ] Copiar os 72 `.java`, assets, data, `pack.mcmeta` (75) e `accesstransformer.cfg` para o destino.

### Divisão de classes e API (P0/P1)

- [ ] Analisar o original e dividir `StorageManagerGUIMenu` em `MenuConnectionLogic`, `MenuTransferLogic`, `MenuShiftDragLogic`, `MenuCraftingLogic`, `MenuInsertionLogic`, `MenuOrganizationLogic`.
- [ ] Dividir `StorageManagerGUIScreen` em `ScreenViewState`, `ScreenTitleEditing`, `ScreenSectionMenus`, `ScreenRemoteRendering`, `ScreenInputHandling`, `ScreenDragPreview`, `ScreenHover`.
- [ ] Renomear `ResourceLocation` → `Identifier` em todo o código e corrigir imports/pacotes/JSpecify.
- [ ] Adaptar GUI ao novo sistema de renderização; converter cores de 6 para 8 dígitos; validar tooltips e texturas.
- [ ] Revisar `MenuType`/extra-data da mão, creative tab e eventos (barramento correto).
- [ ] Manter os 16 payloads com ordem de campos, limites e autoridade do servidor; isolar efeitos S→C.

### Dados, receitas e integrações (P1/P2)

- [ ] Manter DataComponents (sem NBT) e verificar os 3 slots de upgrade do terminal.
- [ ] Copiar receitas **sem** alterar formato/diretório/ingredientes; criar `assets/.../items/*.json` se necessário.
- [ ] Recompilar JEI/REI/Sophisticated/Storage Drawers com as versões fixadas; adicionar Core ao classpath se o compilador pedir.
- [ ] **Não** registrar o Storage Manager como workstation/catalyst; validar U/R e `[+]` em jogo.
- [ ] Reescrever `RecipeViewerPriority` para REI > JEI, escopo limitado à GUI do terminal.
- [ ] Remover qualquer instrumentação de diagnóstico antes do build final.

### Validação final

- [ ] `.\gradlew.bat clean build --no-daemon` com o código portado (sem `NO-SOURCE`).
- [ ] `runClient` e `runServer` sem `FATAL`, sem crash de mixin e sem classes de cliente no servidor.
- [ ] Matriz de clique/shift-clique/arrasto, cadeado trancado/destrancado, SMALL/BIG, singleplayer/multiplayer, inventário vanilla 64 / mod 64 / slot >64.
- [ ] Validar 1 hora de membro quebrado, persistência de `TerminalSavedData`, aba criativa, escala da GUI, cores/textos e texturas.
- [ ] Validar os 4 itens com JEI e REI instalados isoladamente e juntos.

---

## 8. Dúvidas, pressupostos e itens não confirmados

1. **Nenhuma classe Java foi portada até agora.** O destino ainda não tem `src/main/java`; o `build` atual valida apenas o esqueleto.
2. **Versões de terceiros:** as coordenadas de §3.3 foram confirmadas nos Maven oficiais/API Modrinth para 1.21.11, mas a compatibilidade real do código será comprovada somente na compilação e em jogo. Nomes internos usados por reflexão em `RecipeViewerPriority` precisam ser revalidados com `javap` nos JARs reais.
3. **Sophisticated Core:** não foi adicionado ao `build.gradle` para respeitar a lista de cinco mods; é dependência obrigatória dos dois mods Sophisticated e pode precisar de `compileOnly` explícito (§3.3).
4. **GUI 1.21.11:** as assinaturas exatas de `GuiGraphics` e o comportamento do novo `GuiRenderState` só podem ser confirmados com as fontes da versão. Não presumir overloads do 1.21.1 nem do 1.20.1.
5. **Modelos de item:** pode ser necessário criar `assets/simplestoragemanager/items/*.json` (formato 1.21.4+) mesmo com os `models/item/*.json` antigos presentes; confirmar visualmente.
6. **`pack_format`: 75** é o valor de recurso para 1.21.11; conferir ao copiar `pack.mcmeta`.
7. **Direção dos payloads:** `RegisterPayloadHandlersEvent.playBidirectional` pode continuar válido, mas a experiência anterior recomenda direção explícita sempre que possível.
8. **Migração de saves:** mantida a decisão de não converter mundos/itens; origem e destino usam o mesmo sistema de componentes.
9. **Validação Gradle:** a configuração inicial ainda não foi executada nesta pasta; o wrapper foi copiado e aponta para Gradle 9.2.1, que ainda precisa ser baixado/verificado na máquina.
10. **EMI:** fora do escopo por solicitação explícita. Não deve haver referência a EMI no destino, incluindo em `RecipeViewerPriority`.
