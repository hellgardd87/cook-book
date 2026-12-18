export function servingsControl(input) {
    const wrapper = document.createElement("div");
    wrapper.className = "scale-stepper";
    input.before(wrapper);
    input.hidden = true;
    const display = document.createElement("output");
    display.setAttribute("aria-label", "Число порций");

    function button(direction, text, label) {
        const button = document.createElement("button");
        button.type = "button";
        button.dataset.step = direction;
        button.textContent = text;
        button.setAttribute("aria-label", label);
        button.onclick = () => {
            const count = input.valueAsNumber;
            input.value = direction === "down" ? Math.ceil(count) - 1 : Math.floor(count) + 1;
            sync();
            input.dispatchEvent(new Event("input", {bubbles: true}));
        };
        return button;
    }

    const minus = button("down", "−", "Уменьшить число порций");
    const plus = button("up", "+", "Увеличить число порций");
    wrapper.append(minus, input, display, plus);
    function sync() {
        display.value = input.value.replace(".", ",");
        minus.disabled = input.valueAsNumber <= Number(input.min);
        plus.disabled = input.valueAsNumber >= Number(input.max);
    }
    sync();
    return sync;
}
