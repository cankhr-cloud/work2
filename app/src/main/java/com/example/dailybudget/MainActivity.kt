package com.example.dailybudget

import android.app.DatePickerDialog
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class ExpenseEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val amount: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("일일 입력 (이번 달)", "기간별 조회")

    var entries by remember { mutableStateOf(loadEntries(context)) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("일일 금액 합계 관리", fontWeight = FontWeight.Bold) }
                )
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedTab) {
                0 -> DailyInputTab(
                    entries = entries,
                    onAddEntry = { newEntry ->
                        val updated = (entries + newEntry).sortedByDescending { it.date }
                        entries = updated
                        saveEntries(context, updated)
                    },
                    onDeleteEntry = { id ->
                        val updated = entries.filterNot { it.id == id }
                        entries = updated
                        saveEntries(context, updated)
                    }
                )
                1 -> PeriodSummaryTab(entries = entries)
            }
        }
    }
}

@Composable
fun DailyInputTab(
    entries: List<ExpenseEntry>,
    onAddEntry: (ExpenseEntry) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    var selectedDate by remember { mutableStateOf(today) }
    var amountInput by remember { mutableStateOf("") }

    val currentMonthEntries = remember(entries, today) {
        entries.filter {
            val d = LocalDate.parse(it.date, formatter)
            d.year == today.year && d.month == today.month
        }
    }
    val currentMonthTotal = currentMonthEntries.sumOf { it.amount }

    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
        },
        selectedDate.year,
        selectedDate.monthValue - 1,
        selectedDate.dayOfMonth
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "${today.year}년 ${today.monthValue}월 누적 합계",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${formatCurrency(currentMonthTotal)} 원",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "* 매월 1일 0원으로 자동 초기화됩니다.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        OutlinedTextField(
            value = selectedDate.format(formatter),
            onValueChange = {},
            label = { Text("날짜") },
            readOnly = true,
            trailingIcon = {
                IconButton(onClick = { datePickerDialog.show() }) {
                    Icon(Icons.Default.DateRange, contentDescription = "날짜 선택")
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable { datePickerDialog.show() }
        )

        OutlinedTextField(
            value = amountInput,
            onValueChange = { input ->
                if (input.all { it.isDigit() }) {
                    amountInput = input
                }
            },
            label = { Text("금액 (원)") },
            placeholder = { Text("예: 15000") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val amount = amountInput.toLongOrNull()
                if (amount != null && amount > 0) {
                    onAddEntry(
                        ExpenseEntry(
                            date = selectedDate.format(formatter),
                            amount = amount
                        )
                    )
                    amountInput = ""
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("금액 추가하기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        HorizontalDivider()

        Text(
            text = "이번 달 입력 내역 (${currentMonthEntries.size}건)",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(currentMonthEntries, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = item.date, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${formatCurrency(item.amount)} 원",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { onDeleteEntry(item.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "삭제")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeriodSummaryTab(entries: List<ExpenseEntry>) {
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    var startDayInput by remember { mutableStateOf("1") }
    var endDayInput by remember { mutableStateOf("15") }

    val startDay = startDayInput.toIntOrNull()?.coerceIn(1, 31) ?: 1
    val endDay = endDayInput.toIntOrNull()?.coerceIn(1, 31) ?: 31

    val monthlySummaries = remember(entries, startDay, endDay) {
        val groupedByMonth = entries.groupBy {
            val d = LocalDate.parse(it.date, formatter)
            "${d.year}년 ${String.format("%02d", d.monthValue)}월"
        }

        groupedByMonth.map { (yearMonth, monthEntries) ->
            val filtered = monthEntries.filter {
                val day = LocalDate.parse(it.date, formatter).dayOfMonth
                if (startDay <= endDay) {
                    day in startDay..endDay
                } else {
                    day >= startDay
                }
            }
            Triple(yearMonth, filtered.sumOf { it.amount }, filtered.size)
        }.sortedByDescending { it.first }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "매월 반복 구간 설정",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = startDayInput,
                onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) startDayInput = it },
                label = { Text("시작 일 (1~31)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Text("일  ~", fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = endDayInput,
                onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) endDayInput = it },
                label = { Text("종료 일 (1~31)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Text("일", fontWeight = FontWeight.Bold)
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Text(
                text = "조회 기준: 매월 ${startDay}일 ~ ${endDay}일 합계",
                modifier = Modifier.padding(14.dp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }

        HorizontalDivider()

        if (monthlySummaries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("저장된 데이터가 없습니다.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(monthlySummaries) { (yearMonth, totalAmount, count) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "$yearMonth (${startDay}일~${endDay}일)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "해당 기간 입력 ${count}건",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${formatCurrency(totalAmount)} 원",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatCurrency(amount: Long): String {
    return NumberFormat.getNumberInstance(Locale.KOREA).format(amount)
}

fun saveEntries(context: Context, entries: List<ExpenseEntry>) {
    val prefs = context.getSharedPreferences("daily_budget_prefs", Context.MODE_PRIVATE)
    val jsonArray = JSONArray()
    entries.forEach { entry ->
        val obj = JSONObject().apply {
            put("id", entry.id)
            put("date", entry.date)
            put("amount", entry.amount)
        }
        jsonArray.put(obj)
    }
    prefs.edit().putString("entries_json", jsonArray.toString()).apply()
}

fun loadEntries(context: Context): List<ExpenseEntry> {
    val prefs = context.getSharedPreferences("daily_budget_prefs", Context.MODE_PRIVATE)
    val jsonString = prefs.getString("entries_json", null) ?: return emptyList()
    val jsonArray = JSONArray(jsonString)
    val list = mutableListOf<ExpenseEntry>()
    for (i in 0 until jsonArray.length()) {
        val obj = jsonArray.getJSONObject(i)
        list.add(
            ExpenseEntry(
                id = obj.getString("id"),
                date = obj.getString("date"),
                amount = obj.getLong("amount")
            )
        )
    }
    return list
}
