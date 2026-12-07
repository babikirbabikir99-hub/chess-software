const key = "chess-studio-dark";

export function bindTheme(toggle) {
    try {
        toggle.checked = localStorage.getItem(key) !== "false";
    } catch {
        toggle.checked = true;
    }

    const apply = () => {
        document.documentElement.dataset.theme = toggle.checked ? "dark" : "light";
    };
    apply();

    toggle.addEventListener("change", () => {
        apply();
        try {
            localStorage.setItem(key, String(toggle.checked));
        } catch {
            // El tema sigue funcionando aunque no se pueda guardar la preferencia.
        }
    });
}
