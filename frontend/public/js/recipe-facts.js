const svgNamespace = "http://www.w3.org/2000/svg";
const quantityFormat = new Intl.NumberFormat("ru-RU", {maximumSignificantDigits: 15});
const previewPrecision = {
    maximumFractionDigits: 2,
    maximumSignificantDigits: 3,
    roundingPriority: "morePrecision"
};
const previewQuantityFormat = new Intl.NumberFormat("ru-RU", previewPrecision);
const servingPlural = new Intl.PluralRules("ru-RU", previewPrecision);
const servingLabels = {one: "порция", few: "порции", many: "порций", other: "порции"};

export function formatRecipeQuantity(quantity, full = false) {
    return (full ? quantityFormat : previewQuantityFormat).format(quantity);
}

export function createIcon(name) {
    const icon = document.createElementNS(svgNamespace, "svg");
    icon.setAttribute("class", "icon");
    icon.setAttribute("aria-hidden", "true");
    const use = document.createElementNS(svgNamespace, "use");
    use.setAttribute("href", `/icons/lucide.svg?v=2#${name}`);
    icon.append(use);
    return icon;
}

export function recipeFacts({totalMinutes, activeMinutes, servings}, compact = false) {
    const list = document.createElement("dl");
    list.className = "recipe-facts";
    const formattedServings = formatRecipeQuantity(servings);
    const fullServings = formatRecipeQuantity(servings, true);
    const servingLabel = servingLabels[servingPlural.select(servings)];
    const facts = [
        ["clock", "Общее время приготовления", `${totalMinutes} мин`, "всего"]
    ];
    if (!compact) {
        facts.push(["timer", "Активное время приготовления", `${activeMinutes} мин`, "активно"]);
    }
    facts.push(["users", "Количество порций", formattedServings, servingLabel]);

    for (const [iconName, label, value, caption] of facts) {
        const group = document.createElement("div");
        group.title = label;
        const term = document.createElement("dt");
        term.className = "visually-hidden";
        term.textContent = label;
        const description = document.createElement("dd");
        description.className = "with-icon";
        description.append(createIcon(iconName));
        if (compact) {
            description.append(iconName === "users" ? `${value} ${caption}` : value);
        } else {
            const text = document.createElement("span");
            const reading = document.createElement("strong");
            const subtitle = document.createElement("span");
            reading.textContent = value;
            if (iconName === "users" && value !== fullServings) reading.title = fullServings;
            subtitle.textContent = caption;
            text.append(reading, " ", subtitle);
            description.append(text);
        }
        group.append(term, description);
        list.append(group);
    }
    return list;
}
