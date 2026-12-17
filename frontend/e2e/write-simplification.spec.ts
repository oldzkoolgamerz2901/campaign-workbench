import { test, expect } from '@playwright/test';
import { mkdtemp, rm, readFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('WRITE-01–11 compact authoring preserves long front summary and back-only Details', async ({
  page,
  request,
}, info) => {
  const root = await mkdtemp(join(tmpdir(), 'write-simplification-'));
  try {
    const campaign = await (
      await request.post('/api/campaigns', {
        data: { name: 'Write simplification', directory: root },
      })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    const draft = await (
      await request.post(`${base}/drafts`, { data: { type: 'npc', template: false } })
    ).json();
    await page.goto(`/writing?campaign=${campaign.id}&draft=${draft.id}`);
    const tabs = page.getByRole('navigation', { name: 'Editing tabs' });
    const card = page.locator('.preview-panel playing-card');
    await expect(card).toBeVisible();
    await expect(page.getByLabel('Card quote')).toBeHidden();
    await expect(page.getByLabel('Card back text', { exact: true })).toBeHidden();
    await expect(
      page.getByRole('button', { name: /supporting panel|Open full document/ }),
    ).toHaveCount(0);
    await expect(page.locator('library-references, card-fit-preview, draft-reader')).toHaveCount(0);
    await page.getByLabel('Markdown body').fill('# Writer document\nIndependent body.');
    await tabs.getByRole('button', { name: 'Card', exact: true }).click();
    const summary = 'A summary that keeps its full authored value. '.repeat(15);
    const back = 'Back line with complete information.\n'.repeat(40);
    await page.getByLabel('Title', { exact: true }).fill('Summary keeper');
    await page.getByLabel('Card summary', { exact: true }).fill(summary);
    await page.getByLabel('Card quote').fill('A short quote');
    await page.getByLabel('Card back text', { exact: true }).fill(back);
    await expect(page.getByLabel('Card save status')).toHaveText('Saved');
    await expect(card.locator('svg [data-field="summary"]').last()).toContainText('…');
    await expect(card.locator('.fallback')).toHaveCount(0);
    const entry = (await (await request.get(`${base}/cards`)).json()).entries.find(
      (entry: any) => entry.draft === draft.id,
    );
    expect(entry.ready).toBe(true);
    expect(entry.preparationIssues).toEqual([]);
    const session = await (
      await request.post(`${base}/sessions`, { data: { title: 'Summary session', objective: '' } })
    ).json();
    const added = await request.post(`${base}/sessions/${session.id}/library`, {
      data: {
        revision: session.revision,
        key: entry.key,
        capture: null,
        draft: draft.id,
        draftRevision: entry.revision,
      },
    });
    expect(added.ok(), await added.text()).toBe(true);
    for (const width of [1440, 900, 390]) {
      await page.setViewportSize({ width, height: 900 });
      await expect(card).toBeVisible();
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
        true,
      );
      if (width > 650) {
        const editor = await page.locator('.draft-editor').boundingBox();
        const preview = await page.locator('.preview-panel').boundingBox();
        expect(Math.abs(editor!.y - preview!.y)).toBeLessThan(2);
      }
      await page.screenshot({ path: info.outputPath(`write-${width}.png`), fullPage: true });
    }
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    const details = page.getByRole('dialog', { name: 'Card details', exact: true });
    await expect(details.locator('[data-details-back]')).toHaveText(back);
    await expect(details).not.toContainText('A short quote');
    await expect(details).not.toContainText('A summary that');
    await expect(details.getByRole('button', { name: 'Close details' })).toHaveCount(0);
    await details.locator('[data-details-back]').click();
    await expect(details).toBeVisible();
    await page.mouse.click(1, 1);
    await expect(details).toBeHidden();
    await expect(card.getByRole('button', { name: 'Details', exact: true })).toBeFocused();
    await page.reload();
    await tabs.getByRole('button', { name: 'Card', exact: true }).click();
    await expect(page.getByLabel('Card summary', { exact: true })).toHaveValue(summary);
    await page.getByRole('button', { name: 'More writing actions' }).click();
    await expect(page.getByRole('menuitem', { name: 'Writing backup and restore' })).toBeVisible();
    await expect(page.getByRole('menuitem', { name: 'Export history' })).toHaveCount(0);
    await page.getByRole('menuitem', { name: 'Export to campaign', exact: true }).click();
    await page.getByRole('button', { name: 'Inspect export', exact: true }).click();
    await expect(
      page.getByRole('button', { name: 'Download Markdown', exact: true }),
    ).toBeVisible();
    const warning = page.getByLabel('I reviewed the warnings for this export.');
    if (await warning.isVisible()) await warning.check();
    const downloading = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Download Markdown', exact: true }).click();
    const download = await downloading;
    const markdown = await readFile((await download.path())!, 'utf8');
    expect(markdown.replace(/\s+/g, ' ')).toContain(summary.trim());
    await expect(page.getByRole('heading', { name: 'Export history' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Download again' })).toBeVisible();
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test('WRITE-12 keeps validated card text visible during layout checks and autosave', async ({
  page,
  request,
}) => {
  const root = await mkdtemp(join(tmpdir(), 'write-steady-preview-'));
  let releasePrevious = () => {};
  let releaseOther = () => {};
  try {
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'Steady Write preview', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    const createCard = async (title: string) => {
      const draft = await (
        await request.post(`${base}/drafts`, { data: { type: 'npc', template: false } })
      ).json();
      const saved = await request.put(`${base}/drafts/${draft.id}`, {
        data: { revision: draft.revision, fields: { ...draft.fields, title } },
      });
      expect(saved.ok()).toBe(true);
      return draft.id;
    };
    const first = await createCard('Original preview');
    await createCard('Other preview');

    const seen: string[] = [];
    const previous = new Promise<void>((resolve) => (releasePrevious = resolve));
    const other = new Promise<void>((resolve) => (releaseOther = resolve));
    await page.route('**/api/card-layout', async (route) => {
      const { title } = route.request().postDataJSON();
      seen.push(title);
      if (title === 'Delayed preview') await previous;
      if (title === 'Other preview') await other;
      if (title === 'Failed preview') {
        await route.fulfill({ status: 503, json: { detail: 'Layout temporarily unavailable' } });
        return;
      }
      await route.continue().catch((error) => {
        if (title !== 'Delayed preview' || !String(error).includes('Invalid InterceptionId')) throw error;
      });
    });

    await page.goto(`/writing?campaign=${campaign.id}&draft=${first}`);
    const card = page.getByRole('complementary', { name: 'Card preview' });
    const face = card.locator('card-layout-renderer:not(.staged) svg');
    const title = page.getByLabel('Title', { exact: true });
    const checking = card.getByText('Checking card layout…', { exact: true });
    await expect(face).toBeVisible();
    await expect(face).toContainText('Original preview');

    await title.fill('Delayed preview');
    await expect.poll(() => seen).toContain('Delayed preview');
    await expect(face).toBeVisible();
    await expect(face).toContainText('Original preview');
    await expect(checking).toHaveCount(0);
    await title.fill('Newest preview');
    await expect(face).toContainText('Newest preview');
    releasePrevious();
    await expect(page.getByLabel('Card save status')).toHaveText('Saved');
    const count = seen.length;
    expect(seen.filter((item) => item === 'Newest preview')).toHaveLength(1);
    await page.getByLabel('Markdown body').fill('# Body-only edit');
    await expect(page.getByLabel('Card save status')).toHaveText('Saved');
    expect(seen).toHaveLength(count);
    await expect(face).toBeVisible();
    await expect(face).toContainText('Newest preview');

    await page.locator('.draft-list').getByRole('button', { name: /Other preview/ }).click();
    await expect.poll(() => seen).toContain('Other preview');
    await expect(face).toHaveCount(0);
    await expect(checking).toHaveCount(0);
    releaseOther();
    await expect(face).toBeVisible();
    await expect(face).toContainText('Other preview');

    await title.fill('Failed preview');
    await expect(card.getByText('Card layout unavailable.')).toBeVisible();
    await expect(checking).toHaveCount(0);
    await title.fill('Recovered preview');
    await expect(face).toBeVisible();
    await expect(face).toContainText('Recovered preview');
  } finally {
    releasePrevious();
    releaseOther();
    await rm(root, { recursive: true, force: true });
  }
});
