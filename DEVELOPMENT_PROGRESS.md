# XFLasher · feature/miuix-theme

Objetivo: cinco abas Compose, três estilos, três idiomas e fundos configuráveis. Sem alterar comandos, validação de partições ou confirmações de risco.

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
