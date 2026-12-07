import { colorOf, squareAt } from "../../domain/board.js";
import { formatTime, isRunning, remainingTime } from "../../domain/match-clock.js";

const difficulties = { FACIL: "Fácil", MEDIA: "Media", DIFICIL: "Difícil" };

const pieces = {
    k: ["♚", "rey"], q: ["♛", "dama"], r: ["♜", "torre"],
    b: ["♝", "alfil"], n: ["♞", "caballo"], p: ["♟", "peón"],
};

function element(tag, css, text) {
    const node = document.createElement(tag);
    if (css) node.className = css;
    if (text) node.textContent = text;
    return node;
}

function team(color) {
    return color === "White" ? "Blancas" : "Negras";
}

function gameStatus(room, color) {
    if (!room) return "Crea una sala o entra con un código.";
    if (room.status === "WAITING") return "Comparte el código para que se una el segundo jugador.";
    if (room.status === "CHECKMATE") {
        return "Jaque mate. Ganan las " + team(room.turn === "White" ? "Black" : "White").toLowerCase() + ".";
    }
    if (room.status === "TIMEOUT") {
        return "Tiempo agotado. Ganan las " + team(room.turn === "White" ? "Black" : "White").toLowerCase() + ".";
    }
    if (room.status === "DRAW_TIMEOUT") return "Tablas por tiempo agotado: el rival solo tiene su rey.";
    if (room.status === "STALEMATE") return "Tablas por ahogado.";
    if (room.status === "DRAW_MATERIAL") return "Tablas por material insuficiente.";
    if (room.status === "DRAW_REPETITION") return "Tablas por repetición quíntuple.";
    if (room.status === "DRAW_75_MOVES") return "Tablas por la regla de los 75 movimientos.";
    const turn = color === room.turn ? "Tu turno" : "Turno de " + team(room.turn).toLowerCase();
    return room.status === "CHECK" ? turn + " · Jaque" : turn;
}

export class DomView {
    #app;
    #focus = "e2";
    #movesKey;
    #notice = "";
    #lastRoom;
    #computerMode = false;

    constructor() {
        this.nodes = Object.fromEntries([...document.querySelectorAll("[id]")].map(node => [node.id, node]));
    }

    bind(app) {
        this.#app = app;
        const { nodes } = this;
        nodes["computer-mode"].addEventListener("click", () => this.#setMode(!this.#computerMode));
        nodes["room-form"].addEventListener("submit", event => {
            event.preventDefault();
            this.#notice = "";
            const action = event.submitter?.value || "create";
            const difficulty = this.#computerMode ? nodes.difficulty.value : undefined;
            const name = difficulty ? nodes.name.value.trim() || "Jugador" : nodes.name.value;
            app.open(action, nodes.code.value.trim().toUpperCase(), name,
                { minutes: Number(nodes.minutes.value), difficulty });
        });
        nodes.copy.addEventListener("click", async () => {
            try {
                await navigator.clipboard.writeText(location.href);
                this.#notice = "Enlace copiado.";
            } catch {
                this.#notice = "Comparte el código " + app.state.room.code + " o copia el enlace del navegador.";
            }
            this.render(app.state);
        });
        nodes.previous.addEventListener("click", () => app.replay(app.state.ply - 1));
        nodes.next.addEventListener("click", () => app.replay(app.state.ply + 1));
        nodes.live.addEventListener("click", () => app.live());
        nodes.board.addEventListener("keydown", event => this.#navigate(event));
        const dialog = nodes["promotion-dialog"];
        dialog.addEventListener("close", () => app.promote(dialog.returnValue));
    }

    #setMode(computer) {
        this.#computerMode = computer;
        const { nodes } = this;
        nodes["computer-mode"].textContent = computer ? "Volver a salas" : "Jugar contra la máquina";
        nodes["computer-mode"].setAttribute("aria-expanded", String(computer));
        nodes["match-heading"].textContent = computer ? "Partida contra la máquina" : "Salas";
        nodes["opponent-options"].hidden = !computer;
        nodes["online-options"].hidden = computer;
        nodes["new-match"].textContent = computer ? "Empezar partida" : "Crear sala";
    }

    render(state) {
        const { nodes } = this;
        const { room, online, busy, error } = state;
        nodes["room-title"].textContent = room ? "Sala " + room.code : "Tablero";
        nodes.status.textContent = state.replaying ? "Estás viendo una posición del historial." : gameStatus(room, state.color);
        nodes.connection.textContent = online ? (room ? "Sala conectada" : "Tablero local") : "Sin conexión";
        nodes.connection.classList.toggle("offline", !online);
        nodes.copy.hidden = !room;
        nodes["opponent-note"].hidden = !room?.difficulty;
        nodes["opponent-note"].textContent = room?.difficulty ? "Rival: máquina · " + difficulties[room.difficulty] : "";
        nodes.error.hidden = !error;
        nodes.error.textContent = error;
        nodes.notice.hidden = !this.#notice;
        nodes.notice.textContent = this.#notice;
        for (const button of nodes["room-form"].querySelectorAll("button")) button.disabled = busy;
        if (room && room.code !== this.#lastRoom) {
            this.#setMode(Boolean(room.difficulty));
            nodes.code.value = room.code;
            const url = new URL(location.href);
            url.searchParams.set("sala", room.code);
            history.replaceState(null, "", url);
            this.#lastRoom = room.code;
        }
        const flipped = state.color === "Black";
        this.#player(nodes["top-player"], flipped ? "White" : "Black", state);
        this.#player(nodes["bottom-player"], flipped ? "Black" : "White", state);
        this.renderClocks(state);
        this.#board(state, flipped);
        this.#history(state);
        const dialog = nodes["promotion-dialog"];
        if (state.promotion && !dialog.open) {
            dialog.returnValue = "";
            dialog.showModal();
        } else if (!state.promotion && dialog.open) {
            dialog.close();
        }
    }

    #player(node, color, state) {
        const name = color === "White" ? state.room?.white : state.room?.black;
        const yours = color === state.color;
        const turn = !state.replaying && state.room?.turn === color
            && isRunning(state.room.status);
        node.classList.toggle("turn", turn);
        const identity = yours ? "Tú · " + team(color) : team(color);
        const details = turn ? identity + " · Turno" : identity;
        const clock = element("span", "player-clock");
        clock.dataset.color = color;
        clock.setAttribute("role", "timer");
        clock.setAttribute("aria-label", "Reloj de " + team(color).toLowerCase());
        node.replaceChildren(element("span", "disc " + color),
            element("span", "player-name", name || "Sin jugador"), element("span", "player-detail", details), clock);
    }

