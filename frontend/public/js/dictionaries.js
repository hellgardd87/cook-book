import {request} from "./api.js";
import {confirmAction} from "./confirm-action.js";

const labels = {
    products: {search: "Поиск продуктов", add: "Добавить продукт", name: "Название продукта"},
    categories: {search: "Поиск категорий", add: "Добавить категорию", name: "Название категории"},
    equipment: {search: "Поиск посуды и техники", add: "Добавить посуду или технику", name: "Название посуды или техники"}
};
const dictionaries = new Map(Array.from(document.querySelectorAll("[data-dictionary]"), link => {
    const key = link.dataset.dictionary;
    return [key, {
        key, link, labels: labels[key], title: link.firstElementChild.textContent,
        url: `/api/v1/${key}`, entries: null, deleting: new Set(), message: "", loading: false
    }];
}));
const byName = new Intl.Collator("ru-RU", {sensitivity: "base", numeric: true});
const countFormat = new Intl.NumberFormat("ru-RU");
const title = document.querySelector("#dictionary-title");
const search = document.querySelector("#dictionary-search");
const searchLabel = document.querySelector("#dictionary-search-label");
const sort = document.querySelector("#dictionary-sort");
const list = document.querySelector("#dictionary-list");
const total = document.querySelector("#dictionary-total");
const empty = document.querySelector("#dictionary-empty");
const message = document.querySelector("#dictionary-message");
const retry = document.querySelector("#dictionary-retry");
const add = document.querySelector("#dictionary-add");
const dialog = document.querySelector("#dictionary-dialog");
const form = document.querySelector("#dictionary-form");
const nameInput = form.elements.namedItem("name");
const cancel = document.querySelector("#dictionary-cancel");
const save = document.querySelector("#dictionary-save");
const formMessage = document.querySelector("#dictionary-form-message");
const toast = document.querySelector("#dictionary-toast");
let active;
let dialogDictionary;
let toastTimer;

function showToast(text) {
    clearTimeout(toastTimer);
    toast.textContent = text;
    toast.classList.add("is-visible");
    toastTimer = setTimeout(() => {
        toast.classList.remove("is-visible");
        toastTimer = setTimeout(() => { toast.textContent = ""; }, 180);
    }, 4000);
}

function forSearch(value) {
    return value.toLocaleLowerCase("ru-RU").replaceAll("ё", "е");
}

function renderEntries() {
    const entries = active.entries;
    list.hidden = true;
    empty.hidden = true;
    total.hidden = entries === null;
    if (entries === null) {
        list.replaceChildren();
        return;
    }

    const query = forSearch(search.value.trim());
    const direction = sort.value === "desc" ? -1 : 1;
    const matches = entries.filter(entry => forSearch(entry.name).includes(query));
    matches.sort((first, second) => direction * byName.compare(first.name, second.name));
    const dictionary = active;
    list.replaceChildren(...matches.map(entry => {
        const item = document.createElement("li");
        const name = document.createElement("span");
        name.textContent = entry.name;
        const button = document.createElement("button");
        button.type = "button";
        button.className = "text-button dictionary-remove";
        button.textContent = "Удалить";
        button.setAttribute("aria-label", `Удалить «${entry.name}»`);
        button.disabled = dictionary.deleting.has(entry.id);
        button.addEventListener("click", () => removeEntry(dictionary, entry, button));
        item.append(name, button);
        return item;
    }));
    list.hidden = matches.length === 0;
    empty.hidden = matches.length > 0;
    empty.textContent = query ? "По вашему запросу ничего не найдено." : "В этом справочнике пока нет записей.";
    const entryCount = countFormat.format(entries.length);
    total.textContent = query ? `Найдено: ${countFormat.format(matches.length)} из ${entryCount}` : `Всего: ${entryCount}`;
}

function renderDictionary(dictionary) {
    const loaded = dictionary.entries !== null;
    const count = dictionary.link.querySelector(".dictionary-count");
    count.hidden = !loaded;
    if (loaded) count.textContent = countFormat.format(dictionary.entries.length);
    if (dictionary !== active) return;

    add.disabled = search.disabled = sort.disabled = !loaded;
    retry.hidden = loaded || dictionary.loading || !dictionary.message;
    message.textContent = dictionary.loading ? "Загружаем список…" : dictionary.message;
    renderEntries();
}

