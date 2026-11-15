// Local assets: the Monday-first calendar is identical on desktop and mobile.
document.querySelectorAll('input[type="date"]').forEach(input => {
  input.dataset.calendar = 'true';
  input.placeholder = 'YYYY-MM-DD';
  input.pattern = '[0-9]{4}-[0-9]{2}-[0-9]{2}';
  flatpickr(input, {
    locale: { ...flatpickr.l10ns.lt, firstDayOfWeek: 1 },
    dateFormat: 'Y-m-d',
    disableMobile: true,
    allowInput: true,
    minDate: input.min || undefined,
    maxDate: input.max || undefined,
    onChange: () => input.setCustomValidity('')
  });
});
