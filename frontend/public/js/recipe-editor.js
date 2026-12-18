import {request} from "./api.js";
import {servingsControl} from "./servings.js";

const RECIPES_URL = "/api/v1/recipes";
const MAX_PHOTO_BYTES = 5 * 1024 * 1024;
const MAX_PHOTO_SIDE = 4096;
const PHOTO_TYPES = ["image/jpeg", "image/png"];

const form = document.querySelector("#recipe-editor");
const fields = document.querySelector("#editor-fields");
const title = document.querySelector("#editor-title");
const status = document.querySelector("#editor-status");
const retry = document.querySelector("#retry-editor");
const save = document.querySelector("#save-recipe");
const exitEditor = document.querySelector("#exit-editor");
const backEditor = document.querySelector("#back-from-editor");
const backLabel = document.querySelector("#back-editor-label");
const editorActions = document.querySelector("#editor-actions");
const saveStatus = document.querySelector("#save-status");
const productsEmpty = document.querySelector("#products-empty");
const ingredientRows = document.querySelector("#ingredient-rows");
const stepRows = document.querySelector("#step-rows");
const photoInput = document.querySelector("#photo-file");
const photoPreview = document.querySelector("#photo-preview");
const photoDropZone = document.querySelector("#photo-drop-zone");
const photoPlaceholder = document.querySelector("#photo-placeholder");
const photoActions = document.querySelector("#photo-actions");
const replacePhoto = document.querySelector("#replace-photo");
const removePhoto = document.querySelector("#remove-photo");
const photoStatus = document.querySelector("#photo-status");
const freezable = form.elements.namedItem("freezable");
const freezingNote = document.querySelector("#freezing-note-field");
const categoryOptions = document.querySelector("#editor-categories");
const equipmentOptions = document.querySelector("#editor-equipment");
const categorySearch = document.querySelector("#category-search");
const equipmentSearch = document.querySelector("#equipment-search");
const dictionaryDialog = document.querySelector("#dictionary-dialog");
const dictionaryForm = document.querySelector("#dictionary-form");
const dictionaryTitle = document.querySelector("#dictionary-title");
const dictionaryName = document.querySelector("#dictionary-name");
const dictionaryStatus = document.querySelector("#dictionary-status");
const saveDictionaryEntry = document.querySelector("#save-dictionary-entry");
const cancelDictionaryEntry = document.querySelector("#cancel-dictionary-entry");

const params = new URLSearchParams(location.search);
const catalog = params.get("catalog");
let recipeId = params.get("id");
let products = [];
let savedPhotoUrl;
let selectedPhoto;
let removeSavedPhoto = false;
let photoSelection = 0;
let checkingPhoto = false;
let saving = false;
let activeDictionary;

const catalogUrl = new URL("/", window.location.origin);
catalogUrl.search = new URLSearchParams(catalog ?? "").toString();

function recipePage(id) {
    const url = new URL("/recipe.html", window.location.origin);
    url.searchParams.set("id", id);
    if (catalog) url.searchParams.set("catalog", catalog);
    return url.href;
}

function renderEditorMode() {
    title.textContent = recipeId ? "Редактировать рецепт" : "Добавить рецепт";
    save.textContent = recipeId ? "Сохранить изменения" : "Сохранить рецепт";
    backLabel.textContent = recipeId ? "К рецепту" : "К каталогу";
    backEditor.href = exitEditor.href = recipeId ? recipePage(recipeId) : catalogUrl.href;
    document.title = `${title.textContent} · Кулинарная книга`;
}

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
    input.name = name;
    input.type = "checkbox";
    input.value = option.id;
    input.checked = checked;
    label.append(input, option.name);
    return label;
}

function filterOptions(input, container, empty) {
    const normalize = value => value.toLocaleLowerCase("ru-RU").replaceAll("ё", "е");
    const query = normalize(input.value.trim());
    const options = Array.from(container.querySelectorAll("label"));
    for (const option of options) option.hidden = !normalize(option.textContent).includes(query);
    empty.hidden = options.length === 0 || options.some(option => !option.hidden);
    container.hidden = options.length > 0 && !empty.hidden;
}

