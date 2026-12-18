import {request} from "./api.js";
import {confirmAction} from "./confirm-action.js";

const list = document.querySelector("#products");
const empty = document.querySelector("#products-empty");
const search = document.querySelector("#product-search");
const filters = document.querySelector("#stock-filters");
const panels = document.querySelector("#stock-panels");
const loadStatus = document.querySelector("#load-status");
const retry = document.querySelector("#retry-stock");
const editor = document.querySelector("#editor");
const fields = editor.querySelector("fieldset");
const selectedTitle = document.querySelector("#selected");
const editorEmpty = document.querySelector("#editor-empty");
const stockStatus = document.querySelector("#stock-status");
const input = document.querySelector("#amount");
const unit = document.querySelector("#unit");
const always = document.querySelector("#always");
const openAdd = document.querySelector("#open-add");
const addDialog = document.querySelector("#add-dialog");
const add = document.querySelector("#add");
const addFields = add.querySelector("fieldset");
const addStatus = document.querySelector("#add-status");
const newName = document.querySelector("#new-name");
const units = {G: "г", KG: "кг", ML: "мл", L: "л", PCS: "шт."};
const byName = new Intl.Collator("ru-RU", {sensitivity: "base", numeric: true});
const quantityFormat = new Intl.NumberFormat("ru-RU", {maximumFractionDigits: 6});
const amountInputFormat = new Intl.NumberFormat("ru-RU", {maximumFractionDigits: 6, useGrouping: false});
const stocks = new Map();
let products = [];
let selected;
let dirty = false;
let busy = false;

function showStatus(element, text, error = false) {
    element.textContent = text;
    element.classList.toggle("error", error);
}

async function requestJson(path, method = "GET", body) {
    const response = await request(`/api/v1/${path}`, {
        method,
        headers: body ? {"Content-Type": "application/json"} : {},
        body: JSON.stringify(body)
    });
    return response.json();
}

function searchKey(value) {
    return value.toLocaleLowerCase("ru-RU").replaceAll("ё", "е");
}

function hasQuantity(stock) {
    return stock?.amount != null && Number(stock.amount) > 0;
}

function matchesStock(stock, filter) {
    const available = hasQuantity(stock) || stock?.alwaysAtHome === true;
    switch (filter) {
        case "available": return available;
        case "empty": return !available;
        case "always": return stock?.alwaysAtHome === true;
        default: return true;
    }
}

function stockSummary(stock) {
    const summary = document.createElement("span");
    summary.className = "stock-summary";
    if (hasQuantity(stock)) summary.append(`${quantityFormat.format(stock.amount)}\u00a0${units[stock.unit]}`);
    if (stock?.alwaysAtHome) {
        const flag = document.createElement("span");
        flag.className = "stock-always";
        flag.textContent = "Всегда есть дома";
        summary.append(flag);
    }
    if (!summary.hasChildNodes()) {
        summary.classList.add("stock-empty");
        summary.textContent = "Нет запасов";
    }
    return summary;
}

function productRow(product) {
    const item = document.createElement("li");
    const button = document.createElement("button");
    button.type = "button";
    button.className = "stock-row";
    button.dataset.productId = product.id;
    button.setAttribute("aria-pressed", String(selected?.id === product.id));
    const name = document.createElement("span");
    name.textContent = product.name;
    button.append(name, stockSummary(stocks.get(product.id)));
    button.addEventListener("click", async () => {
        if (selected?.id !== product.id) {
            if (!await canSwitch()) return;
            list.querySelector('[aria-pressed="true"]')?.setAttribute("aria-pressed", "false");
            button.setAttribute("aria-pressed", "true");
            selectProduct(product);
        }
        if (matchMedia("(max-width: 48rem)").matches) selectedTitle.focus();
    });
    item.append(button);
    return item;
}

function renderList() {
    const query = searchKey(search.value.trim());
    const filter = filters.querySelector("input:checked").value;
    const matching = products.filter(product => searchKey(product.name).includes(query)
        && matchesStock(stocks.get(product.id), filter));
    list.replaceChildren(...matching.map(productRow));
    list.hidden = matching.length === 0;
    empty.hidden = matching.length > 0;
    empty.textContent = products.length ? "Нет продуктов по выбранным условиям." : "Добавьте первый продукт, чтобы указать его запас.";
}

function renderFromTop() {
    renderList();
    list.scrollTop = 0;
}

async function canSwitch() {
    return !dirty || confirmAction("Сменить продукт?", "Несохранённые изменения запасов будут потеряны.", "Продолжить");
}

