# Progresso (branch feature/miuix-theme)

Objetivo: redesign, temas (Liquid Glass / Miuix / Material 3), claro/escuro/auto, wallpapers. Não alterar lógica de flash/backup; sem merge na main.

Feito: aba Ajustes em Compose (índice 4), substitui o diálogo; 8 switches com as mesmas chaves; aba restaurada após recreate().
NÃO compilado nem testado.

Próximo: 1) compilar e testar; 2) ThemeManager (estilo + modo); 3) Material 3; 4) Miuix (verificar compatibilidade de versões); 5) wallpapers (categoria Wallpaper); 6) migrar Home/Flash/Backup/About/Terminal.

Arquivos: SettingsScreen.kt, MainActivity.kt, GlassBottomNavigation.kt, GlassToggle.kt.
Último commit estável em build: 3632a50 (main).