function selectNewOption(entry, container, field, search) {
    const option = dictionaryOption(entry, field, true);
    if (!container.querySelector("input")) container.replaceChildren();
    container.append(option);
    search.value = "";
    search.dispatchEvent(new Event("input"));
    return option.querySelector("input");
}

function selectNewProduct(entry) {
    products.push(entry);
    productsEmpty.hidden = true;
    const selects = Array.from(ingredientRows.querySelectorAll('[name="productId"]'));
    for (const select of selects) {
        select.add(new Option(entry.name, entry.id));
    }
    const target = selects.find(select => !select.value) ?? addIngredient();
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

function renderPhoto() {
    const url = selectedPhoto?.url ?? (removeSavedPhoto ? null : savedPhotoUrl);
    photoPreview.hidden = !url;
    photoPlaceholder.hidden = Boolean(url);
    photoActions.hidden = !url && !removeSavedPhoto;
    replacePhoto.hidden = !url;
    if (url && photoPreview.getAttribute("src") !== url) photoPreview.src = url;
    if (!url) photoPreview.removeAttribute("src");

    if (selectedPhoto) removePhoto.textContent = savedPhotoUrl ? "Отменить замену" : "Убрать фото";
    else removePhoto.textContent = removeSavedPhoto ? "Вернуть фото" : "Удалить фото";
}

function syncSaveButton() {
    save.disabled = saving || checkingPhoto;
}

function clearSelectedPhoto() {
    if (selectedPhoto) URL.revokeObjectURL(selectedPhoto.url);
    selectedPhoto = null;
}

async function selectPhoto(file) {
    if (!file || saving) return;
    const selection = ++photoSelection;
    photoStatus.textContent = "";
    if (!file.size || file.size > MAX_PHOTO_BYTES || !PHOTO_TYPES.includes(file.type)) {
        checkingPhoto = false;
        syncSaveButton();
        photoStatus.textContent = "Выберите изображение JPEG или PNG размером до 5 МБ.";
        return;
    }

    checkingPhoto = true;
    syncSaveButton();
    const url = URL.createObjectURL(file);
    const image = new Image();
    image.src = url;
    try {
        await image.decode();
        if (selection !== photoSelection) return;
        if (image.naturalWidth > MAX_PHOTO_SIDE || image.naturalHeight > MAX_PHOTO_SIDE) {
            photoStatus.textContent = "Размер фото должен быть не больше 4096 × 4096 пикселей.";
            return;
        }
        clearSelectedPhoto();
        selectedPhoto = {file, url};
        removeSavedPhoto = false;
        renderPhoto();
    } catch (error) {
        if (selection === photoSelection) photoStatus.textContent = "Не удалось прочитать изображение.";
    } finally {
        if (selectedPhoto?.url !== url) URL.revokeObjectURL(url);
        if (selection === photoSelection) {
            checkingPhoto = false;
            syncSaveButton();
        }
    }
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
            for (const name of ["title", "description", "servings", "activeMinutes", "totalMinutes", "freezingNote"]) {
                form.elements.namedItem(name).value = recipe[name] ?? "";
            }
            freezable.checked = recipe.freezable;
            savedPhotoUrl = recipe.photoUrl;
        }
        renderPhoto();
        servingsControl(form.elements.namedItem("servings"));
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
        editorActions.hidden = false;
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
    selectEntry: entry => selectNewOption(entry, categoryOptions, "categoryIds", categorySearch)
}));
document.querySelector("#add-equipment").addEventListener("click", () => openDictionary({
    title: "Новая посуда или техника", url: "/api/v1/equipment",
    selectEntry: entry => selectNewOption(entry, equipmentOptions, "equipmentIds", equipmentSearch)
}));
document.querySelector("#add-product").addEventListener("click", () => openDictionary({
    title: "Новый продукт", url: "/api/v1/products", selectEntry: selectNewProduct
}));
const categoryNoMatches = document.querySelector("#category-no-matches");
const equipmentNoMatches = document.querySelector("#equipment-no-matches");
categorySearch.addEventListener("input", () => filterOptions(categorySearch, categoryOptions, categoryNoMatches));
equipmentSearch.addEventListener("input", () => filterOptions(equipmentSearch, equipmentOptions, equipmentNoMatches));
cancelDictionaryEntry.addEventListener("click", () => dictionaryDialog.close());
dictionaryDialog.addEventListener("cancel", event => {
    if (saveDictionaryEntry.disabled) event.preventDefault();
});

