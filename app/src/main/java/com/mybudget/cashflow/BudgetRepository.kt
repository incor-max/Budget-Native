package com.mybudget.cashflow

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class BudgetRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("budget_app_prefs", Context.MODE_PRIVATE)
    private val DATA_KEY = "budget_app_data"

    fun loadDatabase(): MutableMap<String, MonthData> {
        val result = mutableMapOf<String, MonthData>()
        try {
            val jsonString = prefs.getString(DATA_KEY, null) ?: return result
            val rootObj = JSONObject(jsonString)
            
            val targetObj = if (rootObj.has("budget_app_data") && rootObj.getJSONObject("budget_app_data") is JSONObject) {
                rootObj.getJSONObject("budget_app_data")
            } else if (rootObj.has("database") && rootObj.getJSONObject("database") is JSONObject) {
                rootObj.getJSONObject("database")
            } else {
                rootObj
            }

            val keys = targetObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "notifications") continue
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
            val targetObj = if (rootObj.has("budget_app_data") && rootObj.getJSONObject("budget_app_data") is JSONObject) {
                rootObj.getJSONObject("budget_app_data")
            } else if (rootObj.has("database") && rootObj.getJSONObject("database") is JSONObject) {
                rootObj.getJSONObject("database")
            } else {
                rootObj
            }

            val db = mutableMapOf<String, MonthData>()
            val keys = targetObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == "notifications") continue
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
            return Pair(db, notifsList)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }
}
