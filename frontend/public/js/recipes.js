const PAGE_SIZE = 9;
const RECIPES_URL = "/api/v1/recipes";
const units = {G: "г", KG: "кг", ML: "мл", L: "л", PCS: "шт."};
const unitGroups = [["G", "KG"], ["ML", "L"], ["PCS"]];
const filterNames = ["q", "categoryIds", "equipmentIds", "maxTotalMinutes", "freezable"];
const numberFormat = new Intl.NumberFormat("ru-RU");
const quantityFormat = new Intl.NumberFormat("ru-RU", {maximumSignificantDigits: 15});

const form = document.querySelector("#catalog-filters");
const search = document.querySelector("#search");
const sort = document.querySelector("#catalog-sort");
const maxTime = document.querySelector("#max-time");
const freezable = document.querySelector("#freezable");
const categories = document.querySelector("#category-options");
const equipment = document.querySelector("#equipment-options");
const catalogStatus = document.querySelector("#catalog-status");
const catalogMessage = document.querySelector("#catalog-message");
const messageTitle = document.querySelector("#message-title");
const messageDetail = document.querySelector("#message-detail");
const retry = document.querySelector("#retry-catalog");
const results = document.querySelector("#catalog-results");
const recipes = document.querySelector("#recipe-list");
const template = document.querySelector("#recipe-template");
const pagination = document.querySelector("#catalog-pagination");
const previous = document.querySelector("#previous-page");
const next = document.querySelector("#next-page");
const pagePosition = document.querySelector("#page-position");
const preview = document.querySelector("#recipe-preview");
const previewTitle = document.querySelector("#preview-title");
const previewStatus = document.querySelector("#preview-status");
const previewContent = document.querySelector("#preview-content");
const scalingTemplate = document.querySelector("#recipe-scaling");
const editRecipe = document.querySelector("#edit-recipe");
const deleteRecipe = document.querySelector("#delete-recipe");

let currentQuery = new URLSearchParams(window.location.search);
let catalogRequest;
let previewRequest;

async function request(url, options) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const problem = await response.json().catch(() => null);
        throw new Error(problem?.errors?.[0]?.message ?? problem?.detail ?? "Попробуй ещё раз через несколько секунд.");
    }
    return response;
}

async function fetchJson(url, signal) {
    return (await request(url, {signal})).json();
}

function syncCheckboxes(container, name) {
    const selected = new Set(currentQuery.getAll(name).flatMap(value => value.split(",")));
    for (const input of container.querySelectorAll("input")) {
        input.checked = selected.has(input.value);
    }
}

function syncForm() {
    search.value = currentQuery.get("q") ?? "";
    maxTime.value = currentQuery.get("maxTotalMinutes") ?? "";
    freezable.value = currentQuery.get("freezable") ?? "";
    sort.value = currentQuery.get("sort") ?? "title,asc";
    if (!sort.value) sort.value = "title,asc";
    syncCheckboxes(categories, "categoryIds");
    syncCheckboxes(equipment, "equipmentIds");
}

async function loadOptions({container, url, name, emptyMessage}) {
    try {
        const entries = await fetchJson(url);
        const options = entries.map(({id, name: labelText}) => {
            const label = element("label", "", "filter-option");
            const input = document.createElement("input");
            input.type = "checkbox";
            input.className = "checkbox checkbox-sm";
            input.name = name;
            input.value = id;
            label.append(input, labelText);
            return label;
        });
        container.replaceChildren(...options);
        if (options.length === 0) {
            container.append(element("p", emptyMessage, "muted"));
        }
        syncCheckboxes(container, name);
    } catch (error) {
        const retryOptions = element("button", "Повторить", "btn btn-link text-button");
        retryOptions.type = "button";
        retryOptions.addEventListener("click", () => {
            container.replaceChildren(element("p", "Загружаем…", "muted"));
            loadOptions({container, url, name, emptyMessage});
        });
        container.replaceChildren(element("p", "Фильтр не загрузился.", "muted"), retryOptions);
    }
}

function element(tag, text, className) {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    return node;
}

function setQuery(query, replace = false) {
    currentQuery = query;
    const url = new URL(window.location.href);
    url.search = query.toString();
    if (url.href !== window.location.href) {
        if (replace) history.replaceState(null, "", url);
        else history.pushState(null, "", url);
    }
    loadCatalog();
}

function queryForPage(page) {
    const query = new URLSearchParams(currentQuery);
    if (page > 0) query.set("page", page);
    else query.delete("page");
    return query;
}

function showMessage(title, detail, canRetry = false) {
    messageTitle.textContent = title;
    messageDetail.textContent = detail;
    retry.hidden = !canRetry;
    catalogMessage.hidden = false;
}

