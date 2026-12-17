package com.autumnsun.comparison

import com.autumnsun.feature.todos.data.model.Todo
import com.autumnsun.feature.todos.data.model.TodosResponse
import com.autumnsun.navigator.model.Address
import com.autumnsun.navigator.model.UserProfile
import com.autumnsun.serialization.AppJson
import com.autumnsun.serialization.JsonBigDecimal
import com.sun.management.ThreadMXBean
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.lang.management.ManagementFactory
import java.util.Locale

private const val WARMUP_ROUNDS = 5
private const val MEASUREMENT_ROUNDS = 7
private const val WINDOW_NS = 125_000_000L
private const val BATCH_SIZE = 32

// Her sonuç JVM dışarıdan gözleyebileceği bir alana kaçar.
@Volatile
private var resultSink: Any? = null

private data class BenchmarkCase(
    val payload: String,
    val operation: String,
    val library: String,
    val payloadBytes: Int,
    val execute: () -> Any,
)

internal fun main() {
    val profile = UserProfile(
        fullName = "Deniz Yılmaz",
        age = 30,
        email = "deniz@example.com",
        address = Address("İstanbul", "Türkiye"),
        interests = listOf("Android", "Fotoğrafçılık"),
        isPremium = false,
        createdAt = 1_800_000_000_000L,
    )
    val cases = comparisonCases("UserProfile", profile, UserProfile.serializer(), UserProfile::class.java) +
        listOf(1, 30, 300, 1_000, 3_000).flatMap { count ->
            comparisonCases("Todos$count", todos(count), TodosResponse.serializer(), TodosResponse::class.java)
        } +
        comparisonCases("Accounts30", accounts(30), AccountsResponse.serializer(), AccountsResponse::class.java) +
        comparisonCases("Accounts300", accounts(300), AccountsResponse.serializer(), AccountsResponse::class.java) +
        comparisonCases(
            "Accounts300Sparse", accounts(300, sparse = true),
            AccountsResponse.serializer(), AccountsResponse::class.java,
        ) +
        todosWithUnknownFieldCases()

    val allocation = allocationCounter()
    repeat(WARMUP_ROUNDS) { round ->
        for (case in orderedCases(cases, round)) measure(case, allocation)
    }
    println("payload,operation,library,payload_bytes,round,operations,ns_per_op,bytes_per_op")
    repeat(MEASUREMENT_ROUNDS) { round ->
        for (case in orderedCases(cases, WARMUP_ROUNDS + round)) {
            val sample = measure(case, allocation)
            println(
                "%s,%s,%s,%d,%d,%d,%.2f,%s".format(
                    Locale.ROOT, case.payload, case.operation, case.library, case.payloadBytes,
                    round + 1, sample.operations, sample.nsPerOp,
                    sample.bytesPerOp?.let { "%.2f".format(Locale.ROOT, it) }.orEmpty(),
                ),
            )
        }
    }
}

private fun todos(size: Int): TodosResponse {
    val items = List(size) { index ->
        Todo(
            id = index + 1,
            title = "Görev ${index + 1}: Android sunum notlarını gözden geçir",
            completed = index % 3 == 0,
            userId = index % 25 + 1,
        )
    }
    return TodosResponse(items, total = size, skip = 0, limit = size)
}

@Serializable
private data class AccountsResponse(val accounts: List<Account>, val total: Int)

@Serializable
private data class Account(
    val id: Int,
    val owner: String,
    val balance: JsonBigDecimal,
    val availableBalance: JsonBigDecimal?,
    val activity: List<AccountMovement>,
)

@Serializable
private data class AccountMovement(val amount: JsonBigDecimal, val note: String?)

private fun accounts(count: Int, sparse: Boolean = false): AccountsResponse {
    val accounts = List(count) { index ->
        val id = index + 1
        Account(
            id = id,
            owner = "Örnek müşteri $id",
            balance = BigDecimal("$id.1250"),
            availableBalance = if (sparse && index % 3 != 0) null else BigDecimal("$id.0150"),
            activity = List(3) { item ->
                AccountMovement(
                    amount = BigDecimal("${item + 1}.9000"),
                    note = if (sparse && (index + item) % 3 != 0) null else "Örnek işlem ${item + 1}",
                )
            },
        )
    }
    return AccountsResponse(accounts, count)
}

