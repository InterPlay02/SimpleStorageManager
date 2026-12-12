Este arquivo documenta a subdivisão das classes gigantes `StorageManagerGUIMenu` e `StorageManagerGUIScreen` realizada nesta versão do projeto (Forge 1.20.1). Cada classe auxiliar recebeu um conjunto de métodos por responsabilidade, sem alterar comportamento nem duplicar estado. Abaixo estão listados os métodos que permaneceram nas classes originais e os métodos transferidos para cada classe auxiliar. Ao final de cada seção principal há subseções especiais para os métodos que pertencem a classes anônimas e tipos internos.

# Subdivisão da StorageManagerGUIMenu
- Após a subdivisão, esta classe ficou responsável por manter o estado do menu e delegar as regras específicas às classes auxiliares.
- Métodos que permaneceram nesta classe:

### `StorageManagerGUIMenu(int, Inventory, FriendlyByteBuf)`:
Construtor que lê a mão a partir dos dados extras do pacote.
### `StorageManagerGUIMenu(int, Inventory, InteractionHand)`:
Construtor que inicializa os slots, o estado do terminal e a visão no servidor.
### `addGuiSlot(Slot)`:
Registra um slot customizado no menu.
### `readHand(FriendlyByteBuf)`:
Lê a mão usada para abrir o terminal.
### `terminalStack()`:
Retorna a stack do terminal segura pelo jogador.
### `isPlayerInventorySlot(int)`:
Verifica se o índice pertence ao inventário do jogador.
### `isOutsidePlayerInventorySlot(int)`:
Verifica se o índice está fora do inventário do jogador.
### `isShiftDragExtractionPreviewSlot(int)`:
Verifica se o slot participa da prévia de extração com shift-drag.
### `terminalId()`:
Retorna o UUID do terminal.
### `isTerminalSlot(int)`:
Verifica se o índice é o slot onde o terminal está segurado.
### `clicked(int, int, ClickType, Player)`:
Processa o clique do jogador e toca o som de equipar armadura após a confirmação do servidor.
### `playArmorEquipSound(Player, ItemStack)`:
Toca o som definido pelo item ao equipar a armadura.
### `clearCraftingGrid(ServerPlayer)`:
Devolve os itens da grade de craft e atualiza a visão.
### `toggleInventoryLock(ServerPlayer)`:
Alterna o cadeado do terminal e limpa a memória de origens ao destrancar.
### `view()`:
Retorna o payload de visão atual.
### `applyView(TerminalViewPayload)`:
Aplica a visão enviada pelo servidor, ignorando sequências antigas no cliente.
### `applyConnectionStatus(int, int, Component)`:
Aplica o status e o rótulo de uma conexão ao snapshot.
### `handleViewRequest(TerminalViewRequestPayload)`:
Atende um pedido de visão do cliente com busca, rolagem e escala.
### `refreshServerView()`:
Delega a reconstrução da visão para `MenuConnectionLogic`.
### `tickConnectionAvailability()`:
Delega a checagem periódica das conexões para `MenuConnectionLogic`.
### `getEffectiveUpgradeLevel()`:
Retorna o nível efetivo do upgrade instalado.
### `ownerDisplayName(ServerPlayer)`:
Retorna o nome de exibição do dono do terminal.
### `canUseConnectedInventories(ServerPlayer, boolean)`:
Verifica se o jogador está autorizado a operar os inventários conectados.
### `inventoryLockEnabled(ServerPlayer)`:
Verifica se o bloqueio de inventário está ativo.
### `recordExtraction(ServerPlayer, TerminalConnection, int, ItemStack)`:
Registra uma extração na memória de origens quando o cadeado está trancado.
### `sameOriginConnection(TerminalConnection, TerminalConnection)`:
Compara duas conexões pelo UUID de origem.
### `selectedDimensions()`:
Retorna as dimensões selecionadas no upgrade de nível 2.
### `upgradeLevel(ItemStack)`:
Retorna o nível do item de upgrade informado.
### `canPlaceUpgrade(int, int)`:
Verifica se o upgrade pode ser colocado no slot.
### `canRemoveUpgrade(int)`:
Verifica se o upgrade pode ser removido do slot.
### `handleStorageClick(ServerPlayer, TerminalStorageClickPayload)`:
Delega o clique em storage para `MenuTransferLogic`.
### `handleShiftDragPreview(ServerPlayer, TerminalShiftDragPreviewRequestPayload)`:
Delega a prévia de shift-drag para `MenuShiftDragLogic`.
### `handleRename(ServerPlayer, TerminalRenamePayload)`:
Delega a renomeação para `MenuOrganizationLogic`.
### `handleFilterSave(ServerPlayer, TerminalFilterSavePayload)`:
Delega o salvamento de filtro para `MenuOrganizationLogic`.
### `handleOrganize(ServerPlayer, int, int)`:
Delega a organização para `MenuOrganizationLogic`.
### `dismissNotice(ServerPlayer, TerminalNoticeDismissPayload)`:
Delega a dispensa de aviso para `MenuOrganizationLogic`.
### `slotsChanged(Container)`:
Notifica a mudança nos slots e delega para `MenuCraftingLogic`.
### `removed(Player)`:
Encerra o menu e devolve os itens de craft ao jogador.
### `stillValid(Player)`:
Verifica se o menu continua válido para o jogador.
### `quickMoveStack(Player, int)`:
Delega o shift-click para `MenuCraftingLogic`.
### `canDragTo(Slot)`:
Verifica se o slot aceita arrastar itens.
### `getSlots()`:
Retorna os slots customizados do menu.
### `getMenuState()`:
Retorna o mapa de estado do menu.

