import {request} from "./api.js";
import {confirmAction} from "./confirm-action.js";
import {availabilityPanel} from "./availability.js";
import {servingsControl} from "./servings.js";
import {createIcon, formatRecipeQuantity, recipeFacts} from "./recipe-facts.js";

const RECIPES_URL = "/api/v1/recipes";
const units = {G: "г", KG: "кг", ML: "мл", L: "л", PCS: "шт."};
const unitGroups = [["G", "KG"], ["ML", "L"], ["PCS"]];

const params = new URLSearchParams(window.location.search);
const recipeId = params.get("id") ?? "";
const catalogQuery = new URLSearchParams(params.get("catalog") ?? "");
const catalogUrl = new URL("/", window.location.origin);
catalogUrl.search = catalogQuery.toString();

const recipeTitle = document.querySelector("#recipe-title");
const recipeStatus = document.querySelector("#recipe-status");
const recipeContent = document.querySelector("#recipe-content");
const recipeActions = document.querySelector("#recipe-actions");
const retry = document.querySelector("#retry-recipe");
const scalingTemplate = document.querySelector("#recipe-scaling");
const editRecipe = document.querySelector("#edit-recipe");
const deleteRecipe = document.querySelector("#delete-recipe");

function element(tag, text = "", className) {
    const node = document.createElement(tag);
    node.textContent = text;
    if (className) node.className = className;
    return node;
}

function ingredientAmount(ingredient, full = false) {
    return ingredient.toTaste ? "по вкусу" : `${formatRecipeQuantity(ingredient.amount, full)}\u00a0${units[ingredient.unit]}`;
}

