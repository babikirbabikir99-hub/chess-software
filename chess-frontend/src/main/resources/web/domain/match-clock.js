export function isRunning(status) {
    return status === "PLAYING" || status === "CHECK";
}

export function remainingTime(room, side, now) {
    if (!room?.clock) return null;
    const bank = room.clock[side];
    const elapsed = side === room.turn && isRunning(room.status)
        ? Math.max(0, now - room.clock.receivedAt) : 0;
    return Math.max(0, bank - elapsed);
}

export function formatTime(milliseconds) {
    const seconds = Math.ceil(milliseconds / 1000);
    return Math.floor(seconds / 60) + ":" + String(seconds % 60).padStart(2, "0");
}
