import {request} from "./api.js";
import {recipeFacts} from "./recipe-facts.js";

const PAGE_SIZE = 9;
const VISIBLE_FILTER_OPTIONS = 4;
const FILTER_INPUT_DELAY = 220;
const DEFAULT_SORT = "title,asc";
const RECIPES_URL = "/api/v1/recipes";
const filterNames = ["q", "categoryIds", "equipmentIds", "maxTotalMinutes", "freezable"];
const numberFormat = new Intl.NumberFormat("ru-RU");
const recipePlural = new Intl.PluralRules("ru-RU");
const recipeCountText = {one: ["Найден", "рецепт"], few: ["Найдено", "рецепта"], many: ["Найдено", "рецептов"]};

const form = document.querySelector("#catalog-filters");
const mobileFilters = document.querySelector("#mobile-filters");
const search = document.querySelector("#search");
const sort = document.querySelector("#catalog-sort");
const maxTime = document.querySelector("#max-time");
const freezable = document.querySelector("#freezable");
const optionGroups = [
    {id: "category-options", name: "categoryIds", url: "/api/v1/categories", emptyMessage: "Категорий пока нет."},
    {id: "equipment-options", name: "equipmentIds", url: "/api/v1/equipment", emptyMessage: "Справочник пока пуст."}
].map(group => ({
    ...group,
    container: document.getElementById(group.id),
    toggle: form.querySelector(`[aria-controls="${group.id}"]`)
}));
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

let currentQuery = new URLSearchParams(window.location.search);
let catalogRequest;
let filterTimer;

async function fetchJson(url, signal) {
    return (await request(url, {signal})).json();
}

function renderVisibleOptions({container, toggle}) {
    const expanded = toggle.getAttribute("aria-expanded") === "true";
    const labels = Array.from(container.querySelectorAll("label"));
    let hiddenCount = 0;
    for (const [index, label] of labels.entries()) {
        label.hidden = !expanded && index >= VISIBLE_FILTER_OPTIONS && !label.querySelector("input").checked;
        if (label.hidden) hiddenCount++;
    }
    toggle.hidden = !expanded && hiddenCount === 0;
    toggle.textContent = expanded ? "Свернуть список" : `Показать ещё ${numberFormat.format(hiddenCount)}`;
}

function syncCheckboxes(group) {
    const {container, name} = group;
    const selected = new Set(currentQuery.getAll(name).flatMap(value => value.split(",")));
    for (const input of container.querySelectorAll("input")) {
        input.checked = selected.has(input.value);
    }
    renderVisibleOptions(group);
}

function syncForm() {
    search.value = currentQuery.get("q") ?? "";
    maxTime.value = currentQuery.get("maxTotalMinutes") ?? "";
    freezable.value = currentQuery.get("freezable") ?? "";
    sort.value = currentQuery.get("sort") ?? DEFAULT_SORT;
    if (!sort.value) sort.value = DEFAULT_SORT;
    for (const group of optionGroups) syncCheckboxes(group);
}