## MenuConnectionLogic
- Esta classe ficou responsável por validar conexões, montar a visão do servidor e enviar atualizações aos clientes.
- Métodos que foram transferidos para esta classe:

### `refreshServerView(menu, operationResult)`:
Reconstrói e envia a visão do servidor.
### `tickConnectionAvailability(menu)`:
Verifica periodicamente a disponibilidade das conexões abertas.
### `validateConnections(menu, data, id)`:
Valida as conexões salvas e mantém apenas as ainda válidas.
### `hasItemHandler(level, pos, side)`:
Verifica se o bloco expõe um `IItemHandler` na face informada.
### `firstBrokenOrAnchor(connection)`:
Localiza o primeiro membro quebrado ou a âncora da conexão.
### `isReplacement(menu, connection)`:
Verifica se a conexão aponta para um bloco substituto.
### `targetLevel(menu, connection)`:
Obtém o nível de destino da conexão.
### `resolve(menu, connection)`:
Resolve o adaptador de inventário da conexão.
### `basicAvailabilityStatus(menu, connection)`:
Calcula o status básico de disponibilidade da conexão.
### `verifyConnection(menu, connection, active)`:
Verifica a conexão e atualiza seu status.
### `updateServerSection(menu, connection, resolution)`:
Atualiza a seção do servidor com o resultado da resolução.
### `snapshotSlots(adapter)`:
Copia os itens de um adaptador de inventário.
### `snapshotSlotLimits(adapter)`:
Copia os limites de slot de um adaptador de inventário.
### `sendConnectionStatusUpdate(menu, connection, resolution)`:
Envia aos clientes a atualização de status da conexão.
### `visibleSlotsForSection(menu, targetSection)`:
Lista os slots visíveis de uma seção.
### `effectiveUpgradeLevel(menu)`:
Calcula o nível efetivo dos upgrades instalados.
### `sendView(menu, player, operationResult)`:
Monta e envia o payload de visão ao jogador.
### `originTargetsForView(menu, player)`:
Lista os destinos de origem incluídos na visão.
### `layoutEntries(menu, notices)`:
Monta as entradas de layout do terminal.
### `contentHeight(menu, entries)`:
Calcula a altura total do conteúdo.
### `sectionHeight(menu, slotCount)`:
Calcula a altura de uma seção conforme a quantidade de slots.
### `label(menu, section)`:
Gera o rótulo de uma seção.
### `effectiveLabel(menu, connection, fallback)`:
Gera o rótulo efetivo de uma conexão.
### `coordinate(connection)`:
Formata as coordenadas da conexão.

## MenuTransferLogic
- Esta classe ficou responsável por processar cliques e arrastes em slots remotos e gerenciar os registros de origem.
- Métodos que foram transferidos para esta classe:

