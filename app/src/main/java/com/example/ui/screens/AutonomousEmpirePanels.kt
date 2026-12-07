package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.moneymatrix.data.AutonomousEmpireStateEntity
import com.example.moneymatrix.data.SkillRegistryEntity
import com.example.moneymatrix.data.UpgradeReleaseEntity
import com.example.moneymatrix.engine.AutonomousEmpireEngine
import kotlinx.coroutines.runBlocking

/**
 * AUTONOMOUS EMPIRE CONTROL & COMMAND CENTER UI (Module 14):
 * Displays CEO status, autonomy levels (1-4), active earning operations, skill registry,
 * system health, upgrade releases, spend limits, and emergency kill-switch controls.
 */
@Composable
fun AutonomousEmpireControlPanel(
    autonomousEngine: AutonomousEmpireEngine,
    modifier: Modifier = Modifier
) {
    var state by remember { mutableStateOf(AutonomousEmpireStateEntity()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        state = autonomousEngine.getOrCreateAutonomousState()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.emergencyStopEngaged) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("autonomous_command_center_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (state.emergencyStopEngaged) Icons.Default.Warning else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (state.emergencyStopEngaged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "AUTONOMOUS EMPIRE COMMAND CENTER",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Badge(
                            containerColor = if (state.emergencyStopEngaged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = if (state.emergencyStopEngaged) "EMERGENCY STOP" else "LEVEL ${state.autonomyLevel} AUTONOMY",
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Status: ${state.lastHealthCheckStatus} • Version ${state.activeSoftwareVersion}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Monthly Spend: \$${String.format("%.2f", state.currentMonthSpendUsd)} / \$${String.format("%.2f", state.monthlySpendLimitUsd)}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    if (statusMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = statusMessage!!,
                                modifier = Modifier.padding(8.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    Text("Autonomy Levels (1: Assisted, 2: Supervised, 3: Controlled, 4: Continuous)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (lvl in 1..4) {
                            Button(
                                onClick = {
                                    runBlocking {
                                        state = autonomousEngine.setAutonomyLevel(lvl)
                                        statusMessage = "Autonomy set to Level $lvl"
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.autonomyLevel == lvl) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (state.autonomyLevel == lvl) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.weight(1f).testTag("autonomy_level_$lvl")
                            ) {
                                Text("L$lvl")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                runBlocking {
                                    val engaged = !state.emergencyStopEngaged
                                    state = autonomousEngine.toggleEmergencyStop(engaged)
                                    statusMessage = if (engaged) "Emergency Stop Engaged!" else "Emergency Stop Cleared."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.emergencyStopEngaged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.weight(1f).testTag("emergency_stop_button")
                        ) {
                            Text(if (state.emergencyStopEngaged) "CLEAR STOP" else "EMERGENCY STOP")
                        }

                        Button(
                            onClick = {
                                runBlocking {
                                    statusMessage = "Executing Autonomous CEO Cycle..."
                                    val res = autonomousEngine.executeAutonomousCeoCycle()
                                    statusMessage = res
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("run_ceo_cycle_button")
                        ) {
                            Text("RUN CEO CYCLE")
                        }
                    }
                }
            }
        }
    }
}