function selectSection() {
    const section = new URLSearchParams(location.search).get("section");
    const dictionary = dictionaries.get(section) ?? dictionaries.get("products");
    if (dictionary === active) return;

    active?.link.removeAttribute("aria-current");
    active = dictionary;
    active.link.setAttribute("aria-current", "page");
    title.textContent = active.title;
    searchLabel.textContent = search.placeholder = active.labels.search;
    search.value = "";
    sort.value = "asc";
    renderDictionary(active);
    list.scrollTop = 0;
}

async function loadEntries(dictionary) {
    dictionary.loading = true;
    dictionary.message = "";
    renderDictionary(dictionary);
    try {
        dictionary.entries = await (await request(dictionary.url)).json();
    } catch (error) {
        dictionary.message = `Не удалось загрузить список. ${error.message}`;
    } finally {
        dictionary.loading = false;
        renderDictionary(dictionary);
    }
}

async function removeEntry(dictionary, entry, button) {
    if (dictionary.deleting.has(entry.id)) return;
    const notes = {
        products: "Если у продукта есть домашний запас, он тоже будет удалён.",
        categories: "Категория исчезнет из всех рецептов. Сами рецепты сохранятся.",
        equipment: "Эта запись исчезнет из всех рецептов. Сами рецепты сохранятся."
    };
    if (!await confirmAction(`Удалить «${entry.name}»?`, notes[dictionary.key])) return;

    dictionary.deleting.add(entry.id);
    button.disabled = true;
    dictionary.message = "";
    message.textContent = "";
    try {
        await request(`${dictionary.url}/${entry.id}`, {method: "DELETE"});
        dictionary.entries = dictionary.entries.filter(item => item.id !== entry.id);
        showToast(`Запись «${entry.name}» удалена.`);
    } catch (error) {
        dictionary.message = error.message;
    } finally {
        dictionary.deleting.delete(entry.id);
        renderDictionary(dictionary);
    }
}

add.addEventListener("click", () => {
    dialogDictionary = active;
    document.querySelector("#dictionary-dialog-title").textContent = active.labels.add;
    document.querySelector("#dictionary-name-label").textContent = active.labels.name;
    form.reset();
    formMessage.textContent = "";
    dialog.showModal();
});
cancel.addEventListener("click", () => dialog.close());
dialog.addEventListener("cancel", event => {
    if (save.disabled) event.preventDefault();
});
form.addEventListener("submit", async event => {
    event.preventDefault();
    if (save.disabled) return;
    const name = nameInput.value.trim();
    if (!name) {
        formMessage.textContent = "Введите название.";
        nameInput.focus();
        return;
    }

    const dictionary = dialogDictionary;
    nameInput.readOnly = save.disabled = cancel.disabled = true;
    formMessage.textContent = "Добавляем…";
    try {
        const response = await request(dictionary.url, {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({name})
        });
        const entry = await response.json();
        dictionary.entries.push(entry);
        renderDictionary(dictionary);
        dialog.close();
        showToast(`Запись «${entry.name}» добавлена.`);
    } catch (error) {
        formMessage.textContent = error.message;
    } finally {
        nameInput.readOnly = save.disabled = cancel.disabled = false;
        if (dialog.open) nameInput.focus();
    }
});

function renderFromTop() {
    renderEntries();
    list.scrollTop = 0;
}

search.addEventListener("input", renderFromTop);
sort.addEventListener("change", renderFromTop);
retry.addEventListener("click", () => loadEntries(active));
window.addEventListener("popstate", selectSection);
selectSection();
for (const dictionary of dictionaries.values()) {
    dictionary.link.addEventListener("click", event => {
        if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        if (dictionary === active) return;
        history.pushState(null, "", dictionary.link.href);
        selectSection();
    });
    loadEntries(dictionary);
}
