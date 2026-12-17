import {request} from "./api.js";

const RECIPES_URL = "/api/v1/recipes";
const MAX_PHOTO_BYTES = 5 * 1024 * 1024;
const PHOTO_TYPES = ["image/jpeg", "image/png"];

const form = document.querySelector("#recipe-editor");
const fields = document.querySelector("#editor-fields");
const title = document.querySelector("#editor-title");
const status = document.querySelector("#editor-status");
const retry = document.querySelector("#retry-editor");
const save = document.querySelector("#save-recipe");
const saveStatus = document.querySelector("#save-status");
const productsEmpty = document.querySelector("#products-empty");
const ingredientRows = document.querySelector("#ingredient-rows");
const stepRows = document.querySelector("#step-rows");
const photoInput = document.querySelector("#photo-file");
const photoPreview = document.querySelector("#photo-preview");
const freezable = form.elements.namedItem("freezable");
const freezingNote = document.querySelector("#freezing-note-field");
const categoryOptions = document.querySelector("#editor-categories");
const equipmentOptions = document.querySelector("#editor-equipment");
const dictionaryDialog = document.querySelector("#dictionary-dialog");
const dictionaryForm = document.querySelector("#dictionary-form");
const dictionaryTitle = document.querySelector("#dictionary-title");
const dictionaryName = document.querySelector("#dictionary-name");
const dictionaryStatus = document.querySelector("#dictionary-status");
const saveDictionaryEntry = document.querySelector("#save-dictionary-entry");
const cancelDictionaryEntry = document.querySelector("#cancel-dictionary-entry");

let recipeId = new URLSearchParams(location.search).get("id");
let products = [];
let savedPhotoUrl;
let previewUrl;
let activeDictionary;

function renderOptions(container, options, name, selected) {
    if (!options.length) {
        const empty = document.createElement("p");
        empty.className = "muted";
        empty.textContent = "Справочник пока пуст.";
        container.replaceChildren(empty);
        return;
    }
    container.replaceChildren(...options.map(option => dictionaryOption(option, name, selected.has(option.id))));
}

function dictionaryOption(option, name, checked) {
    const label = document.createElement("label");
    label.className = "filter-option";
    const input = document.createElement("input");
    input.className = "checkbox checkbox-sm";
    input.name = name;
    input.type = "checkbox";
    input.value = option.id;
    input.checked = checked;
    label.append(input, option.name);
    return label;
}

function selectNewOption(entry, container, field) {
    const option = dictionaryOption(entry, field, true);
    if (!container.querySelector("input")) container.replaceChildren();
    container.append(option);
    return option.querySelector("input");
}

function selectNewProduct(entry, target) {
    products.push(entry);
    productsEmpty.hidden = true;
    for (const select of ingredientRows.querySelectorAll('[name="productId"]')) {
        select.add(new Option(entry.name, entry.id));
    }
    target.value = entry.id;
    return target;
}

function openDictionary(dictionary) {
    activeDictionary = dictionary;
    dictionaryForm.reset();
    dictionaryTitle.textContent = dictionary.title;
    dictionaryStatus.textContent = "";
    dictionaryDialog.showModal();
}

function addIngredient(ingredient) {
    const row = document.querySelector("#ingredient-template").content.firstElementChild.cloneNode(true);
    const product = row.querySelector("[name=productId]");
    const amount = row.querySelector("[name=amount]");
    const unit = row.querySelector("[name=unit]");
    const toTaste = row.querySelector("[name=toTaste]");
    for (const item of products) product.add(new Option(item.name, item.id));
    if (ingredient) {
        row.dataset.id = ingredient.id;
        product.value = ingredient.productId;
        amount.value = ingredient.amount ?? "";
        unit.value = ingredient.unit ?? "G";
        toTaste.checked = ingredient.toTaste;
    }
    function syncQuantity() {
        amount.disabled = toTaste.checked;
        unit.disabled = toTaste.checked;
    }
    toTaste.addEventListener("change", syncQuantity);
    syncQuantity();
    row.querySelector(".add-product").addEventListener("click", () => openDictionary({
        title: "Новый продукт", url: "/api/v1/products", selectEntry: entry => selectNewProduct(entry, product)
    }));
    addRow(ingredientRows, row);
    return product;
}

