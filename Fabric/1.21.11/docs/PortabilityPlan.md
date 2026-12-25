# PortabilityPlan — Portabilidade Fabric 1.21.8 → 1.21.11 (SimpleStorageManager)

Este documento descrece o estado atual da pasta `Fabric\1.21.11`, as alterações de build/configuração já aplicadas a partir da base `Fabric\1.21.8`, as mudanças de API entre 1.21.8 e 1.21.11 e a tabela de métodos (forma antiga → nova forma, com risco e mitigação).

A **preparação do ambiente** (Gradle, wrapper, JDK, run config e resources de mod) está **concluída e validada**: `./gradlew build` passa e o botão de play (`Minecraft Client (Fabric 1.21.11)`) abre o Minecraft 1.21.11 com o mod carregado. O port do código-fonte Java **ainda não foi executado**.

---

## 1. Objetivo e escopo

- Base de referência: projeto `Fabric\1.21.8` (SimpleStorageManager 1.0.0).
- Projeto-alvo: `Fabric\1.21.11` (SimpleStorageManager, `mod_version=1.0.0`).
- Escopo desta etapa: preparar os arquivos de build (Gradle), JDK, metadados (`fabric.mod.json`), resources de mod e run config da pasta 1.21.11, espelhando a estrutura da 1.21.8 com versões/API do 1.21.11.
- NÃO executado nesta etapa: cópia e adaptação dos sources Java (`src/main/java`, `src/client/java`) e as mudanças de API listadas na §7.

---

## 2. Situação atual da pasta 1.21.11 (após a preparação)

