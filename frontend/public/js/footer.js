const footer = document.createElement("footer");
footer.className = "site-footer";
footer.innerHTML = `
    <div class="layout footer-inner">
        <strong>Разработчики</strong>
        <address>
            <span>Культишов В.А. <a href="mailto:kultishovva23@oiate.ru">kultishovva23@oiate.ru</a></span>
            <span>Сабадыш Д.В. <a href="mailto:sabadyshdv23@oiate.ru">sabadyshdv23@oiate.ru</a></span>
        </address>
    </div>`;
document.querySelector("main").after(footer);
