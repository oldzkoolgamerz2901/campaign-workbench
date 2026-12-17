import { expect, test } from '@playwright/test';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test.use({ hasTouch: true });

test('C13 Material menus keep keyboard behavior and leave the first outside click available', async ({
  page,
  request,
}) => {
  page.setDefaultTimeout(6000);
  const root = await mkdtemp(join(tmpdir(), 'action-menus-'));
  try {
    const response = await request.post('/api/campaigns', {
      data: { name: 'Action menus', directory: root },
    });
    expect(response.ok(), await response.text()).toBe(true);
    const campaign = await response.json();
    const session = await (
      await request.post(`/api/campaigns/${campaign.id}/sessions`, {
        data: { title: 'Menu session', objective: '' },
      })
    ).json();
    await page.goto(`/?campaign=${campaign.id}&session=${session.id}`);
    const more = page.getByRole('button', { name: 'More session actions' });
    const view = page.getByRole('button', { name: 'View ▾', exact: true });
    const menu = page.getByRole('menu');
    await more.press('Enter');
    await expect(menu.getByRole('menuitem', { name: 'Manage campaign' })).toBeFocused();
    await expect(menu.getByRole('menuitem', { name: 'Export session' })).toBeEnabled();
    await page.keyboard.press('ArrowDown');
    await expect(menu.getByRole('menuitem', { name: 'Export session' })).toBeFocused();
    await page.keyboard.press('Escape');
    await expect(menu).toHaveCount(0);
    await expect(more).toBeFocused();

    await view.click();
    await more.click();
    await expect(menu).toHaveCount(1);
    await expect(menu.getByRole('menuitem', { name: 'Manage campaign' })).toBeVisible();
    await more.click();
    await expect(menu).toHaveCount(0);

    await more.click();
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Write', exact: true })
      .tap();
    const writing = page.getByRole('button', { name: 'More writing actions' });
    await expect(writing).toBeVisible();
    await expect(menu).toHaveCount(0);
    await writing.click();
    await menu.getByRole('menuitem', { name: 'Manage campaign' }).click();
    await expect(menu).toHaveCount(0);
    await page.getByRole('button', { name: 'Close campaign management' }).click();
    await writing.press('Space');
    await expect(menu).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(writing).toBeFocused();
    await expect(menu).toHaveCount(0);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