| Arquivo | Antes (template 1.21.11) | Depois |
|---|---|---|
| `../build.gradle` | TODO (plugin `fabric-loom`, version TODO) | Espelhado da base 1.21.8, com plugin `net.fabricmc.fabric-loom-remap` version `${loom_version}`, maven-publish, `version = "v${project.mod_version}"`, `group = project.maven_group`, `base { archivesName = project.archives_base_name }`, repos CurseMaven (includeGroup `curse.maven`) + maven.shedaniel.me, bloco `loom` (accessWidenerPath, `splitEnvironmentSourceSets()`, mods block), dependências minecraft/mappings (`loom.officialMojangMappings()`)/fabric-loader/fabric-api + modCompileOnly (CurseMaven storage-drawers, CurseMaven REI, REI API), bloco `test`, `processResources` com expand de versão para `fabric.mod.json`, JavaCompile release 25, `java { sourceCompatibility/targetCompatibility 25; withSourcesJar() }` (sem toolchain redirecionando para 21), bloco de args do `runClient` (external-player.properties) |
| `../gradle.properties` | TODO (`minecraft_version=TODO`, `loader_version=TODO`, `mappings_version=TODO`, `fabric_api_version=TODO`) | Versões da 1.21.11: `minecraft_version=1.21.11`, `loader_version=0.20.1`, `loom_version=1.20-SNAPSHOT`, `fabric_api_version=0.141.7+1.21.11`; `mod_version=1.0.0`, `maven_group=net.interplay`, `archives_base_name=SimpleStorageManager-Fabric-1.21.11`; **sem `org.gradle.java.home` nem qualquer caminho local** (o Java 25 é exigido de forma portátil por `../gradle/gradle-daemon-jvm.properties`); flags Gradle mantidas (`jvmargs=-Xmx4G`, parallel, caching, configuration-cache) |
| `../settings.gradle` | pluginManagement com mavenLocal/gradlePluginPortal/maven.neoforged.net + foojay resolver + rootProject `SimpleStorageManager-Fabric-1.21.11` | Espelhado da base 1.21.8: pluginManagement com maven Fabric (`https://maven.fabricmc.net/`), mavenCentral, gradlePluginPortal; `plugins { id 'org.gradle.toolchains.foojay-resolver-convention' version '1.0.0' }`; `rootProject.name = 'SimpleStorageManager-Fabric-1.21.11'` |
| `../gradle/gradle-daemon-jvm.properties` | ausente | Gerado por `./gradlew updateDaemonJvm --jvm-version=25 --jvm-vendor=adoptium`; declara **critérios portáteis** (`toolchainVersion=25`, `toolchainVendor=ADOPTIUM` e URLs de download do Foojay para todas as plataformas), sem nenhum caminho absoluto da máquina. Com isso o daemon do Gradle e o `runClient` usam Java 25 mesmo que `JAVA_HOME` aponte para 21, e o arquivo pode ser versionado no GitHub |
| `../gradle/wrapper/gradle-wrapper.properties` | `distributionUrl=TODO` | `distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.4-bin.zip` |
| `gradlew`, `gradlew.bat`, `../gradle/wrapper/gradle-wrapper.jar` | ausentes | Copiados da base 1.21.8 (setup do Gradle) |
| `../src/main/resources/fabric.mod.json` | TODO em version/depends/license/accessWidener | Conforme a base 1.21.8, com: `"version": "v${version}"`, description da base, license MIT, icon `assets/simplestoragemanager/textures/mod_logo.png`, `accessWidener: "simplestoragemanager.accesswidener"`, depends fabricloader >=0.20.1, minecraft ~1.21.11, **java >=25** (bytecode compilado para Java 25), fabric-api >=0.141.7, suggests roughlyenoughitems/storagedrawers. **`entrypoints` e `mixins` foram omitidos temporariamente** para que o `runClient` abra o jogo sem as classes Java ainda ausentes; restaurar ao portar os sources (valores exatos na §5) |
| `../src/main/resources/simplestoragemanager.accesswidener` | ausente | Copiado da base 1.21.8; validado pelo Loom (`validateAccessWidener` passa) e pelos mapeamentos 1.21.11 |
| `../src/main/resources/simplestoragemanager.mixins.json` | ausente | Copiado da base 1.21.8 (`ItemTossMixin`, `JAVA_21`); será declarado no `fabric.mod.json` junto com o port dos sources |
| `src/main/resources/assets/**`, `data/**` | ausentes | Copiados da base 1.21.8 (itens, modelos, texturas, lang e recipes — 41 + 6 arquivos) |
| `.run\Minecraft Client (Fabric 1.21.11).run.xml` | nome de arquivo antigo (`Minecraft Client (NeoForge 21.1.262).run.xml`) | Arquivo renomeado; configuração `runClient` (Gradle) pronta para o botão de play. Não há run server (conforme solicitado) |
| `.idea\gradle.xml`, `.idea\misc.xml` | `gradleJvm = #JAVA_HOME`, sem ProjectRootManager | `gradleJvm = #GRADLE_JAVA_HOME` (usa a JVM do daemon definida em `../gradle/gradle-daemon-jvm.properties`, sem caminho local); SDK do projeto `temurin-25`, language level `JDK_25` (código do mod em Java 25). `.idea/` é ignorado pelo `.gitignore` do repositório |
| JDK | Temurin 21 instalado | **Temurin 25 instalado** (via Scoop `temurin25-jdk`), exigido pelo Loom 1.20 e usado em todo o projeto: Gradle, compilação e `runClient`. A exigência é declarada de forma portátil em `../gradle/gradle-daemon-jvm.properties` (Java 25, Adoptium), sem caminhos absolutos; em outra máquina o Gradle detecta o JDK local ou baixa automaticamente via Foojay |

---

## 3. Sites e repositórios

