package com.mybudget.cashflow

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

data class BudgetUiState(
    val currentYear: Int = Calendar.getInstance().get(Calendar.YEAR),
    val currentMonth: Int = Calendar.getInstance().get(Calendar.MONTH), // 0-11
    val activeTab: String = "budget", // "budget", "categories", "notifications"
    val database: MutableMap<String, MonthData> = mutableMapOf(),
    val notifications: MutableList<NotificationItem> = mutableListOf(),
    val version: Long = 0L
)

class BudgetViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = BudgetRepository(application)
    private val initializedMonths = mutableSetOf<String>()

    private val _uiState = MutableStateFlow(BudgetUiState())
    val uiState: StateFlow<BudgetUiState> = _uiState.asStateFlow()

    private val _notificationBannerDismissed = MutableStateFlow(repository.loadNotificationBannerDismissed())
    private val _roundNumbers = MutableStateFlow(repository.loadRoundNumbers())
    val roundNumbers: StateFlow<Boolean> = _roundNumbers.asStateFlow()

    fun toggleRoundNumbers(enabled: Boolean) {
        repository.saveRoundNumbers(enabled)
        _roundNumbers.value = enabled
    }
    val notificationBannerDismissed: StateFlow<Boolean> = _notificationBannerDismissed.asStateFlow()

    fun toggleNotificationBannerDismissed(dismissed: Boolean) {
        repository.saveNotificationBannerDismissed(dismissed)
        _notificationBannerDismissed.value = dismissed
    }

    init {
        val db = repository.loadDatabase()
        val notifs = repository.loadNotifications()
        initializedMonths.addAll(repository.loadInitializedMonths())
        if (initializedMonths.addAll(db.keys)) {
            repository.saveInitializedMonths(initializedMonths)
        }
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val month = Calendar.getInstance().get(Calendar.MONTH)

        _uiState.update {
            it.copy(
                database = db,
                notifications = notifs,
                currentYear = year,
                currentMonth = month
            )
        }
        ensureMonthExists(year, month)
        NotificationScheduler.rescheduleAll(application, notifs)
    }

    fun getMonthKey(year: Int, month: Int): String {
        return "%d-%02d".format(year, month + 1)
    }

    fun ensureMonthExists(year: Int, month: Int) {
        val key = getMonthKey(year, month)
        val db = _uiState.value.database
        if (!db.containsKey(key)) {
            val initialCategories = Categories()
            val initialPlans = mutableMapOf<String, Double>()

            if (!initializedMonths.contains(key)) {
                var prevYear = year
                var prevMonth = month - 1
                if (prevMonth < 0) {
                    prevMonth = 11
                    prevYear--
                }
                val prevKey = getMonthKey(prevYear, prevMonth)

                if (db.containsKey(prevKey)) {
                    val prevData = db[prevKey]!!
                    initialCategories.income.addAll(prevData.categories.income)
                    initialCategories.expense.addAll(prevData.categories.expense)
                    initialPlans.putAll(prevData.plans)
                }
            }

            db[key] = MonthData(initialCategories, initialPlans, mutableListOf())
            initializedMonths.add(key)
            repository.saveInitializedMonths(initializedMonths)
            save()
            _uiState.update { it.copy(database = db, version = it.version + 1) }
        } else if (!initializedMonths.contains(key)) {
            initializedMonths.add(key)
            repository.saveInitializedMonths(initializedMonths)
        }
    }


    fun calculateRollingBalance(targetYear: Int, targetMonth: Int): Double {
        val db = _uiState.value.database
        if (db.isEmpty()) return 0.0

        val parsedMonths = db.keys.map { k ->
            val parts = k.split("-")
            Triple(parts[0].toInt(), parts[1].toInt() - 1, k)
        }.sortedWith(compareBy({ it.first }, { it.second }))

        if (parsedMonths.isEmpty()) return 0.0

        val minY = parsedMonths[0].first
        val minM = parsedMonths[0].second

        var cumulative = 0.0
        var y = minY
        var m = minM

        while (true) {
            val k = getMonthKey(y, m)
            val mData = db[k]
            if (mData != null) {
                var inc = 0.0
                var exp = 0.0
                for (op in mData.operations) {
                    if (op.type == "income") inc += op.amount
                    if (op.type == "expense") exp += op.amount
                }
                cumulative += (inc - exp)
            }

            if (y == targetYear && m == targetMonth) break

            m++
            if (m > 11) {
                m = 0
                y++
            }
            if (y > targetYear || (y == targetYear && m > targetMonth)) {
                break
            }
        }
        return cumulative
    }

    fun switchTab(tab: String) {
        _uiState.update { it.copy(activeTab = tab) }
    }
    private fun updateNotificationsForCurrentMonth() {
        val state = _uiState.value
        val key = getMonthKey(state.currentYear, state.currentMonth)
        val monthData = state.database[key]
        val notifications = state.notifications

        var changed = false
        val updatedNotifications = notifications.map { item ->
            if (item.mode == "category" && !item.category.isNullOrBlank() && monthData != null) {
                val planSum = monthData.plans["expense_${item.category}"] ?: 0.0
                if (item.amount != planSum) {
                    changed = true
                    item.copy(amount = planSum)
                } else {
                    item
                }
            } else {
                item
            }
        }

        if (changed) {
            _uiState.update { it.copy(notifications = updatedNotifications.toMutableList(), version = it.version + 1) }
            save()
        }

        NotificationScheduler.rescheduleAll(getApplication(), updatedNotifications)
    }

    fun changeMonth(delta: Int) {
        var m = _uiState.value.currentMonth + delta
        var y = _uiState.value.currentYear
        if (m > 11) {
            m = 0
            y++
        } else if (m < 0) {
            m = 11
            y--
        }
        ensureMonthExists(y, m)
        _uiState.update { it.copy(currentYear = y, currentMonth = m) }
        updateNotificationsForCurrentMonth()
    }

    fun updatePlan(type: String, category: String, value: Double) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        monthData.plans["${type}_${category}"] = value
        save()
        _uiState.update { it.copy(database = db, version = it.version + 1) }
        updateNotificationsForCurrentMonth()
    }

    fun addTransaction(type: String, category: String, amount: Double, comment: String) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        
        val newOp = Transaction(
            id = "op_${System.currentTimeMillis()}_${(0..9999).random()}",
            type = type,
            category = category,
            amount = amount,
            comment = comment,
            date = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("ru", "RU")).format(java.util.Date())
        )
        monthData.operations.add(newOp)
        save()
        _uiState.update { it.copy(database = db, version = it.version + 1) }
        updateNotificationsForCurrentMonth()
    }

    fun deleteTransaction(opId: String) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        monthData.operations.removeIf { it.id == opId }
        save()
        _uiState.update { it.copy(database = db, version = it.version + 1) }
        updateNotificationsForCurrentMonth()
    }

    fun getCurrentMonthData(): MonthData {
        ensureMonthExists(_uiState.value.currentYear, _uiState.value.currentMonth)
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        return _uiState.value.database[key] ?: MonthData()
    }


    fun addCategory(type: String, name: String) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        val list = if (type == "income") monthData.categories.income else monthData.categories.expense
        if (!list.contains(name)) {
            list.add(name)
            save()
            _uiState.update { it.copy(database = db, version = it.version + 1) }
        }
    }

    fun deleteCategory(type: String, index: Int) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        val list = if (type == "income") monthData.categories.income else monthData.categories.expense
        if (index in list.indices) {
            val catName = list[index]
            list.removeAt(index)
            monthData.plans.remove("${type}_${catName}")
            monthData.operations.removeIf { it.type == type && it.category == catName }
            save()
            _uiState.update { it.copy(database = db, version = it.version + 1) }
        }
    }

    fun deleteCategoryByName(type: String, catName: String) {
        val key = getMonthKey(_uiState.value.currentYear, _uiState.value.currentMonth)
        val db = _uiState.value.database
        val monthData = db[key] ?: return
        val list = if (type == "income") monthData.categories.income else monthData.categories.expense
        val index = list.indexOf(catName)
        if (index != -1) {
            list.removeAt(index)
            monthData.plans.remove("${type}_${catName}")
            monthData.operations.removeIf { it.type == type && it.category == catName }
            save()
            _uiState.update { it.copy(database = db, version = it.version + 1) }
        }
    }

    fun copyFromPreviousMonth(): Boolean {
        val currYear = _uiState.value.currentYear
        val currMonth = _uiState.value.currentMonth
        var prevY = currYear
        var prevM = currMonth - 1
        if (prevM < 0) {
            prevM = 11
            prevY--
        }
        val prevKey = getMonthKey(prevY, prevM)
        val currKey = getMonthKey(currYear, currMonth)
        val db = _uiState.value.database
        val prevData = db[prevKey] ?: return false

        if (prevData.categories.income.isEmpty() && prevData.categories.expense.isEmpty()) {
            return false
        }

        val currData = db[currKey] ?: MonthData()
        val copiedCategories = Categories(
            income = prevData.categories.income.toMutableList(),
            expense = prevData.categories.expense.toMutableList()
        )
        val copiedPlans = prevData.plans.toMutableMap()
        val preservedOperations = currData.operations.toMutableList()

        db[currKey] = MonthData(
            categories = copiedCategories,
            plans = copiedPlans,
            operations = preservedOperations
        )
        initializedMonths.add(currKey)
        repository.saveInitializedMonths(initializedMonths)
        save()
        _uiState.update { it.copy(database = db, version = it.version + 1) }
        return true
    }

    fun syncPreviousMonthCategories() {
        copyFromPreviousMonth()
    }

    fun addNotification(item: NotificationItem) {
        val list = _uiState.value.notifications
        list.add(item)
        save()
        NotificationScheduler.scheduleNotification(getApplication(), item)
        _uiState.update { it.copy(notifications = list, version = it.version + 1) }
    }

    fun updateNotification(item: NotificationItem) {
        val list = _uiState.value.notifications
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx != -1) {
            val old = list[idx]
            NotificationScheduler.cancelNotification(getApplication(), old)
            list[idx] = item
            save()
            NotificationScheduler.scheduleNotification(getApplication(), item)
            _uiState.update { it.copy(notifications = list, version = it.version + 1) }
        } else {
            addNotification(item)
        }
    }

    fun toggleNotification(id: String, enabled: Boolean) {
        val list = _uiState.value.notifications
        val idx = list.indexOfFirst { it.id == id }
        if (idx != -1) {
            val old = list[idx]
            val updated = old.copy(enabled = enabled)
            list[idx] = updated
            save()
            if (enabled) {
                NotificationScheduler.scheduleNotification(getApplication(), updated)
            } else {
                NotificationScheduler.cancelNotification(getApplication(), updated)
            }
            _uiState.update { it.copy(notifications = list, version = it.version + 1) }
        }
    }

    fun deleteNotification(id: String) {
        val list = _uiState.value.notifications
        val target = list.firstOrNull { it.id == id }
        if (target != null) {
            NotificationScheduler.cancelNotification(getApplication(), target)
        }
        list.removeIf { it.id == id }
        save()
        _uiState.update { it.copy(notifications = list, version = it.version + 1) }
    }


    fun exportBackupJson(): String {
        return repository.exportToJsonString(_uiState.value.database, _uiState.value.notifications)
    }

    fun validateImportJson(jsonString: String): Boolean {
        return repository.importFromJsonString(jsonString) != null
    }

    fun importBackupJson(jsonString: String): Boolean {
        val res = repository.importFromJsonString(jsonString)
        if (res != null) {
            val oldNotifications = _uiState.value.notifications.toList()
            oldNotifications.forEach { NotificationScheduler.cancelNotification(getApplication(), it) }
            initializedMonths.clear()
            initializedMonths.addAll(res.first.keys)
            repository.saveInitializedMonths(initializedMonths)
            _uiState.update { it.copy(database = res.first, notifications = res.second, version = it.version + 1) }
            ensureMonthExists(_uiState.value.currentYear, _uiState.value.currentMonth)
            NotificationScheduler.rescheduleAll(getApplication(), res.second)
            return true
        }
        return false
    }

    private fun save() {
        repository.saveDatabase(_uiState.value.database, _uiState.value.notifications)
    }
}