### `handleStorageClick(menu, player, click)`:
Processa um clique em slot de storage.
### `handleStorageClickValidated(menu, player, click)`:
Processa o clique após validar o alvo.
### `validRemoteTarget(menu, section, slot)`:
Verifica se o alvo remoto é válido.
### `handleCreativeMenuDrag(menu, player, dragSlots)`:
Trata o arraste no modo criativo.
### `clickRemote(menu, adapter, slot, button)`:
Executa um clique em slot remoto.
### `matchingOriginRecords(menu, player, id, stack)`:
Busca os registros de origem que correspondem à stack.
### `consumeOriginRecords(menu, player, id, records, count)`:
Consome uma quantidade dos registros de origem.
### `consumeMatchingOriginRecords(menu, player, id, stack, count)`:
Consome os registros de origem que casam com a stack.
### `discardOriginRecords(menu, player, id, records)`:
Descarta os registros de origem informados.
### `clickRemoteAtSlot(menu, adapter, slot, button)`:
Executa o clique em um slot remoto específico e retorna a quantidade movida.
### `swapRemoteSlot(menu, adapter, slot, carried, button)`:
Troca a stack carregada com o item do slot remoto.
### `swapSophisticatedRemoteSlot(menu, adapter, slot, handler, carried, existing)`:
Troca itens em um slot do Sophisticated Storage.
### `supportsSophisticatedManualClick(menu, adapter, slot)`:
Verifica se o slot aceita clique manual do Sophisticated Storage.
### `supportsStorageDrawersManualClick(menu, adapter, slot)`:
Verifica se o slot aceita clique manual do Storage Drawers.
### `manualRemoteCapacity(menu, adapter, slot, carried)`:
Calcula a capacidade de inserção manual no slot remoto.
### `isOriginLockedDragStartAllowed(menu, player, carried, dragTargets)`:
Verifica se o arraste é permitido com a origem travada.
### `dragStartConnection(menu, target)`:
Obtém a conexão do slot de início do arraste.
### `handleRemoteDrag(menu, player, click)`:
Trata o arraste sobre slots remotos.
### `insertManualRemoteSlot(menu, destination, carried, requested)`:
Insere manualmente itens em um slot remoto.
### `handleRemoteShiftDrag(menu, player, click)`:
Trata o shift-drag sobre slots remotos.
### `fillRemoteSlotCreative(menu, destination, stack)`:
Preenche um slot remoto no modo criativo.

## MenuShiftDragLogic
- Esta classe ficou responsável por montar e executar planos de transferência com shift-drag e calcular prévias.
- Métodos que foram transferidos para esta classe:

### `handleShiftDragPreview(menu, player, request)`:
Processa a requisição de prévia de shift-drag.
### `handleMenuShiftDrag(menu, player, dragSlots, previewRequestId)`:
Executa o shift-drag no menu.
### `buildShiftDragPlan(menu, player, dragSlots)`:
Monta o plano de transferência do shift-drag.
### `buildPlayerInventoryShiftDragPlan(menu, player, dragSlots)`:
Monta o plano de transferência a partir do inventário do jogador.
### `buildSpecialSlotExtractionPlan(menu, player, dragSlots)`:
Monta o plano de extração de slots especiais.
### `shiftDragPreviewTargets(menu)`:
Lista os alvos da prévia de shift-drag.
### `resolvePreviewAdapter(menu, connection, resolved)`:
Resolve o adaptador usado na prévia.
### `simulatedShiftDragTotalLimit(menu, target, existing, incoming)`:
Calcula o limite total simulado da transferência.
### `executeShiftDragPlan(menu, player, result)`:
Executa o plano de shift-drag montado.
### `executeSpecialSlotExtractionPlan(menu, player, result)`:
Executa a extração de slots especiais do plano.
### `insertShiftDragSlot(menu, target, stack, requested)`:
Insere itens em um slot do plano.
### `destinationKey(section, slot)`:
Gera a chave única de um destino.
### `findOrAddItemType(itemTypes, stack)`:
Localiza ou adiciona um tipo de item na lista.
### `findItemType(itemTypes, stack)`:
Localiza um tipo de item na lista.
### `stackMatches(current, previous)`:
Compara duas stacks para a prévia de shift-drag.

## MenuCraftingLogic
- Esta classe ficou responsável por mover itens da grade de craft e pelo shift-click no menu.
- Métodos que foram transferidos para esta classe:

### `slotsChanged(menu, container)`:
Reage à mudança de slots da grade de craft.
### `returnCraftingItems(menu, player, dropRemainder)`:
Devolve os itens da grade ao jogador ou derruba o excedente.
### `insertIntoPlayerInventory(menu, stack)`:
Insere a stack no inventário do jogador.
### `insertIntoConnectedInventories(menu, stack)`:
Insere a stack nos inventários conectados.
### `insertIntoConnectedInventories(menu, stack, notify)`:
Insere nos inventários conectados com opção de notificar.
### `insertIntoDisplayedConnections(menu, stack)`:
Insere a stack nas conexões exibidas na visão.
### `quickMoveStack(menu, player, index)`:
Executa o shift-click a partir do slot informado.
### `quickMoveUpgrade(menu, player, index)`:
Move o upgrade de um slot de upgrade.
### `quickMoveOutsideSlot(menu, player, index)`:
Move itens de um slot fora do inventário do jogador.
### `findPlayerSlot(menu, start, end, stack)`:
Localiza um slot compatível ou vazio no intervalo do jogador.
### `putInSlot(destination, stack)`:
Coloca a stack em um slot de destino.
### `findConnectedSlot(menu, player, stack)`:
Localiza um slot conectado que aceita a stack.
### `playerRangeHandler(menu, start, end, limitItem)`:
Cria um `IItemHandler` sobre um intervalo de slots do jogador.
### `quickMoveCraftingResult(menu, player)`:
Move o resultado do craft para o destino adequado.
### `insertCraftingOutput(menu, player, output, previousRemote)`:
Insere o resultado do craft no jogador ou em destino remoto.
### `canInsertConnectedStack(menu, destination, stack)`:
Verifica se a stack pode ser inserida no destino conectado.

### Métodos da classe anônima `IItemHandler` criada em `playerRangeHandler`
- Pertencem à classe anônima `IItemHandler` criada em `playerRangeHandler`, dentro de `MenuCraftingLogic`, e implementam a consulta e a inserção de itens em um intervalo de slots do jogador.

### `getSlots()`:
Retorna a quantidade de slots do intervalo.
### `getStackInSlot(slot)`:
Retorna a stack de um slot do intervalo.
### `insertItem(slot, stack, simulate)`:
Insere itens no slot, opcionalmente apenas simulando.
### `extractItem(slot, amount, simulate)`:
Extrai itens do slot, opcionalmente apenas simulando.
### `getSlotLimit(slot)`:
Retorna o limite de itens do slot.
### `isItemValid(slot, stack)`:
Verifica se o slot aceita a stack informada.

## MenuInsertionLogic
- Esta classe ficou responsável pelas regras de inserção e extração em slots remotos e pela simulação de destinos.
- Métodos que foram transferidos para esta classe:

### `insertIntoRememberedOrigins(menu, stack, maximum)`:
Insere itens nas origens lembradas pelo terminal.
### `insertIntoOriginInventory(menu, handler, stack, requested, connection)`:
Insere itens diretamente no inventário de origem.
### `displayedDestinations(menu)`:
Lista os destinos remotos exibidos na visão.
### `addDisplayedDestination(menu, destinations, connection, slot)`:
Adiciona um destino remoto exibido quando a conexão está disponível.
### `destinationsFor(handler, start, end, connection)`:
Monta a lista de destinos de um intervalo de slots.
### `insertIntoDestinations(menu, stack, requested, destinations)`:
Insere itens nos destinos informados.
### `insertIntoDestinations(menu, stack, requested, destinations, emptySlotsOnly)`:
Insere nos destinos, opcionalmente apenas em slots vazios.
### `simulateIntoDestinations(stack, requested, destinations)`:
Simula a inserção nos destinos informados.
### `acceptsInsertionSlot(existing, incoming, pass)`:
Verifica se o slot aceita a stack na passagem atual.
### `isValidRemainder(original, offeredCount, remainder)`:
Verifica se o restante da inserção é válido.
### `insertRemoteSlot(menu, handler, slot, carried, requested, connection)`:
Insere a stack carregada em um slot remoto.
### `filterAllowsInsertion(menu, connection, stack)`:
Verifica se o filtro da conexão permite a inserção.
### `returnToRemoteSlot(menu, handler, slot, stack, connection)`:
Devolve o restante da stack ao slot remoto ou ao jogador.
### `extractRemoteSlot(menu, handler, slot, requested, connection)`:
Extrai itens de um slot remoto com validação.
### `canAcceptRemoteSlot(handler, slot, stack)`:
Verifica se um slot remoto aceita a stack.
### `moveRemoteToPlayer(menu, player, adapter, slot)`:
Move itens de um slot remoto para o jogador.
### `simulatePlayerInsertion(menu, stack, requested)`:
Simula a inserção da stack no inventário do jogador.
### `simulateIntoPlayerRange(menu, stack, requested, start, end)`:
Simula a inserção em um intervalo de slots do jogador.