| Repositório | URL | Uso |
|---|---|---|
| Fabric maven | `https://maven.fabricmc.net/` | Resolução do plugin Loom (`net.fabricmc.fabric-loom-remap`), fabric-loader, fabric-api |
| CurseMaven | `https://cursemaven.com` | Storage Drawers e REI (via IDs de projeto/arquivo da CurseForge) |
| Maven shedaniel (REI API) | `https://maven.shedaniel.me` | `me.shedaniel:RoughlyEnoughItems-api-fabric` (dependência de compile das integrações REI/Storage Drawers) |
| Maven Central | `https://repo.maven.apache.org/maven2` | JUnit BOM/ plataformas (testes) |
| Gradle distributions | `https://services.gradle.org/distributions` | Wrapper (`gradle-9.9.4-bin.zip`) |
| Foojay Disco API | `https://api.foojay.io/disco/v3.0` | URLs portáteis de provisionamento do JDK 25 em `../gradle/gradle-daemon-jvm.properties` (via plugin `org.gradle.toolchains.foojay-resolver-convention`) |
| Mojang | `piston-data.mojang.com` (via Loom) | Minecraft 1.21.11 e as APIs do servidor |

---

## 4. Versões e dependências

| Dependência | 1.21.8 (base) | 1.21.11 (alvo) | Observação |
|---|---|---|---|
| `minecraft_version` | 1.21.8 | 1.21.11 | Confirmado no exemplo oficial Fabric para 1.21.11 |
| `loader_version` | 0.20.1 | 0.20.1 | Inalterado |
| `loom_version` | 1.17.21 | 1.20-SNAPSHOT | Plugin `net.fabricmc.fabric-loom-remap`; o marcador 1.20-SNAPSHOT resolve para `fabric-loom:1.20.2` |
| `fabric_api_version` | 0.136.1+1.21.8 | 0.141.7+1.21.11 | Confirmado no exemplo oficial |
| Gradle wrapper | 9.8.2 | 9.9.4 | `https://services.gradle.org/distributions/gradle-9.9.4-bin.zip` |
| Java (Gradle, compilação e runtime) | Java 21 | **Java 25** | Loom 1.18+ / 1.20 exige Java 25; `../gradle/gradle-daemon-jvm.properties` (`toolchainVersion=25`, `toolchainVendor=ADOPTIUM`) + plugin Foojay em `settings.gradle`, `options.release = 25`, `sourceCompatibility`/`targetCompatibility` 25, `fabric.mod.json` com `"java": ">=25"`; validado com `JAVA_HOME` apontando para Java 21 — o daemon e o `runClient` ainda assim usam Java 25 |
| Mappings | `loom.officialMojangMappings()` | `loom.officialMojangMappings()` | Inalterado (Mojang official mappings) |
| Storage Drawers (CurseMaven) | `curse.maven:storage-drawers-223852:6967708` | `curse.maven:storage-drawers-223852:8861400` | Arquivo 8861400 = Storage Drawers 20.0.1 para 1.21.11 (projeto 223852) |
| REI (CurseMaven) | `curse.maven:roughly-enough-items-310111:6833148` | `curse.maven:roughly-enough-items-310111:7486489` | Arquivo 7486489 = REI 21.11.814 para 1.21.11 (projeto 310111) |
| REI API | `me.shedaniel:RoughlyEnoughItems-api-fabric:20.0.811` | `me.shedaniel:RoughlyEnoughItems-api-fabric:21.11.814` | Versão publicada no maven shedaniel |

---

## 5. Arquivos e alterações (resumo)

