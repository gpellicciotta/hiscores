## Walkthrough & Validation

Command: npx playwright test tests/e2e/recycle-bin.spec.js tests/e2e/inbox.spec.js --grep filters entries and restores|discards selected notifications --project desktop-light --reporter=line (exit 1)

```text
[... 36 lines omitted ...]
    > 73 |         await expect(page.getByRole('searchbox', { name: /find/i })).toBeVisible({ timeout: 5000 });
         |                                                                      ^
      74 |         await page.getByRole('searchbox', { name: /find/i }).fill('snake');
      75 |         await expect(page.locator('li[data-bin-id]')).toHaveCount(2);
      76 |         await page.getByRole('checkbox', { name: /select all/i }).check();
        at C:\Dev-Projects\hiscores\.plan\work\T0042-rebuild-the-recycle-bin-and-inbox-views-on\webapp\tests\e2e\recycle-bin.spec.js:73:70

    Error Context: test-results\recycle-bin-recycle-bin-fi-7e865-es-a-selection-in-one-batch-desktop-light\error-context.md


  2) [desktop-light] › tests\e2e\inbox.spec.js:90:5 › inbox › discards selected notifications in one batch 

    Error: expect(received).toBe(expected) // Object.is equality

    Expected: true
    Received: false

    Call Log:
    - Timeout 5000ms exceeded while waiting on the predicate

      93 |         await card(page, 87).getByRole('checkbox').check();
      94 |         await page.getByRole('button', { name: 'Discard', exact: true }).click();
    > 95 |         await expect.poll(() => log.writes.some(write => write.path === '/api/notifications/discard')).toBe(true);
         |                                                                                                        ^
      96 |     });
      97 |     test('asks a visitor to sign in', async ({ page }) => {
      98 |         await mockApi(page, {});
        at C:\Dev-Projects\hiscores\.plan\work\T0042-rebuild-the-recycle-bin-and-inbox-views-on\webapp\tests\e2e\inbox.spec.js:95:104

    Error Context: test-results\inbox-inbox-discards-selected-notifications-in-one-batch-desktop-light\error-context.md


  2 failed
    [desktop-light] › tests\e2e\inbox.spec.js:90:5 › inbox › discards selected notifications in one batch 
    [desktop-light] › tests\e2e\recycle-bin.spec.js:71:5 › recycle bin › filters entries and restores a selection in one batch 
```
