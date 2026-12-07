import { RoomSession } from "./application/room-session.js";
import { HttpRooms } from "./adapter/out/http-rooms.js";
import { BrowserSeats } from "./adapter/out/browser-seats.js";
import { bindTheme } from "./adapter/out/browser-theme.js";
import { DomView } from "./adapter/in/dom-view.js";

bindTheme(document.getElementById("dark-mode"));
const view = new DomView();
try {
    const config = await fetch("/config");
    if (!config.ok) throw new Error("No se pudo leer la configuración del frontend.");
    const gateway = new HttpRooms((await config.text()).trim());
    const session = new RoomSession(gateway, new BrowserSeats(), state => view.render(state));
    view.bind(session);
    view.render(session.state);

    const room = new URL(location.href).searchParams.get("sala");
    if (room) await session.open("watch", room.trim().toUpperCase());
    window.setInterval(() => session.synchronize(), 1500);
    window.setInterval(() => view.renderClocks(session.state), 200);
} catch (error) {
    const message = document.getElementById("error");
    message.textContent = error.message;
    message.hidden = false;
}
