const list = document.querySelector('#products');
const editor = document.querySelector('#editor');
const fields = editor.querySelector('fieldset');
const input = document.querySelector('#amount');
const unit = document.querySelector('#unit');
const always = document.querySelector('#always');
const add = document.querySelector('#add');
const newName = document.querySelector('#new-name');
const units = {G: 'г', KG: 'кг', ML: 'мл', L: 'л', PCS: 'шт.'};
const stocks = new Map();
let products = [];
let selected;
let dirty = false;

function message(text, error = false) {
    const status = document.querySelector('#status');
    status.textContent = text;
    status.classList.toggle('error', error);
}

async function request(path, method = 'GET', body) {
    const response = await fetch('/api/v1/' + path, {
        method,
        headers: body ? {'Content-Type': 'application/json'} : {},
        body: JSON.stringify(body)
    });
    const result = await response.json();
    if (!response.ok) {
        throw new Error(result.errors?.[0]?.message || result.detail || 'Ошибка запроса');
    }
    return result;
}

function renderList() {
    list.replaceChildren();
    for (const product of products) {
        const stock = stocks.get(product.id);
        const summary = [];
        if (stock?.amount != null) summary.push(stock.amount + ' ' + units[stock.unit]);
        if (stock?.alwaysAtHome) summary.push('Всегда есть дома');
        const item = document.createElement('li');
        const button = document.createElement('button');
        button.textContent = product.name;
        button.setAttribute('aria-pressed', String(selected?.id === product.id));
        const details = document.createElement('small');
        details.textContent = summary.join(' · ') || 'Нет запасов';
        button.append(details);
        button.onclick = () => {
            if (selected?.id === product.id || !canSwitch()) return;
            selectProduct(product);
            message('');
        };
        item.append(button);
        list.append(item);
    }
}

function canSwitch() {
    return !dirty || confirm('Переключиться на другой продукт без сохранения изменений?');
}

function selectProduct(product) {
    selected = product;
    const stock = stocks.get(product.id);
    document.querySelector('#selected').textContent = product.name;
    editor.reset();
    input.value = stock?.amount ?? '';
    unit.value = stock?.unit ?? '';
    always.checked = stock?.alwaysAtHome ?? false;
    dirty = false;
    renderList();
}

function setBusy(busy) {
    fields.disabled = busy || !selected;
    add.querySelector('button').disabled = busy;
    newName.disabled = busy;
    list.inert = busy;
}

editor.oninput = () => {
    dirty = true;
    message('');
};

document.querySelector('#clear').onclick = () => {
    input.value = '';
    unit.value = '';
    dirty = true;
    message('Нажми «Сохранить», чтобы убрать количество.');
};

editor.onsubmit = async event => {
    event.preventDefault();
    const amount = input.value.trim().replace(',', '.');
    if (amount && !/^[0-9]{1,9}(\.[0-9]{1,6})?$/.test(amount)) {
        message('Введи неотрицательное число до 9 цифр перед запятой и до 6 после.', true);
        input.focus();
        return;
    }
    if (amount && !unit.value) {
        message('Выбери единицу измерения.', true);
        unit.focus();
        return;
    }
    setBusy(true);
    try {
        const saved = await request('stock/' + selected.id, 'PUT', {
            amount: amount || null, unit: amount ? unit.value : null, alwaysAtHome: always.checked
        });
        stocks.set(selected.id, saved);
        selectProduct(selected);
        message('Запасы сохранены.');
    } catch (error) {
        message('Не удалось сохранить запасы. ' + error.message, true);
    } finally {
        setBusy(false);
    }
};

add.onsubmit = async event => {
    event.preventDefault();
    if (!newName.value.trim() || !canSwitch()) return;
    setBusy(true);
    try {
        const product = await request('products', 'POST', {name: newName.value.trim()});
        products.push(product);
        products.sort((a, b) => a.name.localeCompare(b.name, 'ru'));
        add.reset();
        selectProduct(product);
        list.querySelector('[aria-pressed=true]').scrollIntoView({block: 'nearest'});
        message('Продукт добавлен.');
    } catch (error) {
        message('Не удалось добавить продукт. ' + error.message, true);
    } finally {
        setBusy(false);
    }
};

async function loadStock() {
    setBusy(true);
    try {
        const [catalog, saved] = await Promise.all([request('products'), request('stock')]);
        products = catalog;
        for (const stock of saved) stocks.set(stock.productId, stock);
        if (products.length) selectProduct(products[0]);
        message(products.length ? '' : 'Добавь первый продукт, чтобы указать запасы.');
        setBusy(false);
    } catch {
        message('Не удалось загрузить запасы. Проверь подключение и обнови страницу.', true);
    }
}

loadStock();
