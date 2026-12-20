package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SchoolDashboardMetrics
import com.example.data.Semester
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.ui.components.EmptyDataState
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SectionHeader
import com.example.ui.navigation.AppDestination
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.UnitSmaColor
import com.example.ui.theme.UnitSmpColor
import com.example.ui.theme.WarningAmber

@Composable
fun DashboardScreen(
    workspace: Workspace,
    metrics: SchoolDashboardMetrics,
    role: UserRole,
    onNavigate: (AppDestination) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Hero Header Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = DeepNavy)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_school_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to DeepNavy.copy(alpha = 0.96f),
                                    0.55f to DeepNavy.copy(alpha = 0.85f),
                                    1.0f to RoyalBlue.copy(alpha = 0.45f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                color = ChampagneGold,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "T.A. ${workspace.academicYear}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = Semester.fromRaw(workspace.activeSemester).label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Al-Hidayah Mancak",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Text(
                                text = "SMP IT & SMA Terpadu • Peran: ${role.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E0F5),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(AppDestination.EXCEL_IMPORT) },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = DeepNavy),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("dashboard_import_excel_btn")
                            ) {
                                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import Excel", style = MaterialTheme.typography.labelLarge)
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clickable { onNavigate(AppDestination.GENERATOR) }
                                    .testTag("dashboard_generate_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                                    Text("Generate Otomatis", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // First-launch Excel Import Callout when empty
        if (metrics.totalTeachers == 0 && metrics.totalSchedules == 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.65f))
                ) {
                    EmptyDataState(
                        title = "Belum Ada Data Guru & Jadwal",
                        message = "Impor file JADWAL KBM SMP-SMA TAHUN AJARAN 2026-2027.xlsx langsung ke aplikasi, atau tambahkan data master guru, kelas, mapel, dan ruangan secara manual.",
                        actionLabel = "Import Excel (.xlsx)",
                        onAction = { onNavigate(AppDestination.EXCEL_IMPORT) },
                        secondaryLabel = "Tambah Guru",
                        onSecondary = { onNavigate(AppDestination.TEACHERS) }
                    )
                }
            }
        }

        // KPI Grid
        item {
            SectionHeader(
                title = "Ringkasan Statistik",
                subtitle = "Kondisi terkini data master & jadwal gabungan SMP/SMA"
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "Total Guru",
                        value = metrics.totalTeachers.toString(),
                        subtitle = "Tenaga pendidik",
                        icon = Icons.Outlined.Person,
                        accentColor = RoyalBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.TEACHERS) }
                    )
                    KpiStatCard(
                        title = "Total Kelas",
                        value = metrics.totalClasses.toString(),
                        subtitle = "VII–IX & X–XII",
                        icon = Icons.Outlined.Class,
                        accentColor = UnitSmpColor,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.CLASSES) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "Mata Pelajaran",
                        value = metrics.totalSubjects.toString(),
                        subtitle = "Kurikulum 2026/2027",
                        icon = Icons.Outlined.MenuBook,
                        accentColor = ChampagneGold,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.SUBJECTS) }
                    )
                    KpiStatCard(
                        title = "Total Ruangan",
                        value = metrics.totalRooms.toString(),
                        subtitle = "Kelas & Lab",
                        icon = Icons.Outlined.MeetingRoom,
                        accentColor = UnitSmaColor,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.ROOMS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "Jam Mengajar",
                        value = "${metrics.totalScheduledHours} JP",
                        subtitle = "${metrics.totalSchedules} slot terjadwal",
                        icon = Icons.Outlined.Schedule,
                        accentColor = SuccessGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.CALENDAR) }
                    )
                    KpiStatCard(
                        title = "Konflik Jadwal",
                        value = metrics.conflictCount.toString(),
                        subtitle = if (metrics.conflictCount == 0) "Bebas bentrok" else "Perlu ditinjau",
                        icon = if (metrics.conflictCount == 0) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                        accentColor = if (metrics.conflictCount == 0) SuccessGreen else DangerRed,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.CONFLICTS) }
                    )
                }
            }
        }

        // Kelengkapan & Distribusi SMP vs SMA Charts (Custom Compose Canvas)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompletionDonutCard(
                    percent = metrics.completionPercent,
                    incompleteCount = metrics.incompleteSchedulesCount,
                    modifier = Modifier.weight(1f)
                )
                UnitSplitCard(
                    smpHours = metrics.smpHours,
                    smaHours = metrics.smaHours,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Distribusi Beban Mengajar Guru
        if (metrics.teacherWorkloads.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "Beban Mengajar Guru",
                            subtitle = "Top guru berdasarkan jam terjadwal / alokasi"
                        )
                        metrics.teacherWorkloads.take(6).forEach { w ->
                            val ratio = (w.scheduledHours.toFloat() / w.maxHours.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val barColor = when {
                                w.scheduledHours > w.maxHours -> DangerRed
                                ratio >= 0.85f -> WarningAmber
                                else -> RoyalBlue
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${w.teacher.code} • ${w.teacher.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${w.scheduledHours}/${w.maxHours} JP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = barColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Statistik Penggunaan Ruangan
        if (metrics.roomUtilizations.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(
                            title = "Penggunaan Ruangan",
                            subtitle = "Okupansi slot mingguan per ruangan"
                        )
                        metrics.roomUtilizations.take(5).forEach { u ->
                            val pct = (u.usedPeriods.toFloat() / u.totalAvailablePeriods.coerceAtLeast(1)).coerceIn(0f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(u.room.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${u.usedPeriods}/${u.totalAvailablePeriods} slot (${(pct * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall, color = UnitSmpColor)
                                }
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                                    color = UnitSmpColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Akses Cepat
        item {
            SectionHeader(title = "Akses Cepat", subtitle = "Modul utama penyusunan jadwal")
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionTile("Kalender", Icons.Outlined.CalendarMonth, RoyalBlue, Modifier.weight(1f)) {
                    onNavigate(AppDestination.CALENDAR)
                }
                QuickActionTile("Alokasi JP", Icons.Outlined.Schedule, UnitSmpColor, Modifier.weight(1f)) {
                    onNavigate(AppDestination.ALLOCATIONS)
                }
                QuickActionTile("Export PDF", Icons.Outlined.Print, ChampagneGold, Modifier.weight(1f)) {
                    onNavigate(AppDestination.EXPORT)
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun CompletionDonutCard(percent: Int, incompleteCount: Int, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Kelengkapan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                val activeColor = if (percent >= 90) SuccessGreen else ChampagneGold
                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 18f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 360f * (percent / 100f),
                        useCenter = false,
                        style = Stroke(width = 18f, cap = StrokeCap.Round)
                    )
                }
                Text("$percent%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = if (incompleteCount == 0) "Semua alokasi lengkap" else "$incompleteCount alokasi kurang",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UnitSplitCard(smpHours: Int, smaHours: Int, modifier: Modifier = Modifier) {
    val total = (smpHours + smaHours).coerceAtLeast(1)
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("SMP vs SMA", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val smpW = size.width * (smpHours.toFloat() / total)
                    if (smpHours > 0) drawRect(color = UnitSmpColor, size = size.copy(width = smpW))
                    if (smaHours > 0) drawRect(color = UnitSmaColor, topLeft = androidx.compose.ui.geometry.Offset(smpW, 0f), size = size.copy(width = size.width - smpW))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("SMP IT", style = MaterialTheme.typography.labelSmall, color = UnitSmpColor, fontWeight = FontWeight.Bold)
                    Text("$smpHours JP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("SMA Terpadu", style = MaterialTheme.typography.labelSmall, color = UnitSmaColor, fontWeight = FontWeight.Bold)
                    Text("$smaHours JP", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = "Gabungan: ${smpHours + smaHours} JP/mgg",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
    }
}
