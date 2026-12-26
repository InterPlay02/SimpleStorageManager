# Simple Storage Manager - documentacao do Mod
Versão do Java: 21

## 1. Build e ambiente

O projeto principal usa NeoForge `21.1.262` em `build.gradle`; suas tarefas normais (`runClient`, `runServer`, `compileJava`, `build`) usam essa versão. O intervalo declarado para a dependência NeoForge está em `src/main/resources/META-INF/neoforge.mods.toml`, em `versionRange="[21.1.262,21.2)"`. Esse arquivo é copiado para `build/resources/main/META-INF/neoforge.mods.toml` por `processResources` e incluído no JAR. A faixa declara a compatibilidade pretendida; não garante compatibilidade funcional em cada versão.

As dependências de Sophisticated Core, Sophisticated Storage, Sophisticated Backpacks e Storage Drawers são `compileOnly`. O Maven da Modrinth publica `maven-metadata.xml` com o ID do projeto como `artifactId`, então o `build.gradle` usa os IDs (`nmoqTijg`, `hMlaZH8f`, `TyCTlI4b`, `guitPqEi`) para que os ranges de compatibilidade do `gradle.properties` sejam resolvidos; os ranges ficam limitados à linha 1.21.1. O Storage Drawers mantém o range, mas o classpath de compile é ancorado no ID do build NeoForge `px0CCB06` via `resolutionStrategy.force` (o número de versão na Modrinth aponta para o JAR Forge, com tipos ofuscados). Nenhum desses mods é incorporado ao JAR.

## 2. Versões e compatibilidade

### Compatibilidade com o EMI (Every Mod Is Included)

Adicionada integração opcional (soft dependency) com o EMI `1.1.xx+1.21.1` (qualquer versão >= `1.1.24+1.21.1`): `compileOnly` da API do mod; o Simple Storage Manager funciona sem o EMI instalado. `EmiTerminalIntegration` (`@EmiEntrypoint`, `EmiPlugin`) registra a tela do terminal no EMI: Bounds da tela (`StorageManagerGUIScreen`). Handler de receitas (`TerminalEmiRecipeHandler`, `StandardRecipeHandler`) para o menu do terminal: 9 slots da grade de crafting como fontes de entrada e slots de crafting, mais o inventário do jogador (principal + hotbar) como fontes adicionais; o slot de resultado é a saída. Suporta apenas receitas da categoria CRAFTING com árvore de receitas. Provedor de stack (`TerminalStackProvider`) para que as teclas de atalho do EMI (R = receitas, U = usos) funcionem ao passar o mouse sobre itens na tela do terminal, usando o hit-test compartilhado (`TerminalHoverHit`) e cobrindo também os inventários conectados (snapshots). Dependência opcional declarada em `neoforge.mods.toml` (`modId="emi"`, `type="optional"`, lado CLIENT). A transferência de receitas só é carregada quando o EMI está instalado; o servidor continua sendo a autoridade para a transferência real de itens.

### Compatibilidade com o JEI (Just Enough Items)

Adicionada integração opcional com o JEI `19.71.x.xxx` (qualquer versão >= `19.71.0.470`): `compileOnly` da API do mod; o Simple Storage Manager funciona sem o JEI instalado. `JeiTerminalIntegration` (`@JeiPlugin`, `IModPlugin`) registra o terminal no JEI: Handler de transferência de receitas: os 9 slots da grade de crafting como slots de receita (destino do botão `[+]` mover itens para a Crafting Grid) e os 36 slots do inventário do player (principal + hotbar) como fontes de ingredientes, de modo que o JEI reconheça os itens do player com o terminal aberto. Handler de GUI que expõe o item sob o mouse via `TerminalHoverHit` (inclui snapshots remotos) para as teclas de atalho do JEI (R = receitas, U = usos e favoritos). **Não** registra o terminal como catalisador de crafting: isso faria o U sobre o item mostrar todas as receitas de crafting do jogo, em vez da receita onde ele é ingrediente. A receita de upgrade é `isSpecial()` de propósito (o resultado copia o terminal de entrada para preservar componentes/filtros/cadeado). A extensão padrão de crafting do JEI descarta receitas `isSpecial()`, então `registerVanillaCategoryExtensions` registra uma extensão para `StorageManagerUpgradeRecipe` com o padrão moldado e `isHandled() = true`. Assim o U sobre o Storage Manager mostra a receita de upgrade. Dependência declarada em `build.gradle` como `compileOnly "mezz.jei:jei-1.21.1-neoforge:[19.71.0.470,)"`; nenhum código do JEI é empacotado no JAR.

### Compatibilidade com o REI (Roughly Enough Items)