## MenuOrganizationLogic
- Esta classe ficou responsável por renomear, salvar filtros, organizar inventários e dispensar avisos.
- Métodos que foram transferidos para esta classe:

### `handleRename(menu, player, payload)`:
Aplica a renomeação enviada pelo cliente.
### `handleFilterSave(menu, player, payload)`:
Salva o filtro de uma seção.
### `handleOrganize(menu, player, section, option)`:
Organiza o inventário de uma seção.
### `dismissNotice(menu, player, payload)`:
Dispensa um aviso do terminal.
### `broadcastOrganizeToTerminalViewers(menu, requester, connectionId)`:
Transmite a organização aos espectadores do terminal.
### `broadcastFilterToTerminalViewers(menu, requester, connectionId)`:
Transmite o filtro atualizado aos espectadores.
### `broadcastRenameToTerminalViewers(menu, requester)`:
Transmite a renomeação aos espectadores.

## Métodos de tipos internos
- Pertencem ao `ResultSlot` anônimo do construtor e aos records e classes declaradas dentro de `StorageManagerGUIMenu` (`ServerSection`, `LayoutEntry`, `ShiftDragPlanResult`, `ShiftDragSnapshot` e `ComponentText`).

### `isActive()`:
Mantém o slot de resultado ativo somente no servidor.
### `stackAt(slot)`:
Retorna a stack de um slot da seção.
### `slotLimitAt(slot, stack)`:
Retorna o limite de um slot da seção.
### `section(index, section)`:
Cria uma entrada de layout para uma seção.
### `notice(notice)`:
Cria uma entrada de layout para um aviso.
### `incomplete()`:
Cria um resultado de plano incompleto.
### `matches(other)`:
Compara o snapshot de shift-drag com outro snapshot.
### `statusLabel(status)`:
Retorna o texto traduzido do status de conexão.

## Construtores utilitários
- Cada uma das seis classes auxiliares desta subdivisão possui um construtor privado vazio, usado apenas para impedir a instanciação da classe.

# Subdivisão da StorageManagerGUIScreen
- Após a subdivisão, esta classe ficou responsável por manter o estado visual da tela, o ciclo de renderização e delegar as regras específicas às classes auxiliares.
- Métodos que permaneceram nesta classe:

### `StorageManagerGUIScreen(StorageManagerGUIMenu, Inventory, Component)`:
Construtor que inicializa a tela e seus campos.
### `init()`:
Inicializa os widgets e escolhe a variante SMALL ou BIG pela escala configurada.
### `requestView(int)`:
Solicita uma nova visão ao servidor com o scroll informado.
### `applyView(TerminalViewPayload)`:
Delega a aplicação da visão para `ScreenViewState`.
### `applyConnectionStatus(TerminalConnectionStatusPayload)`:
Delega o status de conexão para `ScreenViewState`.
### `applyShiftDragPreview(TerminalShiftDragPreviewPayload)`:
Delega a prévia de shift-drag para `ScreenDragPreview`.
### `mouseClicked(double, double, int)`:
Delega o clique do mouse para `ScreenInputHandling`.
### `mouseDragged(double, double, int, double, double)`:
Delega o arraste do mouse para `ScreenInputHandling`.
### `mouseReleased(double, double, int)`:
Delega a soltura do mouse para `ScreenInputHandling`.
### `mouseScrolled(double, double, double)`:
Delega o scroll do mouse para `ScreenInputHandling`.
### `keyPressed(int, int, int)`:
Delega a tecla pressionada para `ScreenInputHandling`.
### `charTyped(char, int)`:
Delega o caractere digitado para `ScreenInputHandling`.
### `resize(Minecraft, int, int)`:
Ajusta os elementos da tela após redimensionamento.
### `updateMenuState(int, String, Object)`:
Atualiza o estado do menu pela interface legada do MCreator.
### `getSlotAtRelative(double, double)`:
Delega a busca de slot para `ScreenHover`.
### `getHoveredItem(double, double)`:
Retorna o item sob o cursor usando `TerminalHoverHit`.
### `getHoveredSlotRect(double, double)`:
Delega a obtenção do retângulo do slot sob o mouse para `ScreenHover`.
### `render(GuiGraphics, int, int, float)`:
Renderiza a tela, as prévias visuais e os tooltips manuais.
### `renderBg(GuiGraphics, float, int, int)`:
Delega o fundo da tela para `ScreenRemoteRendering`.
### `renderLabels(GuiGraphics, int, int)`:
Delega os rótulos da tela para `ScreenRemoteRendering`.
### `renderTooltip(GuiGraphics, int, int)`:
Mantém o tooltip padrão vazio.
### `font()`:
Acessor da fonte usada pela tela.
### `mc()`:
Acessor da instância do Minecraft.
### `menu()`:
Acessor do menu associado à tela.
### `left()`:
Acessor da posição esquerda da tela.
### `top()`:
Acessor da posição superior da tela.
### `titleX()`:
Acessor da coordenada X do título.
### `titleY()`:
Acessor da coordenada Y do título.
### `imageW()`:
Acessor da largura da imagem de fundo.
### `imageH()`:
Acessor da altura da imagem de fundo.
### `titleComp()`:
Acessor do componente de título.
### `remoteSlotLimit(long, ItemStack)`:
Retorna o limite de stack de um slot remoto.
### `isInside(TerminalScreenLayout.Rect, double, double)`:
Verifica se o mouse está dentro de um retângulo.
### `pointHit(TerminalScreenLayout.Point, double, double)`:
Verifica se o mouse atingiu um ponto da interface.
### `isPointInside(TerminalScreenLayout.Point, int, double, double)`:
Verifica se um ponto com tamanho está sob o mouse.
### `key(int, int)`:
Gera a chave única de uma posição seção/slot.
### `sectionHeight(int)`:
Calcula a altura de uma seção.