function selectProduct(product) {
    selected = product;
    const stock = stocks.get(product.id);
    selectedTitle.textContent = product.name;
    editor.hidden = false;
    editorEmpty.hidden = true;
    input.value = stock?.amount == null ? "" : amountInputFormat.format(stock.amount);
    unit.value = stock?.unit ?? "";
    always.checked = stock?.alwaysAtHome ?? false;
    dirty = false;
    fields.disabled = busy;
    showStatus(stockStatus, "");
}

function setBusy(next) {
    busy = next;
    fields.disabled = busy || !selected;
    openAdd.disabled = search.disabled = filters.disabled = addFields.disabled = busy;
    list.inert = busy;
}

search.addEventListener("input", renderFromTop);
filters.addEventListener("change", renderFromTop);
editor.addEventListener("input", () => {
    dirty = true;
    showStatus(stockStatus, "");
});
document.querySelector("#clear").addEventListener("click", () => {
    input.value = "";
    unit.value = "";
    dirty = true;
    showStatus(stockStatus, "Нажмите «Сохранить», чтобы убрать количество.");
});

editor.addEventListener("submit", async event => {
    event.preventDefault();
    if (busy || !selected) return;
    const amount = input.value.trim().replace(",", ".");
    if (amount && !/^[0-9]{1,9}(\.[0-9]{1,6})?$/.test(amount)) {
        showStatus(stockStatus, "Введите неотрицательное число до 9 цифр перед запятой и до 6 после.", true);
        input.focus();
        return;
    }
    if (amount && !unit.value) {
        showStatus(stockStatus, "Выберите единицу измерения.", true);
        unit.focus();
        return;
    }

    const body = {amount: amount || null, unit: amount ? unit.value : null, alwaysAtHome: always.checked};
    setBusy(true);
    try {
        stocks.set(selected.id, await requestJson(`stock/${selected.id}`, "PUT", body));
        selectProduct(selected);
        renderList();
        showStatus(stockStatus, "Запасы сохранены.");
    } catch (error) {
        showStatus(stockStatus, `Не удалось сохранить запасы. ${error.message}`, true);
    } finally {
        setBusy(false);
    }
});

openAdd.addEventListener("click", () => {
    add.reset();
    showStatus(addStatus, "");
    addDialog.showModal();
});
document.querySelector("#cancel-add").addEventListener("click", () => addDialog.close());
addDialog.addEventListener("cancel", event => {
    if (busy) event.preventDefault();
});
add.addEventListener("submit", async event => {
    event.preventDefault();
    if (busy) return;
    const name = newName.value.trim();
    if (!name) {
        showStatus(addStatus, "Введите название продукта.", true);
        newName.focus();
        return;
    }
    if (!await canSwitch()) return;

    setBusy(true);
    showStatus(addStatus, "Добавляем продукт…");
    try {
        const product = await requestJson("products", "POST", {name});
        products.push(product);
        products.sort((first, second) => byName.compare(first.name, second.name));
        search.value = "";
        filters.querySelector('[value="all"]').checked = true;
        selectProduct(product);
        renderList();
        const row = list.querySelector('[aria-pressed="true"]');
        const offset = row.getBoundingClientRect().top - list.getBoundingClientRect().top;
        list.scrollTop += offset - (list.clientHeight - row.offsetHeight) / 2;
        addDialog.close();
        showStatus(stockStatus, "Продукт добавлен.");
    } catch (error) {
        showStatus(addStatus, `Не удалось добавить продукт. ${error.message}`, true);
    } finally {
        setBusy(false);
        if (addDialog.open) newName.focus();
        else selectedTitle.focus({preventScroll: !matchMedia("(max-width: 48rem)").matches});
    }
});

async function loadStock() {
    setBusy(true);
    retry.hidden = true;
    showStatus(loadStatus, "Загружаем запасы…");
    try {
        const [catalog, saved] = await Promise.all([requestJson("products"), requestJson("stock")]);
        products = catalog.sort((first, second) => byName.compare(first.name, second.name));
        for (const stock of saved) stocks.set(stock.productId, stock);
        const productId = Number(new URLSearchParams(location.search).get("productId"));
        if (products.length) selectProduct(products.find(product => product.id === productId) ?? products[0]);
        renderList();
        panels.hidden = false;
        showStatus(loadStatus, "");
    } catch (error) {
        showStatus(loadStatus, `Не удалось загрузить запасы. ${error.message}`, true);
        retry.hidden = false;
    } finally {
        setBusy(false);
    }
}

retry.addEventListener("click", loadStock);
loadStock();