function recipeCard(recipe) {
    const card = template.content.firstElementChild.cloneNode(true);
    if (recipe.photoUrl) {
        const photo = card.querySelector(".recipe-photo");
        photo.hidden = false;
        photo.addEventListener("error", () => { photo.hidden = true; }, {once: true});
        photo.src = recipe.photoUrl;
    }
    card.querySelector(".recipe-title").textContent = recipe.title;
    card.querySelector(".recipe-description").textContent = recipe.description;
    card.querySelector(".freezing-label").hidden = !recipe.freezable;
    card.querySelector(".total-time").textContent = `${recipe.totalMinutes} мин`;
    card.querySelector(".active-time").textContent = `${recipe.activeMinutes} мин`;
    card.querySelector(".servings").textContent = recipe.servings;
    const open = card.querySelector(".open-recipe");
    open.setAttribute("aria-label", `Открыть рецепт ${recipe.title}`);
    open.addEventListener("click", () => openRecipe(recipe));
    return card;
}

async function loadCatalog() {
    catalogRequest?.abort();
    catalogRequest = new AbortController();
    const {signal} = catalogRequest;
    const query = new URLSearchParams(currentQuery);
    query.set("size", PAGE_SIZE);
    recipes.replaceChildren();
    recipes.setAttribute("aria-busy", "true");
    catalogStatus.textContent = "Загружаем рецепты…";
    catalogMessage.hidden = true;
    pagination.hidden = true;

    try {
        const {content, page} = await fetchJson(`${RECIPES_URL}?${query}`, signal);
        if (signal.aborted) return;
        if (page.number > 0 && page.number >= page.totalPages) {
            setQuery(queryForPage(page.totalPages - 1), true);
            return;
        }

        catalogStatus.textContent = `Всего рецептов — ${numberFormat.format(page.totalElements)}`;
        if (content.length === 0) {
            const filtered = filterNames.some(name => query.has(name));
            showMessage(filtered ? "Рецепты не найдены" : "Каталог пока пуст",
                filtered ? "Попробуй изменить запрос или сбросить фильтры." : "Нажми «Добавить рецепт», чтобы создать первый.");
            return;
        }

        recipes.replaceChildren(...content.map(recipeCard));
        pagination.hidden = page.totalPages <= 1;
        pagePosition.textContent = `Страница ${page.number + 1} из ${page.totalPages}`;
        previous.disabled = page.number === 0;
        previous.dataset.page = page.number - 1;
        next.disabled = page.number + 1 >= page.totalPages;
        next.dataset.page = page.number + 1;
    } catch (error) {
        if (signal.aborted) return;
        catalogStatus.textContent = "Ошибка загрузки";
        showMessage("Не удалось загрузить каталог", error.message, true);
    } finally {
        if (!signal.aborted) recipes.setAttribute("aria-busy", "false");
    }
}

function ingredientAmount(ingredient) {
    return ingredient.toTaste ? "по вкусу" : `${quantityFormat.format(ingredient.amount)} ${units[ingredient.unit]}`;
}

function ingredientList(ingredients) {
    const list = element("ul", "");
    for (const ingredient of ingredients) {
        list.append(element("li", `${ingredient.productName} — ${ingredientAmount(ingredient)}`));
    }
    return list;
}

function cookingSummary({totalMinutes, activeMinutes, servings}) {
    return `${totalMinutes} мин всего · ${activeMinutes} мин активно · ${quantityFormat.format(servings)} порц.`;
}

function renderScaling(recipe, signal) {
    const panel = scalingTemplate.content.firstElementChild.cloneNode(true);
    const scaleForm = panel.querySelector(".scale-form");
    const fields = scaleForm.querySelector("fieldset");
    const servingFields = scaleForm.querySelector("[data-serving-fields]");
    const ingredientFields = scaleForm.querySelector("[data-ingredient-fields]");
    const mode = scaleForm.elements.namedItem("mode");
    const servings = scaleForm.elements.namedItem("servings");
    const ingredientId = scaleForm.elements.namedItem("ingredientId");
    const amount = scaleForm.elements.namedItem("amount");
    const unit = scaleForm.elements.namedItem("unit");
    const message = panel.querySelector(".scale-status");
    const result = panel.querySelector(".scale-result");
    const selectable = new Map();

    servings.value = recipe.servings;
    recipe.ingredients.forEach((ingredient, index) => {
        if (ingredient.toTaste) return;
        selectable.set(ingredient.id, ingredient);
        const label = `${index + 1}. ${ingredient.productName} · ${ingredientAmount(ingredient)}`;
        ingredientId.add(new Option(label, ingredient.id));
    });
    mode.querySelector('[value="ingredient"]').disabled = selectable.size === 0;

    function syncMode() {
        const byIngredient = mode.value === "ingredient";
        servingFields.hidden = servingFields.disabled = byIngredient;
        ingredientFields.hidden = ingredientFields.disabled = !byIngredient;
    }

    function syncIngredient() {
        const selected = selectable.get(Number(ingredientId.value));
        if (!selected) return;
        const compatible = unitGroups.find(group => group.includes(selected.unit));
        unit.replaceChildren(...compatible.map(code => new Option(units[code], code)));
        unit.value = selected.unit;
        amount.value = "";
    }

    mode.addEventListener("change", syncMode);
    ingredientId.addEventListener("change", syncIngredient);
    scaleForm.addEventListener("input", () => {
        result.hidden = true;
        message.textContent = "";
    });
    scaleForm.addEventListener("submit", async event => {
        event.preventDefault();
        const payload = mode.value === "ingredient"
            ? {ingredientId: Number(ingredientId.value), amount: amount.value, unit: unit.value}
            : {servings: servings.valueAsNumber};

        fields.disabled = true;
        result.hidden = true;
        message.textContent = "Пересчитываем…";
        try {
            const response = await request(`${RECIPES_URL}/${recipe.id}/scale`, {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(payload),
                signal
            });
            const scaled = await response.json();
            if (signal.aborted) return;
            result.hidden = false;
            result.replaceChildren(element("p", cookingSummary(scaled)), ingredientList(scaled.ingredients));
            message.textContent = "";
        } catch (error) {
            if (!signal.aborted) message.textContent = `Не удалось пересчитать рецепт. ${error.message}`;
        } finally {
            fields.disabled = false;
        }
    });

    syncMode();
    syncIngredient();
    return panel;
}

