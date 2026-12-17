import { screen } from '@testing-library/dom';
import { describe, expect, it } from 'vitest';
import { renderVerifyEmailPage } from '../../src/pages/verifyEmailPage';

describe('email verification page', () => {
    it('подтверждает email по токену', async () => {
        history.replaceState({}, '', '/verify-email?token=good-token');

        await renderVerifyEmailPage();

        expect(await screen.findByText('Email успешно подтвержден')).not.toBeNull();
    });

    it('показывает ошибку без токена', async () => {
        history.replaceState({}, '', '/verify-email');

        await renderVerifyEmailPage();

        expect(await screen.findByText(/Ссылка недействительна/)).not.toBeNull();
    });

    it('показывает ошибку для недействительного токена', async () => {
        history.replaceState({}, '', '/verify-email?token=invalid-token');

        await renderVerifyEmailPage();

        expect(await screen.findByText('Недействительная ссылка')).not.toBeNull();
    });
});
