(function (phone, code, action) {
    if (location.origin !== 'https://parent.geotrackny.com') return 'other';
    const path = location.pathname.toLowerCase().replace(/\/$/, '');
    const phoneField = document.querySelector('form input#Phone[name="Phone"]');
    const sms = document.querySelector('form input[name="Communication"][value="SMS"]');
    const login = document.querySelector('form #submitBtn[type="submit"]');
    const fill = (input, value) => {
        input.value = value;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        input.dispatchEvent(new Event('change', { bubbles: true }));
    };
    if (path === '/account/login' && phoneField && sms && login &&
        phoneField.form === sms.form && sms.form === login.form &&
        new URL(login.form.action).origin === location.origin) {
        if (phone && action === 'request' && !login.disabled) {
            fill(phoneField, phone);
            if (!sms.checked) sms.click();
            login.click();
            return 'requested';
        }
        return 'login';
    }

    const fields = [...document.querySelectorAll('form input')].filter(input =>
        ['text', 'tel', 'number', 'password'].includes(input.type) &&
        input.offsetWidth > 0 && input.offsetHeight > 0 &&
        !input.disabled && !input.readOnly && input.name.toLowerCase() !== 'phone' &&
        new URL(input.form.action).origin === location.origin &&
        (input.autocomplete === 'one-time-code' ||
            /^(?:(?:sms|verification|security|confirmation|validation|access|auth|pass|login)[_-]?)?(?:code|pin|otp)$/i
                .test(input.name || input.id))
    );
    if (fields.length !== 1) return 'other';
    const field = fields[0];
    if (!code) return 'verification';
    if (field.value || (field.maxLength > 0 && code.length > field.maxLength)) return 'verification';
    const submit = [...field.form.querySelectorAll('button, input[type="submit"]')]
        .filter(button => button.type === 'submit' && !button.disabled && button.offsetWidth > 0 &&
            !button.hasAttribute('formaction'));
    if (submit.length !== 1) return 'verification';
    fill(field, code);
    submit[0].click();
    return 'submitted';
})