Integração opcional com o REI `16.0.799` para Minecraft 1.21.1 / NeoForge 21.1.x (`rei_version=[16.0.799,17.0.0)` em `gradle.properties`): `compileOnly` da API; o Simple Storage Manager funciona sem o REI instalado e nenhum código do REI é empacotado no JAR. Cloth Config e Architectury já vêm como dependências transitivas da API. `ReiTerminalIntegration` (`@REIPluginClient`, `REIClientPlugin`) registra um `SimpleTransferHandler` para o menu do terminal: os 9 slots da grade (45–53) são o destino do botão `[+]` mover itens e o inventário do player (principal + hotbar) é a fonte de ingredientes — exatamente como o REI faz na crafting table vanilla, o que permite encontrar os itens do jogador com o terminal aberto. **Não** registra o item como workstation de crafting, para que o U mostre a receita onde ele é ingrediente em vez de todas as receitas da categoria. `registerDisplays` usa `registerRecipeFiller` para `StorageManagerUpgradeRecipe` (categoria `RecipeType.CRAFTING`) e gera um `DefaultCustomShapedDisplay` com os 9 ingredients e o terminal avançado como saída. Isso é necessário porque a receita é `isSpecial()` e o gerador padrão do REI cobre apenas ShapedRecipe/ShapelessRecipe. A categoria de crafting do REI faz cast direto para `DefaultCraftingDisplay`, então um `BasicDisplay` genérico causa `ClassCastException`; por isso a classe `DefaultCustomShapedDisplay` do JAR completo do REI é usada, com `compileOnly` de `me.shedaniel:RoughlyEnoughItems-neoforge` (sem transitives). Na API do REI 16.0.799 para NeoForge o registro é feito no plugin cliente (`DisplayRegistry`); não existe `ServerDisplayRegistry` nessa versão, ao contrário do Fabric 1.21.8. Um `FocusedStackProvider` expõe o item sob o mouse via `TerminalHoverHit` (inventário, hotbar, grade, resultado e seções remotas) para as teclas de atalho do REI (receitas/usos/favoritos). Ele apenas informa o stack ao REI: não intercepta cliques, então a extração do resultado continua normal. A transferência continua sendo validada e executada no servidor pelo mecanismo padrão do REI; nenhuma área clicável extra foi adicionada à GUI.

### Prioridade entre visualizadores de receitas (EMI / REI / JEI)

Regra aplicada somente enquanto a GUI do terminal está aberta: **EMI > REI > JEI**. Se apenas um dos três estiver instalado, nada muda; com dois ou mais, os de menor prioridade ficam escondidos (barra de busca, itens, favoritos e atalhos) e são restaurados ao fechar o terminal. Fora do terminal, cada mod mantém seu comportamento normal. O estado do visualizador vencedor nunca é sobrescrito: se o jogador tiver desligado a overlay dele (por exemplo, a do EMI), nenhuma overlay aparece no terminal — igual a quando só ele está instalado. `RecipeViewerPriority` (`@EventBusSubscriber`, lado CLIENT) verifica quais mods estão instalados com `ModList.isLoaded` e usa o mesmo mecanismo das teclas de mostrar/esconder overlay de cada mod (REI via `ConfigObject.setOverlayVisible`, JEI via `IClientToggleState.setOverlayEnabled`; o EMI nunca é escondido). Todo acesso é feito por reflexão para que nenhum desses mods seja obrigatório — eles continuam sendo `compileOnly`. As teclas de receita/usos/favorito dos viewers suprimidos não são bloqueadas globalmente (isso também quebraria os atalhos do vencedor e os cliques na GUI); apenas a tecla que religaria a overlay suprimida é cancelada.

## 3. Registro de conteúdo

### 3a. Itens

Os itens do mod incluem upgrades e o item principal de gerenciamento. Os upgrades são armazenados nos três slots do componente `minecraft:container` do próprio terminal: nível 3 no slot superior, nível 2 no médio e nível 1 no inferior. A colocação respeita a posição e a dependência dos níveis; níveis inferiores não podem ser removidos enquanto houver um nível superior instalado. As dimensões do nível 2 são selecionadas na GUI aberta ao usar o item `dimensional_infinity_upgrade`. A tela lista as dimensões registradas no servidor, permite selecionar até cinco e envia a seleção somente ao salvar. O servidor valida o limite e o registro antes de atualizar o componente persistente `simplestoragemanager:dimension_selection` no próprio upgrade; cancelar descarta as alterações locais.

Ao segurar o Storage Manager, o clique direito no ar abre a GUI do terminal. Ao clicar em um bloco ou entidade, o alvo recebe a interação normal primeiro e a GUI só abre se essa interação não for consumida: o mod não cancela o evento de clique no bloco (`PlayerInteractEvent.RightClickBlock` no NeoForge, `UseBlockCallback` no Fabric) e abre a tela a partir de `StorageManagerItem#useOn` e `interactLivingEntity`, ganchos que o pipeline chama somente após o bloco ou a entidade retornar `PASS`. Assim, portas, botões, alavancas, baús e entidades interativas mantêm seu comportamento normal, enquanto cliques em alvos sem interação continuam abrindo o terminal. Um controle por jogador e tick impede que um único clique abra a GUI mais de uma vez. O shift+clique continua reservado para conectar ou desconectar inventários.

