package com.mybudget.cashflow

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class BudgetRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("budget_app_prefs", Context.MODE_PRIVATE)
    private val DATA_KEY = "budget_app_data"
    private val INITIALIZED_MONTHS_KEY = "initialized_months"
    private val ROUND_NUMBERS_KEY = "round_numbers_key"

    private val NOTIFICATION_BANNER_DISMISSED_KEY = "notification_banner_dismissed"

    fun loadNotificationBannerDismissed(): Boolean {
        return prefs.getBoolean(NOTIFICATION_BANNER_DISMISSED_KEY, false)
    }

    fun saveNotificationBannerDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(NOTIFICATION_BANNER_DISMISSED_KEY, dismissed).apply()
    }

    fun saveRoundNumbers(enabled: Boolean) {
        prefs.edit().putBoolean(ROUND_NUMBERS_KEY, enabled).apply()
    }
    fun loadRoundNumbers(): Boolean {
        return prefs.getBoolean(ROUND_NUMBERS_KEY, false)
    }

    fun loadInitializedMonths(): MutableSet<String> {
        return (prefs.getStringSet(INITIALIZED_MONTHS_KEY, emptySet()) ?: emptySet()).toMutableSet()
    }

    fun saveInitializedMonths(months: Set<String>) {
        prefs.edit().putStringSet(INITIALIZED_MONTHS_KEY, months.toSet()).apply()
    }

    fun markMonthInitialized(monthKey: String) {
        val current = loadInitializedMonths()
        if (current.add(monthKey)) {
            saveInitializedMonths(current)
        }
    }

    fun isMonthInitialized(monthKey: String): Boolean {
        return loadInitializedMonths().contains(monthKey)
    }

    fun loadDatabase(): MutableMap<String, MonthData> {
        val result = mutableMapOf<String, MonthData>()
        try {
            val jsonString = prefs.getString(DATA_KEY, null) ?: return result
            val rootObj = JSONObject(jsonString)

            val targetObj = if (rootObj.has("budget_app_data") && rootObj.optJSONObject("budget_app_data") != null) {
                rootObj.getJSONObject("budget_app_data")
            } else if (rootObj.has("database") && rootObj.optJSONObject("database") != null) {
                rootObj.getJSONObject("database")
            } else {
                rootObj
            }

            val keys = targetObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "notifications" || key == "initialized_months" || key == "version") continue
                val monthObj = targetObj.optJSONObject(key)
                if (monthObj != null) {
                    result[key] = MonthData.fromJSONObject(monthObj)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun loadNotifications(): MutableList<NotificationItem> {
        val list = mutableListOf<NotificationItem>()
        try {
            val jsonString = prefs.getString(DATA_KEY, null) ?: return list
            val rootObj = JSONObject(jsonString)
            val targetObj = if (rootObj.has("budget_app_data")) rootObj.getJSONObject("budget_app_data") else rootObj
            val notifsArr = targetObj.optJSONArray("notifications") ?: return list
            for (i in 0 until notifsArr.length()) {
                val nObj = notifsArr.optJSONObject(i)
                if (nObj != null) {
                    list.add(NotificationItem.fromJSONObject(nObj))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun saveDatabase(database: Map<String, MonthData>, notifications: List<NotificationItem>) {
        try {
            val rootObj = JSONObject()
            for ((k, v) in database) {
                rootObj.put(k, v.toJSONObject())
            }
            val notifsArr = JSONArray()
            for (n in notifications) {
                notifsArr.put(n.toJSONObject())
            }
            rootObj.put("notifications", notifsArr)
            rootObj.put("version", "2.0.0")

            prefs.edit().putString(DATA_KEY, rootObj.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun exportToJsonString(database: Map<String, MonthData>, notifications: List<NotificationItem>): String {
        val rootObj = JSONObject()
        val dataObj = JSONObject()
        for ((k, v) in database) {
            dataObj.put(k, v.toJSONObject())
        }
        val notifsArr = JSONArray()
        for (n in notifications) {
            notifsArr.put(n.toJSONObject())
        }
        dataObj.put("notifications", notifsArr)

        rootObj.put("version", "2.0.0")
        rootObj.put("budget_app_data", dataObj)
        return rootObj.toString(2)
    }

    fun importFromJsonString(jsonString: String): Pair<MutableMap<String, MonthData>, MutableList<NotificationItem>>? {
        try {
            val rootObj = JSONObject(jsonString)
            val targetObj = if (rootObj.has("budget_app_data") && rootObj.optJSONObject("budget_app_data") != null) {
                rootObj.getJSONObject("budget_app_data")
            } else if (rootObj.has("database") && rootObj.optJSONObject("database") != null) {
                rootObj.getJSONObject("database")
            } else {
                rootObj
            }

            val db = mutableMapOf<String, MonthData>()
            val keys = targetObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "notifications" || key == "initialized_months" || key == "version") continue
                val monthObj = targetObj.optJSONObject(key)
                if (monthObj != null) {
                    db[key] = MonthData.fromJSONObject(monthObj)
                }
            }

            val notifsList = mutableListOf<NotificationItem>()
            val notifsArr = targetObj.optJSONArray("notifications")
            if (notifsArr != null) {
                for (i in 0 until notifsArr.length()) {
                    val nObj = notifsArr.optJSONObject(i)
                    if (nObj != null) {
                        notifsList.add(NotificationItem.fromJSONObject(nObj))
                    }
                }
            }

            saveDatabase(db, notifsList)
            saveInitializedMonths(db.keys)
            return Pair(db, notifsList)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }
}
