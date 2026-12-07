let txType = 'expense';
let selectedCategory = '';

function setTxType(type, btn) {
    txType = type;
    selectedCategory = '';
    document.querySelectorAll('.tx-type-btn').forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    if (window.updateTxTypeUI) window.updateTxTypeUI();
}
document.addEventListener('DOMContentLoaded', () => {
    const MONTH_NAMES = [
        'Январь', 'Февраль', 'Март', 'Апрель', 'Май', 'Июнь',
        'Июль', 'Август', 'Сентябрь', 'Октябрь', 'Ноябрь', 'Декабрь'
    ];

    let state = {
        currentYear: new Date().getFullYear(),
        currentMonth: new Date().getMonth(),
        activeTab: 'budget',
        database: {}
    };

    let openModalsStack = [];
    let savedScrollY = 0;

    function openModal(modalId) {
        const modal = document.getElementById(modalId);
        if (!modal) return;

        if (openModalsStack.length === 0) {
            savedScrollY = window.pageYOffset || document.documentElement.scrollTop || document.body.scrollTop || 0;
            const appContainer = document.getElementById('app');

            document.documentElement.style.overflow = 'hidden';
            document.documentElement.style.touchAction = 'none';
            document.body.style.overflow = 'hidden';
            document.body.style.touchAction = 'none';
            if (appContainer) {
                appContainer.style.overflow = 'hidden';
                appContainer.style.touchAction = 'none';
                appContainer.style.position = 'fixed';
                appContainer.style.width = '100%';
                appContainer.style.top = `-${savedScrollY}px`;
            }
        }

        if (!openModalsStack.includes(modalId)) {
            openModalsStack.push(modalId);
        }

        modal.classList.add('active');
    }

    function closeModal(modalId) {
        const modal = document.getElementById(modalId);
        if (modal) {
            modal.classList.remove('active');
        }

        const index = openModalsStack.indexOf(modalId);
        if (index !== -1) {
            openModalsStack.splice(index, 1);
        }

        if (openModalsStack.length === 0) {
            const appContainer = document.getElementById('app');

            document.documentElement.style.overflow = '';
            document.documentElement.style.touchAction = '';
            document.body.style.overflow = '';
            document.body.style.touchAction = '';
            if (appContainer) {
                appContainer.style.overflow = '';
                appContainer.style.touchAction = '';
                appContainer.style.position = '';
                appContainer.style.width = '';
                appContainer.style.top = '';
            }
            window.scrollTo(0, savedScrollY);
        }
    }


    function loadData() {
        try {
            const saved = localStorage.getItem('budget_app_data');
            if (saved) {
                state.database = JSON.parse(saved);
            }
        } catch (e) {
            console.error('Failed to load data from localStorage', e);
        }
    }

    function saveData() {
        try {
            localStorage.setItem('budget_app_data', JSON.stringify(state.database));
        } catch (e) {
            console.error('Failed to save data to localStorage', e);
        }
    }

    loadData();

    function getMonthKey(year, month) {
        return `${year}-${String(month + 1).padStart(2, '0')}`;
    }

    function calculateRollingBalance(targetYear, targetMonth) {
        let keys = Object.keys(state.database);
        if (keys.length === 0) return 0;

        let parsedMonths = keys.map(k => {
            let parts = k.split('-');
            return { year: parseInt(parts[0]), month: parseInt(parts[1]) - 1, key: k };
        });

        parsedMonths.sort((a, b) => (a.year !== b.year) ? (a.year - b.year) : (a.month - b.month));

        let minY = parsedMonths[0].year;
        let minM = parsedMonths[0].month;

        let cumulative = 0;
        let y = minY;
        let m = minM;

        while (true) {
            let k = getMonthKey(y, m);
            let mData = state.database[k];
            let inc = 0;
            let exp = 0;
            if (mData && mData.operations) {
                mData.operations.forEach(op => {
                    if (op.type === 'income') inc += Number(op.amount || 0);
                    if (op.type === 'expense') exp += Number(op.amount || 0);
                });
            }
            cumulative += (inc - exp);

            if (y === targetYear && m === targetMonth) {
                break;
            }

            m++;
            if (m > 11) {
                m = 0;
                y++;
            }
            if (y > targetYear || (y === targetYear && m > targetMonth)) {
                break;
            }
        }
        return cumulative;
    }

    function ensureMonthExists(year, month) {
        const key = getMonthKey(year, month);
        if (!state.database[key]) {
            let prevYear = year;
            let prevMonth = month - 1;
            if (prevMonth < 0) {
                prevMonth = 11;
                prevYear--;
            }
            const prevKey = getMonthKey(prevYear, prevMonth);

            let initialCategories = { income: [], expense: [] };
            let initialPlans = {};

            if (state.database[prevKey]) {
                const prevData = state.database[prevKey];
                initialCategories = JSON.parse(JSON.stringify(prevData.categories));
                initialPlans = JSON.parse(JSON.stringify(prevData.plans || {}));
            } else {
                initialCategories = { income: [], expense: [] };
                initialPlans = {};
            }

            state.database[key] = {
                categories: initialCategories,
                plans: initialPlans,
                operations: []
            };
            saveData();
        }
    }

    function getCurrentMonthData() {
        ensureMonthExists(state.currentYear, state.currentMonth);
        return state.database[getMonthKey(state.currentYear, state.currentMonth)];
    }

    function formatMoney(amount) {
        return Number(amount || 0).toLocaleString('ru-RU') + ' ₽';
    }

    const tabBudgetBtn = document.querySelector('[data-tab="budget"]');
    const tabCategoriesBtn = document.querySelector('[data-tab="categories"]');
    const tabNotificationsBtn = document.querySelector('[data-tab="notifications"]');
    const tabBudgetPane = document.getElementById('tab-budget');
    const tabCategoriesPane = document.getElementById('tab-categories');
    const tabNotificationsPane = document.getElementById('tab-notifications');

    const syncPrevMonthBtn = document.getElementById('sync-prev-month-btn');
    const backupModalBtn = document.getElementById('backup-modal-btn');

    const monthSelectorEl = document.querySelector('.month-selector');

    function switchTab(tabName) {
        state.activeTab = tabName;
        // Remove active class from all panes/buttons
        tabBudgetBtn.classList.remove('active');
        tabCategoriesBtn.classList.remove('active');
        if (tabNotificationsBtn) tabNotificationsBtn.classList.remove('active');
        tabBudgetPane.classList.remove('active');
        tabCategoriesPane.classList.remove('active');
        if (tabNotificationsPane) tabNotificationsPane.classList.remove('active');

        if (monthSelectorEl) {
            monthSelectorEl.style.display = (tabName === 'notifications') ? 'none' : 'grid';
        }

        syncPrevMonthBtn.style.display = 'none';
        backupModalBtn.style.display = 'none';
        syncPrevMonthBtn.classList.remove('vertical-action-btn');
        backupModalBtn.classList.remove('vertical-action-btn');

        if (tabName === 'budget') {
            tabBudgetBtn.classList.add('active');
            tabBudgetPane.classList.add('active');
            renderBudget();
        } else if (tabName === 'categories') {
            tabCategoriesBtn.classList.add('active');
            tabCategoriesPane.classList.add('active');
            syncPrevMonthBtn.style.display = 'flex';
            backupModalBtn.style.display = 'flex';
            syncPrevMonthBtn.classList.add('vertical-action-btn');
            backupModalBtn.classList.add('vertical-action-btn');
            renderCategories();
        } else if (tabName === 'notifications') {
            if (tabNotificationsBtn) tabNotificationsBtn.classList.add('active');
            if (tabNotificationsPane) tabNotificationsPane.classList.add('active');
            renderNotifications();
        }
    }

    tabBudgetBtn.addEventListener('click', () => switchTab('budget'));
    tabCategoriesBtn.addEventListener('click', () => switchTab('categories'));
    if (tabNotificationsBtn) tabNotificationsBtn.addEventListener('click', () => switchTab('notifications'));

    const prevMonthBtn = document.getElementById('prev-month-btn');
    const nextMonthBtn = document.getElementById('next-month-btn');
    const currentMonthLabel = document.getElementById('current-month-label');

    function updateMonthLabel() {
        currentMonthLabel.textContent = `${MONTH_NAMES[state.currentMonth]} ${state.currentYear}`;
    }

    function changeMonth(delta) {
        state.currentMonth += delta;
        if (state.currentMonth > 11) {
            state.currentMonth = 0;
            state.currentYear++;
        } else if (state.currentMonth < 0) {
            state.currentMonth = 11;
            state.currentYear--;
        }
        updateMonthLabel();
        ensureMonthExists(state.currentYear, state.currentMonth);

        currentMonthLabel.classList.remove('anim-slide-left', 'anim-slide-right');
        tabBudgetPane.classList.remove('anim-slide-left', 'anim-slide-right');
        tabCategoriesPane.classList.remove('anim-slide-left', 'anim-slide-right');

        void currentMonthLabel.offsetWidth;

        const animClass = delta > 0 ? 'anim-slide-left' : 'anim-slide-right';
        currentMonthLabel.classList.add(animClass);
        if (state.activeTab === 'budget') {
            tabBudgetPane.classList.add(animClass);
        } else {
            tabCategoriesPane.classList.add(animClass);
        }

        renderCurrentView();
    }

    prevMonthBtn.addEventListener('click', () => changeMonth(-1));
    nextMonthBtn.addEventListener('click', () => changeMonth(1));

    function renderCurrentView() {
        updateMonthLabel();
        if (state.activeTab === 'budget') {
            renderBudget();
        } else if (state.activeTab === 'categories') {
            renderCategories();
        } else if (state.activeTab === 'notifications') {
            renderNotifications();
        }
    }

    function renderBudget() {
        const monthData = getCurrentMonthData();
        const categories = monthData.categories;
        const plans = monthData.plans || {};
        const operations = monthData.operations || [];

        const incomeFacts = {};
        const expenseFacts = {};

        operations.forEach(op => {
            if (op.type === 'income') {
                incomeFacts[op.category] = (incomeFacts[op.category] || 0) + Number(op.amount);
            } else if (op.type === 'expense') {
                expenseFacts[op.category] = (expenseFacts[op.category] || 0) + Number(op.amount);
            }
        });

        const incomeTbody = document.querySelector('#income-table tbody');
        incomeTbody.innerHTML = '';
        let totalIncomePlan = 0;
        let totalIncomeFact = 0;

        if (categories.income.length === 0) {
            incomeTbody.innerHTML = `<tr><td colspan="3" class="empty-notice">Нет статей доходов. Добавьте их во вкладке «Статьи».</td></tr>`;
        } else {
            categories.income.forEach(cat => {
                const planKey = `income_${cat}`;
                const planVal = Number(plans[planKey] || 0);
                const factVal = Number(incomeFacts[cat] || 0);

                totalIncomePlan += planVal;
                totalIncomeFact += factVal;

                const tr = document.createElement('tr');
                tr.innerHTML = `
                    <td><button class="article-name-link" data-type="income" data-category="${escapeHtml(cat)}">${escapeHtml(cat)}</button></td>
                    <td><input type="number" class="plan-input" data-type="income" data-category="${escapeHtml(cat)}" value="${planVal || ''}" placeholder="0"></td>
                    <td>${formatMoney(factVal)}</td>
                `;
                incomeTbody.appendChild(tr);
            });
        }

        document.getElementById('income-total-plan').textContent = formatMoney(totalIncomePlan);
        document.getElementById('income-total-fact').textContent = formatMoney(totalIncomeFact);

        const expenseTbody = document.querySelector('#expense-table tbody');
        expenseTbody.innerHTML = '';
        let totalExpensePlan = 0;
        let totalExpenseFact = 0;
        let totalExpenseOverrun = 0;

        if (categories.expense.length === 0) {
            expenseTbody.innerHTML = `<tr><td colspan="3" class="empty-notice">Нет статей расходов. Добавьте их во вкладке «Статьи».</td></tr>`;
        } else {
            categories.expense.forEach(cat => {
                const planKey = `expense_${cat}`;
                const planVal = Number(plans[planKey] || 0);
                const factVal = Number(expenseFacts[cat] || 0);
                const overrun = factVal > planVal ? factVal - planVal : 0;

                totalExpensePlan += planVal;
                totalExpenseFact += factVal;
                totalExpenseOverrun += overrun;

                const tr = document.createElement('tr');
                if (overrun > 0) {
                    tr.innerHTML = `
                        <td><button class="article-name-link" data-type="expense" data-category="${escapeHtml(cat)}">${escapeHtml(cat)}</button></td>
                        <td><input type="number" class="plan-input" data-type="expense" data-category="${escapeHtml(cat)}" value="${planVal || ''}" placeholder="0"></td>
                        <td>
                            <div class="fact-with-overrun">
                                <span class="fact-main-amount">${formatMoney(factVal)}</span>
                                <span class="fact-overrun-sub">+${formatMoney(overrun)}</span>
                            </div>
                        </td>
                    `;
                } else {
                    tr.innerHTML = `
                        <td><button class="article-name-link" data-type="expense" data-category="${escapeHtml(cat)}">${escapeHtml(cat)}</button></td>
                        <td><input type="number" class="plan-input" data-type="expense" data-category="${escapeHtml(cat)}" value="${planVal || ''}" placeholder="0"></td>
                        <td>${formatMoney(factVal)}</td>
                    `;
                }
                expenseTbody.appendChild(tr);
            });
        }

        document.getElementById('expense-total-plan').textContent = formatMoney(totalExpensePlan);
        const expenseTotalFactEl = document.getElementById('expense-total-fact');
        if (totalExpenseOverrun > 0) {
            expenseTotalFactEl.innerHTML = `
                <div class="fact-with-overrun">
                    <span class="fact-main-amount">${formatMoney(totalExpenseFact)}</span>
                    <span class="fact-overrun-sub">+${formatMoney(totalExpenseOverrun)}</span>
                </div>
            `;
        } else {
            expenseTotalFactEl.textContent = formatMoney(totalExpenseFact);
        }

        document.getElementById('summary-income').textContent = formatMoney(totalIncomeFact);
        document.getElementById('summary-expense').textContent = formatMoney(totalExpenseFact);
        const balance = calculateRollingBalance(state.currentYear, state.currentMonth);
        const balanceEl = document.getElementById('summary-balance');
        balanceEl.textContent = formatMoney(balance);
        if (balance < 0) {
            balanceEl.style.color = 'var(--accent-red)';
        } else if (balance > 0) {
            balanceEl.style.color = 'var(--accent-green)';
        } else {
            balanceEl.style.color = 'var(--text-primary)';
        }

        document.querySelectorAll('.plan-input').forEach(input => {
            input.addEventListener('change', (e) => {
                const type = e.target.dataset.type;
                const cat = e.target.dataset.category;
                const val = parseFloat(e.target.value) || 0;
                const mData = getCurrentMonthData();
                if (!mData.plans) mData.plans = {};
                mData.plans[`${type}_${cat}`] = val;
                saveData();
                renderBudget();
                if (type === 'expense') {
                    const notifs = state.database.notifications || [];
                    notifs.forEach(n => {
                        if (n.mode === 'article' && n.category === cat) {
                            rescheduleSingleReminder(n);
                        }
                    });
                }
            });
        });

        document.querySelectorAll('.article-name-link').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const type = e.target.dataset.type;
                const category = e.target.dataset.category;
                openDetailsModal(type, category);
            });
        });
    }

    function renderCategories() {
        const monthData = getCurrentMonthData();
        const categories = monthData.categories;

        const expenseListEl = document.getElementById('categories-expense-list');
        const incomeListEl = document.getElementById('categories-income-list');

        expenseListEl.innerHTML = '';
        incomeListEl.innerHTML = '';

        if (categories.expense.length === 0) {
            expenseListEl.innerHTML = `<div class="empty-notice">Нет статей расходов.</div>`;
        } else {
            categories.expense.forEach((cat, index) => {
                const div = document.createElement('div');
                div.className = 'category-item';
                div.innerHTML = `
                    <span>${escapeHtml(cat)}</span>
                    <button class="btn-delete-cat" data-type="expense" data-index="${index}" title="Удалить">&times;</button>
                `;
                expenseListEl.appendChild(div);
            });
        }

        if (categories.income.length === 0) {
            incomeListEl.innerHTML = `<div class="empty-notice">Нет статей доходов.</div>`;
        } else {
            categories.income.forEach((cat, index) => {
                const div = document.createElement('div');
                div.className = 'category-item';
                div.innerHTML = `
                    <span>${escapeHtml(cat)}</span>
                    <button class="btn-delete-cat" data-type="income" data-index="${index}" title="Удалить">&times;</button>
                `;
                incomeListEl.appendChild(div);
            });
        }

        document.querySelectorAll('.btn-delete-cat').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const type = e.target.dataset.type;
                const index = parseInt(e.target.dataset.index);
                const catName = categories[type][index];

                if (confirm(`Удалить статью «${catName}»? Все операции по ней также будут удалены.`)) {
                    categories[type].splice(index, 1);
                    if (monthData.plans) {
                        delete monthData.plans[`${type}_${catName}`];
                    }
                    monthData.operations = monthData.operations.filter(op => !(op.type === type && op.category === catName));
                    saveData();
                    renderCategories();
                }
            });
        });
    }

    let newCategoryType = 'expense';
    const categoryTypeBtns = document.querySelectorAll('#add-category-form .cat-type-btn');
    categoryTypeBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            categoryTypeBtns.forEach(b => b.classList.remove('active'));
            const targetBtn = e.currentTarget;
            targetBtn.classList.add('active');
            newCategoryType = targetBtn.dataset.type;
        });
    });

    const addCategoryForm = document.getElementById('add-category-form');
    addCategoryForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const input = document.getElementById('category-name-input');
        const name = input.value.trim();
        if (!name) return;

        const monthData = getCurrentMonthData();
        if (monthData.categories[newCategoryType].includes(name)) {
            alert('Такая статья уже существует в этом месяце!');
            return;
        }

        monthData.categories[newCategoryType].push(name);
        input.value = '';
        saveData();
        renderCategories();
        addCategoryForm.reset();
        closeModal('modal-category');
    });

    document.querySelectorAll('[data-close]').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const modalId = e.target.dataset.close;
            closeModal(modalId);
        });
    });

    document.querySelectorAll('.modal').forEach(modal => {
        modal.addEventListener('click', (e) => {
            if (e.target === modal) {
                closeModal(modal.id);
            }
        });
    });

    const fabBtn = document.getElementById('fab-add-transaction');

    fabBtn.addEventListener('click', () => {
    if (state.activeTab === 'categories') {
        newCategoryType = 'expense';
        categoryTypeBtns.forEach(b => {
            if (b.dataset.type === 'expense') {
                b.classList.add('active');
            } else {
                b.classList.remove('active');
            }
        });
        openModal('modal-category');
    } else if (state.activeTab === 'notifications') {
        openNotificationModal();
    } else {
        txType = 'expense';
        selectedCategory = '';
        document.querySelectorAll('.tx-type-btn').forEach(b => {
            if (b.dataset.type === 'expense') {
                b.classList.add('active');
            } else {
                b.classList.remove('active');
            }
        });
        updateTxTypeUI();
        openModal('modal-transaction');
    }
    });

    const txTypeBtns = document.querySelectorAll('.tx-type-btn');
    txTypeBtns.forEach(btn => {
        btn.addEventListener('click', (e) => {
            txTypeBtns.forEach(b => b.classList.remove('active'));
            e.target.classList.add('active');
            txType = e.target.dataset.type;
            selectedCategory = '';
            updateTxTypeUI();
        });
    });

    function updateTxTypeUI() {
        const monthData = getCurrentMonthData();
        const categories = monthData.categories[txType] || [];
        const container = document.getElementById('tx-categories-tags');
        container.innerHTML = '';

        if (categories.length === 0) {
            container.innerHTML = `<div class="empty-notice">Сначала добавьте статьи ${txType === 'expense' ? 'расходов' : 'доходов'} во вкладке «Статьи».</div>`;
            selectedCategory = '';
            return;
        }

        if (!categories.includes(selectedCategory)) {
            selectedCategory = categories[0];
        }

        categories.forEach(cat => {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = `tag-btn ${cat === selectedCategory ? 'selected' : ''}`;
            btn.textContent = cat;
            btn.addEventListener('click', () => {
                selectedCategory = cat;
                document.querySelectorAll('#tx-categories-tags .tag-btn').forEach(b => b.classList.remove('selected'));
                btn.classList.add('selected');
            });
            container.appendChild(btn);
        });
    }

    window.updateTxTypeUI = updateTxTypeUI

    const transactionForm = document.getElementById('transaction-form');
    transactionForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const amount = parseFloat(document.getElementById('tx-amount').value);
        const comment = document.getElementById('tx-comment').value.trim();

        if (isNaN(amount) || amount <= 0) {
            alert('Введите корректную сумму.');
            return;
        }

        if (!selectedCategory) {
            alert('Выберите статью.');
            return;
        }

        const monthData = getCurrentMonthData();
        if (!monthData.operations) monthData.operations = [];

        const newOp = {
            id: 'op_' + Date.now() + '_' + Math.random().toString(36).substr(2, 5),
            type: txType,
            category: selectedCategory,
            amount: amount,
            comment: comment,
            date: new Date().toLocaleDateString('ru-RU', { day: '2-digit', month: '2-digit', year: 'numeric' })
        };

        monthData.operations.push(newOp);
        saveData();
        transactionForm.reset();
        closeModal('modal-transaction');
        renderCurrentView();
    });

    function openDetailsModal(type, category) {
        const monthData = getCurrentMonthData();
        const operations = (monthData.operations || []).filter(op => op.type === type && op.category === category);

        document.getElementById('details-modal-title').textContent = `Статья: ${category}`;
        const listEl = document.getElementById('details-operations-list');
        listEl.innerHTML = '';

        if (operations.length === 0) {
            listEl.innerHTML = `<div class="empty-notice-center">Операций за этот месяц пока нет</div>`;
        } else {
            operations.forEach(op => {
                const div = document.createElement('div');
                div.className = 'operation-item';
                div.innerHTML = `
                    <div class="operation-info">
                        <span class="operation-amount ${op.type}">${op.type === 'income' ? '+' : '-'}${formatMoney(op.amount)}</span>
                        ${op.comment ? `<span class="operation-comment">${escapeHtml(op.comment)}</span>` : ''}
                        <span class="operation-date">${op.date}</span>
                    </div>
                    <button class="btn-delete-op" data-id="${op.id}" title="Удалить операцию">&times;</button>
                `;
                listEl.appendChild(div);
            });

            listEl.querySelectorAll('.btn-delete-op').forEach(btn => {
                btn.addEventListener('click', (e) => {
                    const opId = e.target.dataset.id;
                    if (confirm('Удалить эту операцию?')) {
                        monthData.operations = monthData.operations.filter(o => o.id !== opId);
                        saveData();
                        openDetailsModal(type, category);
                        renderCurrentView();
                    }
                });
            });
        }

        openModal('modal-details');
    }

    function escapeHtml(str) {
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    syncPrevMonthBtn.addEventListener('click', () => {
        syncPrevMonthBtn.classList.add('active');
        setTimeout(() => syncPrevMonthBtn.classList.remove('active'), 300);

        let prevYear = state.currentYear;
        let prevMonth = state.currentMonth - 1;
        if (prevMonth < 0) {
            prevMonth = 11;
            prevYear--;
        }
        const prevKey = getMonthKey(prevYear, prevMonth);
        const prevData = state.database[prevKey];

        if (!prevData || ((!prevData.categories.expense || prevData.categories.expense.length === 0) && (!prevData.categories.income || prevData.categories.income.length === 0))) {
            alert('В прошлом месяце нет статей для переноса');
            return;
        }

        const currentData = getCurrentMonthData();
        if (!currentData.categories) {
            currentData.categories = { income: [], expense: [] };
        }
        if (!currentData.plans) {
            currentData.plans = {};
        }

        let addedAny = false;

        // Sync expense categories and plans
        if (prevData.categories.expense) {
            prevData.categories.expense.forEach(cat => {
                if (!currentData.categories.expense.includes(cat)) {
                    currentData.categories.expense.push(cat);
                    addedAny = true;
                }
                const prevPlanKey = `expense_${cat}`;
                const currPlanKey = `expense_${cat}`;
                if (prevData.plans && prevData.plans[prevPlanKey] !== undefined && (currentData.plans[currPlanKey] === undefined || currentData.plans[currPlanKey] === '')) {
                    currentData.plans[currPlanKey] = prevData.plans[prevPlanKey];
                }
            });
        }

        // Sync income categories and plans
        if (prevData.categories.income) {
            prevData.categories.income.forEach(cat => {
                if (!currentData.categories.income.includes(cat)) {
                    currentData.categories.income.push(cat);
                    addedAny = true;
                }
                const prevPlanKey = `income_${cat}`;
                const currPlanKey = `income_${cat}`;
                if (prevData.plans && prevData.plans[prevPlanKey] !== undefined && (currentData.plans[currPlanKey] === undefined || currentData.plans[currPlanKey] === '')) {
                    currentData.plans[currPlanKey] = prevData.plans[prevPlanKey];
                }
            });
        }

        saveData();
        renderCurrentView();
    });
    ensureMonthExists(state.currentYear, state.currentMonth);
    backupModalBtn.addEventListener('click', () => {
        backupModalBtn.classList.add('active');
        setTimeout(() => backupModalBtn.classList.remove('active'), 300);
        openModal('modal-backup');
    });
    renderCurrentView();
    window.renderCurrentView = renderCurrentView;

    function renderNotifications() {
        const notificationsListEl = document.getElementById('notifications-list');
        if (!notificationsListEl) return;

        notificationsListEl.innerHTML = '';
        const notifications = state.database.notifications || [];

        if (notifications.length === 0) {
            notificationsListEl.innerHTML = `<div class="empty-notice">Нет активных напоминаний</div>`;
            return;
        }

        notifications.forEach((notif) => {
            const card = document.createElement('div');
            card.className = `notification-card ${notif.active ? '' : 'inactive'}`;

            let titleText = '';
            let amountText = '';
            let amountClass = 'notification-amount';

            if (notif.mode === 'article') {
                titleText = notif.category || 'Не указана';
                const planVal = getRealCurrentCalendarMonthPlan(notif.category);
                if (planVal !== null && planVal > 0) {
                    amountText = formatMoney(planVal);
                } else {
                    amountText = 'План не задан (0 ₽)';
                    amountClass += ' not-set';
                }
            } else {
                titleText = notif.name || 'Свой платеж';
                amountText = notif.amount !== undefined ? formatMoney(notif.amount) : '0 ₽';
            }

            let advanceText = '';
            if (Array.isArray(notif.advanceDays) && notif.advanceDays.length > 0) {
                const parts = notif.advanceDays.map(d => d === 0 ? 'День в день' : `за ${d} дн.`);
                advanceText = parts.join(', ');
            } else {
                advanceText = 'День в день';
            }

            card.innerHTML = `
                <div class="notification-card-header">
                    <div class="notification-title-area">
                        <span class="notification-title">${escapeHtml(titleText)}</span>
                        <span class="${amountClass}">${escapeHtml(amountText)}</span>
                    </div>
                    <label class="switch" title="Включить / Выключить">
                        <input type="checkbox" class="notif-toggle-checkbox" data-id="${notif.id}" ${notif.active ? 'checked' : ''}>
                        <span class="slider"></span>
                    </label>
                </div>
                <div class="notification-meta">
                    <span>${notif.day}-е число • ${notif.time || '10:00'}</span> • <span>${escapeHtml(advanceText)}</span>
                </div>
                <div class="notification-card-footer">
                    <button class="btn-icon-action btn-edit-notif" data-id="${notif.id}" title="Редактировать">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"></path><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"></path></svg>
                        <span>Ред.</span>
                    </button>
                    <button class="btn-icon-action btn-delete-notif" data-id="${notif.id}" title="Удалить">
                        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"></polyline><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path><line x1="10" y1="11" x2="10" y2="17"></line><line x1="14" y1="11" x2="14" y2="17"></line></svg>
                        <span>Удалить</span>
                    </button>
                </div>
            `;
            notificationsListEl.appendChild(card);
        });

        notificationsListEl.querySelectorAll('.notif-toggle-checkbox').forEach(checkbox => {
            checkbox.addEventListener('change', (e) => {
                const id = e.target.dataset.id;
                const checked = e.target.checked;
                const notif = (state.database.notifications || []).find(n => n.id === id);
                if (notif) {
                    notif.active = checked;
                    notif.enabled = checked;
                    saveData();
                    rescheduleSingleReminder(notif);
                    renderNotifications();
                }
            });
        });

        notificationsListEl.querySelectorAll('.btn-edit-notif').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const id = e.currentTarget.dataset.id;
                const notif = (state.database.notifications || []).find(n => n.id === id);
                if (notif) {
                    openNotificationModal(notif);
                }
            });
        });

        notificationsListEl.querySelectorAll('.btn-delete-notif').forEach(btn => {
            btn.addEventListener('click', async (e) => {
                const id = e.currentTarget.dataset.id;
                if (confirm('Удалить это уведомление?')) {
                    const notif = (state.database.notifications || []).find(n => n.id === id);
                    if (notif) {
                        notif.enabled = false;
                        await rescheduleSingleReminder(notif);
                    }
                    state.database.notifications = (state.database.notifications || []).filter(n => n.id !== id);
                    saveData();
                    renderNotifications();
                }
            });
        });
    }



    // Native Offline Notifications & Smart Recalculation (Capacitor)
    const LocalNotifications = (window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.LocalNotifications) || (window.Capacitor && window.Capacitor.registerPlugin ? window.Capacitor.registerPlugin('LocalNotifications') : null);

    function getNextTwoTriggerDates(dayOfMonth, hour, minute, daysBefore) {
        const now = new Date();
        const year = now.getFullYear();
        const month = now.getMonth();

        const getValidDate = (y, m, d, h, min, subDays) => {
            const daysInMonth = new Date(y, m + 1, 0).getDate();
            const targetDay = Math.min(Math.max(1, d), daysInMonth);
            const dateObj = new Date(y, m, targetDay, h, min, 0, 0);
            if (subDays > 0) {
                dateObj.setDate(dateObj.getDate() - subDays);
            }
            return dateObj;
        };

        let y1 = year;
        let m1 = month;
        let date1 = getValidDate(y1, m1, dayOfMonth, hour, minute, daysBefore);

        if (date1.getTime() <= now.getTime()) {
            m1++;
            if (m1 > 11) {
                m1 = 0;
                y1++;
            }
            date1 = getValidDate(y1, m1, dayOfMonth, hour, minute, daysBefore);
        }

        let y2 = y1;
        let m2 = m1 + 1;
        if (m2 > 11) {
            m2 = 0;
            y2++;
        }
        let date2 = getValidDate(y2, m2, dayOfMonth, hour, minute, daysBefore);

        return [date1, date2];
    }
    // Fallback and plugin initialization logic with permissions
    async function initAppPlugins() {
        const StatusBar = getCapPlugin('StatusBar');
        const NavigationBar = getCapPlugin('NavigationBar');

        if (StatusBar) {
            try {
                await StatusBar.setOverlaysWebView({ overlay: false });
                await StatusBar.setBackgroundColor({ color: '#0d1117' });
                await StatusBar.setStyle({ style: 'DARK' });
            } catch (e) {
                console.error('StatusBar error:', e);
            }
        } else if (window.StatusBar) {
            try {
                StatusBar.overlaysWebView(false);
                StatusBar.backgroundColorByHexString('#0d1117');
                StatusBar.styleLightContent();
            } catch (e) {
                console.error(e);
            }
        }

        if (NavigationBar) {
            try {
                await NavigationBar.setColor({ color: '#161b22', darkButtons: false });
            } catch (e) {
                console.error('NavigationBar error:', e);
            }
        } else if (window.NavigationBar) {
            try {
                NavigationBar.setNavigationBarColor({ color: '#161b22', darkButtons: false });
            } catch (e) {
                console.error(e);
            }
        }

        if (LocalNotifications) {
            try {
                const perm = await LocalNotifications.checkPermissions();
                if (perm.display !== 'granted') {
                    await LocalNotifications.requestPermissions();
                }

                if (LocalNotifications.checkExactNotificationSetting) {
                    const exact = await LocalNotifications.checkExactNotificationSetting();
                    if (exact.exact_alarm !== 'granted') {
                        if (LocalNotifications.changeExactNotificationSetting) {
                            await LocalNotifications.changeExactNotificationSetting();
                        }
                    }
                }

                await refreshExpiredRemindersOnStart();
            } catch (notifErr) {
                console.error('LocalNotifications initialization error:', notifErr);
            }
        }
    }

    setTimeout(() => {
        initAppPlugins();
    }, 1000);

    setTimeout(async () => {
        if (LocalNotifications && LocalNotifications.checkPermissions) {
            const p = await LocalNotifications.checkPermissions();
            if (p.display !== 'granted') {
                await LocalNotifications.requestPermissions();
            }
        }
    }, 1000);


    // Notifications Logic & State
    let notifMode = 'article'; // 'article' or 'custom'
    let notifSelectedCategory = '';
    let notifAdvanceDays = [0]; // Array of selected advance days
    let editingNotifId = null;

    function getRealCurrentMonthKey() {
        const now = new Date();
        return getMonthKey(now.getFullYear(), now.getMonth());
    }

    function getRealCurrentCalendarMonthPlan(categoryName) {
        const realKey = getRealCurrentMonthKey();
        const mData = state.database[realKey];
        if (!mData || !mData.plans) return null;
        const planVal = mData.plans[`expense_${categoryName}`];
        if (planVal !== undefined && planVal !== '' && !isNaN(planVal)) {
            return Number(planVal);
        }
        return null;
    }

    function openNotificationModal(editNotif = null) {
        const titleEl = document.getElementById('notification-modal-title');
        const editIdInput = document.getElementById('notification-edit-id');
        const dayInput = document.getElementById('notif-day');
        const timeInput = document.getElementById('notif-time');
        const customNameInput = document.getElementById('notif-custom-name');
        const customAmountInput = document.getElementById('notif-custom-amount');

        if (editNotif) {
            titleEl.textContent = 'Редактировать уведомление';
            editIdInput.value = editNotif.id;
            notifMode = editNotif.mode || 'article';
            dayInput.value = editNotif.day || 1;
            timeInput.value = editNotif.time || '10:00';
            notifAdvanceDays = Array.isArray(editNotif.advanceDays) ? [...editNotif.advanceDays] : [0];

            if (notifMode === 'article') {
                notifSelectedCategory = editNotif.category || '';
            } else {
                customNameInput.value = editNotif.name || '';
                customAmountInput.value = editNotif.amount !== undefined ? editNotif.amount : '';
            }
        } else {
            titleEl.textContent = 'Новое уведомление';
            editIdInput.value = '';
            notifMode = 'article';
            dayInput.value = 1;
            timeInput.value = '10:00';
            notifAdvanceDays = [0];
            notifSelectedCategory = '';
            customNameInput.value = '';
            customAmountInput.value = '';
        }

        document.querySelectorAll('.notif-mode-btn').forEach(btn => {
            if (btn.dataset.mode === notifMode) {
                btn.classList.add('active');
            } else {
                btn.classList.remove('active');
            }
        });

        updateNotifModeUI();
        updateNotifChipsUI();
        openModal('modal-notification');
    }

    function renderNotifCategoriesTags() {
        const realKey = getRealCurrentMonthKey();
        const mData = state.database[realKey];
        const expenseCategories = (mData && mData.categories && mData.categories.expense) ? mData.categories.expense : [];
        const container = document.getElementById('notif-categories-tags');
        container.innerHTML = '';

        if (expenseCategories.length === 0) {
            container.innerHTML = `<div class="empty-notice">Нет статей расходов в реальном текущем месяце. Добавьте их во вкладке «Статьи».</div>`;
            notifSelectedCategory = '';
            document.getElementById('notif-article-plan-display').value = 'План не задан';
            return;
        }

        if (!expenseCategories.includes(notifSelectedCategory)) {
            notifSelectedCategory = expenseCategories[0];
        }

        expenseCategories.forEach(cat => {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = `tag-btn ${cat === notifSelectedCategory ? 'selected' : ''}`;
            btn.textContent = cat;
            btn.addEventListener('click', () => {
                notifSelectedCategory = cat;
                document.querySelectorAll('#notif-categories-tags .tag-btn').forEach(b => b.classList.remove('selected'));
                btn.classList.add('selected');
                updateNotifArticlePlanDisplay();
            });
            container.appendChild(btn);
        });

        updateNotifArticlePlanDisplay();
    }

    function updateNotifArticlePlanDisplay() {
        const displayInput = document.getElementById('notif-article-plan-display');
        if (notifMode !== 'article' || !notifSelectedCategory) {
            displayInput.value = 'План не задан';
            return;
        }
        const planVal = getRealCurrentCalendarMonthPlan(notifSelectedCategory);
        if (planVal !== null && planVal > 0) {
            displayInput.value = formatMoney(planVal);
        } else {
            displayInput.value = 'План не задан (0 ₽)';
        }
    }

    function updateNotifChipsUI() {
        document.querySelectorAll('.advance-chip').forEach(btn => {
            const days = parseInt(btn.dataset.days);
            if (notifAdvanceDays.includes(days)) {
                btn.classList.add('selected');
            } else {
                btn.classList.remove('selected');
            }
        });
    }
    function updateNotifModeUI() {
        const articleSec = document.getElementById('notif-mode-article-section');
        const customSec = document.getElementById('notif-mode-custom-section');

        if (notifMode === 'article') {
            articleSec.style.display = 'block';
            customSec.style.display = 'none';
            renderNotifCategoriesTags();
        } else {
            articleSec.style.display = 'none';
            customSec.style.display = 'block';
        }
    }

    document.querySelectorAll('.notif-mode-btn').forEach(btn => {
        btn.addEventListener('click', (e) => {
            document.querySelectorAll('.notif-mode-btn').forEach(b => b.classList.remove('active'));
            e.currentTarget.classList.add('active');
            notifMode = e.currentTarget.dataset.mode;
            updateNotifModeUI();
        });
    });

    document.querySelectorAll('.advance-chip').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const days = parseInt(e.currentTarget.dataset.days);
            const idx = notifAdvanceDays.indexOf(days);
            if (idx > -1) {
                if (notifAdvanceDays.length > 1) {
                    notifAdvanceDays.splice(idx, 1);
                } else {
                    return;
                }
            } else {
                notifAdvanceDays.push(days);
                notifAdvanceDays.sort((a, b) => a - b);
            }
            updateNotifChipsUI();
        });
    });
    const notificationForm = document.getElementById('notification-form');
    if (notificationForm) {
        notificationForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const editId = document.getElementById('notification-edit-id').value;
            const dayVal = parseInt(document.getElementById('notif-day').value);
            const timeVal = document.getElementById('notif-time').value;

            if (isNaN(dayVal) || dayVal < 1 || dayVal > 31) {
                alert('Введите корректный день платежа от 1 до 31.');
                return;
            }

            if (!timeVal) {
                alert('Укажите время уведомления.');
                return;
            }

            if (!state.database.notifications) {
                state.database.notifications = [];
            }

            let notifData = {
                id: editId || ('notif_' + Date.now() + '_' + Math.random().toString(36).substr(2, 5)),
                active: true,
                mode: notifMode,
                day: dayVal,
                time: timeVal,
                advanceDays: [...notifAdvanceDays]
            };

            if (notifMode === 'article') {
                if (!notifSelectedCategory) {
                    alert('Выберите статью расхода.');
                    return;
                }
                notifData.category = notifSelectedCategory;
            } else {
                const nameVal = document.getElementById('notif-custom-name').value.trim();
                const amountVal = parseFloat(document.getElementById('notif-custom-amount').value);
                if (!nameVal) {
                    alert('Введите название платежа.');
                    return;
                }
                if (isNaN(amountVal) || amountVal < 0) {
                    alert('Введите корректную сумму.');
                    return;
                }
                notifData.name = nameVal;
                notifData.amount = amountVal;
            }

            if (editId) {
                const index = state.database.notifications.findIndex(n => n.id === editId);
                if (index > -1) {
                    notifData.active = state.database.notifications[index].active;
                    notifData.enabled = state.database.notifications[index].enabled !== false;
                    state.database.notifications[index] = notifData;
                } else {
                    notifData.enabled = true;
                    state.database.notifications.push(notifData);
                }
                saveData();
                try {
                    await rescheduleSingleReminder(notifData);
                } catch (rescheduleErr) {
                    console.error('Error rescheduling notification:', rescheduleErr);
                }
                closeModal('modal-notification');
                renderNotifications();
            } else {
                notifData.enabled = true;
                state.database.notifications.push(notifData);
                saveData();
                try {
                    await rescheduleSingleReminder(notifData);
                } catch (rescheduleErr) {
                    console.error('Error rescheduling notification:', rescheduleErr);
                }
                closeModal('modal-notification');
                renderNotifications();
            }

    // Diagnostic status without alert
            const checkAndShowStatus = async () => {
                try {
                    if (window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.LocalNotifications) {
                        const pending = await window.Capacitor.Plugins.LocalNotifications.getPending();
                        console.log('Scheduled notifications count:', pending && pending.notifications ? pending.notifications.length : 0);
                    }
                } catch (e) {
                    console.warn('Error checking scheduled notifications:', e);
                }
            };

            setTimeout(checkAndShowStatus, 400);
        });
    }
    const exportDeviceBackupBtn = document.getElementById('export-device-backup-btn');
    const exportShareBackupBtn = document.getElementById('export-share-backup-btn');
    const importBackupBtn = document.getElementById('import-backup-btn');
    const importFileInput = document.getElementById('import-file-input');

    if (exportDeviceBackupBtn) {
        exportDeviceBackupBtn.addEventListener('click', async () => {
            try {
                const dataString = JSON.stringify(state.database, null, 2);
                const todayStr = new Date().toISOString().slice(0, 10);
                const filename = `CashFlow_backup_${todayStr}.json`;

                const Filesystem = getCapPlugin('Filesystem');
                if (Filesystem && Filesystem.writeFile) {
                    try {
                        if (Filesystem.requestPermissions) {
                            await Filesystem.requestPermissions();
                        }
                    } catch (permErr) {
                        console.warn('Filesystem requestPermissions warning:', permErr);
                    }

                    const Directory = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.Filesystem && window.Capacitor.Plugins.Filesystem.Directory ? window.Capacitor.Plugins.Filesystem.Directory : { Documents: 'DOCUMENTS', Data: 'DATA' };
                    
                    await Filesystem.writeFile({
                        path: filename,
                        data: dataString,
                        directory: Directory.Documents || 'DOCUMENTS',
                        encoding: 'utf8'
                    });

                    alert('Бэкап сохранён в папку Документы');
                    closeModal('modal-backup');
                    return;
                }

                const blob = new Blob([dataString], { type: 'application/json' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = filename;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                setTimeout(() => URL.revokeObjectURL(url), 1000);
                alert('Бэкап сохранён в папку Документы');
                closeModal('modal-backup');
            } catch (e) {
                console.error('Export device backup failed:', e);
                alert('Не удалось сохранить бэкап: ' + (e.message || e));
            }
        });
    }

    if (exportShareBackupBtn) {
        exportShareBackupBtn.addEventListener('click', async () => {
            try {
                const dataString = JSON.stringify(state.database, null, 2);
                const todayStr = new Date().toISOString().slice(0, 10);
                const filename = `CashFlow_backup_${todayStr}.json`;

                const Share = getCapPlugin('Share');
                const Filesystem = getCapPlugin('Filesystem');

                if (Share && Share.share && Filesystem && Filesystem.writeFile) {
                    const Directory = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.Filesystem && window.Capacitor.Plugins.Filesystem.Directory ? window.Capacitor.Plugins.Filesystem.Directory : { Cache: 'CACHE', Documents: 'DOCUMENTS' };
                    
                    const writeResult = await Filesystem.writeFile({
                        path: filename,
                        data: dataString,
                        directory: Directory.Cache || 'CACHE',
                        encoding: 'utf8'
                    });

                    let fileUri = writeResult.uri;
                    if (!fileUri && Filesystem.getUri) {
                        const uriResult = await Filesystem.getUri({
                            directory: Directory.Cache || 'CACHE',
                            path: filename
                        });
                        fileUri = uriResult.uri;
                    }

                    await Share.share({
                        title: 'Резервная копия бюджета',
                        text: `Резервная копия приложения «Личный Бюджет» от ${todayStr}`,
                        url: fileUri,
                        dialogTitle: 'Отправить бэкап'
                    });
                    closeModal('modal-backup');
                    return;
                }

                const blob = new Blob([dataString], { type: 'application/json' });
                if (navigator.share && navigator.canShare) {
                    const file = new File([blob], filename, { type: 'application/json' });
                    const shareData = {
                        files: [file],
                        title: 'Резервная копия бюджета',
                        text: `Резервная копия приложения «Личный Бюджет» от ${todayStr}`
                    };
                    if (navigator.canShare(shareData)) {
                        try {
                            await navigator.share(shareData);
                            closeModal('modal-backup');
                            return;
                        } catch (err) {
                            if (err.name !== 'AbortError') {
                                console.warn('Share API failed, falling back to download:', err);
                            } else {
                                return;
                            }
                        }
                    }
                }

                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = filename;
                document.body.appendChild(a);
                a.click();
                document.body.removeChild(a);
                setTimeout(() => URL.revokeObjectURL(url), 1000);
                closeModal('modal-backup');
            } catch (e) {
                console.error('Export share backup failed:', e);
                alert('Не удалось отправить бэкап: ' + (e.message || e));
            }
        });
    }


    if (importBackupBtn && importFileInput) {
        importBackupBtn.addEventListener('click', () => {
            if (confirm('Внимание! Загрузка резервной копии перезапишет текущие данные приложения. Продолжить?')) {
                importFileInput.value = '';
                importFileInput.click();
            }
        });

        importFileInput.addEventListener('change', (e) => {
            const file = e.target.files && e.target.files[0];
            if (!file) return;

            const reader = new FileReader();
            reader.onload = async (event) => {
                try {
                    const content = event.target.result;
                    let parsed;
                    try {
                        parsed = JSON.parse(content);
                    } catch (jsonErr) {
                        throw new Error('Некорректный формат JSON: ' + jsonErr.message);
                    }

                    if (!parsed || typeof parsed !== 'object') {
                        throw new Error('Загруженный файл не содержит корректный объект данных.');
                    }

                    let targetData = parsed;
                    if (parsed.budget_app_data && typeof parsed.budget_app_data === 'object') {
                        targetData = parsed.budget_app_data;
                    } else if (parsed.database && typeof parsed.database === 'object') {
                        targetData = parsed.database;
                    }

                    // Validate that targetData has at least some valid month keys or structure (e.g. YYYY-MM or category/operations)
                    let keys = Object.keys(targetData);
                    if (keys.length === 0) {
                        throw new Error('Файл не содержит данных о бюджете.');
                    }

                    // Check if keys look like YYYY-MM or if values contain categories/operations
                    let isValidStructure = keys.some(k => /^\d{4}-\d{2}$/.test(k) || (targetData[k] && (targetData[k].categories || targetData[k].operations)));
                    if (!isValidStructure) {
                        throw new Error('Структура данных в файле не соответствует формату приложения «Личный Бюджет».');
                    }

                    state.database = targetData;
                    saveData();
                    ensureMonthExists(state.currentYear, state.currentMonth);
                    const restoredNotifs = state.database.notifications || [];
                    for (const n of restoredNotifs) {
                        await rescheduleSingleReminder(n);
                    }

                    renderCurrentView();
                    alert('Резервная копия успешно восстановлена');
                    closeModal('modal-backup');
                } catch (err) {
                    console.error('Import backup failed:', err);
                    alert('Ошибка при чтении файла: ' + (err.message || 'файл поврежден или имеет неверный формат.'));
                }
            };
            reader.onerror = () => {
                alert('Не удалось прочитать выбранный файл.');
            };
            reader.readAsText(file);
        });
    }

    // Autonomous Smooth Wave Animation for Cologne Barcode on Articles Tab
    const cologneBars = document.querySelectorAll('.cologne-bar');
    if (cologneBars.length > 0) {
        cologneBars.forEach((bar, index) => {
            bar.style.animation = `cologneWaveAnim 3.2s ease-in-out infinite`;
            bar.style.animationDelay = `${index * 0.12}s`;
        });
    }

});