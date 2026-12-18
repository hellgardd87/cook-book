import {servingsControl} from "./servings.js";

const $ = selector => document.querySelector(selector);
const api = "/api/v1/plan";
const editor = $("#editor");
const mode = $("#mode");
const amount = $("#amount");
const portions = $("#portions");
const syncButtons = servingsControl(portions);
const unit = $("#unit");
const units = {G: "г", KG: "кг", ML: "мл", L: "л", PCS: "шт."};
const number = new Intl.NumberFormat("ru-RU", {maximumSignificantDigits: 15});
const included = new Set();
let dishes = [];
let recipe;
let copyText = "";

function element(tag, text, className = "") {
    const node = document.createElement(tag);
    node.className = className;
    node.textContent = text;
    return node;
}

async function request(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const problem = await response.json().catch(() => ({}));
        throw new Error(problem.errors?.[0]?.message || problem.detail || "Не удалось выполнить запрос.");
    }
    if (response.status !== 204) return response.json();
}

function showDish(dish) {
    const row = element("li", "", "dish");
    const info = element("div", "");
    const link = element("a", dish.title, "dish-title");
    link.href = "/recipe.html?id=" + dish.recipeId;
    const count = portions.cloneNode();
    count.removeAttribute("id");
    count.value = dish.servings;
    const controls = element("div", "Порции", "dish-portions");
    controls.append(count);
    info.append(link, controls);
    const sync = servingsControl(count);
    count.oninput = async () => {
        const servings = count.valueAsNumber;
        count.value = dish.servings;
        sync();
        await saveDish(dish.recipeId, {servings});
    };
    const actions = element("div", "", "actions");
    const edit = element("button", "Изменить");
    const remove = element("button", "Убрать");
    edit.onclick = () => openEditor(dish.recipeId);
    remove.onclick = () => update(dish.recipeId, {method: "DELETE"});
    actions.append(edit, remove);
    row.append(info, actions);
    return row;
}

function productRow(product) {
    const row = element("tr", "");
    row.append(element("td", product.productName));
    for (const value of [product.required, product.available, product.missing]) {
        row.append(element("td", number.format(value) + " " + units[product.unit]));
    }
    return row;
}

function stapleChoice(product) {
    const label = element("label", "");
    const checkbox = document.createElement("input");
    checkbox.type = "checkbox";
    checkbox.className = "checkbox checkbox-sm";
    checkbox.checked = !product.excluded;
    checkbox.onchange = async () => {
        if (checkbox.checked) included.add(product.productId);
        else included.delete(product.productId);
        await loadPlan();
    };
    label.append(checkbox, product.productName);
    return label;
}

function showProducts(products) {
    const active = products.filter(product => !product.excluded);
    const measured = active.filter(product => !product.toTaste);
    const taste = active.filter(product => product.toTaste);
    const staples = new Map(products.filter(p => p.alwaysAtHome).map(p => [p.productId, p]));
    $("#products").replaceChildren(...measured.map(productRow));
    $("table").hidden = !measured.length;
    $("#taste").hidden = !taste.length;
    $("#taste p").textContent = taste.map(p => p.productName).join(", ");
    $("#staples").hidden = !staples.size;
    $("#choices").replaceChildren(...Array.from(staples.values(), stapleChoice));

    const lines = measured.filter(p => p.missing > 0)
        .map(p => p.productName + " — " + number.format(p.missing) + " " + units[p.unit]);
    for (const product of taste) lines.push(product.productName + " — по вкусу");
    copyText = lines.join("\n");
    $("#copy").disabled = !copyText;
    $("#manual-copy").hidden = true;
    $("#summary").textContent = !dishes.length ? "Здесь появятся продукты для выбранных блюд."
        : !lines.length ? "Докупить ничего не нужно."
        : "Позиций для покупки — " + lines.length + ". Запасы учтены один раз.";
}