Desde a última versão publicada, o Storage Manager passou a poder ser fixado nas superfícies com **Shift+Delete**, que também desafixa o terminal apontado. O shift+clique direito continua reservado para conectar ou desconectar inventários e não fixa mais o terminal. A seleção do alvo para desafixar usa uma AABB de busca e um clip por raycast contra a bounding box, escolhendo o ponto de interseção mais próximo ao longo do raio. A entidade `PinnedTerminalEntity` nasce na mesma posição de uma alavanca ou item frame do Vanilla (`entityPos = hitBlock.relative(clickedFace)` e centro deslocado em `-0.46875` na direção clicada). A direção e o `PinYaw` são enviados no pacote de spawn e persistidos em NBT, sincronizando cliente e servidor. No teto o topo do item aponta na direção **oposta** à do piso, e o terminal fixado pode ser rotacionado normalmente. O renderer segue o pipeline do `ItemFrameRenderer` do Vanilla, com correções de offset para piso, teto e paredes, e desenha o item 15% menor (escala `0.85`). Nas telas do mod, os botões de filtro e organização ficam escondidos enquanto a seção exibida é "Resultados da Busca".

### 3b. Menu e tela

As coordenadas são relativas ao canto superior esquerdo da textura. O item usa deslocamento de `(1, 1)` dentro do slot de 18x18. O recorte da area principal e aplicado com scissor depois de somar `leftPos` e `topPos`.

| Elemento | SMALL | BIG |
| --- | --- | --- |
| Imagem | 216x230 | 216x342 |
| Area principal | (31,23)-(192,65) | (31,23)-(192,177) |
| Trilho | (198,23)-(210,141) | (198,23)-(210,141) |
| Pesquisa | (103,8)-(192,19) | (103,8)-(192,19) |
| Upgrade 3/2/1 | (6,5), (6,23), (6,41) | iguais |
| Miniatura do jogador | (24,70)-(74,141) | (24,181)-(74,252) |
| Armadura | (7,70), (7,88), (7,106), (7,124) | (7,181), (7,199), (7,217), (7,235) |
| Mao secundaria | (75,124) | (75,235) |
| Crafting | origem (103,80), passo 18 | origem (103,191), passo 18 |
| Resultado | (175,98) | (175,209) |
| Botao X | (156,70) | (156,182) |
| Cadeado (10x10) | (83,70) | (83,182) |
| Inventario principal | origem (31,147), 3x9 | origem (31,258), 3x9 |
| Hotbar | origem (31,205), 9 slots | origem (31,316), 9 slots |

Todos os valores ficam em `TerminalScreenLayout`. A moldura, o nome, os slots, os itens e os textos de estado das secoes sao desenhados dentro do scissor da area principal. O botão X usa as imagens completas, redimensionadas para 8x8 pixels, em `assets/simplestoragemanager/textures/screens/cross_button.png` e `assets/simplestoragemanager/textures/screens/cross_button_highlighted.png`. Seu tooltip usa `gui.simplestoragemanager.storage_manager_gui.clear_crafting`. O botão X nos avisos verdes de substituição exibe a tooltip traduzida `screen.simplestoragemanager.dismiss_notice`. Cada seção indisponível mostra no canto superior direito um ícone de alerta de 10x10 pixels, usando as imagens completas `assets/simplestoragemanager/textures/screens/report_button.png` e `assets/simplestoragemanager/textures/screens/report_button_highlighted.png`; seu tooltip traduzido quebra automaticamente em linhas. O cadeado usa `unlocked_button.png`, `unlocked_button_highlighted.png`, `locked_button.png` e `locked_button_highlighted.png`: cada textura original de 20x20 é desenhada inteira em 10x10, com amostragem nearest-neighbor (sem recorte). O hover e o estado atual escolhem conjuntamente a textura; as tooltips traduzidas `screen.simplestoragemanager.inventory_lock.*` mostram a descrição detalhada ao pressionar Shift e quebram automaticamente em linhas. Os itens nos slots de armadura, mão secundária, crafting, resultado e inventário/hotbar do jogador mostram os tooltips padrão de ItemStack. A miniatura de crafting tem nove slots contíguos, com passo 18, e um slot de resultado nos pontos indicados na tabela. Os itens da grade são persistidos apenas durante a vida do menu; ao fechá-lo, são devolvidos ou derrubados.

### 3c. Data components

O ItemStack guarda apenas `terminal_id`. Conexões, membros de multiblocos, membros quebrados, avisos, proprietário e estado persistente do cadeado ficam em `TerminalSavedData` no save do mundo. `TerminalSavedData` também persiste o UUID do proprietário do terminal. A propriedade é definida na primeira conexão de inventário; outros jogadores podem consultar a GUI, mas operações pelo terminal e alterações de conexões são recusadas no servidor. A identidade do bloco por membro é persistida como ID de registro, sem referência em cache. Quebras mantêm o membro vinculado durante até uma hora; substituições de outro tipo também invalidam o vínculo quando verificadas. Conexões antigas sem esses IDs são carregadas e recebem a identidade atual na primeira redescoberta; uma substituição anterior a essa migração não pode ser distinguida. Blocos idênticos substituídos por mecanismos que não disparam `BlockEvent.BreakEvent` também não podem ser distinguidos apenas por posição e ID de registro.

O arquivo de configuração SERVER `simplestoragemanager-server.toml` define `protectConnectedInventories` (padrão `false`). Quando ativo, impede conectar um inventário atualmente vinculado a outro terminal. O mesmo arquivo de configuração SERVER define `scrollSpeed` (padrão `27`, intervalo 1–500), que é a velocidade em pixels por tick da rolagem da barra de rolagem da área principal da GUI do terminal. O player pode ajustar para rolagem mais rápida ou mais lenta.

### 3d. Receitas