function renderScaling(recipe, updatePreview) {
    const panel = scalingTemplate.content.firstElementChild.cloneNode(true);
    const scaleForm = panel.querySelector(".scale-form");
    const fields = scaleForm.querySelector("fieldset");
    const ingredientFields = scaleForm.querySelector("[data-ingredient-fields]");
    const mode = scaleForm.elements.namedItem("mode");
    const servings = scaleForm.elements.namedItem("servings");
    const ingredientId = scaleForm.elements.namedItem("ingredientId");
    const amount = scaleForm.elements.namedItem("amount");
    const unit = scaleForm.elements.namedItem("unit");
    const message = panel.querySelector(".scale-status");
    const selectable = new Map();
    const add = document.querySelector("#add-to-plan");
    const feedback = document.querySelector("#plan-feedback");
    let feedbackTimer;
    const refresh = availabilityPanel(recipe.id, count => {
        mode.value = "servings";
        syncMode();
        servings.value = count;
        syncButtons();
        clearPendingScale();
        scaleForm.requestSubmit();
    });
    let scaleRequest;
    let scaleTimer;
    let preview = recipe;
    let previewSelection;

    function display(result, payload = {servings: recipe.servings}) {
        preview = result;
        previewSelection = payload;
        servings.value = result.servings;
        syncButtons();
        updatePreview(result);
        refresh(result, !!payload.ingredientId);
    }
    window.addEventListener("pageshow", event => {
        if (event.persisted) refresh(preview, !!previewSelection.ingredientId);
    });

    function showFeedback(text, visible = false) {
        message.classList.toggle("visually-hidden", !visible);
        message.textContent = text;
    }

    function clearPendingScale() {
        clearTimeout(scaleTimer);
        scaleRequest?.abort();
        scaleRequest = undefined;
        scaleForm.removeAttribute("aria-busy");
        showFeedback("");
    }

    servings.defaultValue = recipe.servings;
    const syncButtons = servingsControl(servings);
    recipe.ingredients.forEach((ingredient, index) => {
        if (ingredient.toTaste) return;
        selectable.set(ingredient.id, ingredient);
        const label = `${index + 1}. ${ingredient.productName} · ${ingredientAmount(ingredient)}`;
        ingredientId.add(new Option(label, ingredient.id));
    });
    fields.querySelector('[name="mode"][value="ingredient"]').disabled = selectable.size === 0;

    function syncMode() {
        const byIngredient = mode.value === "ingredient";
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

    for (const option of mode) option.addEventListener("change", syncMode);
    ingredientId.addEventListener("change", syncIngredient);
    scaleForm.addEventListener("input", event => {
        clearPendingScale();
        if (event.target === servings) {
            scaleForm.requestSubmit();
        } else if (event.target === amount || event.target === unit) {
            if (amount.validity.valid) {
                scaleTimer = setTimeout(() => scaleForm.requestSubmit(), 300);
            } else if (amount.value || amount.validity.badInput) {
                showFeedback(amount.validationMessage, true);
            }
        }
    });
    scaleForm.querySelector("[data-scale-reset]").addEventListener("click", () => {
        clearPendingScale();
        scaleForm.reset();
        syncMode();
        syncIngredient();
        display(recipe);
        showFeedback("Восстановлены исходные количества.");
    });
    function selection() {
        if (mode.value === "ingredient") {
            return {ingredientId: Number(ingredientId.value), amount: amount.value, unit: unit.value};
        }
        // До первого шага дробное число порций задаётся исходным запросом по ингредиенту.
        if (!Number.isInteger(servings.valueAsNumber)) return previewSelection;
        return {servings: servings.valueAsNumber};
    }

    add.onclick = async () => {
        if (!scaleForm.reportValidity()) return;
        const payload = selection();
        clearTimeout(feedbackTimer);
        feedback.classList.remove("save-error");
        fields.disabled = add.disabled = true;
        feedback.textContent = "Сохраняем…";
        try {
            await request("/api/v1/plan/" + recipe.id, {
                method: "PUT",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(payload)
            });
            feedback.textContent = "Рецепт добавлен в план готовки";
            feedbackTimer = setTimeout(() => { feedback.textContent = ""; }, 3000);
        } catch (error) {
            feedback.classList.add("save-error");
            feedback.textContent = "Не удалось сохранить блюдо. " + error.message;
        } finally {
            fields.disabled = add.disabled = false;
        }
    };

    scaleForm.addEventListener("submit", async event => {
        event.preventDefault();
        clearTimeout(scaleTimer);
        if (scaleRequest) return;
        const payload = selection();

        const controller = new AbortController();
        scaleRequest = controller;
        scaleForm.setAttribute("aria-busy", "true");
        showFeedback("Пересчитываем…");
        try {
            const response = await request(`${RECIPES_URL}/${recipe.id}/scale`, {
                method: "POST",
                headers: {"Content-Type": "application/json"},
                body: JSON.stringify(payload),
                signal: controller.signal
            });
            const scaled = await response.json();
            if (controller.signal.aborted) return;
            display(scaled, payload);
            showFeedback("Количество ингредиентов обновлено.");
        } catch (error) {
            if (!controller.signal.aborted) showFeedback(`Не удалось пересчитать рецепт. ${error.message}`, true);
        } finally {
            if (scaleRequest === controller) {
                scaleRequest = undefined;
                scaleForm.removeAttribute("aria-busy");
            }
        }
    });

    syncMode();
    syncIngredient();
    display(recipe);
    return panel;
}

function renderRecipe(recipe) {
    recipeTitle.textContent = recipe.title;
    recipeContent.querySelector("#recipe-description").textContent = recipe.description;

    const categories = recipeContent.querySelector("#recipe-categories");
    categories.replaceChildren(...recipe.categories.map(category => {
        const item = element("li", "", "with-icon");
        item.append(createIcon("utensils"), category.name);
        return item;
    }));
    categories.hidden = recipe.categories.length === 0;

    const photo = recipeContent.querySelector("#recipe-photo");
    photo.hidden = !recipe.photoUrl;
    photo.alt = `Фото блюда «${recipe.title}»`;
    photo.onerror = () => { photo.hidden = true; };
    if (recipe.photoUrl) photo.src = recipe.photoUrl;

    const steps = recipeContent.querySelector("#recipe-steps");
    steps.replaceChildren(...recipe.steps.map((step, index) => {
        const row = element("li");
        const number = element("span", index + 1, "recipe-step-number");
        number.setAttribute("aria-hidden", "true");
        row.append(number, element("span", step));
        return row;
    }));

    const equipment = recipeContent.querySelector("#recipe-equipment");
    equipment.replaceChildren(...recipe.equipment.map(item => element("li", item.name)));
    equipment.closest("section").hidden = recipe.equipment.length === 0;

    recipeContent.querySelector("#recipe-freezing").hidden = !recipe.freezable;
    recipeContent.querySelector("#recipe-freezing-note").textContent = recipe.freezingNote?.trim() ?? "";

    const ingredients = recipeContent.querySelector("#recipe-ingredients");
    const amountLabels = new Map();
    ingredients.replaceChildren(...recipe.ingredients.map(ingredient => {
        const item = element("li", "", "recipe-ingredient-row");
        const name = element("span", ingredient.productName, "recipe-ingredient-name");
        const quantity = element("span", "", "recipe-ingredient-amount");
        amountLabels.set(ingredient.id, quantity);
        item.append(name, quantity);
        return item;
    }));

    const facts = recipeContent.querySelector("#recipe-detail-facts");
    function updatePreview({servings, ingredients}) {
        facts.replaceChildren(recipeFacts({...recipe, servings}));
        for (const ingredient of ingredients) {
            const label = amountLabels.get(ingredient.id);
            const preview = ingredientAmount(ingredient);
            const full = ingredientAmount(ingredient, true);
            label.textContent = preview;
            if (preview === full) label.removeAttribute("title");
            else label.title = full;
        }
    }

    recipeContent.querySelector("#recipe-scaling-panel").replaceChildren(renderScaling(recipe, updatePreview));
}

async function removeRecipe(recipe) {
    if (!await confirmAction(`Удалить рецепт «${recipe.title}»?`, "Рецепт исчезнет из каталога и плана готовки.")) return;

    deleteRecipe.disabled = true;
    recipeStatus.textContent = "Удаляем рецепт…";
    try {
        await request(`${RECIPES_URL}/${recipe.id}`, {method: "DELETE"});
        window.location.replace(catalogUrl.href);
    } catch (error) {
        recipeStatus.textContent = `Не удалось удалить рецепт. ${error.message}`;
        deleteRecipe.disabled = false;
    }
}

async function loadRecipe() {
    retry.hidden = true;
    if (!/^[1-9]\d*$/.test(recipeId) || Number(recipeId) > 2147483647) {
        recipeStatus.textContent = "Проверь адрес рецепта или открой его из каталога.";
        return;
    }
    recipeStatus.textContent = "Загружаем рецепт…";
    try {
        const response = await request(`${RECIPES_URL}/${recipeId}`);
        const recipe = await response.json();
        renderRecipe(recipe);
        document.title = `${recipe.title} · Кулинарная книга`;

        const editorUrl = new URL("/recipe-editor.html", window.location.origin);
        editorUrl.searchParams.set("id", recipe.id);
        if (catalogQuery.size) editorUrl.searchParams.set("catalog", catalogQuery.toString());
        editRecipe.href = editorUrl.href;
        deleteRecipe.onclick = () => removeRecipe(recipe);

        recipeStatus.textContent = "";
        recipeContent.hidden = false;
        recipeActions.hidden = false;
    } catch (error) {
        recipeStatus.textContent = `Не удалось открыть рецепт. ${error.message}`;
        retry.hidden = false;
    }
}

document.querySelector("#back-to-catalog").href = catalogUrl.href;
retry.addEventListener("click", loadRecipe);
loadRecipe();
