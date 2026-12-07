function decode(text) {
    const room = { moves: [] };
    let seat;
    for (const line of text.split(/\r?\n/)) {
        const [type, ...fields] = line.split("\t");
        switch (type) {
            case "SESSION":
                seat = { token: fields[0], color: fields[1] };
                break;
            case "ROOM": {
                const [code, createdAt, status, turn, white, black, difficulty, whiteMs, blackMs] = fields;
                Object.assign(room, { code, createdAt, status, turn, white, black, difficulty });
                if (whiteMs !== undefined && whiteMs !== "" && blackMs !== undefined && blackMs !== "") {
                    room.clock = { White: Number(whiteMs), Black: Number(blackMs), receivedAt: performance.now() };
                }
                break;
            }
            case "INITIAL":
                [room.initial] = fields;
                break;
            case "MOVE": {
                const [from, to, at, board, promotion] = fields;
                room.moves.push({ from, to, at, board, promotion });
                break;
            }
            case "":
                break;
            default:
                throw new Error("El servidor devolvió un registro desconocido.");
        }
    }
    if (!room.code || !/^[prnbqk.]{64}$/i.test(room.initial)) {
        throw new Error("El servidor devolvió una partida incompleta.");
    }
    return { room, seat };
}

export class HttpRooms {
    constructor(baseUrl) {
        this.url = baseUrl.replace(/\/$/, "") + "/api/rooms";
    }

    create(name, { minutes = 0, difficulty } = {}) {
        const fields = { name, minutes };
        if (difficulty) fields.difficulty = difficulty;
        return this.#request("", fields);
    }

    join(code, name) {
        return this.#request("/" + encodeURIComponent(code) + "/join", { name });
    }

    async read(code) {
        const result = await this.#request("/" + encodeURIComponent(code));
        return result.room;
    }

    async play(code, token, ply, from, to, promotion) {
        const fields = { ply, from, to };
        if (promotion) fields.promotion = promotion;
        const result = await this.#request("/" + encodeURIComponent(code) + "/moves", fields, token);
        return result.room;
    }

    async #request(path, fields, token) {
        const options = { signal: AbortSignal.timeout(6000) };
        if (fields) {
            options.method = "POST";
            options.body = new URLSearchParams(fields);
        }
        if (token) options.headers = { Authorization: "Bearer " + token };

        let response, body;
        try {
            response = await fetch(this.url + path, options);
            body = await response.text();
        } catch {
            const error = new Error("No hay conexión con el servidor. Se volverá a intentar al consultar la sala.");
            error.offline = true;
            throw error;
        }
        if (!response.ok) throw new Error(body.trim() || "El servidor devolvió un error.");
        return decode(body);
    }
}