A grade e o resultado de crafting existem no menu e são sincronizados pelo sistema normal de slots. O servidor consulta as receitas `CRAFTING` e usa `ResultSlot` para consumir ingredientes e devolver sobras de receitas especiais. Shift-clique simples nos slots de upgrade, armadura, mão secundária e crafting tenta mover a pilha inteira primeiro para um slot compatível do inventário principal, depois para a hotbar e, por fim, para o primeiro slot vazio disponível dos inventários conectados. Se nenhum destino comportar a pilha inteira, a operação não a move. O shift-clique e o shift-arrasto no resultado repetem a receita enquanto o resultado e a receita continuarem iguais e houver destino para cada produto. Shift-clique + arrasto iniciado em upgrades, armadura ou crafting extrai progressivamente para pilhas compatíveis e slots vazios do inventário principal/hotbar, sem usar inventários conectados como destino. A prévia de upgrades é local e imediata; upgrades inferiores só são previstos e removidos quando os superiores já foram totalmente transferidos na sequência visitada. Ao soltar, o servidor replaneja e executa a operação. O payload `TerminalClearCraftingPayload` envia somente a intenção do botão X; toda inserção e decisão sobre itens ocorre no servidor. Ao limpar a grade ou fechar o menu, cada pilha tenta primeiro completar pilhas e ocupar slots vazios do inventário principal, depois a hotbar e então os primeiros slots vazios dos inventários conectados, na ordem salva. O botão mantém na grade qualquer sobra sem destino; ao fechar, a sobra é derrubada perto do jogador.

Também foi adicionada a receita shapeless `simplestoragemanager:storage_manager_copy`, que copia integralmente os dados persistentes de um terminal configurado para um terminal novo. Não existe padrão de posição: os dois Storage Managers podem ser colocados em **qualquer slot** da grade 2x2 ou 3x3, em qualquer ordem. Um dos terminais precisa ter dados copiáveis (origem) e o outro precisa estar sem dados (destino, que pode ter ID próprio desde que nunca tenha sido usado); a origem pode ser simples ou avançada, e o destino precisa ser do mesmo tier. Upgrades não impedem a cópia e não são copiados. Na cópia são replicados: proprietário, estado do cadeado, avisos, nomes customizados, configurações de organização e filtros (com `ItemStack` clonadas, nunca compartilhadas). Cada conexão recebe um novo UUID via remapeio, de modo que os dois terminais não compartilhem identificadores de conexão, e não há restrição de dono para usar a receita. O resultado da crafting leva um componente temporário `simplestoragemanager:copy_source_id` com o ID da origem; ele é consumido ao retirar o resultado, quando `copyTerminalData` duplica os dados persistidos sob o novo ID do terminal copiado. O marcador nunca vaza para o inventário do jogador, e a finalização também funciona quando a cópia é feita na crafting table vanilla, na primeira abertura do terminal copiado. O JSON da receita usa o formato de ingredientes adequado a cada versão: `{"item": "..."}` no Forge 1.20.1 e no NeoForge 1.21.1, e strings simples (`"simplestoragemanager:storage_manager"`) no Fabric 1.21.8 e no NeoForge 1.21.11, por causa da mudança de formato ocorrida no Minecraft 1.21.2. Nas versões 1.21.x, `CraftingInput.of()` compacta a grade ao menor retângulo que contém os itens; por isso a validação de tamanho da receita foi ajustada para aceitar também inputs 2x1 e 1x2 (dois terminais na mesma linha ou coluna), eliminando a dependência de posição que existia antes.

## 4. Config

As configurações do servidor são definidas no arquivo `simplestoragemanager-server.toml`. `protectConnectedInventories` (padrão `false`) impede conectar um inventário atualmente vinculado a outro terminal. `protectConnectedInventories` (padrão `false`) impede conectar um inventário atualmente vinculado a outro terminal. `scrollSpeed` (padrão `27`, intervalo 1–500) controla a velocidade em pixels por tick da rolagem da barra de rolagem da área principal da GUI do terminal. O player pode ajustar para rolagem mais rápida ou mais lenta.

## 5. Rede

As operações de rede envolvem payloads específicos para cada ação. Cliques e arrastos em inventários conectados usam `TerminalStorageClickPayload`; operações em lote carregam um número de sequência e o cliente mantém a previsão até receber um único `TerminalViewPayload` de confirmação com os slots remotos e locais finais. Snapshots com sequência anterior são ignorados. Arrastos enviam a lista ordenada de alvos ao soltar, sem pacote durante o movimento. Inserções remotas comuns simulam `insertItem` no slot de destino. O payload `TerminalLockTogglePayload` envia somente a intenção de alternar o estado do cadeado. O servidor valida a propriedade e sincroniza o snapshot da GUI. `TerminalClearCraftingPayload` envia somente a intenção do botão X; toda inserção e decisão sobre itens ocorre no servidor. O servidor reavalia a disponibilidade das conexões abertas a cada 20 ticks (um contador por menu) e envia atualizações apenas para conexões cujo estado mudou. Verificações ativas em operações reiniciam o contador; depósitos, retiradas e devoluções da grade consultam novamente o alcance e os chunks no momento da operação. Conexões do terminal mantêm a ordem de conexão e um UUID próprio, persistidos junto da dimensão, posição e ID de registro do bloco âncora. Dados antigos recebem UUIDs estáveis durante a migração. O tipo salvo é apenas uma identificação da implementação resolvida; nenhum handler remoto é armazenado e a resolução continua respeitando a disponibilidade de chunks.

