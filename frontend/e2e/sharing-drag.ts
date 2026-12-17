import { expect, Page, Locator } from '@playwright/test';

export async function drag(page: Page, source: Locator, target: Locator) {
  await source.scrollIntoViewIfNeeded();
  await target.scrollIntoViewIfNeeded();
  const from = (await source.boundingBox())!;
  await page.mouse.move(from.x + from.width / 2, from.y + 150);
  await page.mouse.down();
  await page.mouse.move(from.x + from.width / 2 + 15, from.y + 155, { steps: 4 });
  await expect(page.locator('.cdk-drag-preview')).toBeVisible();
  const to = (await target.boundingBox())!;
  await page.mouse.move(to.x + to.width / 4, to.y + 150, { steps: 12 });
  await expect(target.locator('xpath=../..')).toHaveClass(/sharing-insert-before/);
  await page.mouse.up();
}

export async function expandedCard(page: Page, source: Locator) {
  const expanded = page.getByRole('dialog', { name: 'Expanded card', exact: true });
  if (!(await expanded.isVisible())) await source.locator('article').click();
  await expect(expanded).toBeVisible();
  await expect(expanded.locator('.expanded-title')).toHaveCount(0);
  return expanded;
}

export async function cardAction(page: Page, source: Locator, action: string) {
  const dialog = page.getByRole('dialog', { name: 'Expanded card', exact: true });
  const surface = (await dialog.isVisible()) ? dialog : source;
  await surface.getByLabel('Card actions', { exact: true }).click();
  const label = action === 'Return to Group' ? action : action + '…';
  await surface.getByRole('button', { name: label, exact: true }).click();
}

export async function claimCard(page: Page, source: Locator) {
  const expanded = await expandedCard(page, source);
  await expanded.getByRole('button', { name: 'Claim to My Cards' }).click();
}

export async function moveSharedCard(page: Page, source: Locator, destination: string) {
  await cardAction(page, source, 'Move to');
  const editor = page.getByRole('dialog', { name: 'Move card' });
  await expect(editor.getByText('Position', { exact: true })).toHaveCount(0);
  await editor.getByRole('radio', { name: destination, exact: true }).check();
  await editor.getByRole('button', { name: 'Move', exact: true }).click();
}
