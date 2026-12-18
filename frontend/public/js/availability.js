import {request} from "./api.js";
import {formatRecipeQuantity} from "./recipe-facts.js";

const units = {G: "г", KG: "кг", ML: "мл", L: "л", PCS: "шт."};
const groups = [["G", "KG"], ["ML", "L"], ["PCS"]];
const factor = {G: 1, KG: 1000, ML: 1, L: 1000, PCS: 1};

function node(tag, text, className = "") {
    const element = document.createElement(tag);
    element.className = className;
    element.textContent = text;
    return element;
}

// Для пересчёта по ингредиенту берём количества из /scale, включая дробные порции.
// В /availability одинаковые продукты уже объединены по виду измерения.
function scaledItem(item, ingredients) {
    const compatible = groups.find(group => group.includes(item.unit));
    const sum = ingredients.filter(i => i.productId === item.productId && !i.toTaste && compatible.includes(i.unit))
        .reduce((total, i) => total + i.amount * factor[i.unit], 0);
    const required = Number((sum / factor[item.unit]).toPrecision(15));
    const missing = item.alwaysAtHome ? 0 : Math.max(0, required - item.available);
    return {...item, required, missing};
}

function stockRow(item) {
    const row = document.createElement("tr");
    const link = node("a", item.productName);
    link.href = "/stock.html?productId=" + item.productId;
    link.title = "Изменить запас";
    const name = node("th", "");
    name.scope = "row";
    name.append(link);
    const quantity = value => formatRecipeQuantity(value, true) + " " + units[item.unit];
    row.append(name, node("td", quantity(item.required)),
        node("td", item.alwaysAtHome ? "Всегда" : quantity(item.available)),
        node("td", item.missing > 0 ? quantity(item.missing) : "—", item.missing > 0 ? "shortage" : ""));
    return row;
}

export function availabilityPanel(recipeId, useServings) {
    const result = document.querySelector("#stock-result");
    const useMaximum = document.querySelector("#use-maximum");
    let pending;

    function render(items, maximum, servings) {
        const limit = items.filter(item => !item.alwaysAtHome && item.maxServings === maximum);
        const names = [...new Set(limit.map(item => item.productName))];
        const enough = items.every(item => item.missing === 0);
        result.replaceChildren();
        if (!items.length) {
            result.append(node("p", "Все ингредиенты указаны по вкусу. Рассчитать число порций нельзя."));
            return;
        }
        if (maximum === null) {
            result.append(node("p", "Все продукты с указанным количеством отмечены «Всегда есть дома»."));
        } else {
            const title = node("p", "Полных порций из запасов", "stock-maximum");
            title.prepend(node("strong", formatRecipeQuantity(maximum, true)));
            result.append(title, node("p", "Первыми закончатся " + names.join(", "), "stock-limit"));
        }
        const summary = enough ? "Всего хватает." : "Нужно докупить продукты.";
        result.append(node("p", "Порции · " + formatRecipeQuantity(servings, true) + ". " + summary, "stock-summary"));
        const table = node("table", "", "stock-breakdown");
        const header = table.createTHead().insertRow();
        for (const text of ["Продукт", "Нужно", "Дома", "Купить"]) header.append(node("th", text));
        table.createTBody().append(...items.map(stockRow));
        result.append(table);
        if (maximum > 0 && maximum !== servings) {
            useMaximum.textContent = "Пересчитать на максимум · " + formatRecipeQuantity(maximum, true);
            useMaximum.onclick = () => useServings(maximum);
            useMaximum.hidden = false;
        }
    }

    return async function refresh(preview, byIngredient) {
        pending?.abort();
        const controller = new AbortController();
        pending = controller;
        useMaximum.hidden = true;
        result.textContent = "Проверяем запасы…";
        try {
            const query = byIngredient ? "" : "?servings=" + preview.servings;
            const response = await request("/api/v1/recipes/" + recipeId + "/availability" + query,
                {signal: controller.signal});
            const {ingredients, maxServings} = await response.json();
            if (controller.signal.aborted) return;
            const items = byIngredient ? ingredients.map(item => scaledItem(item, preview.ingredients)) : ingredients;
            render(items, maxServings, preview.servings);
        } catch (error) {
            if (controller.signal.aborted) return;
            const retry = node("button", "Повторить", "text-button");
            retry.type = "button";
            retry.onclick = () => refresh(preview, byIngredient);
            result.replaceChildren(node("p", "Не удалось проверить запасы."), retry);
        }
    };
}
