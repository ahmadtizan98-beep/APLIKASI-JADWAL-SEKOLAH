package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Workspace
import com.example.engine.ExcelImportPreview
import com.example.engine.ExportEngine
import com.example.ui.components.EmptyDataState
import com.example.ui.components.SectionHeader
import com.example.ui.components.UnitBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSoft

@Composable
fun ExcelImportScreen(
    workspace: Workspace,
    preview: ExcelImportPreview?,
    isBusy: Boolean,
    canEdit: Boolean,
    onPickExcel: (Uri, String) -> Unit,
    onResolveUnmapped: (String, String) -> Unit,
    onCommitImport: () -> Unit,
    onClearPreview: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var displayName = "jadwal_kbm.xlsx"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) {
                    displayName = c.getString(idx) ?: displayName
                }
            }
            onPickExcel(uri, displayName)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepNavy)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Import Excel Multi-Sheet (.xlsx)", style = MaterialTheme.typography.titleLarge, color = androidx.compose.ui.graphics.Color.White)
                    Text(
                        text = "Unggah JADWAL KBM SMP-SMA TAHUN AJARAN 2026-2027.xlsx. Sistem membaca sheet SMA ALHIDAYAH dan SMP ALHIDAYAH, mendeteksi merged cells, kode guru (KD), jam istirahat/salat, serta menampilkan pratinjau sebelum disimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = androidx.compose.ui.graphics.Color(0xFFD6E0F5)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                launcher.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/octet-stream"))
                            },
                            enabled = canEdit && !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = DeepNavy),
                            modifier = Modifier.testTag("excel_pick_file_button")
                        ) {
                            Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih File .xlsx")
                        }
                        OutlinedButton(
                            onClick = {
                                ExportEngine.generateExcelWorkbook(
                                    context, workspace, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), templateOnly = true
                                ).onSuccess { f ->
                                    ExportEngine.shareFile(context, f, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Bagikan Template Excel")
                                }.onFailure {
                                    onNotify("Gagal membuat template: ${it.localizedMessage}")
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Template", color = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }
            }
        }

        if (preview == null) {
            item {
                EmptyDataState(
                    title = "Siap Membaca Workbook Sekolah",
                    message = "Pilih file .xlsx dari perangkat Anda. Seluruh data yang belum dapat dipetakan akan dimasukkan ke daftar konfirmasi admin — tidak ada data yang dihapus otomatis."
                )
            }
        } else {
            item {
                SectionHeader(
                    title = "Pratinjau: ${preview.fileName}",
                    subtitle = "${preview.sheets.size} sheet • ${preview.teachers.size} guru • ${preview.classes.size} kelas • ${preview.subjects.size} mapel • ${preview.schedules.size} entri jadwal"
                )
            }

            // Sheet cards
            items(preview.sheets) { sheet ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(sheet.name, style = MaterialTheme.typography.titleMedium)
                            UnitBadge(sheet.detectedUnit.name)
                        }
                        Text(
                            text = "${sheet.rowCount} baris × ${sheet.colCount} kolom • ${sheet.mergedRangeCount} merged cells • Kelas: ${sheet.detectedClasses.ifEmpty { listOf("belum terdeteksi") }.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Mini preview grid
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            sheet.previewGrid.take(6).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    row.take(6).forEach { cell ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.width(84.dp)
                                        ) {
                                            Text(
                                                text = cell.ifBlank { "-" }.take(12),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Unmapped data review list (CRITICAL requirement: never drop unknown data!)
            if (preview.unmappedItems.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Perlu Konfirmasi Admin (${preview.unmappedItems.size})",
                        subtitle = "Sel/data yang belum dikenali otomatis tidak dihapus"
                    )
                }
                items(preview.unmappedItems.take(25), key = { it.id }) { item ->
                    Surface(
                        color = WarningAmberSoft,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                Text("${item.sheetName} • ${item.cellRef} (${item.contextDay} / ${item.contextClass})", style = MaterialTheme.typography.labelLarge, color = DeepNavy)
                            }
                            Text("Isi sel: \"${item.rawText}\" — ${item.suggestedAction}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("PENDING" to "Tinjau", "SUBJECT" to "Mapel", "BREAK" to "Jeda", "IGNORE" to "Lewati").forEach { (code, label) ->
                                    FilterChip(
                                        selected = item.resolution == code,
                                        onClick = { onResolveUnmapped(item.id, code) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Confirm & Commit actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onClearPreview, modifier = Modifier.weight(1f)) {
                        Text("Batal")
                    }
                    Button(
                        onClick = onCommitImport,
                        enabled = canEdit && !isBusy && (preview.teachers.isNotEmpty() || preview.schedules.isNotEmpty()),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = androidx.compose.ui.graphics.Color.White),
                        modifier = Modifier.weight(1.6f).testTag("excel_commit_button")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Konfirmasi & Simpan")
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
