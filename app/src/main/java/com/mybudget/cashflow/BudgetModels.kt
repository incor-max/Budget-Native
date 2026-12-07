package com.mybudget.cashflow

import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class Transaction(
    val id: String,
    val type: String, // "income" or "expense"
    val category: String,
    val amount: Double,
    val comment: String,
    val date: String
) {
    fun toJSONObject(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("type", type)
            put("category", category)
            put("amount", amount)
            put("comment", comment)
            put("date", date)
        }
    }

    companion object {
        fun fromJSONObject(json: JSONObject): Transaction {
            return Transaction(
                id = json.optString("id", "op_${System.currentTimeMillis()}"),
                type = json.optString("type", "expense"),
                category = json.optString("category", ""),
                amount = json.optDouble("amount", 0.0),
                comment = json.optString("comment", ""),
                date = json.optString("date", "")
            )
        }
    }
}

data class Categories(
    val income: MutableList<String> = mutableListOf(),
    val expense: MutableList<String> = mutableListOf()
) {
    fun toJSONObject(): JSONObject {
        return JSONObject().apply {
            put("income", JSONArray(income))
            put("expense", JSONArray(expense))
        }
    }

    companion object {
        fun fromJSONObject(json: JSONObject?): Categories {
            if (json == null) return Categories()
            val incomeArr = json.optJSONArray("income") ?: JSONArray()
            val expenseArr = json.optJSONArray("expense") ?: JSONArray()
            
            val incomeList = mutableListOf<String>()
            for (i in 0 until incomeArr.length()) {
                incomeList.add(incomeArr.getString(i))
            }
            
            val expenseList = mutableListOf<String>()
            for (i in 0 until expenseArr.length()) {
                expenseList.add(expenseArr.getString(i))
            }
            
            return Categories(incomeList, expenseList)
        }
    }
}


data class MonthData(
    val categories: Categories = Categories(),
    val plans: MutableMap<String, Double> = mutableMapOf(),
    val operations: MutableList<Transaction> = mutableListOf()
) {
    fun toJSONObject(): JSONObject {
        val plansObj = JSONObject()
        for ((k, v) in plans) {
            plansObj.put(k, v)
        }

        val opsArr = JSONArray()
        for (op in operations) {
            opsArr.put(op.toJSONObject())
        }

        return JSONObject().apply {
            put("categories", categories.toJSONObject())
            put("plans", plansObj)
            put("operations", opsArr)
        }
    }

    companion object {
        fun fromJSONObject(json: JSONObject?): MonthData {
            if (json == null) return MonthData()
            
            val categories = Categories.fromJSONObject(json.optJSONObject("categories"))
            
            val plansMap = mutableMapOf<String, Double>()
            val plansObj = json.optJSONObject("plans")
            if (plansObj != null) {
                val keys = plansObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    plansMap[key] = plansObj.optDouble(key, 0.0)
                }
            }

            val opsArr = json.optJSONArray("operations") ?: JSONArray()
            val opsList = mutableListOf<Transaction>()
            for (i in 0 until opsArr.length()) {
                val opObj = opsArr.optJSONObject(i)
                if (opObj != null) {
                    opsList.add(Transaction.fromJSONObject(opObj))
                }
            }

            return MonthData(categories, plansMap, opsList)
        }
    }
}

data class NotificationItem(
    val id: String,
    val mode: String, // "article" or "custom"
    val category: String?,
    val name: String?,
    val amount: Double?,
    val day: Int,
    val time: String,
    val advanceDays: List<Int>,
    val active: Boolean,
    val enabled: Boolean
) {
    fun toJSONObject(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("mode", mode)
            if (category != null) put("category", category)
            if (name != null) put("name", name)
            if (amount != null) put("amount", amount)
            put("day", day)
            put("time", time)
            put("advanceDays", JSONArray(advanceDays))
            put("active", active)
            put("enabled", enabled)
        }
    }

    companion object {
        fun fromJSONObject(json: JSONObject): NotificationItem {
            val advArr = json.optJSONArray("advanceDays") ?: JSONArray()
            val advList = mutableListOf<Int>()
            for (i in 0 until advArr.length()) {
                advList.add(advArr.getInt(i))
            }
            if (advList.isEmpty()) advList.add(0)

            return NotificationItem(
                id = json.optString("id", "notif_${System.currentTimeMillis()}"),
                mode = json.optString("mode", "article"),
                category = if (json.has("category")) json.getString("category") else null,
                name = if (json.has("name")) json.getString("name") else null,
                amount = if (json.has("amount") && !json.isNull("amount")) json.getDouble("amount") else null,
                day = json.optInt("day", 1),
                time = json.optString("time", "10:00"),
                advanceDays = advList,
                active = json.optBoolean("active", true),
                enabled = json.optBoolean("enabled", true)
            )
        }
    }
}

object MoneyUtils {
    private val symbols = DecimalFormatSymbols(Locale("ru", "RU")).apply {
        groupingSeparator = ' '
    }
    private val formatter = DecimalFormat("#,##0", symbols)

    fun format(amount: Double): String {
        return "${formatter.format(amount)} ₽"
    }
}

