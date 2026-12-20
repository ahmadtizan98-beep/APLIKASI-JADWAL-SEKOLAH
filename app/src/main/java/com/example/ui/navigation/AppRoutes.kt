package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.ui.graphics.vector.ImageVector

enum class MenuGroup(val title: String) {
    UTAMA("UTAMA"),
    MASTER("DATA MASTER"),
    JADWAL("PENYUSUNAN JADWAL"),
    LAPORAN("VALIDASI & LAPORAN"),
    SISTEM("ADMINISTRASI SISTEM")
}

enum class AppDestination(
    val route: String,
    val title: String,
    val shortTitle: String,
    val icon: ImageVector,
    val group: MenuGroup
) {
    DASHBOARD("dashboard", "Dashboard", "Dashboard", Icons.Outlined.Dashboard, MenuGroup.UTAMA),
    TEACHERS("teachers", "Data Guru", "Guru", Icons.Outlined.Person, MenuGroup.MASTER),
    CLASSES("classes", "Data Kelas", "Kelas", Icons.Outlined.Class, MenuGroup.MASTER),
    SUBJECTS("subjects", "Mata Pelajaran", "Mapel", Icons.Outlined.MenuBook, MenuGroup.MASTER),
    ROOMS("rooms", "Data Ruangan", "Ruangan", Icons.Outlined.MeetingRoom, MenuGroup.MASTER),
    ALLOCATIONS("allocations", "Alokasi Jam Mengajar", "Alokasi", Icons.Outlined.TableChart, MenuGroup.MASTER),
    TIME_SETTINGS("time_settings", "Pengaturan Jam KBM", "Jam KBM", Icons.Outlined.Schedule, MenuGroup.MASTER),
    EXCEL_IMPORT("excel_import", "Import Excel", "Import", Icons.Outlined.UploadFile, MenuGroup.JADWAL),
    GENERATOR("generator", "Generator Jadwal Otomatis", "Generator", Icons.Outlined.AutoAwesome, MenuGroup.JADWAL),
    CALENDAR("calendar", "Kalender Jadwal", "Kalender", Icons.Outlined.CalendarMonth, MenuGroup.JADWAL),
    SCHEDULE_SMP("schedule_smp", "Jadwal SMP", "SMP", Icons.Outlined.School, MenuGroup.JADWAL),
    SCHEDULE_SMA("schedule_sma", "Jadwal SMA", "SMA", Icons.Outlined.School, MenuGroup.JADWAL),
    TEACHER_SCHEDULE("teacher_schedule", "Jadwal Guru", "Per Guru", Icons.Outlined.Badge, MenuGroup.JADWAL),
    ROOM_SCHEDULE("room_schedule", "Jadwal Ruangan", "Per Ruang", Icons.Outlined.MeetingRoom, MenuGroup.JADWAL),
    CONFLICTS("conflicts", "Validasi Konflik", "Konflik", Icons.Outlined.WarningAmber, MenuGroup.LAPORAN),
    EXPORT("export", "Cetak & Export", "Export", Icons.Outlined.Print, MenuGroup.LAPORAN),
    HISTORY("history", "Riwayat Perubahan", "Riwayat", Icons.Outlined.History, MenuGroup.LAPORAN),
    SETTINGS("settings", "Pengaturan Sistem", "Pengaturan", Icons.Outlined.Settings, MenuGroup.SISTEM),
    USERS("users", "Manajemen Pengguna", "Pengguna", Icons.Outlined.ManageAccounts, MenuGroup.SISTEM)
}

val PrimaryBottomDestinations = listOf(
    AppDestination.DASHBOARD,
    AppDestination.CALENDAR,
    AppDestination.GENERATOR,
    AppDestination.TEACHERS
)