## 6. Eventos do servidor

O servidor é a fonte da verdade para todas as operações. O cliente envia pesquisa, rolagem e cliques; o servidor recalcula a visualização e valida cada operação. Cliques remotos, depósitos, shift-cliques e devoluções de crafting verificam a propriedade no servidor, e mensagens novas estão em `message.simplestoragemmanager.terminal_not_owner` e `message.simplestoragemmanager.terminal_not_owner_connection`. O instante da quebra de um membro conectado é persistido; se continuar quebrada por uma hora de tempo real, a conexão e a seção são removidas. Cada conexão também salva IDs de bloco por posição, permitindo rejeitar e remover membros substituídos quando os chunks estão carregados. Tests JUnit sem dependência de runtime Minecraft cobrem a regra do nível efetivo para upgrade nível 2 vazio e a autorização por UUID. Persistência NBT e eventos de bloco requerem validação em jogo.

## 7. Persistência e acesso a inventários

### 7a. Dados persistentes

O proprietário é o UUID persistente do jogador que conecta o primeiro inventário ao terminal; terminais sem proprietário não permitem mutações remotas. Pesquisa e visualização continuam abertas. Dados antigos recebem UUIDs estáveis durante a migração. O tipo salvo é apenas uma identificação da implementação resolvida; nenhum handler remoto é armazenado e a resolução continua respeitando a disponibilidade de chunks. `TerminalSavedData` também persiste o UUID do proprietário do terminal. A propriedade é definida na primeira conexão de inventário; outros jogadores podem consultar a GUI, mas operações pelo terminal e alterações de conexões são recusadas no servidor. `TerminalSavedData` persiste a quantidade separadamente dos dados do item para não herdar o limite de 99 do codec Vanilla de `ItemStack`; a quantidade segue o limite inteiro do handler e o cliente também recebe a capacidade por slot para prever inserções em pilhas acima do máximo padrão. A configuração de organização (opção selecionada, direção atual e se já foi organizado pelo menos uma vez) é persistida por conexão em `TerminalSavedData` (NBT `OrganizeConfigs`), sobrevivendo a fechar/reabrir a GUI e reiniciar o jogo. A configuração de filtro também persiste após fechar a GUI, salvar/recarregar o mundo e reiniciar o jogo. Fechar a GUI sem salvar descarta as alterações não salvas e preserva a configuração anterior.

### 7b. Inventários

O funcionamento atual de cada clique/arrasto contra inventários conectados, com foco nos cliques de mouse (esquerdo e direito) e em arrastos, com e sem shift, para inserção e extração.

O baú do End vanilla é conectado com shift+clique como os demais inventários. Como o bloco não expõe capacidade de item, a conexão é marcada com `ImplementationKind.ENDER_CHEST` e persiste apenas dimensão, posição, lado e ID do bloco; os itens continuam no `PlayerEnderChestContainer` de cada jogador. `InventoryAdapter.resolve` usa o jogador que está visualizando o terminal, não o dono, e devolve um `InvWrapper` sobre o baú do End pessoal dele, de modo que inserções, extrações e arrastos afetam esse inventário. Se vários jogadores conectarem seus terminais ao mesmo baú físico com a proteção desativada, cada um vê somente os próprios itens; os avisos de rename, filtro e organização reconstróem a visualização de cada espectador para não misturar os inventários. Cada terminal aceita no máximo um baú do End, mesmo que seja em outra coordenada. As regras de propriedade não mudaram: quem não é dono pode ver o próprio baú do End, mas não pode modificá-lo pelo terminal.

## Comportamentos esperados para cada tipo de click

1. Clique simples esquerdo (pegar, depositar, trocar).
2. Clique simples direito (mesmo que o esquerdo, porém limitado a um item por operação, metade ao extrair).
3. Shift-clique no inventário do player, incluindo hotbar, envia a pilha toda ao primeiro slot vazio, priorizando pilhas parciais.
4. Shift-clique no inventário conectado envia a pilha inteira (ou limitado ao máximo do item em slots que aceitam mais de 64) para o inventário do player primeiro, depois pra hotbar, ou cancela.
5. Shift-clique + arrasto em inventário conectado envia todas as pilhas sobre as quais o mouse passar, respeitando as regras de shift-click acima.
6. Shift-clique + arrasto no inventário do player envia cada pilha para o primeiro slot válido de algum inventário conectado ao terminal:
   - Primeiro tenta enviar para pilhas parciais do mesmo tipo que ainda possuem espaço para inserção.
   - Depois tenta enviar para o primeiro slot vazio.
   - O "espaço para inserção" é definido primeiro pelo limite máximo do próprio item (64, 16 ou 1) e depois é definido pelo limite máximo do próprio slot (64 ou mais). Ou seja, nos slots convencionais, o limite do item determina quando a pilha está cheia. Nos slots que aceitam mais de 64 itens, o limite do slot determina quando a pilha está cheia, desde que o item seja empilhável.
   - Um "slot válido" é definido pelo fato de haver espaço para inserção, independente do limite máximo de itens que cabe no slot. Ou seja, se a quantidade de itens presente no slot for menor que os limites (primeiro do item e depois do slot), então há espaço para inserção.
   - Fórmula pra calcular o espaço para inserção: if (slotMax == 64 && itemMax == 64 && itemCount < 64) || (slotMax == 64 && itemMax == 16 && itemCount < 16) || (slotMax > 64 && itemMax > 1 && itemCount < slotMax) {return true} else {return false};