## ScreenViewState
- Esta classe ficou responsável por aplicar snapshots de visão e acompanhar o estado das conexões na tela.
- Métodos que foram transferidos para esta classe:

### `applyView(screen, payload)`:
Aplica o payload de visão aos mapas da tela.
### `applyOriginSlotLimits(screen, payload)`:
Aplica os limites de slot das origens.
### `applyConnectionStatus(screen, payload)`:
Aplica o status de conexão recebido do servidor.
### `setSectionLabel(screen, sectionIndex, label)`:
Define o rótulo de uma seção.

## ScreenTitleEditing
- Esta classe ficou responsável por editar, desenhar e animar os títulos das seções.
- Métodos que foram transferidos para esta classe:

### `measureTitleWidth(screen, text)`:
Mede a largura do texto do título.
### `animatedTitleOffset(screen, sectionIndex, maxScroll)`:
Calcula o deslocamento animado do título.
### `drawClippedTitle(screen, graphics, label, titleX, titleY, offset)`:
Desenha o título recortado na área disponível.
### `updateTitleEditBoxRect(screen, sectionIndex)`:
Atualiza a posição da caixa de edição do título.
### `startTitleEdit(screen, sectionIndex)`:
Inicia a edição do título de uma seção.
### `confirmTitleEdit(screen)`:
Confirma e envia o título editado.
### `cancelTitleEdit(screen)`:
Cancela a edição do título.
### `titleSectionAt(screen, mouseX, mouseY)`:
Identifica a seção do título sob o mouse.
### `handleTitleClick(screen, sectionIndex, mouseX, mouseY, button)`:
Processa o clique na área do título.

## ScreenSectionMenus
- Esta classe ficou responsável pelos menus de organização e filtro das seções.
- Métodos que foram transferidos para esta classe:

