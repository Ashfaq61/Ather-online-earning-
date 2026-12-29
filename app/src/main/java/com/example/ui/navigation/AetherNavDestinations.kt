package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.ui.graphics.vector.ImageVector

enum class AetherDestination(
    val route: String,
    val title: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    CEO_COMMAND_CENTER("ceo_command_center", "CEO Command Center", "CEO", Icons.Filled.Hub),
    MONEY_MATRIX("money_matrix", "Money Matrix Empire", "Money Matrix", Icons.Filled.AttachMoney),
    AI_CHAT("ai_chat", "AI Chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    AI_WORKFORCE("ai_workforce", "AI Workforce", "Agents", Icons.Filled.Groups),
    EARNING_PLATFORMS("earning_platforms", "Earning Platforms", "Platforms", Icons.Filled.TravelExplore),
    AUTONOMOUS_TASKS("autonomous_tasks", "Autonomous Tasks", "Tasks", Icons.Filled.Checklist),
    BROWSER_AUTOMATION("browser_automation", "Browser Automation", "Browser", Icons.Filled.Public),
    ANDROID_AUTOMATION("android_automation", "Android Automation", "Android", Icons.Filled.Android),
    AI_TOOL_FACTORY("ai_tool_factory", "AI Tool Factory", "Factory", Icons.Filled.PrecisionManufacturing),
    DIGITAL_PRODUCTS("digital_products", "Digital Products", "Products", Icons.Filled.Inventory2),
    CLIENTS_AND_SALES("clients_and_sales", "Freelance Hub", "Freelance", Icons.Filled.Handshake),
    FINANCE_AND_EARNINGS("finance_and_earnings", "Finance & Earnings", "Finance", Icons.Filled.AccountBalanceWallet),
    COMPANY_MEMORY("company_memory", "Company Memory", "Memory", Icons.Filled.Memory),
    ANALYTICS("analytics", "Analytics", "Analytics", Icons.AutoMirrored.Filled.ShowChart),
    SECURITY_CENTER("security_center", "Security Center", "Security", Icons.Filled.Security),
    TIKTOK_ASSISTANT("tiktok_assistant", "TikTok LIVE Assistant", "TikTok LIVE", Icons.Filled.LiveTv),
    SETTINGS("settings", "Settings & API Hub", "Settings", Icons.Filled.Settings)
}