7. Arrasto esquerdo sem Shift em inventário conectado distribui os itens pelos slots e equaliza as quantidades, caso o cadeado esteja destrancado.
   - Com cadeado trancado, esta operação só funciona no inventário principal do player, na hotbar e no inventário de origem do item.
   - Caso não haja inventário de origem, então o funcionamento é igual à quando o cadeado está destrancado.
8. Arrasto direito sem Shift em inventário conectado distribui apenas um item em cada slot sobre os quais o mouse passar, caso o cadeado esteja destrancado.
   - Com cadeado trancado, esta operação só funciona no inventário principal do player, na hotbar e no inventário de origem do item.
   - Caso não haja inventário de origem, então o funcionamento é igual à quando o cadeado está destrancado.
9. Qualquer clique com cadeado trancado deve ter os mesmos comportamentos descritos acima, porém sempre priorizando o inventário de origem:
   - O "inventário de origem" é o inventário conectado ao terminal de onde o item saiu em uma extração anterior.
   - Clique esquerdo fora do inventário de origem com item no cursor enquanto o cadeado está trancado, envia a pilha para o primeiro slot do inventário de origem com espaço para inserção, priorizando pilhas parciais.
   - Clique direito faz o mesmo, porém um item de cada vez.
10. Somente quando o jogo estiver no modo criativo:
   - Clicar com a roda do mouse sobre um item com o cursor vazio cria uma cópia do stack completo do item que tá no slot e envia-o para o cursor.
   - Clicar em slot vazio com item no cursor (com ou sem arrasto), criar cópias do stack, enviando-as aos slots sobre os quais o mouse passar (limitando-se primeiro à quantidade máxima do item e depois à do slot). Passar sobre slot que já contenha item durante a operação de arrasto ignora o slot cheio, independente do item presente no slot.
   - Clicar em slot com item, tendo item no cursor, não faz nada.
   - O clique com a roda do mouse não é afetado pelo cadeado, ele funciona da mesma forma em todo tipo de slot, independente do cadeado.
   - Somente nos seguintes slots da GUI que ele vai ser limitado: slots de upgrades (não insere itens que não sejam upgrades, limitado a 1 em cada slot), slots de armadura (só aceita armaduras, limitado a 1 por slot), slot de resultado de receitas (é slot de saída). Todos os outros slots funcionam como descritos acima.

#### Clique simples com item no cursor (sem shift)

- Botão direito (1): se o item do slot for diferente do item do cursor → swap (1:1, exigindo pilha única). Se for o mesmo item → insere 1 unidade (limitando ao espaço disponível).
- Botão esquerdo (0): se o item do slot for diferente do item do cursor → swap, permitido apenas quando a pilha do slot tem quantidade ≤ limite do item (`existing.getCount() <= existing.getMaxStackSize()`); caso contrário nada acontece. Se for o mesmo item → consulta a capacidade real do slot (`simulatedCapacity` para Sophisticated Storage/Storage Drawers, `insertRemoteSlot` para handlers genéricos): com espaço → insere/soma as quantidades (excedente permanece no cursor); sem espaço → nada (sem swap, sem inserção).

#### Clique simples com shift (shift-click)

- Extração com shift: rota dedicada (`shiftRemoval`) que envia intenção ao servidor e executa a extração conforme as regras de extração.

#### Arraste sem shift

- Início: `StorageManagerGUIMenu.handleRemoteDrag` (servidor), disparado pelo payload do cliente quando o arrasto começa sem shift.
- Botão esquerdo: `requested = carried.getCount()`; botão direito: `requested = min(carried.getCount(), targets)`.
- Prioridade de origem (cadeado trancado): com cursor com registro de origem e nenhum destino sendo a origem → devolução à origem via `insertIntoRememberedOrigins` antes da distribuição; excedente segue para os destinos visitados.
- Distribuição: `ManualInsertionRules.planDrag`; integrações específicas (Sophisticated/Storage Drawers) usam os slots manuais quando suportados.

#### Arrasto com shift (shift-drag)

- `handleRemoteShiftDrag` / `ShiftDragPlanner`: devolução primeiro aos origins lembrados, depois destino remoto por tipo de item; preview cumulativa via `TerminalShiftDragPreviewPayload`.

#### Extração (clique e arrasto de saída)

- Sem shift: clique esquerdo extrai limite do item (`extractionCount`); clique direito extrai metade (`rightClickAmount`).
- Com shift: extração via rota shift.

## 8. Cliente e interface

A escolha da escala da GUI acontece no `init()` da tela usando `Minecraft.getInstance().options.guiScale().get()`, sem usar a escala efetiva de `Window`.

| Valor configurado | Textura |
| --- | --- |
| 0 (Auto) | SMALL |
| 1 | BIG |
| 2 | BIG |
| 3 | SMALL |
| 4 | SMALL |