| Arquivo | Alteração |
|---|---|
| `../build.gradle` | Plugin `net.fabricmc.fabric-loom-remap` version `${loom_version}` (em vez de `fabric-loom` version TODO); `version = "v${project.mod_version}"`; `group = project.maven_group`; `base { archivesName = project.archives_base_name }`; repos CurseMaven (includeGroup `curse.maven`) + maven.shedaniel.me; bloco `loom` mantido (accessWidenerPath, `splitEnvironmentSourceSets()`, mods block main+client); dependências atualizadas: minecraft 1.21.11, mappings official Mojang, fabric-loader 0.20.1, fabric-api 0.141.7+1.21.11, modCompileOnly storage-drawers 8861400, modCompileOnly REI 7486489, modCompileOnly REI API 21.11.814; junit test block mantido; `processResources` expand de versão mantido; JavaCompile release 25; `java` com `sourceCompatibility`/`targetCompatibility` 25 + `withSourcesJar()` (sem toolchain 21); bloco de args do runClient mantido |
| `../gradle.properties` | `minecraft_version=1.21.11`, `loader_version=0.20.1`, `loom_version=1.20-SNAPSHOT`, `fabric_api_version=0.141.7+1.21.11`, `mod_version=1.0.0`, `maven_group=net.interplay`, `archives_base_name=SimpleStorageManager-Fabric-1.21.11`; **sem `org.gradle.java.home` nem caminhos locais**; `mappings_version` removido (não usado com `loom.officialMojangMappings()`) |
| `../settings.gradle` | pluginManagement: maven Fabric (`https://maven.fabricmc.net/`), mavenCentral, gradlePluginPortal; plugin `org.gradle.toolchains.foojay-resolver-convention:1.0.0`; `rootProject.name = 'SimpleStorageManager-Fabric-1.21.11'` |
| `../gradle/gradle-daemon-jvm.properties` | Critérios portáteis da JVM do daemon: `toolchainVersion=25`, `toolchainVendor=ADOPTIUM` + URLs Foojay por plataforma; sem caminhos locais, versionável no GitHub |
| `../gradle/wrapper/gradle-wrapper.properties` | `distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.4-bin.zip` |
| `../src/main/resources/fabric.mod.json` | version `"v${version}"` (expand do processResources), depends `minecraft: ~1.21.11`, `fabric-api: >=0.141.7`, `java: >=25`, `accessWidener`, icon, description, license e suggests mantidos da base. `entrypoints` e `mixins` serão restaurados ao copiar os sources Java: |
| ↳ `entrypoints` (restaurar no port) | `"main": ["net.interplay.simplestoragemanager.SimpleStorageManager"]`, `"client": ["net.interplay.simplestoragemanager.client.SimpleStorageManagerClient"]`, `"rei_common": ["net.interplay.simplestoragemanager.integration.ReiUpgradeRecipePlugin"]`, `"rei_client": ["net.interplay.simplestoragemanager.integration.ReiTerminalIntegration"]` |
| ↳ `mixins` (restaurar no port) | `["simplestoragemanager.mixins.json"]` |
| `../src/main/resources` | Copiados da base 1.21.8: `simplestoragemanager.accesswidener`, `simplestoragemanager.mixins.json` (com `compatibilityLevel: JAVA_21`, nível mínimo válido em Java 25), `assets/simplestoragemanager/**`, `data/simplestoragemanager/recipe/*.json` |
| `../.run` | Arquivo renomeado para `Minecraft Client (Fabric 1.21.11).run.xml`, com nome interno "Minecraft Client (Fabric 1.21.11)" e task `runClient` |
| `../.idea/gradle.xml`, `.idea/misc.xml` | Gradle JVM = `#GRADLE_JAVA_HOME` (sem caminho local); SDK do projeto = temurin-25 (language level JDK_25) |
| `gradlew`, `gradlew.bat`, `../gradle/wrapper/gradle-wrapper.jar` | Copiados da base 1.21.8 (setup do Gradle) |
| JDK | Temurin 25 instalado via Scoop; exigência declarada de forma portátil em `../gradle/gradle-daemon-jvm.properties`, sem paths locais em arquivos versionados |

Validação realizada: `./gradlew build` (BUILD SUCCESSFUL, `validateAccessWidener` OK, com `JAVA_HOME` apontando para Java 21 e daemon em Java 25), `./gradlew --version` (Daemon JVM: "Compatible with Java 25, Eclipse Temurin ... from gradle/gradle-daemon-jvm.properties") e `./gradlew runClient` (Minecraft 1.21.11 em **java 25** + Fabric Loader 0.20.1 + Fabric API 0.141.7 + `simplestoragemanager` carregados até o menu principal, OpenAL/Sound engine inicializados, sem crash reports).

---

## 6. Mudanças de API (resumo)