function addStep(instruction = "") {
    const row = document.querySelector("#step-template").content.firstElementChild.cloneNode(true);
    const text = row.querySelector("textarea");
    text.value = instruction;
    addRow(stepRows, row);
    return text;
}

function addRow(container, row) {
    row.querySelector(".remove-row").addEventListener("click", () => {
        row.remove();
        refreshRemoveButtons(container);
    });
    container.append(row);
    refreshRemoveButtons(container);
}

function refreshRemoveButtons(container) {
    for (const button of container.querySelectorAll(".remove-row")) {
        button.disabled = container.childElementCount === 1;
    }
}

function showPhoto(url) {
    photoPreview.hidden = !url;
    if (url) photoPreview.src = url;
    else photoPreview.removeAttribute("src");
}

async function loadEditor() {
    retry.hidden = true;
    status.hidden = false;
    status.textContent = "Загружаем редактор…";
    try {
        if (recipeId && !/^[1-9]\d*$/.test(recipeId)) throw new Error("Проверь адрес рецепта.");
        const [productList, categories, equipment, recipe] = await Promise.all([
            request("/api/v1/products").then(response => response.json()),
            request("/api/v1/categories").then(response => response.json()),
            request("/api/v1/equipment").then(response => response.json()),
            recipeId ? request(`${RECIPES_URL}/${recipeId}`).then(response => response.json()) : null
        ]);
        products = productList;
        productsEmpty.hidden = products.length > 0;
        if (recipe) {
            title.textContent = "Редактировать рецепт";
            for (const name of ["title", "description", "servings", "activeMinutes", "totalMinutes", "freezingNote"]) {
                form.elements.namedItem(name).value = recipe[name] ?? "";
            }
            freezable.checked = recipe.freezable;
            savedPhotoUrl = recipe.photoUrl;
            showPhoto(savedPhotoUrl);
        }
        freezingNote.hidden = !freezable.checked;
        renderOptions(categoryOptions, categories, "categoryIds",
            new Set(recipe?.categories.map(category => category.id)));
        renderOptions(equipmentOptions, equipment, "equipmentIds",
            new Set(recipe?.equipment.map(item => item.id)));
        const ingredients = recipe?.ingredients.length ? recipe.ingredients : [null];
        const steps = recipe?.steps.length ? recipe.steps : [""];
        ingredients.forEach(addIngredient);
        steps.forEach(addStep);
        status.hidden = true;
        form.hidden = false;
    } catch (error) {
        status.textContent = `Не удалось открыть редактор. ${error.message}`;
        retry.hidden = false;
    }
}

function readRecipe() {
    const values = new FormData(form);
    return {
        title: values.get("title").trim(),
        description: values.get("description").trim(),
        servings: Number(values.get("servings")),
        activeMinutes: Number(values.get("activeMinutes")),
        totalMinutes: Number(values.get("totalMinutes")),
        freezable: freezable.checked,
        freezingNote: freezable.checked ? values.get("freezingNote").trim() || null : null,
        categoryIds: values.getAll("categoryIds").map(Number),
        equipmentIds: values.getAll("equipmentIds").map(Number),
        steps: Array.from(stepRows.querySelectorAll("textarea"), step => step.value.trim()),
        ingredients: Array.from(ingredientRows.children, row => {
            const toTaste = row.querySelector("[name=toTaste]").checked;
            return {
                id: row.dataset.id ? Number(row.dataset.id) : null,
                productId: Number(row.querySelector("[name=productId]").value),
                amount: toTaste ? null : row.querySelector("[name=amount]").value,
                unit: toTaste ? null : row.querySelector("[name=unit]").value,
                toTaste
            };
        })
    };
}