Essa tabela e implementada por `TerminalScaleChoice`. A variante e escolhida novamente apenas na abertura da tela.

| Recurso | ID/caminho                                                                |
| --- |---------------------------------------------------------------------------|
| Terminal | `simplestoragemanager:storage_manager`                                    |
| Upgrade 1 | `simplestoragemanager:infinity_upgrade`                                   |
| Upgrade dimensional | `simplestoragemanager:dimensional_infinity_upgrade`                       |
| Upgrade multidimensional | `simplestoragemanager:multidimensional_infinity_upgrade`                   |
| Menu | `simplestoragemanager:storage_manager_gui`                                |
| Fundo SMALL | `assets/simplestoragemanager/textures/screens/storage_manager_gui.png`    |
| Fundo BIG | `assets/simplestoragemanager/textures/screens/storage_manager_gui_big.png` |
| Slot vazio | `assets/simplestoragemanager/textures/screens/slot.png`                   |
| Scroller | `scroller.png` e `scroller_disabled.png`                                  |
| Botao X | `cross_button.png` e `cross_button_highlighted.png`                       |

A tela desenha tooltips dos slots manualmente. A tooltip de item remoto só aparece sobre um slot remoto válido dentro da área principal da variante atual; a hit-test dos slots locais também usa suas posições customizadas, incluindo a variante BIG, sem suprimir tooltips de slots do jogador, upgrades ou crafting. O hit-test compartilhado dos visualizadores de receita fica em `TerminalHoverHit`, fora da tela: recebe coordenadas absolutas do mouse e resolve primeiro as seções remotas (snapshots), depois o slot de resultado e os slots locais; devolve sempre um `Result` (vazio quando não há item). `StorageManagerGUIScreen` só expõe `getHoveredItem`/`getHoveredSlotRect`, que delegam a ele. JEI, REI e EMI usam esse hit-test para que R/U/favoritos funcionem também sobre itens em inventários conectados.

A pesquisa usa `TerminalViewRequestPayload` e é executada no servidor sobre todos os slots de todas as conexões. Além dos itens, a pesquisa também encontra seções inteiras pelo nome (nome customizado do player ou nome do bloco, busca parcial sem diferenciar maiúsculas de minúsculas): primeiro aparecem os itens que casam com a query, e logo abaixo aparecem as seções cujos nomes correspondem, mostrando o inventário inteiro de cada uma. Mesmo sem itens correspondentes, a seção aparece se o nome bater com o digitado.

## 9. Integrações opcionais

### 9a. REI v16.0.799 para Minecraft 1.21.1 / NeoForge 21.1.x

Integração opcional com o REI: `compileOnly` da API; o Simple Storage Manager funciona sem o REI instalado e nenhum código do REI é empacotado no JAR. Cloth Config e Architectury já vêm como dependências transitivas da API. `ReiTerminalIntegration` (`@REIPluginClient`, `REIClientPlugin`) registra um `SimpleTransferHandler` para o menu do terminal: os 9 slots da grade (45–53) são o destino do botão `[+]` mover itens e o inventário do player (principal + hotbar) é a fonte de ingredientes. **Não** registra o item como workstation de crafting. `registerDisplays` usa `registerRecipeFiller` para `StorageManagerUpgradeRecipe` (categoria `RecipeType.CRAFTING`) e gera um `DefaultCustomShapedDisplay` com os 9 ingredients e o terminal avançado como saída.

### 9b. JEI v19.71.0.470+

Integração opcional com o JEI: `compileOnly` da API do mod; o Simple Storage Manager funciona sem o JEI instalado. `JeiTerminalIntegration` (`@JeiPlugin`, `IModPlugin`) registra o terminal no JEI: Handler de transferência de receitas com os 9 slots da grade de crafting como slots de receita e os 36 slots do inventário do player como fontes de ingredientes. Handler de GUI que expõe o item sob o mouse via `TerminalHoverHit` para as teclas de atalho do JEI (R = receitas, U = usos e favoritos). **Não** registra o terminal como catalisador de crafting. A receita de upgrade é `isSpecial()`; `registerVanillaCategoryExtensions` registra uma extensão para `StorageManagerUpgradeRecipe` com o padrão moldado e `isHandled() = true`.

### 9c. EMI v1.1.24+1.21.1

Integração opcional (soft dependency) com o EMI `1.1.xx+1.21.1`: `compileOnly` da API do mod; o Simple Storage Manager funciona sem o EMI instalado. `EmiTerminalIntegration` (`@EmiEntrypoint`, `EmiPlugin`) registra a tela do terminal no EMI: Bounds da tela (`StorageManagerGUIScreen`). Handler de receitas para o menu do terminal: 9 slots da grade de crafting como fontes de entrada e slots de crafting, mais o inventário do jogador (principal + hotbar) como fontes adicionais; o slot de resultado é a saída. Suporta apenas receitas da categoria CRAFTING com árvore de receitas. Provedor de stack para que as teclas de atalho do EMI (R = receitas, U = usos) funcionem ao passar o mouse sobre itens na tela do terminal, usando o hit-test compartilhado (`TerminalHoverHit`) e cobrindo também os inventários conectados (snapshots).

### 9d. Storage Drawers 1.21.1-13.11.4