### `sectionButtonRects(screen, top)`:
Calcula os retângulos dos botões de seção.
### `sectionButtonHit(screen, mouseX, mouseY)`:
Identifica o botão de seção sob o mouse.
### `handleSectionButtonClick(screen, button)`:
Processa o clique em um botão de seção.
### `openSectionMenu(screen, sourceButton, sourceSection, mouseX, mouseY)`:
Abre o menu de uma seção.
### `closeSectionMenu(screen)`:
Fecha o menu de seção aberto.
### `toggleFilterEditMode(screen, section)`:
Ativa ou desativa a edição do filtro da seção.
### `startFilterEdit(screen, section)`:
Inicia a edição do filtro da seção.
### `saveFilter(screen, section)`:
Salva e envia o filtro editado.
### `filterListsEqual(a, b)`:
Compara duas listas de filtro.
### `handleFilterSlotClick(screen, section, slot, button)`:
Processa o clique em um slot do filtro.
### `clearFilterSlot(screen, section, slot)`:
Limpa um slot do filtro.
### `isFilterEditing(screen, section)`:
Verifica se o filtro da seção está em edição.
### `filterSlotStack(screen, section, slot)`:
Retorna a stack de um slot do filtro.
### `selectSectionMenuOption(screen, sourceButton, option)`:
Seleciona uma opção do menu de seção.
### `sectionMenuSelectedOrganizeFor(screen, section)`:
Retorna a opção de organização selecionada da seção.
### `sectionMenuSelectedFor(screen, sourceButton)`:
Retorna a opção selecionada no menu de seção.
### `sectionMenuLineCount(sourceButton)`:
Retorna a quantidade de linhas do menu de seção.
### `sectionMenuLineSelectable(sourceButton, line)`:
Verifica se uma linha do menu é selecionável.
### `sectionMenuLine(screen, sourceButton, line)`:
Retorna o texto de uma linha do menu.
### `sectionMenuTranslationKey(sourceButton, option)`:
Retorna a chave de tradução de uma opção do menu.
### `sectionMenuOptionAt(screen, mouseX, mouseY, sourceButton)`:
Identifica a opção do menu sob o mouse.
### `renderSectionMenu(screen, graphics, mouseX, mouseY, sourceButton)`:
Desenha o menu de seção aberto.
### `handleSectionMenuClick(screen, mouseX, mouseY, button, sourceButton)`:
Processa o clique no menu de seção.

## ScreenRemoteRendering
- Esta classe ficou responsável por desenhar o fundo, os slots remotos, o inventário, os rótulos e os tooltips da tela.
- Métodos que foram transferidos para esta classe:

### `renderBg(screen, graphics, partialTick, mouseX, mouseY)`:
Desenha o fundo da tela.
### `renderPlayer(screen, graphics, mouseX, mouseY)`:
Desenha os slots do jogador e sua miniatura.
### `drawRemoteSections(screen, graphics, mouseX, mouseY)`:
Desenha as seções remotas do terminal.
### `drawUnavailable(screen, graphics, section, left, top, right, bottom, mouseX, mouseY)`:
Desenha o aviso de conexão indisponível.
### `drawReplacementNotice(screen, graphics, notice, left, top, right, bottom, mouseX, mouseY)`:
Desenha o aviso de bloco substituto.
### `renderStaticItems(screen, graphics)`:
Desenha os itens dos slots estáticos.
### `renderCrafting(screen, graphics)`:
Desenha a grade e o resultado de craft.
### `renderSlotItem(screen, graphics, slot, point)`:
Desenha o item de um slot em uma posição específica.
### `renderItemDecorations(screen, graphics, stack, x, y)`:
Desenha decorações como contagem e durabilidade do item.
### `drawDottedFrame(screen, graphics, left, top, right, bottom, color)`:
Desenha um contorno pontilhado.
### `renderLabels(screen, graphics, mouseX, mouseY)`:
Desenha os rótulos da tela.
### `renderOverlays(screen, graphics, mouseX, mouseY)`:
Desenha os tooltips manuais dos botões, slots remotos e slots locais.

## ScreenInputHandling
- Esta classe ficou responsável por processar cliques, arrastes, scroll e eventos de teclado da tela.
- Métodos que foram transferidos para esta classe:

### `mouseClicked(screen, mouseX, mouseY, button)`:
Processa o clique do mouse.
### `isCreativePickButton(screen, button)`:
Verifica se o botão é de pegada no modo criativo.
### `mouseDragged(screen, mouseX, mouseY, button, dragX, dragY)`:
Processa o arraste do mouse.
### `mouseReleased(screen, mouseX, mouseY, button)`:
Processa a soltura do mouse.
### `updateScroll(screen, mouseY)`:
Atualiza o deslocamento da barra de rolagem.
### `mouseScrolled(screen, mouseX, mouseY, scrollY)`:
Processa o scroll do mouse.
### `keyPressed(screen, keyCode, scanCode, modifiers)`:
Processa a tecla pressionada.
### `charTyped(screen, codePoint, modifiers)`:
Processa o caractere digitado.

