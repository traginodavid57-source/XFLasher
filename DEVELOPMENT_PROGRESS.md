# XFLasher · feature/miuix-theme

Objetivo: seis abas Compose, três estilos, três idiomas e fundos configuráveis. Sem alterar comandos, validação de partições ou confirmações de risco.

## Base verificada
- Claude 7f69c65 e ce530ac: Ajustes, oito preferências, restauração da aba, dois estilos e wallpaper privado. Mantidos SDK 36, workflow build.yml e exclusão de APKs.
- Último build estável confirmado d6e6059, Actions 51371404976. Teste a8d24db / 51388706610 em emulador API 35: cinco abas, rotação, Material → Glass, fonte após reinício, indonésio com retorno a Ajustes. Sem crash. Sem root, mensagens de erro apareciam em slot e recovery. Contraste ruim nos botões. Não validou os oito switches nem wallpaper.

## Integração
- ab931e4, 0457dc3: Appearance.kt, SettingsScreen.kt e navegação. Miuix 0.8.7 (minSdk 23, compile 36, Compose 1.10.2), Material 3 e Backdrop 1.0.6. Claro, escuro e automático. Tema muda sem recriar a Activity.
- e748377, b3afb7d: recursos en/in/pt-rBR, Lang.kt e AppCompat com migração de app_language, localeConfig. MainActivity usa estado Compose nas quatro abas restantes. XML restrito ao terminal para preservar log e controles. Sem consulta root na inicialização. Consultas explícitas param quando o acesso é negado.
- b7f1591: Wallpaper.kt importa cópia estática privada (32 MiB, amostragem até 1600 px), prévia, desfoque API 31+, escurecimento e remoção. A importação substitui a cópia anterior. Sistema e bloqueio dependem do Android/OEM. Nova tentativa somente leitura via su exige toque explícito. Falha mantém o fundo anterior.
- Ordem ajustada para compilar uma vez após integrar recursos e componentes compartilhados. Em validação: Actions 51389577028. aapt2 compile passou nos recursos. Próximo: confirmar build, executar theme-ui e revisar capturas.

## Pendências e segurança
Verificar aparelhos reais ARM64/Mali, recortes, wallpapers protegidos, permissões negadas, desfoque, fluidez, terminal e diálogos técnicos. Não testar flash, restauração ou escrita real. Não desinstalar para contornar assinatura. Termux sem SDK completo. Rollback em branch limpa: git revert --no-commit d6e6059..HEAD e git commit. Reverter a integração em conjunto porque as telas compartilham recursos e tema. Não fazer merge na main.

## Retomada
- a8bad0d finalizou rótulos de arquivos e terminal e plurais de cache. A compilação local dos recursos com aapt2 passou.
- ffdef55 adicionou validação em emuladores API 29, 30, 31 e 35. Os testes só usam um APK compilado da mesma árvore de código.
- O build 51389577028 falhou porque o Miuix 0.8.7 não contém o RadioButton importado. O commit 746f140 usa o Checkbox disponível no AAR. A nova compilação é 51390284088 e a validação é 51390292003.
- O estado ocupado do terminal já era local à Activity. A rotação automatizada é feita com o app ocioso. A sobrevivência do terminal à recriação durante operações críticas segue sem validação.

- O Debug 51390284088 passou. Release falhou sem storeFile. Nos quatro emuladores, o diálogo Miuix encerrou o app por falta do NavigationEventDispatcherOwner. Activity Compose 1.12.4 incorpora NavigationEvent para ComponentActivity e ComponentDialog.

## Validação da revisão c57e3a7
- Último Debug estável confirmado: c57e3a7, Actions 51392143340, artefato XFLasher-debug. Release sem artefato assinado, pois SigningConfig release não tem storeFile no runner.
- Actions 51392150976 passou nas APIs 29, 30, 31 e 35. Cinco abas, três estilos, três modos, oito switches, persistência de fonte e preferências, rotação em Ajustes e troca en → id → pt-BR → en. Buffers de crash vazios.
- Wallpaper personalizado validado na API 35 pelo seletor de fotos, prévia, escurecimento, desfoque, persistência após reinício, reset e remoção. Capturas shots-29/30/31/35 anexadas ao run. Revisão visual das capturas API 35 para os três estilos e português.
- Testes físicos no Malachite/Mali, wallpapers do sistema por OEM e root, operação do terminal durante recriação e operações críticas continuam pendentes. Nenhuma operação em partições foi realizada.