photoPreview.addEventListener("error", () => {
    photoPreview.hidden = true;
    photoPlaceholder.hidden = false;
    replacePhoto.hidden = true;
    photoStatus.textContent = "Не удалось показать фото.";
});
for (const button of document.querySelectorAll("[data-pick-photo]")) {
    button.addEventListener("click", () => photoInput.click());
}
photoInput.addEventListener("change", () => {
    selectPhoto(photoInput.files[0]);
    photoInput.value = "";
});
photoDropZone.addEventListener("dragover", event => {
    if (!event.dataTransfer.types.includes("Files")) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = saving ? "none" : "copy";
    photoDropZone.classList.toggle("is-dragging", !saving);
});
photoDropZone.addEventListener("dragleave", event => {
    if (!photoDropZone.contains(event.relatedTarget)) photoDropZone.classList.remove("is-dragging");
});
photoDropZone.addEventListener("drop", event => {
    event.preventDefault();
    photoDropZone.classList.remove("is-dragging");
    selectPhoto(event.dataTransfer.files[0]);
});
removePhoto.addEventListener("click", () => {
    photoSelection++;
    checkingPhoto = false;
    syncSaveButton();
    if (selectedPhoto) clearSelectedPhoto();
    else removeSavedPhoto = !removeSavedPhoto;
    renderPhoto();
    photoStatus.textContent = removeSavedPhoto ? "Фото будет удалено после сохранения." : "";
    if (photoActions.hidden) photoPlaceholder.querySelector("button").focus();
});

form.addEventListener("submit", async event => {
    event.preventDefault();
    if (saving || checkingPhoto) return;
    const body = JSON.stringify(readRecipe());
    const file = selectedPhoto?.file;
    let recipeSaved = false;
    saving = true;
    syncSaveButton();
    fields.disabled = true;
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
        const savedRecipePage = recipePage(recipeId);
        renderEditorMode();
        params.set("id", recipeId);
        history.replaceState(null, "", `/recipe-editor.html?${params}`);

        if (file || removeSavedPhoto) {
            ingredientRows.replaceChildren();
            saved.ingredients.forEach(addIngredient);
        }
        if (file) {
            saveStatus.textContent = "Загружаем фото…";
            const upload = new FormData();
            upload.set("photo", file);
            await request(`${RECIPES_URL}/${recipeId}/photo`, {method: "PUT", body: upload});
        } else if (removeSavedPhoto) {
            saveStatus.textContent = "Удаляем фото…";
            await request(`${RECIPES_URL}/${recipeId}/photo`, {method: "DELETE"});
        }
        location.assign(savedRecipePage);
    } catch (error) {
        saveStatus.textContent = recipeSaved
            ? `Рецепт сохранён. Не удалось ${file ? "загрузить" : "удалить"} фото. ${error.message}`
            : `Не удалось сохранить рецепт. ${error.message}`;
    } finally {
        fields.disabled = false;
        saving = false;
        syncSaveButton();
    }
});

freezable.addEventListener("change", () => { freezingNote.hidden = !freezable.checked; });
document.querySelector("#add-ingredient").addEventListener("click", () => addIngredient().focus());
document.querySelector("#add-step").addEventListener("click", () => addStep().focus());
retry.addEventListener("click", loadEditor);
renderEditorMode();
loadEditor();