function renderPreview(recipe, signal) {
    const steps = element("ol", "");
    for (const step of recipe.steps) steps.append(element("li", step));

    previewContent.replaceChildren(
        element("p", recipe.description),
        element("p", cookingSummary(recipe)),
        element("h3", "Ингредиенты"), ingredientList(recipe.ingredients),
        renderScaling(recipe, signal),
        element("h3", "Приготовление"), steps
    );
    if (recipe.photoUrl) {
        const photo = document.createElement("img");
        photo.className = "preview-photo";
        photo.alt = `Фото блюда «${recipe.title}»`;
        photo.addEventListener("error", () => photo.remove(), {once: true});
        photo.src = recipe.photoUrl;
        previewContent.prepend(photo);
    }
    if (recipe.categories.length) {
        previewContent.append(element("h3", "Категории"),
            element("p", recipe.categories.map(category => category.name).join(", ")));
    }
    if (recipe.equipment.length) {
        previewContent.append(element("h3", "Посуда и техника"),
            element("p", recipe.equipment.map(item => item.name).join(", ")));
    }
    if (recipe.freezable) {
        previewContent.append(element("h3", "Можно заморозить"));
        if (recipe.freezingNote?.trim()) previewContent.append(element("p", recipe.freezingNote));
    }
}

async function openRecipe(summary) {
    previewRequest?.abort();
    previewRequest = new AbortController();
    const {signal} = previewRequest;
    previewTitle.textContent = summary.title;
    previewStatus.textContent = "Загружаем рецепт…";
    previewContent.replaceChildren();
    editRecipe.hidden = true;
    deleteRecipe.hidden = true;
    deleteRecipe.disabled = false;
    preview.showModal();

    try {
        const recipe = await fetchJson(`${RECIPES_URL}/${summary.id}`, signal);
        if (signal.aborted) return;
        previewStatus.textContent = "";
        renderPreview(recipe, signal);
        editRecipe.href = `/recipe-editor.html?id=${recipe.id}`;
        editRecipe.hidden = false;
        deleteRecipe.onclick = () => removeRecipe(recipe, signal);
        deleteRecipe.hidden = false;
    } catch (error) {
        if (!signal.aborted) previewStatus.textContent = `Не удалось открыть рецепт. ${error.message}`;
    }
}

async function removeRecipe(recipe, signal) {
    if (!window.confirm(`Удалить рецепт «${recipe.title}»?`)) return;

    deleteRecipe.disabled = true;
    previewStatus.textContent = "Удаляем рецепт…";
    try {
        await request(`${RECIPES_URL}/${recipe.id}`, {method: "DELETE"});
        if (!signal.aborted) preview.close();
        await loadCatalog();
        if (!preview.open) results.focus();
    } catch (error) {
        if (!signal.aborted) previewStatus.textContent = `Не удалось удалить рецепт. ${error.message}`;
    } finally {
        if (!signal.aborted) deleteRecipe.disabled = false;
    }
}

form.addEventListener("submit", event => {
    event.preventDefault();
    const query = new URLSearchParams();
    for (const [name, value] of new FormData(form)) {
        if (value.trim()) query.append(name, value.trim());
    }
    setQuery(query);
});
sort.addEventListener("change", () => form.requestSubmit());
document.querySelector("#reset-filters").addEventListener("click", () => {
    setQuery(new URLSearchParams());
    syncForm();
});
retry.addEventListener("click", loadCatalog);
for (const button of [previous, next]) {
    button.addEventListener("click", () => {
        results.focus();
        setQuery(queryForPage(Number(button.dataset.page)));
    });
}
preview.addEventListener("close", () => previewRequest?.abort());
window.addEventListener("popstate", () => {
    currentQuery = new URLSearchParams(window.location.search);
    syncForm();
    loadCatalog();
});

syncForm();
loadCatalog();
loadOptions({container: categories, name: "categoryIds", url: "/api/v1/categories", emptyMessage: "Категорий пока нет."});
loadOptions({container: equipment, name: "equipmentIds", url: "/api/v1/equipment", emptyMessage: "Справочник пока пуст."});