Dependência `compileOnly`. O mod expõe somente os drawers físicos, em ordem estável por posição no grupo, mesmo quando o protótipo altera a ordem dinâmica do handler; o slot virtual interno 0 não aparece no terminal. A integração escreve pela API pública `IDrawerGroup`/`IDrawer`, sem usar o full scan de `insertItem`. A quantidade debitada é a diferença medida na contagem da gaveta. Os demais handlers continuam no caminho genérico; extração e shift mantêm suas regras com o índice traduzido para a ordem física estável.

### 9e. Sophisticated Storage v1.21.1-1.6.9.2199

Dependência `compileOnly`. A mochila Sophisticated é resolvida quando colocada como bloco (`BackpackBlockEntity`); seu handler exposto é associado ao `InventoryHandler` interno. Storage Drawers expõe somente os drawers físicos, em ordem estável por posição no grupo, mesmo quando o protótipo altera a ordem dinâmica do handler; o slot virtual interno 0 não aparece no terminal. A integração escreve pela API pública `IDrawerGroup`/`IDrawer`, sem usar o full scan de `insertItem`. A quantidade debitada é a diferença medida na contagem da gaveta. Os demais handlers continuam no caminho genérico; extração e shift mantêm suas regras com o índice traduzido para a ordem física estável.

### 9f. Sophisticated Backpacks v1.21.1-3.26.14.2222

Dependência `compileOnly`. Integração para os modos de transferência e extração. Shift-clique do inventário do jogador não transfere upgrades para os slots do terminal. Shift-clique em um upgrade instalado tenta movê-lo, nesta ordem, para um slot compatível do inventário principal, hotbar e inventários conectados disponíveis; se não encontrar destino, não o remove.

### 9g. Prioridade entre recipe viewers

Com mais de um recipe viewer instalado, quem mostra a receita é o viewer com o overlay ativado. A regra (`RecipeViewerPriority`, adaptada da versão Forge 1.20.1) só é avaliada no momento em que um atalho de receita/usos/favorito é apertado com o terminal aberto: um overlay ativado, deixa como está; mais de um ativado, mantém o de maior prioridade (EMI > REI > JEI) e desativa os outros; nenhum ativado, ativa o instalado de maior prioridade. Nenhum estado é salvo/restaurado e nenhuma tecla é cancelada. Como REI e JEI tratam os atalhos mesmo com o overlay desativado, o viewer perdedor também é bloqueado na origem do item sob o mouse: o focused-stack provider responde "sem item" para o REI (`reiShouldYield`), o GUI handler responde vazio para o JEI (`jeiShouldYield`) e o stack provider responde vazio para o EMI (`emiShouldYield`).

Com o EMI instalado, a camada JEMI dele pula o registro dos plugins de GUI e vanilla do JEI (overlay, receitas, catalisadores) e dos plugins JEI de mods que ele trata, incluindo o SSM. `JeiGuiRevivePlugin` (UID com namespace próprio para não ser pulado) delega essas fases de volta aos plugins originais do JEI, com o overlay do JEI começando desativado; sem EMI ele não faz nada. Como o REI consome R/U mesmo com o overlay desativado, quando o JEI é o vencedor no terminal o SSM abre a tela de receitas do JEI diretamente e cancela a tecla. Validado em jogo em 2026-12-25: EMI, REI e JEI mostram fabricação, upgrade e duplicação, cada um no seu overlay/GUI, sem receita duplicada.

### 9h. Outras

Outras integrações mod podem ser compatíveis atravéz do hit-test compartilhado (`TerminalHoverHit`) e do sistema de payloads padrão. A compatibilidade depende das funcionalidades específicas de cada mod e deve ser verificada caso a caso.

## 10. Resumo da subdivisão de classes

Esta refatoração subdividiu as classes gigantes em classes auxiliares menores e mais organizadas, sem alterar nenhum comportamento ou introduzir novas bottlenecks de performance.

### Derivadas de `StorageManagerGUIMenu`

Foram criadas 6 classes auxiliares responsáveis pela lógica de menus do inventário:

- **MenuConnectionLogic** — Lógica de resolução de conexões, status de disponibilidade e construção de seções de servidor.
- **MenuTransferLogic** — Lógica de transferência entre inventários.
- **MenuShiftDragLogic** — Planejamento e execução de shift-drag (arrastos com tecl Shift).
- **MenuCraftingLogic** — Lógica da grade de crafting vanilla.
- **MenuInsertionLogic** — Regras de inserção e validação de destinos.
- **MenuOrganizationLogic** — Lógica de organização e ordenação de inventários.

### Derivadas de `StorageManagerGUIScreen`

Foram criadas 7 classes auxiliares responsáveis pela lógica de tela e interface:

- **ScreenViewState** — Estado de visualização, cache de layout e gerenciamento de mapas FastUtil.
- **ScreenTitleEditing** — Estado e hit-test para edição de títulos de seções.
- **ScreenSectionMenus** — Construção e hit-test de botões de seções.
- **ScreenRemoteRendering** — Desenho de seções remotas, culling e retângulos de scissor.
- **ScreenInputHandling** — Delegação de inputs de mouse e teclado para as outras helpers.
- **ScreenDragPreview** — Lógica de preview do item arrastado.
- **ScreenHover** — Cache de entradas e hit-test de hover.