dictionaryForm.addEventListener("submit", async event => {
    event.preventDefault();
    const name = dictionaryName.value.trim();
    if (!name) {
        dictionaryStatus.textContent = "Введите название.";
        dictionaryName.focus();
        return;
    }

    const {url, selectEntry} = activeDictionary;
    for (const control of dictionaryForm.elements) control.disabled = true;
    dictionaryStatus.textContent = "Добавляем…";
    try {
        const response = await request(url, {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({name})
        });
        const selected = selectEntry(await response.json());
        dictionaryDialog.close();
        selected.focus();
    } catch (error) {
        dictionaryStatus.textContent = `Не удалось добавить запись. ${error.message}`;
    } finally {
        for (const control of dictionaryForm.elements) control.disabled = false;
    }
});

document.querySelector("#add-category").addEventListener("click", () => openDictionary({
    title: "Новая категория", url: "/api/v1/categories",
    selectEntry: entry => selectNewOption(entry, categoryOptions, "categoryIds")
}));
document.querySelector("#add-equipment").addEventListener("click", () => openDictionary({
    title: "Новая посуда или техника", url: "/api/v1/equipment",
    selectEntry: entry => selectNewOption(entry, equipmentOptions, "equipmentIds")
}));
cancelDictionaryEntry.addEventListener("click", () => dictionaryDialog.close());
dictionaryDialog.addEventListener("cancel", event => {
    if (saveDictionaryEntry.disabled) event.preventDefault();
});

photoPreview.addEventListener("error", () => { photoPreview.hidden = true; });
photoInput.addEventListener("change", () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;
    photoInput.setCustomValidity("");
    const file = photoInput.files[0];
    if (file && (file.size > MAX_PHOTO_BYTES || !PHOTO_TYPES.includes(file.type))) {
        photoInput.setCustomValidity("Выбери JPEG или PNG размером до 5 МБ.");
        photoInput.reportValidity();
    } else if (file) {
        previewUrl = URL.createObjectURL(file);
    }
    showPhoto(previewUrl ?? savedPhotoUrl);
});

form.addEventListener("submit", async event => {
    event.preventDefault();
    const body = JSON.stringify(readRecipe());
    const file = photoInput.files[0];
    let recipeSaved = false;
    fields.disabled = true;
    save.disabled = true;
    saveStatus.textContent = "Сохраняем рецепт…";
    try {
        const url = recipeId ? `${RECIPES_URL}/${recipeId}` : RECIPES_URL;
        const response = await request(url, {
            method: recipeId ? "PUT" : "POST", headers: {"Content-Type": "application/json"}, body
        });
        const saved = await response.json();
        recipeSaved = true;
        recipeId = saved.id;
        savedPhotoUrl = saved.photoUrl;
        history.replaceState(null, "", `/recipe-editor.html?id=${recipeId}`);

        if (file) {
            title.textContent = "Редактировать рецепт";
            ingredientRows.replaceChildren();
            saved.ingredients.forEach(addIngredient);
            saveStatus.textContent = "Загружаем фото…";
            const upload = new FormData();
            upload.set("photo", file);
            await request(`${RECIPES_URL}/${recipeId}/photo`, {method: "PUT", body: upload});
        }
        location.assign("/recipes.html");
    } catch (error) {
        saveStatus.textContent = recipeSaved
            ? `Рецепт сохранён. Не удалось загрузить фото. ${error.message}`
            : `Не удалось сохранить рецепт. ${error.message}`;
    } finally {
        fields.disabled = false;
        save.disabled = false;
    }
});

freezable.addEventListener("change", () => { freezingNote.hidden = !freezable.checked; });
document.querySelector("#add-ingredient").addEventListener("click", () => addIngredient().focus());
document.querySelector("#add-step").addEventListener("click", () => addStep().focus());
retry.addEventListener("click", loadEditor);
loadEditor();
