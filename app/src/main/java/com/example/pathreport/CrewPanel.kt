package com.example.pathreport

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun CrewSummary(crew: TripCrew?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("운전자: ${crew.driverLabel()}", style = MaterialTheme.typography.bodyMedium)
        Text("동승자: ${crew.companionsLabel()}", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun CrewPanel(data: CareData, busy: Boolean, message: String,
    save: ((CareData) -> CareData, () -> Unit) -> Unit) {
    var choosingDriver by remember { mutableStateOf<Boolean?>(null) }
    val crew = data.crewSnapshot()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("운행 담당자", style = MaterialTheme.typography.titleLarge)
            Text("변경하기 전까지 마지막 선택이 유지됩니다.", style = MaterialTheme.typography.bodySmall)
            listOf(true, false).forEach { driver ->
                TextButton(enabled = !busy, onClick = { choosingDriver = driver }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CareSymbol(if (driver) R.drawable.ic_car else R.drawable.ic_people)
                        Column(Modifier.weight(1f)) {
                            Text(if (driver) "운전자 · 1명" else "동승자 · 여러 명 선택 가능", style = MaterialTheme.typography.bodySmall)
                            Text(if (driver) crew.driver?.name ?: "운전자를 선택해 주세요"
                                else crew.companions.joinToString(" · ") { it.name }.ifEmpty { "동승자를 추가해 주세요" },
                                style = MaterialTheme.typography.titleMedium)
                        }
                        Text("변경")
                    }
                }
            }
        }
    }
    choosingDriver?.let { driver -> key(driver) {
        var ids by remember { mutableStateOf(if (driver) listOfNotNull(data.crewSelection.driverId).toSet() else data.crewSelection.companionIds.toSet()) }
        var deleting by remember { mutableStateOf<StaffMember?>(null) }
        var managing by remember { mutableStateOf(false) }
        var adding by remember { mutableStateOf(false) }
        // Personal input stays in memory; never include it in saved-instance state.
        var name by remember { mutableStateOf("") }
        val duplicate = data.staff.any { it.name.equals(name.trim(), true) }
        val available = data.staff.filter { driver || it.id != data.crewSelection.driverId }
        val validIds = ids.intersect(available.map { it.id }.toSet())
        val selectedNames = available.filter { it.id in validIds }.sortedByKoreanName { it.name }.map { it.name }
        CareEditorSheet(title = if (driver) "운전자 선택" else "동승자 선택", busy = busy,
            dismiss = { choosingDriver = null }, dismissLabel = "닫기", footer = {
                if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (selectedNames.isEmpty()) "선택된 ${if (driver) "운전자" else "동승자"} 없음"
                        else if (driver) "${selectedNames.single()} 선택됨" else "동승자 ${selectedNames.size}명 선택됨",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(enabled = !busy && validIds.isNotEmpty(), onClick = { ids = emptySet() }) { Text("선택 해제") }
                }
                Button(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), onClick = {
                    save({ latest ->
                        val selected = validIds.filter { id -> latest.staff.any { it.id == id } }
                        val next = if (driver) {
                            val id = selected.singleOrNull()
                            latest.crewSelection.copy(driverId = id, companionIds = latest.crewSelection.companionIds.filterNot { it == id })
                        } else latest.crewSelection.copy(companionIds = selected.filterNot { it == latest.crewSelection.driverId })
                        latest.selectCrew(next)
                    }, { choosingDriver = null })
                }) {
                    Text(when {
                        busy -> "저장 중…"
                        selectedNames.isEmpty() -> "${if (driver) "운전자" else "동승자"} 없이 선택 완료"
                        driver -> "${selectedNames.single()}으로 선택 완료"
                        else -> "동승자 ${selectedNames.size}명 선택 완료"
                    })
                }
            }) {
            Text(if (driver) "이번 운행을 담당할 직원을 선택해주세요."
                else "함께 탑승할 직원을 선택해주세요. 여러 명 선택할 수 있어요.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("등록된 직원 ${available.size}명", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(enabled = !busy, onClick = { managing = !managing }) { Text(if (managing) "관리 완료" else "명단 관리") }
            }
            available.sortedByKoreanName { it.name }.forEach { person ->
                val selected = person.id in validIds
                Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)) else null,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).toggleable(selected, enabled = !busy,
                            role = if (driver) Role.RadioButton else Role.Checkbox,
                            onValueChange = { checked -> ids = if (driver) setOf(person.id) else if (checked) ids + person.id else ids - person.id })
                            .heightIn(min = 72.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (driver) RadioButton(selected = selected, onClick = null, enabled = !busy)
                            else Checkbox(checked = selected, onCheckedChange = null, enabled = !busy)
                            Spacer(Modifier.width(12.dp))
                            Text(person.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        }
                        if (managing) IconButton(enabled = !busy, onClick = { deleting = person }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = "${person.name} 직원 삭제",
                                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        } else if (selected) Text("선택됨", Modifier.padding(horizontal = 8.dp),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (available.isEmpty()) Text("선택할 직원이 없습니다. 새 직원을 등록해주세요.", style = MaterialTheme.typography.bodyMedium)
            if (!driver && data.crewSelection.driverId != null) Text("선택한 운전자는 동승자 목록에서 제외됩니다.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                onClick = { adding = !adding; if (!adding) name = "" }) {
                Text(if (adding) "직원 등록 접기" else "+ 새 직원 등록")
            }
            if (adding) CareBlueSection(whiteBackground = true) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("직원 이름") },
                    singleLine = true, enabled = !busy, isError = duplicate, modifier = Modifier.fillMaxWidth())
                if (duplicate) Text("같은 이름이 있습니다. 동명이인은 구분할 수 있는 이름으로 등록해 주세요.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                FilledTonalButton(enabled = !busy && name.isNotBlank() && !duplicate, onClick = {
                    val person = StaffMember(name = name.trim())
                    save({ it.withStaff(person) }, {
                        ids = if (driver) setOf(person.id) else ids + person.id
                        name = ""; adding = false
                    })
                }, modifier = Modifier.fillMaxWidth()) { Text("이름 등록") }
            }
            deleting?.let { person ->
                AlertDialog(onDismissRequest = { if (!busy) deleting = null },
                    title = { Text("직원을 삭제할까요?") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${person.name}님을 운전자·동승자 공용 명단에서 삭제합니다. 현재 선택에서도 해제됩니다. 과거 운행 기록과 엑셀에 표시될 당시 담당자 이름은 유지됩니다.")
                            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    confirmButton = { TextButton(enabled = !busy, onClick = {
                        save({ it.withoutStaff(person.id) }, { ids = ids - person.id; deleting = null })
                    }) { Text("직원 삭제", color = MaterialTheme.colorScheme.error) } },
                    dismissButton = { TextButton(enabled = !busy, onClick = { deleting = null }) { Text("취소") } })
            }
        }
    } }
}
