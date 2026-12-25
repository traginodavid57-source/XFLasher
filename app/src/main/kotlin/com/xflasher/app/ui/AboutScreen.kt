package com.xflasher.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xflasher.app.AppController
import com.xflasher.app.Lang
import com.xflasher.app.R
import com.xflasher.app.core.UpdateChecker

@Composable
fun AboutScreen(controller: AppController) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = Lang.string(R.string.v2_about_xflasher),
                subtitle = Lang.string(R.string.v2_version_2_0_build_20)
            )
        }

        item {
            Panel {
                SectionLabel(Lang.string(R.string.v2_what_xflasher_does))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = Lang.t("XFLasher is a root-based flashing utility for raw partition images, AnyKernel3 packages, recovery-compatible backups, and offline boot/AVB/root patching.", "XFLasher adalah utilitas flashing berbasis root untuk image partisi mentah, paket AnyKernel3, backup kompatibel recovery, serta patch boot/AVB/root offline.", "O XFlasher é uma ferramenta de gravação via root para imagens brutas de partições, pacotes AnyKernel3, backups compatíveis com recovery e patches offline de boot, AVB e root."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Panel {
                SectionLabel(Lang.t("Engine capabilities", "Kemampuan engine", "Recursos do mecanismo"))
                Spacer(Modifier.height(6.dp))
                KeyValueRow(
                    Lang.t("Image writing", "Menulis image", "Gravação de imagens"),
                    Lang.t("Image, AnyKernel ZIP, queue, profiles, simulation without writing", "Image, ZIP AnyKernel, antrean, profil, simulasi tanpa menulis", "Imagem, ZIP AnyKernel, fila, perfis e simulação sem gravação")
                )
                KeyValueRow(
                    Lang.t("Image handling", "Penanganan image", "Manipulação de imagens"),
                    Lang.t("Sparse expansion, gzip/lz4/zstd/xz/bzip2 decompression", "Uraian sparse, dekompresi gzip/lz4/zstd/xz/bzip2", "Expansão de imagens sparse e descompactação gzip/lz4/zstd/xz/bzip2")
                )
                KeyValueRow(
                    Lang.t("Boot & AVB", "Boot & AVB", "Boot e AVB"),
                    Lang.t("Fstab patch, KernelSU injection, vbmeta patch, AVB strip", "Patch fstab, sisipkan KernelSU, patch vbmeta, hapus AVB", "Patch de fstab, injeção de KernelSU, patch de vbmeta e remoção de AVB")
                )
                KeyValueRow(
                    Lang.string(R.string.v2_dynamic_partitions),
                    Lang.t("lpdump, metadata backup, live resize, repack plan", "lpdump, backup metadata, ubah ukuran langsung, rencana pembuatan ulang", "lpdump, backup de metadados, redimensionamento em execução e plano de reconstrução")
                )
                KeyValueRow(
                    Lang.string(R.string.v2_safety),
                    Lang.t("Header sanity check, verification, boot watchdog", "Cek header, verifikasi, watchdog boot", "Verificação de cabeçalho, validação e watchdog de boot")
                )
                KeyValueRow(
                    Lang.string(R.string.v2_diagnostics),
                    Lang.t("History, log files, SHA verification, tool availability check", "Riwayat, file log, verifikasi SHA, cek ketersediaan tool", "Histórico, arquivos de log, verificação SHA e disponibilidade de ferramentas")
                )
            }
        }

        item {
            Panel {
                SectionLabel(Lang.string(R.string.v2_updates))
                Spacer(Modifier.height(6.dp))
                if (controller.updateLoading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = Lang.t("Checking GitHub releases...", "Memeriksa rilis di GitHub...", "Verificando releases no GitHub..."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (controller.updateChecked && !controller.updateLoading) {
                    val release = controller.updateRelease
                    if (release == null) {
                        Notice(
                            text = Lang.t("Could not reach the update server.", "Tidak dapat menghubungi server pembaruan.", "Não foi possível acessar o servidor de atualizações."),
                            color = StatusWarn
                        )
                    } else {
                        val newer = UpdateChecker.isNewer("2.0", release.tag)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusChip(
                                text = if (newer) {
                                    Lang.t("Update available", "Pembaruan tersedia", "Atualização disponível")
                                } else {
                                    Lang.t("Up to date", "Sudah terbaru", "Atualizado")
                                },
                                color = if (newer) StatusOk else MaterialTheme.colorScheme.primary
                            )
                            StatusChip(
                                text = release.tag.ifBlank { "?" },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        KeyValueRow(Lang.t("Release", "Rilis", "Release"), release.name.ifBlank { release.tag })
                        KeyValueRow(Lang.t("Published", "Dipublikasikan", "Publicado"), release.publishedAt.take(10))
                        if (release.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            MonoBlock(text = release.body.take(1500), maxHeight = 180)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SecondaryAction(
                                text = Lang.t("Open release", "Buka rilis", "Abrir release"),
                                onClick = { controller.openUrl(release.htmlUrl) },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryAction(
                                text = Lang.t("Open APK", "Buka APK", "Abrir APK"),
                                onClick = { release.apkUrl?.let { controller.openUrl(it) } },
                                enabled = release.apkUrl != null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrimaryAction(
                    text = Lang.string(R.string.v2_check_for_updates),
                    onClick = { controller.checkUpdates() },
                    enabled = !controller.updateLoading,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Panel {
                SectionLabel(Lang.string(R.string.v2_links))
                Spacer(Modifier.height(8.dp))
                NavRow(
                    title = "GitHub",
                    icon = GitHubIcon,
                    subtitle = "github.com/sennamyb/XFLasher",
                    onClick = { controller.openUrl("https://github.com/sennamyb/XFLasher") }
                )
                Spacer(Modifier.height(8.dp))
                NavRow(
                    title = "Telegram",
                    icon = TelegramIcon,
                    subtitle = "t.me/sennamyb",
                    onClick = { controller.openUrl("https://t.me/sennamyb") }
                )
                Spacer(Modifier.height(8.dp))
                NavRow(
                    title = Lang.string(R.string.v2_author),
                    icon = Icons.Filled.Person,
                    subtitle = "@sennamyb",
                    onClick = { controller.openUrl("https://t.me/sennamyb") }
                )
            }
        }

        item {
            Panel {
                KeyValueRow(Lang.string(R.string.v2_application), "XFLasher")
                KeyValueRow(Lang.t("Version", "Versi", "Versão"), "2.0 (20)", mono = true)
                KeyValueRow(Lang.t("Package", "Paket", "Pacote"), "com.xflasher.app", mono = true)
            }
        }
    }
}