Auditoria feita contra os mapeamentos oficiais Mojang 1.21.8 vs 1.21.11, os primais NeoForge (1.21.8→1.21.9, 1.21.9→1.21.10, 1.21.10→1.21.11) e a lista de imports dos sources da base (`Fabric\1.21.8\src`).

Principais renomeações (1.21.10 → 1.21.11, "The Rename Shuffle"):

1. `net.minecraft.resources.ResourceLocation` → `net.minecraft.resources.Identifier`. Todo o código que importava `ResourceLocation` (≈30 arquivos) precisa importar `Identifier`; todas as ocorrências de tipo e os receptores estáticos mudam de nome (`ResourceLocation.parse(...)` → `Identifier.parse(...)`, etc.).
2. `ResourceKey#location()` → `ResourceKey#identifier()`.
3. Pacote `net.minecraft.advancements.critereon` → `net.minecraft.advancements.criterion`.
4. `net.minecraft.util.ResourceLocationPattern` → `net.minecraft.util.IdentifierPattern`; `net.minecraft.util.parsing.packrat.commands.ResourceLocationParseRule` → `...IdentifierParseRule`.
5. `net.minecraft.util.BlockUtil`, `FileUtil`, `Util` movidos para `net.minecraft.util`.
6. `FriendlyByteBuf#readResourceLocation`/`writeResourceLocation` → `readIdentifier`/`writeIdentifier`.
7. `SoundInstance#getLocation` → `getIdentifier`; `AbstractSoundInstance#location` → `identifier`.
8. `GameRule#getResourceLocation` → `getIdentifier`.
9. `ResourceLocationException` → `IdentifierException`; `ResourceLocationArgument` → `IdentifierArgument`.
10. `JigsawBlockEditScreen#isValidResourceLocation` → `isValidIdentifier`.

Símbolos verificados como **ainda existentes** (sem mudança de nome/import):

- `net.minecraft.world.item.Item.TooltipContext` (import fonte; binário `Item$TooltipContext`) — usado em 3 arquivos para o override de `appendHoverText`, cuja assinatura permanece `appendHoverText(ItemStack, TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)`.
- `net.minecraft.network.protocol.common.custom.CustomPacketPayload` — usado por ~20 payloads da mod.
- `net.minecraft.util.datafix.DataFixTypes`, `net.minecraft.nbt.ListTag`, `Tag`, `CompoundTag`, `net.minecraft.util.FormattedCharSequence`.
- Classes de entidade usadas: `Entity`, `EntityType`, `LivingEntity`, `ItemEntity`, `HangingEntity`, `EquipmentSlot`, `MobCategory`, `Player`, `Inventory`.
- `SimpleSoundInstance.forUI(SoundEvent, float)`.
- Access widener: `accessible class net/minecraft/client/gui/screens/MenuScreens$ScreenConstructor` e `accessible method MenuScreens register (Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/gui/screens/MenuScreens$ScreenConstructor;)V` — confirmados presentes no mapeamento 1.21.11 e validados pelo `validateAccessWidener`.

---

## 7. Tabela de métodos (forma antiga → nova forma, risco, mitigação)

