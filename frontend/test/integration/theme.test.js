import { screen } from '@testing-library/dom';
import { describe, expect, it } from 'vitest';
import { renderHomeBoard } from '../../src/components/homeBoard';
import {
    applyTheme,
    getTheme,
    themeLabel,
    toggleTheme,
} from '../../src/services/theme';

describe('theme', () => {
    it('применяет тёмную тему и сохраняет выбор', () => {
        applyTheme('dark');

        expect(document.documentElement.dataset.theme).toBe('dark');
        expect(document.documentElement.style.colorScheme).toBe('dark');
        expect(localStorage.getItem('theme')).toBe('dark');
        expect(getTheme()).toBe('dark');
        expect(themeLabel()).toBe('Включить светлую тему');
    });

    it('переключает тему', () => {
        applyTheme('light');

        toggleTheme();

        expect(getTheme()).toBe('dark');
        expect(localStorage.getItem('theme')).toBe('dark');
    });

    it('обновляет подпись кнопки в меню', () => {
        document.body.innerHTML = renderHomeBoard();

        applyTheme('dark');

        const button = screen.getByRole('menuitem', { name: 'Включить светлую тему', hidden: true });
        expect(button.textContent).toBe('Включить светлую тему');
    });

    it('поддерживает светлую тему по умолчанию', () => {
        applyTheme('light');

        expect(getTheme()).toBe('light');
        expect(themeLabel()).toBe('Включить тёмную тему');
    });
});