private fun todosWithUnknownFieldCases(): List<BenchmarkCase> {
    val value = todos(300)
    val serializer = TodosResponse.serializer()
    val root = AppJson.encodeToJsonElement(serializer, value) as JsonObject
    val payload = JsonObject(root + ("serverMetadata" to JsonPrimitive("v2"))).toString()
    return decodeCases("Todos300Unknown", value, serializer, TodosResponse::class.java, payload)
}

private fun <T : Any> comparisonCases(
    label: String,
    value: T,
    serializer: KSerializer<T>,
    type: Class<T>,
): List<BenchmarkCase> {
    val payload = AppJson.encodeToString(serializer, value)
    val gsonPayload = comparisonGson.toJson(value, type)
    val bytes = payload.toByteArray(Charsets.UTF_8).size
    check(AppJson.parseToJsonElement(payload) == AppJson.parseToJsonElement(gsonPayload))
    check(bytes == gsonPayload.toByteArray(Charsets.UTF_8).size)
    return listOf(
        BenchmarkCase(label, "encode", "kotlinx", bytes) { AppJson.encodeToString(serializer, value) },
        BenchmarkCase(label, "encode", "gson", bytes) { comparisonGson.toJson(value, type) },
    ) + decodeCases(label, value, serializer, type, payload)
}

private fun <T : Any> decodeCases(
    label: String,
    value: T,
    serializer: KSerializer<T>,
    type: Class<T>,
    payload: String,
): List<BenchmarkCase> {
    check(AppJson.decodeFromString(serializer, payload) == value)
    check(comparisonGson.fromJson(payload, type) == value)
    val bytes = payload.toByteArray(Charsets.UTF_8).size
    return listOf(
        BenchmarkCase(label, "decode", "kotlinx", bytes) { AppJson.decodeFromString(serializer, payload) },
        BenchmarkCase(label, "decode", "gson", bytes) { comparisonGson.fromJson(payload, type) },
    )
}

// Her çift ardışık çalışır. Tur başında senaryo ve çift içindeki kütüphane sırası döner.
private fun orderedCases(cases: List<BenchmarkCase>, round: Int): List<BenchmarkCase> {
    val pairs = cases.chunked(2)
    val start = round % pairs.size
    val rotated = pairs.drop(start) + pairs.take(start)
    return rotated.flatMap { pair -> if (round % 2 == 0) pair else pair.reversed() }
}

private fun allocationCounter(): ThreadMXBean? {
    val counter = ManagementFactory.getThreadMXBean() as? ThreadMXBean ?: return null
    if (!counter.isThreadAllocatedMemorySupported) return null
    if (!counter.isThreadAllocatedMemoryEnabled) counter.isThreadAllocatedMemoryEnabled = true
    return counter
}

private data class Sample(val operations: Long, val nsPerOp: Double, val bytesPerOp: Double?)

private fun measure(case: BenchmarkCase, allocation: ThreadMXBean?): Sample {
    var operations = 0L
    val bytesBefore = allocation?.currentThreadAllocatedBytes
    val startedAt = System.nanoTime()
    var elapsed: Long
    do {
        repeat(BATCH_SIZE) { resultSink = case.execute() }
        operations += BATCH_SIZE
        elapsed = System.nanoTime() - startedAt
    } while (elapsed < WINDOW_NS)
    val bytesAfter = allocation?.currentThreadAllocatedBytes
    val bytesPerOp = if (bytesBefore != null && bytesBefore >= 0 && bytesAfter != null && bytesAfter >= bytesBefore) {
        (bytesAfter - bytesBefore).toDouble() / operations
    } else {
        null
    }
    return Sample(operations, elapsed.toDouble() / operations, bytesPerOp)
}