async function loadPlan() {
    const query = new URLSearchParams();
    for (const id of included) query.append("includeProductIds", id);
    $(".plan-grid").inert = true;
    $("#status").textContent = "";
    try {
        const plan = await request(api + "?" + query);
        dishes = plan.dishes;
        $("#dishes").replaceChildren(...dishes.map(showDish));
        $("#dish-count").textContent = dishes.length;
        $("#empty").hidden = dishes.length > 0;
        showProducts(plan.products);
        $(".plan-grid").hidden = false;
        return true;
    } catch (error) {
        $(".plan-grid").hidden = true;
        $("#status").textContent = error.message + " Обнови страницу, чтобы повторить.";
        return false;
    } finally {
        $(".plan-grid").inert = false;
    }
}

function saveDish(id, payload) {
    return update(id, {method: "PUT", headers: {"Content-Type": "application/json"}, body: JSON.stringify(payload)});
}

async function update(id, options) {
    $("#save").disabled = true;
    $("#cancel").disabled = true;
    $(".plan-grid").inert = true;
    try {
        await request(api + "/" + id, options);
        editor.close();
        await loadPlan();
    } catch (error) {
        $(editor.open ? "#error" : "#status").textContent = error.message;
    } finally {
        $("#save").disabled = false;
        $("#cancel").disabled = false;
        $(".plan-grid").inert = false;
    }
}

function changeMode() {
    const selected = recipe.ingredients.find(i => String(i.id) === mode.value);
    $(".plan-quantity").hidden = amount.disabled = !selected;
    $("#portion-field").hidden = mode.value !== "";
    $("#save").disabled = !selected && !Number.isInteger(portions.valueAsNumber);
    if (selected) {
        const compatible = [["G", "KG"], ["ML", "L"], ["PCS"]].find(group => group.includes(selected.unit));
        unit.replaceChildren(...compatible.map(key => new Option(units[key], key)));
        unit.value = selected.unit;
        amount.value = selected.amount;
    }
}

async function openEditor(id) {
    $(".plan-grid").inert = true;
    try {
        recipe = await request("/api/v1/recipes/" + id);
        const current = dishes.find(dish => dish.recipeId === recipe.id);
        $("#dish-title").textContent = recipe.title;
        $("#original").textContent = "Порций по рецепту — " + recipe.servings
            + (current ? ". Сейчас в плане — " + number.format(current.servings) : "");
        $("#save").textContent = current ? "Сохранить" : "Добавить в план";
        mode.replaceChildren(new Option("Количеству порций", ""));
        portions.value = current?.servings ?? recipe.servings;
        syncButtons();
        for (const ingredient of recipe.ingredients) {
            if (!ingredient.toTaste) {
                const label = ingredient.productName + " · " + number.format(ingredient.amount) + " " + units[ingredient.unit];
                mode.add(new Option(label, ingredient.id));
            }
        }
        changeMode();
        $("#error").textContent = "";
        editor.showModal();
    } catch (error) {
        $("#status").textContent = error.message;
    } finally {
        $(".plan-grid").inert = false;
    }
}

mode.onchange = changeMode;
portions.oninput = changeMode;
$("#cancel").onclick = () => editor.close();
editor.oncancel = event => { if ($("#cancel").disabled) event.preventDefault(); };
$("#editor form").onsubmit = event => {
    event.preventDefault();
    const payload = mode.value
        ? {ingredientId: Number(mode.value), amount: amount.value, unit: unit.value}
        : {servings: portions.valueAsNumber};
    saveDish(recipe.id, payload);
};

$("#copy").onclick = async () => {
    try {
        await navigator.clipboard.writeText(copyText);
        $("#status").textContent = "Список покупок скопирован.";
    } catch {
        const manual = $("#manual-copy");
        manual.hidden = false;
        manual.value = copyText;
        manual.select();
        $("#status").textContent = "Скопируй выделенный текст вручную.";
    }
};

async function init() {
    const id = new URLSearchParams(location.search).get("recipeId");
    if (await loadPlan() && id && /^[1-9]\d*$/.test(id)) {
        history.replaceState(null, "", "/plan.html");
        await openEditor(id);
    }
}

window.addEventListener("pageshow", event => { if (event.persisted) loadPlan(); });
init();
