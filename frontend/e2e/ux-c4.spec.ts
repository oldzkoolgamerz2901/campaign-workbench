import { test, expect } from '@playwright/test';
import { mkdtemp, writeFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('WRITE-01–06 permanent preview and Card-only fields retain editor context at each viewport', async ({
  page,
  request,
}, info) => {
  test.setTimeout(90_000);
  const root = await mkdtemp(join(tmpdir(), 'ux-c4-'));
  try {
    for (let i = 0; i < 35; i++)
      await writeFile(join(root, `reference-${i}.md`), `# Reference ${i}\nResearch material.`);
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'UX-C4', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    await request.post(`${base}/sources/refresh`);
    const draft = await (
      await request.post(`${base}/drafts`, { data: { type: 'npc', template: false } })
    ).json();
    expect(
      (
        await request.put(`${base}/drafts/${draft.id}`, {
          data: {
            revision: draft.revision,
            fields: {
              ...draft.fields,
              title: 'Panel context',
              body: '# Writing context\n' + 'Long writing passage.\n'.repeat(200),
            },
          },
        })
      ).ok(),
    ).toBe(true);
    await page.goto(`/writing?campaign=${campaign.id}&draft=${draft.id}`);
    await expect(page.getByLabel('Title', { exact: true })).toHaveValue('Panel context');
    for (const [width, height] of [
      [1280, 800],
      [1440, 900],
      [390, 844],
    ]) {
      await page.setViewportSize({ width, height });
      const card = page.locator('.preview-panel playing-card');
      await expect(card).toBeVisible();
      await expect(page.getByRole('navigation', { name: 'Supporting panel modes' })).toHaveCount(0);
      await expect(page.getByRole('button', { name: /supporting panel/ })).toHaveCount(0);
      await expect(page.getByLabel('Markdown body')).toHaveValue(/Long writing passage/);
      await page
        .getByRole('navigation', { name: 'Editing tabs' })
        .getByRole('button', { name: 'Card', exact: true })
        .click();
      await expect(page.getByLabel('Card quote')).toBeVisible();
      await expect(page.getByLabel('Card back text', { exact: true })).toBeVisible();
      await expect(page.getByLabel('Markdown body')).toBeHidden();
      await page
        .getByRole('navigation', { name: 'Editing tabs' })
        .getByRole('button', { name: 'Document', exact: true })
        .click();
      await expect(page.getByLabel('Card quote')).toBeHidden();
      await expect(page.getByLabel('Card back text', { exact: true })).toBeHidden();
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
        true,
      );
      await page.screenshot({
        path: info.outputPath(`write-support-${width}.png`),
        fullPage: true,
      });
    }
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
