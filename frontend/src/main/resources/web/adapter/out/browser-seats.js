export class BrowserSeats {
    // Conserva una sesión en memoria también cuando el navegador bloquea localStorage.
    #memory = new Map();

    get(code) {
        if (this.#memory.has(code)) return this.#memory.get(code);
        try {
            return JSON.parse(localStorage.getItem("chess-studio-seat-" + code));
        } catch {
            return null;
        }
    }

    save(code, seat) {
        this.#memory.set(code, seat);
        try {
            localStorage.setItem("chess-studio-seat-" + code, JSON.stringify(seat));
        } catch {
            // La sesión actual sigue disponible en memoria.
        }
    }
}
