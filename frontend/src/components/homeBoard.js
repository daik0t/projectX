import { themeLabel } from "../services/theme";

export function renderHomeBoard() {
    return `
    <div class="home-board-overlay" id="home-board-overlay" aria-hidden="true"></div>
    <div class="home-board" id="home-board" role="menu" aria-label="Меню" aria-hidden="true">
        <button id="btn-theme" type="button" role="menuitem">${themeLabel()}</button>
        <button class="btn-exit" id="btn-exit" type="button" role="menuitem">Выход</button>
    </div>
    `
}