| # | Forma antiga (1.21.8) | Nova forma (1.21.11) | Onde aparece no mod | Risco | Mitigação |
|---|---|---|---|---|---|
| 1 | `import net.minecraft.resources.ResourceLocation;` | `import net.minecraft.resources.Identifier;` | ~30 arquivos | Erro de compilação: símbolo `ResourceLocation` não encontrado | Substituir a linha de import |
| 2 | `ResourceLocation` como tipo (variáveis, parâmetros, retornos, `Map<...>`, constantes) | `Identifier` | ~30 arquivos | Erros de tipo (incompatibilidade) | Renomear todas as ocorrências de tipo de `ResourceLocation` para `Identifier` |
| 3 | `ResourceLocation.parse(x)` | `Identifier.parse(x)` | `TerminalSavedData`, `InventoryOrganizerLogic`, `StorageManagerGUIMenu` | Erro de compilação | Apenas o receptor estático muda; `parse` continua existindo em `Identifier` |
| 4 | `ResourceLocation.tryParse(x)` | `Identifier.tryParse(x)` | `DimensionalUpgradeSelectionScreen` | Erro de compilação | Idem (método mantido em `Identifier`) |
| 5 | `ResourceLocation.fromNamespaceAndPath(ns, path)` | `Identifier.fromNamespaceAndPath(ns, path)` | ~20 arquivos | Erro de compilação | Idem (método mantido em `Identifier`) |
| 6 | `BuiltInRegistries.ITEM.getKey(stack.getItem())` atribuído a variável do tipo `ResourceLocation` | retorno passa a ser `Identifier` | `MenuConnectionLogic`, `InventoryOrganizerLogic` | Incompatibilidade de tipos | Reatribuir a variável como `Identifier` |
| 7 | `ResourceKey#location()` (ex.: `connection.dimension().location()`) | `ResourceKey#identifier()` | `TerminalSavedData` (3 ocorrências), `MenuConnectionLogic` (2), `ReiUpgradeRecipePlugin` (`holder.id().location()`, a verificar) | Erro de compilação: `location()` não existe mais | Trocar `.location()` por `.identifier()` nessas chamadas |
| 8 | `net.minecraft.advancements.critereon` (pacote) | `net.minecraft.advancements.criterion` | nenhum | nenhum impacto | nenhuma ação (o mod não usa critereon) |
| 9 | `net.minecraft.util.ResourceLocationPattern` | `net.minecraft.util.IdentifierPattern` | nenhum | nenhum impacto | nenhuma ação |
| 10 | `net.minecraft.util.parsing.packrat.commands.ResourceLocationParseRule` | `...IdentifierParseRule` | nenhum | nenhum impacto | nenhuma ação |
| 11 | `net.minecraft.util.BlockUtil`, `net.minecraft.util.FileUtil`, `net.minecraft.util.Util` | `net.minecraft.util.BlockUtil`, `FileUtil`, `Util` | nenhum | nenhum impacto | nenhuma ação |
| 12 | `ResourceLocationException` (classe) | `IdentifierException` | nenhum | nenhum impacto | nenhuma ação |
| 13 | `ResourceLocationArgument` (classe) | `IdentifierArgument` | nenhum | nenhum impacto | nenhuma ação |
| 14 | `JigsawBlockEditScreen#isValidResourceLocation` | `isValidIdentifier` | nenhum | nenhum impacto | nenhuma ação |
| 15 | `FriendlyByteBuf#readResourceLocation` | `readIdentifier` | nenhum | nenhum impacto | nenhuma ação |
| 16 | `FriendlyByteBuf#writeResourceLocation` | `writeIdentifier` | nenhum | nenhum impacto | nenhuma ação |
| 17 | `SoundInstance#getLocation` | `getIdentifier` | nenhum | nenhum impacto | nenhuma ação |
| 18 | `AbstractSoundInstance#location` (getter) | `identifier` | nenhum | nenhum impacto | nenhuma ação |
| 19 | `GameRule#getResourceLocation` | `getIdentifier` | nenhum | nenhum impacto | nenhuma ação |
| 20 | `import net.minecraft.world.item.Item.TooltipContext;` | permanece `import net.minecraft.world.item.Item.TooltipContext;` (binário `Item$TooltipContext`) | 3 arquivos (`InfinityUpgradeItem`, `MultidimensionalInfinityUpgradeItem`, `DimensionalInfinityUpgradeItem`) | nenhum impacto (verificado nos mapeamentos) | manter o import |
| 21 | `appendHoverText(ItemStack, TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` | mesma assinatura | 3 arquivos (override em itens de upgrade) | nenhum impacto | manter o `@Override` |
| 22 | `import net.minecraft.network.protocol.common.custom.CustomPacketPayload;` / `implements CustomPacketPayload` | idem | ~20 arquivos (payloads da mod) | nenhum impacto | manter |
| 23 | `DataFixTypes`, `ListTag`, `Tag`, `NbtOps`, `CompoundTag` | idem | vários arquivos (`TerminalSavedData`, payloads de NBT) | nenhum impacto | manter |
| 24 | `FormattedCharSequence` | idem | 7 arquivos de GUI | nenhum impacto | manter |
| 25 | `accessible class MenuScreens$ScreenConstructor` e `accessible method MenuScreens register (MenuType, MenuScreens$ScreenConstructor)` (access widener) | idem | `simplestoragemanager.accesswidener` | nenhum impacto (validado por `validateAccessWidener`) | manter |
| 26 | `SimpleSoundInstance.forUI(SoundEvent, float)` | idem | 7 arquivos de GUI | nenhum impacto | manter |
| 27 | Demais imports net.minecraft (Entity, EntityType, LivingEntity, ItemEntity, HangingEntity, EquipmentSlot, MobCategory, Player, Inventory, BlockPos, Direction, Registry, HolderLookup, NonNullList, UUIDUtil, Registries, BuiltInRegistries, RegistryAccess, TagKey, ResourceKey, SavedData, etc.) | idem (presentes no mapeamento 1.21.11) | todo o código | nenhum impacto | manter |