## ScreenDragPreview
- Esta classe ficou responsável por gerenciar o arraste de itens e as prévias visuais, incluindo shift-drag.
- Métodos que foram transferidos para esta classe:

### `isManualDragStartAllowed(screen, carried, startInOriginInventory, startInPlayerInventory)`:
Verifica se o arraste manual pode começar.
### `isPlayerInventoryDragStartSlot(screen, slotIndex)`:
Verifica se o slot inicial pertence ao inventário do jogador.
### `isCraftingDragStartSlot(screen, slotIndex)`:
Verifica se o slot inicial pertence à grade de craft.
### `isRemoteDragStartInOrigin(screen, hit)`:
Verifica se o arraste remoto começa em inventário de origem.
### `clearItemDragState(screen)`:
Limpa o estado de arraste de itens.
### `beginRemoteDrag(screen, hit, button, shift, creative)`:
Inicia o arraste a partir de um slot remoto.
### `beginStaticDrag(screen, slot, button, shift, creative)`:
Inicia o arraste a partir de um slot estático.
### `addStaticDragTarget(screen, slot)`:
Adiciona um slot estático como alvo do arraste.
### `updateCombinedPreview(screen)`:
Atualiza a prévia combinada de jogador e remoto.
### `updateStaticPreview(screen)`:
Atualiza a prévia dos slots estáticos.
### `updateShiftPreview(screen)`:
Atualiza a prévia do shift-drag.
### `isUpgradeExtractionShiftDrag(screen)`:
Verifica se o shift-drag extrai um upgrade.
### `updateUpgradeExtractionPreview(screen)`:
Atualiza a prévia de extração de upgrade.
### `applyShiftDragPreview(screen, payload)`:
Aplica a prévia de shift-drag recebida do servidor.
### `finishItemDrag(screen)`:
Finaliza o arraste e envia as operações.
### `sendShiftDragCommit(screen)`:
Envia a confirmação do shift-drag ao servidor.
### `cancelPendingShiftDrag(screen)`:
Cancela um shift-drag pendente.
### `addRemoteDragTarget(screen, hit)`:
Adiciona um slot remoto como alvo do arraste.
### `finishDragWhenCarriedIsEmpty(screen)`:
Finaliza o arraste quando a stack carregada esvazia.
### `eligibleDragSlotCount(screen)`:
Conta os slots elegíveis para o arraste.
### `updateRemotePreview(screen)`:
Atualiza a prévia dos slots remotos.
### `insertPreviewIntoPlayerInventory(screen, moving)`:
Insere a prévia no inventário do jogador.
### `clearRemotePreview(screen)`:
Limpa a prévia dos slots remotos.
### `publishVisualPreview(screen)`:
Publica a prévia visual na stack carregada.
### `clearVisualPreview(screen)`:
Remove a prévia visual da stack carregada.

## ScreenHover
- Esta classe ficou responsável por identificar o item, o slot e o contexto sob o cursor.
- Métodos que foram transferidos para esta classe:

### `layoutEntries(screen)`:
Retorna as entradas de layout usadas no hover.
### `hoverContext(screen)`:
Monta o contexto de hover para `TerminalHoverHit`.
### `getSlotAtRelative(screen, x, y)`:
Retorna o slot em coordenadas relativas à tela.
### `getHoveredItem(screen, mouseX, mouseY)`:
Retorna o item sob o mouse.
### `getHoveredSlotRect(screen, mouseX, mouseY)`:
Retorna o retângulo do slot sob o mouse.
### `remoteHitAt(screen, mouseX, mouseY)`:
Identifica o slot remoto sob o mouse.
### `clickNotice(screen, mouseX, mouseY)`:
Dispensa um aviso ao clicar nele.
### `staticSlotAt(screen, mouseX, mouseY)`:
Retorna o slot estático sob o mouse.

## Métodos de tipos internos
- Pertencem à classe anônima `ClientTooltipPositioner` e ao record `ClientLayoutEntry`, declarados dentro de `StorageManagerGUIScreen`.

### `positionTooltip(guiLeft, guiTop, mouseX, mouseY, width, height)`:
Posiciona a tooltip do menu de seção.
### `section(index, section)`:
Cria uma entrada de layout para uma seção.
### `notice(notice)`:
Cria uma entrada de layout para um aviso.

## Construtores utilitários
- Cada uma das sete classes auxiliares desta subdivisão possui um construtor privado vazio, usado apenas para impedir a instanciação da classe.