    renderClocks(state) {
        const now = performance.now();
        for (const clock of document.querySelectorAll(".player-clock")) {
            const remaining = remainingTime(state.room, clock.dataset.color, now);
            clock.hidden = remaining === null;
            if (remaining === null) continue;
            const formatted = formatTime(remaining);
            if (clock.textContent !== formatted) clock.textContent = formatted;
            clock.classList.toggle("running", clock.dataset.color === state.room.turn && isRunning(state.room.status));
            clock.classList.toggle("low", remaining <= 10_000);
        }
    }

    #board(state, flipped) {
        const container = this.nodes.board;
        const active = container.contains(document.activeElement);
        const fragment = document.createDocumentFragment();
        const last = state.room?.moves[state.ply - 1];
        for (let display = 0; display < 64; display++) {
            const index = flipped ? 63 - display : display;
            const square = squareAt(index);
            const piece = state.board[index];
            const color = colorOf(piece);
            const description = pieces[piece.toLowerCase()];
            const dark = (Math.floor(display / 8) + display % 8) % 2 !== 0;
            const button = element("button", "square " + (dark ? "dark" : "light"));
            button.type = "button";
            button.dataset.square = square;
            button.tabIndex = square === this.#focus ? 0 : -1;
            button.setAttribute("aria-label", square + (description ? ", " + description[1] + " · " + team(color) : ", vacía"));
            button.setAttribute("aria-pressed", String(state.selected === square));
            button.classList.toggle("available", state.canPlay);
            button.classList.toggle("selected", state.selected === square);
            button.classList.toggle("last", last?.from === square || last?.to === square);
            button.addEventListener("click", () => {
                this.#focus = square;
                this.#app.select(square, piece);
            });
            button.addEventListener("focus", () => {
                const previous = container.querySelector('[tabindex="0"]');
                if (previous && previous !== button) previous.tabIndex = -1;
                this.#focus = square;
                button.tabIndex = 0;
            });

            if (description) {
                const glyph = element("span", "piece " + color, description[0]);
                glyph.setAttribute("aria-hidden", "true");
                button.append(glyph);
            }
            if (display % 8 === 0) button.append(element("span", "coordinate rank", square[1]));
            if (display >= 56) button.append(element("span", "coordinate file", square[0]));
            fragment.append(button);
        }
        container.replaceChildren(fragment);
        if (active) container.querySelector('[tabindex="0"]').focus({ preventScroll: true });
    }

    #navigate(event) {
        const step = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -8, ArrowDown: 8 }[event.key];
        if (!step || !event.target.matches("button[data-square]")) return;
        event.preventDefault();
        const buttons = [...this.nodes.board.children];
        const from = buttons.indexOf(event.target);
        const to = from + step;
        if (Math.abs(step) === 1 && Math.floor(from / 8) !== Math.floor(to / 8)) return;
        buttons[to]?.focus();
    }

    #history(state) {
        const { nodes } = this;
        const moves = state.room?.moves ?? [];
        nodes["move-count"].textContent = moves.length + (moves.length === 1 ? " jugada" : " jugadas");
        nodes["empty-history"].hidden = moves.length > 0;
        nodes.replay.hidden = moves.length === 0;
        const key = state.room?.code + ":" + moves.length;
        if (key !== this.#movesKey) {
            const entries = moves.map((move, index) => {
                const item = element("li");
                const side = team(index % 2 === 0 ? "White" : "Black");
                const promotion = move.promotion ? " = " + pieces[move.promotion.toLowerCase()][1] : "";
                const button = element("button", "", move.from + " → " + move.to + promotion + " · " + side);
                button.type = "button";
                button.title = new Date(move.at).toLocaleString("es");
                button.addEventListener("click", () => this.#app.replay(index + 1));
                item.append(button);
                return item;
            });
            nodes.moves.replaceChildren(...entries);
            if (!state.replaying) nodes.moves.scrollTop = nodes.moves.scrollHeight;
            this.#movesKey = key;
        }
        [...nodes.moves.querySelectorAll("button")].forEach((button, index) =>
            button.setAttribute("aria-current", String(state.ply === index + 1)));
        nodes.previous.disabled = state.ply === 0 || state.busy;
        nodes.next.disabled = state.ply === moves.length || state.busy;
        nodes.live.disabled = !state.replaying || state.busy;
        nodes["replay-label"].textContent = state.replaying
            ? "Posición " + state.ply + " de " + moves.length
            : "Partida en directo";
    }
}
