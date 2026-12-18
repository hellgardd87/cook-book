const brand = document.querySelector(".brand");
const hat = brand.querySelector(".icon");
const canAnimate = matchMedia("(hover: hover) and (prefers-reduced-motion: no-preference)");

brand.addEventListener("mouseenter", () => {
    if (canAnimate.matches) hat.classList.add("is-hopping");
});

function finishHop() {
    hat.classList.remove("is-hopping");
}

hat.addEventListener("animationend", finishHop);
hat.addEventListener("animationcancel", finishHop);
