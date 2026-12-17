import { screen, waitFor } from '@testing-library/dom';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { renderSettingsPage } from '../../src/pages/settingsPage';
import { seedSession } from '../helpers';
import { server, testUser } from '../msw/server';

async function openProfile() {
    seedSession();
    await renderSettingsPage();
    await screen.findByText('Tester');
}

describe('email binding', () => {
    it('привязывает почту через форму профиля', async () => {
        server.use(
            http.get('http://localhost/api/users/me', () =>
                HttpResponse.json({ ...testUser, email: null, emailVerified: false })
            )
        );

        const user = userEvent.setup();
        await openProfile();

        await user.click(screen.getByRole('button', { name: 'Привязать почту' }));
        await user.type(screen.getByLabelText('Email'), 'new@example.com');
        await user.click(screen.getByRole('button', { name: 'Отправить письмо' }));

        expect(await screen.findByText(/Письмо для подтверждения отправлено на new@example.com/))
            .not.toBeNull();
        await waitFor(() => {
            expect(document.querySelector('.profile-email').textContent).toBe('new@example.com');
        });
        expect(screen.getByRole('button', { name: 'Подтвердить почту' })).not.toBeNull();
    });

    it('повторно отправляет письмо для неподтверждённой почты', async () => {
        const user = userEvent.setup();
        await openProfile();

        await user.click(screen.getByRole('button', { name: 'Подтвердить почту' }));

        expect(await screen.findByText('Письмо для подтверждения отправлено')).not.toBeNull();
        expect(screen.queryByLabelText('Email')).toBeNull();
    });

    it('не показывает форму для подтверждённого email', async () => {
        server.use(
            http.get('http://localhost/api/users/me', () =>
                HttpResponse.json({ ...testUser, emailVerified: true })
            )
        );

        await openProfile();

        expect(screen.queryByRole('button', { name: 'Привязать почту' })).toBeNull();
        expect(screen.queryByRole('button', { name: 'Подтвердить почту' })).toBeNull();
        expect(screen.getByText('Email подтверждён и привязан к аккаунту.')).not.toBeNull();
    });

    it('проверяет формат email до запроса', async () => {
        server.use(
            http.get('http://localhost/api/users/me', () =>
                HttpResponse.json({ ...testUser, email: null, emailVerified: false })
            )
        );

        const user = userEvent.setup();
        await openProfile();

        await user.click(screen.getByRole('button', { name: 'Привязать почту' }));
        await user.type(screen.getByLabelText('Email'), 'bad-email');
        await user.click(screen.getByRole('button', { name: 'Отправить письмо' }));

        expect(await screen.findByText('Введите корректный email')).not.toBeNull();
    });
});
