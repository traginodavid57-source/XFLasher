# Progresso (branch feature/miuix-theme)

Objetivo: redesign, temas (Liquid Glass / Miuix / Material 3), claro/escuro/auto, wallpapers. Não alterar lógica de flash/backup; sem merge na main.

Feito: aba Ajustes em Compose (índice 4), substitui o diálogo; 8 switches com as mesmas chaves; aba restaurada após recreate().
NÃO compilado nem testado.

Feito também: seletor Liquid Glass / Material 3; wallpaper personalizado (cópia privada, escurecimento, desfoque API 31+). NÃO compilado.

Próximo: compilar/testar; Miuix; claro/escuro/auto (exige tirar cores fixas do XML); wallpapers do sistema; migrar telas.

Arquivos: SettingsScreen.kt, MainActivity.kt, GlassBottomNavigation.kt, GlassToggle.kt, Wallpaper.kt.
Último commit estável em build: 3632a50 (main).
