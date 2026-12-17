import {request} from "./api.js";

const byName = new Intl.Collator("ru-RU");
const toast = document.querySelector("#dictionary-toast");
let toastTimer;

function showToast(message) {
    clearTimeout(toastTimer);
    toast.textContent = message;
    toastTimer = setTimeout(() => {
        toast.textContent = "";
    }, 4000);
}

function setupDictionary(panel) {
    const url = `/api/v1/${panel.dataset.dictionary}`;
    const form = panel.querySelector("form");
    const input = form.elements.namedItem("name");
    const submit = form.querySelector('button[type="submit"]');
    const message = panel.querySelector(".dictionary-message");
    const retry = panel.querySelector(".dictionary-retry");
    const empty = panel.querySelector(".dictionary-empty");
    const list = panel.querySelector(".dictionary-list");
    const deleting = new Set();
    let entries = [];

    function renderEntries() {
        entries.sort((first, second) => byName.compare(first.name, second.name));
        list.replaceChildren(...entries.map(entry => {
            const item = document.createElement("li");
            const name = document.createElement("span");
            name.textContent = entry.name;
            const button = document.createElement("button");
            button.type = "button";
            button.className = "btn btn-link text-button dictionary-remove";
            button.textContent = "Удалить";
            button.setAttribute("aria-label", `Удалить «${entry.name}»`);
            button.disabled = deleting.has(entry.id);
            button.addEventListener("click", () => removeEntry(entry, button));
            item.append(name, button);
            return item;
        }));
        empty.hidden = entries.length > 0;
        list.hidden = entries.length === 0;
    }

    async function removeEntry(entry, button) {
        if (deleting.has(entry.id)) return;
        const stockNote = panel.dataset.dictionary === "products"
            ? "\nЕсли у продукта есть домашний запас, он тоже будет удалён."
            : "";
        if (!window.confirm(`Удалить «${entry.name}»?${stockNote}`)) return;

        deleting.add(entry.id);
        button.disabled = true;
        message.textContent = "";
        try {
            await request(`${url}/${entry.id}`, {method: "DELETE"});
            entries = entries.filter(item => item.id !== entry.id);
            showToast(`Запись «${entry.name}» удалена.`);
        } catch (error) {
            message.textContent = error.message;
        } finally {
            deleting.delete(entry.id);
            renderEntries();
        }
    }

    async function loadEntries() {
        retry.hidden = true;
        message.textContent = "Загружаем список…";
        try {
            entries = await (await request(url)).json();
            renderEntries();
            submit.disabled = false;
            message.textContent = "";
        } catch (error) {
            message.textContent = `Не удалось загрузить список. ${error.message}`;
            retry.hidden = false;
        }
    }

    form.addEventListener("submit", async event => {
        event.preventDefault();
        if (submit.disabled) return;
        const name = input.value.trim();
        if (!name) {
            message.textContent = "Введи название.";
            input.focus();
            return;
        }

        input.readOnly = true;
        submit.disabled = true;
        message.textContent = "Добавляем…";
        try {
            const response = await request(url, {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify({name})
            });
            const entry = await response.json();
            entries.push(entry);
            renderEntries();
            form.reset();
            message.textContent = "";
            showToast(`Запись «${entry.name}» добавлена.`);
        } catch (error) {
            message.textContent = error.message;
        } finally {
            input.readOnly = false;
            submit.disabled = false;
            input.focus();
        }
    });

    retry.addEventListener("click", loadEntries);
    loadEntries();
}

document.querySelectorAll("[data-dictionary]").forEach(setupDictionary);