async function loadOptions(group) {
    const {container, url, name, emptyMessage} = group;
    try {
        const entries = await fetchJson(url);
        const options = entries.map(({id, name: labelText}) => {
            const label = element("label", "", "filter-option");
            const input = document.createElement("input");
            input.type = "checkbox";
            input.name = name;
            input.value = id;
            label.append(input, labelText);
            return label;
        });
        container.replaceChildren(...options);
        if (options.length === 0) {
            container.append(element("p", emptyMessage, "muted"));
        }
        syncCheckboxes(group);
    } catch (error) {
        const retryOptions = element("button", "Повторить", "btn btn-link text-button");
        retryOptions.type = "button";
        retryOptions.addEventListener("click", () => {
            container.replaceChildren(element("p", "Загружаем…", "muted"));
            loadOptions(group);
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
    clearTimeout(filterTimer);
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
        const placeholder = card.querySelector(".recipe-photo-placeholder");
        photo.hidden = false;
        photo.addEventListener("load", () => { placeholder.hidden = true; }, {once: true});
        photo.addEventListener("error", () => { photo.hidden = true; }, {once: true});
        photo.src = recipe.photoUrl;
    }
    card.querySelector(".recipe-description").textContent = recipe.description;
    card.querySelector(".freezing-label").hidden = !recipe.freezable;
    const planLink = card.querySelector(".plan-link");
    planLink.href = `/plan.html?recipeId=${recipe.id}`;
    planLink.before(recipeFacts(recipe, true));

    const open = card.querySelector(".open-recipe");
    const recipeUrl = new URL("/recipe.html", window.location.origin);
    recipeUrl.searchParams.set("id", recipe.id);
    if (currentQuery.size) recipeUrl.searchParams.set("catalog", currentQuery.toString());
    open.href = recipeUrl.href;
    open.textContent = recipe.title;
    return card;
}

async function loadCatalog() {
    catalogRequest?.abort();
    catalogRequest = new AbortController();
    const {signal} = catalogRequest;
    const query = new URLSearchParams(currentQuery);
    query.set("size", PAGE_SIZE);
    recipes.setAttribute("aria-busy", "true");
    if (!recipes.firstElementChild) catalogStatus.textContent = "Загружаем рецепты…";
    catalogMessage.hidden = true;
    pagination.hidden = true;

    try {
        const {content, page} = await fetchJson(`${RECIPES_URL}?${query}`, signal);
        if (signal.aborted) return;
        if (page.number > 0 && page.number >= page.totalPages) {
            setQuery(queryForPage(page.totalPages - 1), true);
            return;
        }

        const [found, label] = recipeCountText[recipePlural.select(page.totalElements)] ?? recipeCountText.many;
        catalogStatus.textContent = `${found} ${numberFormat.format(page.totalElements)} ${label}`;
        if (content.length === 0) {
            recipes.replaceChildren();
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
        recipes.replaceChildren();
        catalogStatus.textContent = "Ошибка загрузки";
        showMessage("Не удалось загрузить каталог", error.message, true);
    } finally {
        if (!signal.aborted) recipes.setAttribute("aria-busy", "false");
    }
}

function applyFilters() {
    clearTimeout(filterTimer);
    if (!maxTime.validity.valid) return;
    const query = new URLSearchParams();
    for (const [name, value] of new FormData(form)) {
        const cleaned = value.trim();
        if (cleaned && (name !== "sort" || cleaned !== DEFAULT_SORT)) query.append(name, cleaned);
    }
    if (query.toString() !== currentQuery.toString()) setQuery(query);
}

function scheduleFilters(event) {
    clearTimeout(filterTimer);
    if (!event.isComposing) filterTimer = setTimeout(applyFilters, FILTER_INPUT_DELAY);
}

form.addEventListener("submit", event => {
    event.preventDefault();
    applyFilters();
});
form.addEventListener("change", event => {
    if (event.target.matches('input[type="checkbox"], select')) applyFilters();
});
search.addEventListener("input", scheduleFilters);
maxTime.addEventListener("input", scheduleFilters);
sort.addEventListener("change", applyFilters);
function showMobileFilters(expanded) {
    mobileFilters.setAttribute("aria-expanded", String(expanded));
    mobileFilters.textContent = expanded ? "Скрыть фильтры" : "Фильтры";
}
mobileFilters.addEventListener("click", () => showMobileFilters(mobileFilters.getAttribute("aria-expanded") !== "true"));
form.addEventListener("invalid", event => {
    showMobileFilters(true);
    const group = event.target.closest("details");
    if (group) group.open = true;
}, true);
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
window.addEventListener("popstate", () => {
    clearTimeout(filterTimer);
    currentQuery = new URLSearchParams(window.location.search);
    syncForm();
    loadCatalog();
});

syncForm();
loadCatalog();
for (const group of optionGroups) {
    const {container, toggle} = group;
    toggle.addEventListener("click", () => {
        toggle.setAttribute("aria-expanded", String(toggle.getAttribute("aria-expanded") !== "true"));
        renderVisibleOptions(group);
        if (toggle.hidden) toggle.closest("details").querySelector("summary").focus();
    });
    container.addEventListener("change", event => {
        renderVisibleOptions(group);
        if (event.target.closest("label")?.hidden) toggle.focus();
    });
    loadOptions(group);
}