Observação sobre `holder.id().location()` em `ReiUpgradeRecipePlugin` (linhas 45 e 61): o tipo exato de `holder` vem da API do REI e não foi possível confirmar a mudança de método; trate como pendência de verificação no build do port.

---

## 8. Notas gerais e próxima etapa (port do código)

- A base usa `version = "v${project.mod_version}"` no `../build.gradle` e `"version": "v${version}"` no `fabric.mod.json` (com `expand` no `processResources` passando o `mod_version` sem o prefixo "v"). Mantido o mesmo esquema.
- O plugin do Loom para 1.21.11 é `net.fabricmc.fabric-loom-remap` (id confirmado no exemplo oficial Fabric 1.21.11); mapeamento via `loom.officialMojangMappings()` (Mojang official).
- `loom_version=1.20-SNAPSHOT` foi escolhido conforme o exemplo oficial; o marcador resolve para a release `1.20.2`.
- A import `net.minecraft.world.item.Item.TooltipContext` permanece válida no 1.21.11 (a classe binária é `Item$TooltipContext`; o nome de fonte usa ponto).
- **Java 25 em todo o projeto, sem caminhos pessoais nos arquivos versionados:** `loom_version=1.20-SNAPSHOT` resolve para `fabric-loom:1.20.2`, que exige Java 25. A exigência fica declarada em `../gradle/gradle-daemon-jvm.properties` (`toolchainVersion=25`, `toolchainVendor=ADOPTIUM`, URLs Foojay por plataforma), gerada por `./gradlew updateDaemonJvm --jvm-version=25 --jvm-vendor=adoptium`. Esse critério tem precedência sobre `JAVA_HOME` e `org.gradle.java.home`: mesmo com `JAVA_HOME` em Java 21, o Gradle e o `runClient` usam Java 25. Complementam a configuração `options.release = 25`, `sourceCompatibility`/`targetCompatibility` 25, `"java": ">=25"` no `fabric.mod.json` e `.idea/misc.xml` (`temurin-25` / `JDK_25`). Não há `org.gradle.java.home` nem `C:/Users/...` em nenhum arquivo versionado. Durante a execução em Java 25, o Minecraft 1.21.11 loga apenas avisos não bloqueantes do LWJGL/JNA sobre native access e `sun.misc.Unsafe`.
- **Para iniciar o port:** copiar `src/main/java` e `src/client/java` da base 1.21.8 aplicando a §7, restaurar `entrypoints` e `mixins` no `fabric.mod.json` conforme a §5 e rodar `./gradlew build` para validar eventuais incompatibilidades de API não listadas aqui.