## Refinamento visual (Claude, após 5d5abfa)
**Estado: não compilado.** Sem acesso ao Google Maven; só verificação de sintaxe com kotlinc 2.3.10 (sem erros de sintaxe, tipos não verificados) e conferência de assinaturas nos fontes do Miuix 0.8.7 e Backdrop 1.0.6. Último estável continua c57e3a7. Código até 4d7a31c. Dependências inalteradas.

- Surfaces.kt (novo): Panel agrupa conteúdo. Glass: blur 10 dp + lente leve. Miuix: blur 20 dp sem lente. Material: tonal, sem blur (decisão de identidade). Blur só com wallpaper.
- Appearance.kt, LiquidButton.kt: papéis primário, secundário e destrutivo; vidro translúcido com cantos de 14 dp; desabilitado sem interação.
- GlassBottomNavigation.kt: FloatingNavigationBar do Miuix com blur; barra Material flutuante com NavigationBar oficial (sem Expressive).
- MainActivity.kt (só UI e backdrops), SettingsScreen.kt, Wallpaper.kt: informações compactas, grupos, partições em duas colunas, checkbox Miuix. Removidos os atalhos duplicados para Flash e Ajustes em Sobre.
- "Efeitos de vidro" desligado também desativa o blur do Miuix.

Pendente: Build APK e Theme UI (29/30/31/35); revisar capturas; diálogos programáticos (partição, risco, backup, reboot), diálogo de idioma e terminal não foram redesenhados; vídeo de referência e capturas antigas não foram analisados. Desempenho: cada painel visível aplica um blur próprio; medir rolagem em Ajustes no Mali. Conferir nav Miuix em telas < 342 dp ou fonte grande, e sliders do teste de wallpaper.
Rollback: git revert --no-commit 5d5abfa..HEAD && git commit.

## Validação do refinamento (d26d7f2)
- Build APK passou. Theme UI passou nas APIs 29, 30 e 31. A API 35 falhou por ANR do Quickstep (launcher do emulador), crash.txt vazio; lente e wallpaper na 35 seguem sem validação.
- Revisão das capturas 31: corrigidos cores de superfície do Miuix, cards só de título e divisores sobrando. Teste agora dispensa ANR de outros apps. Correções ainda não compiladas.
- Pendente: capturas com wallpaper (API 35), que é onde o vidro e o blur localizado aparecem.

## Correção de interface sobre 1cc7e63
- 838b4c5: cards Glass e Miuix com blur local de 8 dp sobre wallpaper, camada tonal para contraste e fallback sólido. O wallpaper mantém a regulagem global em Wallpaper.kt. Botões e switches comuns usam componentes sólidos. Títulos ficam fora dos cards.
- A barra Glass mantém lente, gestos e animações do catálogo Backdrop 1.0.6 (896a94a). A barra Miuix usa FloatingNavigationBar sem backdrop extra. Material usa NavigationBar e NavigationBarItem oficiais em uma superfície flutuante; a toolbar Expressive foi avaliada, mas o componente de navegação mantém o indicador selecionado e os rótulos das cinco abas.
- MainActivity mede a altura da barra e dos insets para definir a folga de rolagem em todas as abas. A separação entre conteúdo e controles segue o exemplo do Kotlin, com APIs Android.
- b0c872b amplia Theme UI para visitar as cinco abas em cada tema. Build Debug 51448563624 e Theme UI 51448562103 em andamento. Rollback do refinamento atual: reverta b0c872b e 838b4c5, nessa ordem.

### Resultado em 0bf3c51
- O primeiro Theme UI encontrou a barra Miuix deslocada. 0bf3c51 eliminou a margem de sistema duplicada que o componente já incorpora.
- Debug 51449508215 passou. Theme UI 51449514394 passou em API 29, 30, 31 e 35. Validou as cinco abas em cada estilo, modos do sistema/claro/escuro, oito switches, persistência, idiomas e rotação de Ajustes. API 35 validou wallpaper personalizado, desfoque, escurecimento, reset e remoção.
- Capturas revisadas na API 35 para Glass, Miuix, Material e wallpaper. Os quatro buffers de crash estavam vazios. Pendentes: validação em Mali, medição de fluidez, análise dedicada de ANR/renderização, recortes e fontes grandes, rotação de todas as abas e wallpaper do sistema em hardware físico.
- Rollback da interface nesta rodada: git revert 0bf3c51 b0c872b 838b4c5.

