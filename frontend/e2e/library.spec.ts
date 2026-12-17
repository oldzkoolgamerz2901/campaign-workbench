import { test, expect } from '@playwright/test';
import { mkdtemp, mkdir, writeFile, readFile, rm, symlink } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('register, browse, search, refresh, configure and reopen isolated campaigns', async ({
  page,
}) => {
  const root = await mkdtemp(join(tmpdir(), 'workbench-browser-'));
  const first = join(root, 'first'),
    second = join(root, 'second');
  const name = 'Library ' + root.split('/').pop();
  const original =
    '# Repeat\nFirst needle\n\n# Repeat\nSecond needle\n\n[next](nested/next%20page.md#destination)\n\n[missing](absent.md)\n\n| A | B |\n| - | - |\n| x | y |\n\n![remote](https://example.invalid/image.png)\n\n<script>window.campaignInjected = true</script>';
  await mkdir(join(first, 'nested'), { recursive: true });
  await mkdir(join(second, 'different'), { recursive: true });
  await writeFile(join(first, 'source.md'), original);
  await writeFile(join(first, 'nested/next page.md'), '# Destination\nLinked target');
  await writeFile(join(first, 'AGENTS.md'), '# Instructions');
  await symlink(join(first, 'source.md'), join(first, 'alias.md'));
  await writeFile(join(second, 'different/else.md'), '# Else\nOther campaign');
  const remote: string[] = [];
  page.on('request', (request) => {
    if (request.url().includes('example.invalid')) remote.push(request.url());
  });
  const management = page.getByRole('dialog', { name: 'Campaign management' });
  const openRegistration = management.getByRole('button', { name: 'Register a campaign', exact: true });
  const closeManagement = management.getByRole('button', { name: 'Close campaign management' });
  const register = async () => {
    const captured = page.waitForResponse(
      (response) =>
        response.request().method() === 'POST' &&
        new URL(response.url()).pathname.endsWith('/sources/refresh') &&
        response.ok(),
    );
    await management.getByRole('button', { name: 'Register', exact: true }).click();
    await captured;
    await expect(openRegistration).toBeVisible();
  };
  const manageCampaign = async () => {
    await page.getByRole('button', { name: 'Manage campaign', exact: true }).click();
  };
  try {
    const campaignsLoaded = page.waitForResponse(
      (response) =>
        response.request().method() === 'GET' &&
        new URL(response.url()).pathname === '/api/campaigns' &&
        response.ok(),
    );
    await page.goto('/library');
    const initial = await (await campaignsLoaded).json();
    if (initial.selected)
      await expect(page.getByLabel('Campaign', { exact: true })).toHaveValue(initial.selected);
    if (initial.campaigns.length) await manageCampaign();
    await expect(management).toBeVisible();
    await expect(page.locator('dialog[open]')).toHaveCount(1);
    await openRegistration.click();
    await expect(management.getByLabel('Display name')).toBeFocused();
    await management.getByRole('button', { name: 'Cancel' }).click();
    await expect(openRegistration).toBeFocused();
    await openRegistration.click();
    await management.getByLabel('Display name').fill(name);
    const invalidDirectory = join(first, 'missing');
    await management.getByLabel('Folder path').fill(invalidDirectory);
    await management.getByRole('button', { name: 'Register', exact: true }).click();
    await expect(management.getByRole('alert')).toBeVisible();
    await expect(management.getByLabel('Display name')).toHaveValue(name);
    await expect(management.getByLabel('Folder path')).toHaveValue(invalidDirectory);
    await management.getByLabel('Folder path').fill(first);
    await register();
    await expect(management.getByRole('heading', { name })).toBeVisible();
    await closeManagement.click();
    await expect(page.getByLabel('Campaign', { exact: true }).locator('option:checked')).toHaveText(
      name,
    );
    await expect(page.getByLabel('Campaign', { exact: true })).toBeEnabled();
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await expect(
      page.getByRole('button', { name: new RegExp('^' + 'source.md'.replaceAll('.', '[.]')) }),
    ).toBeVisible();
    await expect(
      page.getByRole('button', { name: new RegExp('^' + 'AGENTS.md'.replaceAll('.', '[.]')) }),
    ).toHaveCount(0);
    await expect(
      page.getByRole('button', { name: new RegExp('^' + 'alias.md'.replaceAll('.', '[.]')) }),
    ).toHaveCount(0);
    await page.getByLabel('Search Library').fill('NEEDLE');
    await page.getByRole('button', { name: 'Search', exact: true }).click();
    const hits = page.locator('.catalogue-row button');
    await expect(hits).toHaveCount(1);
    await hits.first().click();
    await expect(page.locator('.document-reader')).toContainText('Second needle');
    await expect(page.locator('.document-reader table')).toBeVisible();
    await expect(page.locator('.document-reader img')).toHaveCount(0);
    expect(await page.evaluate(() => 'campaignInjected' in window)).toBe(false);
    expect(remote).toEqual([]);
    await page.getByRole('link', { name: 'next', exact: true }).click();
    await expect(page.locator('.document-reader')).toContainText('Linked target');
    await page.getByRole('button', { name: 'Clear search', exact: true }).click();
    await page
      .getByRole('button', { name: new RegExp('^' + 'source.md'.replaceAll('.', '[.]')) })
      .click();
    await expect(page.locator('.document-reader')).toContainText(
      'Missing or unsupported captured Source document/section link',
    );
    await expect(page.getByRole('complementary', { name: 'Related cards' })).toHaveCount(0);
    await page.getByRole('link', { name: 'missing', exact: true }).click();
    await expect(page.getByRole('alert')).toContainText('unavailable');
    expect(await readFile(join(first, 'source.md'), 'utf8')).toBe(original);
    await writeFile(join(first, 'source.md'), '# Updated\nNew passage');
    await page
      .getByRole('button', { name: new RegExp('^' + 'source.md'.replaceAll('.', '[.]')) })
      .click();
    await expect(page.locator('.document-reader')).toContainText('First needle');
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await page
      .getByRole('button', { name: new RegExp('^' + 'source.md'.replaceAll('.', '[.]')) })
      .click();
    await expect(page.locator('.document-reader')).toContainText('New passage');
    await manageCampaign();
    await management.getByRole('button', { name: 'Source rules', exact: true }).click();
    const includes = management.getByLabel('Include patterns');
    const originalIncludes = await includes.inputValue();
    await includes.fill('');
    await management.getByLabel('Exclude patterns').fill('**/AGENTS.md\nsource.md');
    const saveRules = management.getByRole('button', { name: 'Save source rules' });
    await saveRules.click();
    await expect(management.getByRole('alert')).toBeVisible();
    await expect(management.getByLabel('Exclude patterns')).toHaveValue('**/AGENTS.md\nsource.md');
    await includes.fill(originalIncludes);
    await saveRules.click();
    await expect(management.getByRole('status')).toContainText('Source rules saved');
    await management.getByRole('button', { name: 'Back' }).click();
    await openRegistration.click();
    await management.getByLabel('Display name').fill(name + ' Other');
    await management.getByLabel('Folder path').fill(second);
    let registrationRequests = 0;
    page.on('request', (request) => {
      if (request.method() === 'POST' && new URL(request.url()).pathname === '/api/campaigns')
        registrationRequests++;
    });
    await page.route('**/sources/refresh', (route) =>
      route.fulfill({ status: 422, json: { detail: 'Folder temporarily unavailable.' } }),
    );
    await management.getByRole('button', { name: 'Register', exact: true }).click();
    await expect(management.getByRole('alert')).toHaveText('Campaign registered. Folder temporarily unavailable.');
    await page.unroute('**/sources/refresh');
    await management.getByRole('button', { name: 'Retry selection and refresh' }).click();
    await expect(openRegistration).toBeVisible();
    await expect(management.getByRole('heading', { name: name + ' Other' })).toBeVisible();
    await closeManagement.click();
    expect(registrationRequests).toBe(1);
    await expect(page.getByLabel('Campaign', { exact: true }).locator('option:checked')).toHaveText(
      name + ' Other',
    );
    await expect(page.getByLabel('Campaign', { exact: true })).toBeEnabled();
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await expect(
      page.getByRole('button', {
        name: new RegExp('^' + 'different/else.md'.replaceAll('.', '[.]')),
      }),
    ).toBeVisible();
    await expect(
      page.getByRole('button', {
        name: new RegExp('^' + 'nested/next page.md'.replaceAll('.', '[.]')),
      }),
    ).toHaveCount(0);
    const selector = page.getByLabel('Campaign', { exact: true });
    await page.reload();
    await expect(
      page.getByRole('button', {
        name: new RegExp('^' + 'different/else.md'.replaceAll('.', '[.]')),
      }),
    ).toBeVisible();
    await selector.selectOption({ label: name });
    await expect(selector).toBeEnabled();
    await expect(
      page.getByRole('button', {
        name: new RegExp('^' + 'nested/next page.md'.replaceAll('.', '[.]')),
      }),
    ).toBeVisible();
    expect(await readFile(join(first, 'source.md'), 'utf8')).toBe('# Updated\nNew passage');

    await page.getByRole('button', { name: 'Write', exact: true }).click();
    await page.getByRole('button', { name: 'More writing actions' }).click();
    await page.getByRole('menuitem', { name: 'Manage campaign' }).click();
    await openRegistration.click();
    await expect(management).toBeVisible();
    await management.getByRole('button', { name: 'Cancel' }).click();
    await closeManagement.click();

    await page.getByRole('button', { name: 'Prepare', exact: true }).click();
    await page.getByRole('button', { name: 'More session actions' }).click();
    await page.getByRole('menuitem', { name: 'Manage campaign' }).click();
    await openRegistration.click();
    await expect(management).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(management).toBeHidden();
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
