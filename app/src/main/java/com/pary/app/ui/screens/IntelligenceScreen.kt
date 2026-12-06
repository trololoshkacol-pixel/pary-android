package com.pary.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pary.app.data.Store
import com.pary.app.intelligence.ParyIntelligence
import com.pary.app.intelligence.StoreIntelligenceRepository
import com.pary.app.ui.EmptyState
import com.pary.app.ui.LocalExtra
import com.pary.app.ui.ParyCard
import com.pary.app.ui.SectionHeader
import com.pary.app.ui.rememberNow
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun IntelligenceScreen(modifier: Modifier = Modifier) {
    val now = rememberNow(60)
    val report = remember(now, Store.tasks, Store.grades, Store.exams) {
        ParyIntelligence(StoreIntelligenceRepository()).analyze(now)
    }
    val openTasks = Store.tasks.count { !it.done }
    val formatter = remember { DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale("ru")) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ParyCard {
                Text(
                    "PARY INTELLIGENCE",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text("Твой учебный навигатор", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Локальный анализ задач, оценок и экзаменов. Личные заметки и учётные данные не передаются в модель или сеть.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "$openTasks активных задач · ${Store.grades.size} оценок · ${Store.exams.count {
                        !it.passed && !it.at.isBefore(now)
                    }} предстоящих экзаменов",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        item { SectionHeader("Рекомендации", "${report.insights.size}") }
        if (report.insights.isEmpty()) {
            item {
                ParyCard {
                    Text("Сейчас всё спокойно", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Когда появятся близкие дедлайны, экзамены или предметы с низкой средней оценкой, рекомендации отобразятся здесь.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(report.insights) { insight ->
                ParyCard {
                    Text(
                        insight.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(insight.description, style = MaterialTheme.typography.bodyMedium)
                    insight.subject?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item { SectionHeader("Что сделать сначала", "${report.plannedTasks.size}") }
        if (report.plannedTasks.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.CheckCircle,
                    title = "Нет открытых задач",
                    subtitle = "Добавленные задачи появятся в персональном плане."
                )
            }
        } else {
            items(report.plannedTasks) { planned ->
                ParyCard {
                    Text(
                        planned.task.title.ifBlank { "Задача без названия" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val meta = buildList {
                        if (planned.task.subject.isNotBlank()) add(planned.task.subject)
                        add(planned.task.due?.format(formatter) ?: "Без срока")
                    }.joinToString(" · ")
                    Spacer(Modifier.height(3.dp))
                    Text(
                        meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        planned.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalExtra.current.warning
                    )
                }
            }
        }
    }
}