### APK direto e navegação por ícones
- 679fcdb publica app-debug.apk e app-release.apk com upload-artifact v7 e archive: false. Theme UI e publicação de Release usam download-artifact v8.
- 3c04c23 remove os rótulos visuais das cinco abas em todos os estilos, preservando as descrições localizadas. f40f278 adapta a automação aos limites reportados por UIAutomator.
- Debug 51456163176 publicado como APK direto. Theme UI 51457025139 passou nas APIs 29, 30 e 31. Ver o mesmo run para o resultado da API 35. Release assinado não foi executado nesta rodada.
- API 35 passou com o mesmo APK na execução 51456163747. A execução 51457025139 falhou nessa API ao procurar a fonte de 13sp após a reabertura, com a Home ainda visível. Reexecução isolada iniciada. As APIs 29, 30 e 31 passaram na matriz ajustada.

### Seletores de aparência inferiores
- d7922c0 troca os diálogos de estilo e modo de cor por WindowBottomSheet no Miuix e ModalBottomSheet nos demais estilos. 9ff198e mantém as opções Miuix acima da navegação do Android.
- Debug 51461485860 compilado. Theme UI 51461491781 passou nas APIs 29, 30, 31 e 35.
- A captura do InstallerX Revived foi usada para conferir a referência da barra translúcida. A integração de GlassNavigationBar dos exemplos mais novos do Miuix fica separada deste ajuste. O app mantém Miuix 0.8.7.

### Ajuste pela gravação
- 3822f77 usa o painel flutuante WindowBottomSheet nos três estilos e restaura o blur da navegação Miuix quando os efeitos estão ligados e a API suporta. Miuix 0.8.7 e Kyant Backdrop mantidos.
- Debug 51463729091 compilado. Theme UI 51463736657 passou nas APIs 29, 30 e 31. Na API 35, a navegação pelos três estilos passou. A automação parou ao procurar 13sp depois de reabrir Ajustes. As capturas mostram um ANR do Quickstep durante o teste. Buffer de crash vazio. Reexecução isolada iniciada.

### Controles Liquid Glass restaurados
- dd51ded restaura LiquidButton e adiciona polegar óptico aos sliders de wallpaper no tema Glass, respeitando o toggle de efeitos e o fallback pré-API 31. A lógica de interação e acessibilidade dos sliders continua no componente Material.
- Build Debug 51466374744 e Theme UI 51466381080 passaram, incluindo movimentação e persistência dos sliders na API 35. Pendente inspeção da refração em hardware físico.

### LiquidSlider oficial
- A revisão e28a7d6 integra o componente do catálogo Kyant 1.0.6 (896a94a) em glass/LiquidSlider.kt. A licença Apache 2.0 e os créditos estão em assets/licenses/AndroidLiquidGlass.txt.
- O AppSlider mantém Miuix e Material 3, incluindo o fallback pré-API 31. A adaptação usa o tema do app, semântica de progresso, atualização ao arrastar e gravação no fim da interação. A captura do gesto usa a trilha fixa e considera a posição final do dedo para evitar o arraste interrompido observado no emulador.
- Debug 51596672550 e Theme UI 51596677576 passaram nas APIs 29, 30, 31 e 35. Na API 35 o teste verificou arraste do escurecimento, toque no desfoque, persistência, reset e remoção. Pendente conferência em hardware físico e TalkBack.

### Dispositivo e detalhes por slot
- dd78943 agrupa os dados do aparelho na Inicial e mostra os slots A/B identificados. O sufixo é consultado via getprop sem root. A atualização manual verifica apenas a existência dos dispositivos de bloco. Theme UI 51599783614 passou nas quatro APIs nessa revisão.
- fbc40bc adiciona Visualizar, estado de boot via bootctl e atalhos para Flash, Backup e lista de restauração. O kernel exibido é o em execução. O slot visualizado não altera os destinos das operações. Debug 51600969486 compilou. Pendentes testes em aparelho A/B e verificação dos atalhos. Sem leitura de imagens de partição, SHA-1 ou montagem de vendor_dlkm.

### Informações de boot nos slots
- 8da6f04 compacta a Inicial e os detalhes. A atualização manual lê os cabeçalhos e a assinatura do primeiro conteúdo de boot e init_boot. O SHA-1 identifica a partição boot atual e pode diferir do hash original recuperado pelo Magisk. O card mostra 8 caracteres e os detalhes mostram o valor completo. Nenhuma escrita em partições.
- Debug 51602704416, aapt2 e BootImageInfoTest.kt com cabeçalhos sintéticos passaram. Pendente conferir a leitura via root e o layout no aparelho A/B.

