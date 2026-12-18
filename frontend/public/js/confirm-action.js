export function confirmAction(title, message, action = "Удалить") {
    const dialog = document.createElement("dialog");
    dialog.className = "modal action-confirm";
    dialog.setAttribute("aria-labelledby", "confirm-title");
    dialog.setAttribute("aria-describedby", "confirm-message");
    dialog.innerHTML = `
        <form method="dialog" class="modal-box preview-inner">
            <h2 id="confirm-title"></h2>
            <p id="confirm-message"></p>
            <div class="preview-actions">
                <button class="btn button secondary" value="cancel" autofocus>Отмена</button>
                <button class="btn button primary" value="confirm"></button>
            </div>
        </form>`;
    dialog.querySelector("h2").textContent = title;
    dialog.querySelector("p").textContent = message;
    dialog.querySelector('[value="confirm"]').textContent = action;
    dialog.addEventListener("click", event => {
        if (event.target === dialog) dialog.close();
    });
    document.body.append(dialog);
    return new Promise(resolve => {
        dialog.addEventListener("close", () => {
            dialog.remove();
            resolve(dialog.returnValue === "confirm");
        }, {once: true});
        dialog.showModal();
    });
}