## XFLasher 2.0
- Base oficial sennamyb/XFLasher 4b79f21. O commit 1d7c07a integrou o controlador, motor, Inicial oficial, ferramentas e terminal. A navegação agora tem seis abas. Ajustes, temas, wallpapers e preferências continuam na implementação da branch. O build Debug 51685649788 passou nessa revisão.
- c370e80 adicionou traduções, confirmações para filas, scripts e restauração bruta e verificação do binário nativo. O build 51686199039 falhou nas descrições das ferramentas. 914b5d1 corrigiu os tipos, reutilizou os switches e o seletor de idioma, traduziu as confirmações de imagem e ZIP e ampliou o teste de interface.
- Verificações locais aprovadas em 914b5d1. Recursos aapt2, sintaxe do teste Python, cabeçalhos sintéticos de boot e compatibilidade com partições. O teste JVM bloqueia acesso ao shell. SHA-256 do binário confere com NativeBinary.kt.
- Debug 914b5d1 compilado no Termux com SDK 36, Build Tools 36 e aapt2 local. APK íntegro, assinatura v2 verificada e SHA-256 do binário embarcado confirmado. Última revisão compilada 914b5d1.
- Pendentes a matriz de emuladores, inspeção visual em hardware e revisão dos textos secundários e do terminal que ainda usam inglês como fallback em pt-BR. Sem operações reais em partições.
- Para reverter a integração inteira, em uma árvore limpa na branch de desenvolvimento, execute `git revert --no-commit 9b55a07..HEAD` e revise antes de criar o commit. Se houver mudanças posteriores, limite o intervalo ao último commit desta integração.

## Refinamento da interface 2.0
- 8db61a4 adicionou ícones vetoriais na aba Sobre, retirou a faixa de Configurações e limitou a opacidade global do wallpaper para contraste. O controle de fonte usa AppSlider de 10 a 24 sp, com prévia, passos de 1 sp e a mesma chave terminal_font_size.
- 2da807f centralizou os seletores em SelectionSheet.kt. O backdrop captura o app e a barra enquanto o menu está aberto. Liquid Glass usa a mesma janela, com lente na API 33 ou superior. Miuix usa WindowBottomSheet e Material 3 usa ModalBottomSheet. O blur depende de aceleração gráfica e API 31 ou superior. A origem da imagem é salva após importação bem-sucedida.
- Debug 2da807f compilado no Termux, assinatura v2 verificada, 174 chaves v2 em cada idioma, sintaxe de theme_ui.py e git diff --check aprovados. O teste cobre os menus, a fonte e o wallpaper. Pendente execução em emulador ou aparelho, incluindo captura entre janelas, fluidez, rotação, persistência, screenshots e logcat. ADB sem dispositivos. Nenhuma operação de flash executada.

## Estilo da barra de navegação
- 32764c1 manteve as seis abas e adicionou Estilo da barra de navegação abaixo do tema. As preferências nav_miuix e nav_material são independentes. Liquid Glass fica fixo no tema Glass e opcional nos outros. O seletor usa o menu inferior do tema com miniaturas. O blur da barra é independente do backdrop dos cards.
- Referência InstallerX Revived, MiuixGlassNavigationBar.kt, Miuix 0.9.5-rc06. O módulo GlassNavigationBar requer Kotlin 2.5 e Compose 1.13. A variante HyperOS 4 usa FloatingNavigationBar 0.8.7 com ícones e texto, contorno e indicador animado local. HyperOS 3 usa ícones. Material You usa NavigationBar e Expressive usa ShortNavigationBar do Material 3 1.4.0. Dependências mantidas.
- Debug 32764c1 compilado no Termux. Assinatura v2, aapt2, recursos nos três idiomas e sintaxe de theme_ui.py verificados. Teste JVM com preferências simuladas passou nas sete combinações, três modos, troca de tema e recuperação de preferências antigas e inválidas.
- O teste de emulador inclui capturas por estilo, rotação, wallpaper, persistência e logs. ADB sem dispositivos. Pendentes execução real, screenshots, desempenho e análise de logcat. Nenhuma operação de flash ou escrita em partições.

## Atualização do Kotlin e Compose
- Kotlin e compilador Compose 2.5.0, Compose BOM 2026.12.00, AGP 9.4.1 com Kotlin integrado e Gradle 9.6.0. O Compose UI 1.13.1 exige SDK 37.1. Atualizados compileSdk e a instalação no build.yml. Java 17, minSdk 29, targetSdk 34, Miuix 0.8.7 e Backdrop 1.0.6 mantidos.
- Debug compilado no Termux com aapt2 local. Assinatura v2 verificada. APK contém UI, Foundation e Runtime 1.13.1 e Material 3 1.5.0. Avisos de APIs obsoletas em Slider, Checkbox, ModalBottomSheet e cores das barras do sistema. Pendente teste em dispositivo e validação no GitHub Actions.
