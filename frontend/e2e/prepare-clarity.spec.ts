import { test, expect } from '@playwright/test';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('P1 chooser edits, guarded saves, reader menu, conditional modes and clean responsive Prepare', async ({
  page,
  request,
}, info) => {
  test.setTimeout(90_000);
  page.setDefaultTimeout(10_000);
  const root = await mkdtemp(join(tmpdir(), 'prepare-clarity-'));
  try {
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'Prepare clarity', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    let session = await (
      await request.post(`${base}/sessions`, {
        data: { title: 'Prepare session', objective: 'Original objective' },
      })
    ).json();
    const second = await (
      await request.post(`${base}/sessions`, { data: { title: 'Other session', objective: '' } })
    ).json();
    let scene: any;
    for (const [type, title] of [
      ['scene', 'Clarity scene'],
      ['npc', 'Clarity NPC'],
    ]) {
      const created = await (
        await request.post(`${base}/drafts`, { data: { type, template: false } })
      ).json();
      const draft = await (
        await request.put(`${base}/drafts/${created.id}`, {
          data: {
            revision: created.revision,
            fields: {
              ...created.fields,
              title,
              backText: 'Complete card back.\n'.repeat(60),
              path: `${type}.md`,
              body: `# ${title}\n\n## Quick reference\nAt a glance.\n\n## Background\n${'Long preparation reference.\n\n'.repeat(100)}`,
            },
          },
        })
      ).json();
      if (type === 'scene') scene = draft;
      const catalogue = await (await request.get(`${base}/cards`)).json();
      const entry = catalogue.entries.find((e: any) => e.draft === draft.id);
      const added = await request.post(`${base}/sessions/${session.id}/library`, {
        data: {
          revision: session.revision,
          key: entry.key,
          capture: null,
          draft: draft.id,
          draftRevision: draft.revision,
        },
      });
      expect(added.ok(), await added.text()).toBe(true);
      session = (await added.json()).session;
    }
    await page.goto(`/?campaign=${campaign.id}&session=${session.id}&view=prepare`);
    const source = page.getByRole('article', { name: 'Prepared source', exact: true });
    const contents = page.getByLabel('Session outline');
    const chooser = page.getByRole('region', { name: 'Campaign sessions' });
    const sessionButton = page.getByRole('button', { name: 'Sessions / New session', exact: true });
    await sessionButton.click();
    await chooser.getByLabel('Session title', { exact: true }).fill('Edited session');
    await chooser.getByLabel('Session objective', { exact: true }).fill('Edited objective');
    await chooser.getByRole('button', { name: 'Close session chooser' }).click();
    await expect(page.getByLabel('Session save status')).toHaveText('Saved');
    await page.reload();
    await sessionButton.click();
    await expect(chooser.getByLabel('Session title', { exact: true })).toHaveValue(
      'Edited session',
    );
    await expect(chooser.getByLabel('Session objective', { exact: true })).toHaveValue(
      'Edited objective',
    );
    await page.route(`**${base}/sessions/${session.id}`, (route) =>
      route.request().method() === 'PUT'
        ? route.fulfill({ status: 503, json: { detail: 'Synthetic failed save' } })
        : route.continue(),
    );
    await chooser.getByLabel('Session objective', { exact: true }).fill('Retained objective');
    await expect(page.getByLabel('Session save status')).toHaveText('Save failed');
    page.once('dialog', (dialog) => dialog.dismiss());
    await chooser.getByRole('button', { name: 'Other session', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Edited session', exact: true })).toBeVisible();
    if (!(await chooser.isVisible())) await sessionButton.click();
    await expect(chooser.getByLabel('Session objective', { exact: true })).toHaveValue(
      'Retained objective',
    );
    await page.unroute(`**${base}/sessions/${session.id}`);
    await chooser.getByRole('button', { name: 'Close session chooser' }).click();
    await page.getByRole('button', { name: 'Retry save', exact: true }).click();
    await expect(page.getByLabel('Session save status')).toHaveText('Saved');
    expect((await (await request.get(`${base}/sessions/${session.id}`)).json()).objective).toBe(
      'Retained objective',
    );
    await contents.getByRole('button', { name: 'Clarity scene', exact: true }).click();
    await expect(source.getByRole('button', { name: 'Document', exact: true })).toHaveAttribute(
      'aria-pressed',
      'true',
    );
    await expect(source.getByRole('button', { name: 'Read', exact: true })).toHaveCount(0);
    await expect(source.locator('details.provenance')).toHaveCount(0);
    await expect(source.getByText('Card back text', { exact: true })).toHaveCount(0);
    await expect(page.getByRole('button', { name: /^(Hide|Show) notes$/ })).toHaveCount(0);
    await expect(contents.getByRole('button', { name: /Library|Session notes/ })).toHaveCount(0);
    await expect(page.locator('.notes-page').getByLabel('Session objective')).toHaveCount(0);
    await page.getByRole('button', { name: 'More session actions' }).click();
    await expect(
      page.getByRole('menuitem', { name: /Sessions \/ New session|Session details/ }),
    ).toHaveCount(0);
    await page.keyboard.press('Escape');
    const tools = source.getByRole('button', { name: 'Document tools' });
    await tools.focus();
    await tools.press('Enter');
    await expect(
      page.getByRole('menuitem', { name: 'Document outline', exact: true }),
    ).toBeFocused();
    await page.keyboard.press('Escape');
    await expect(tools).toBeFocused();
    await tools.click();
    await page.getByRole('menuitem', { name: 'Document outline', exact: true }).click();
    await source
      .getByRole('navigation', { name: 'Document outline' })
      .getByRole('button', { name: 'Background', exact: true })
      .click();
    await expect(source.locator('h2:focus')).toHaveText('Background');
    await tools.click();
    // Outside actions work on the first click and close the tools menu.
    await source.getByRole('button', { name: 'Card', exact: true }).click();
    await expect(page.getByRole('menu')).toHaveCount(0);
    await source
      .locator('playing-card')
      .getByRole('button', { name: 'Details', exact: true })
      .click();
    await expect(page.getByRole('dialog')).toContainText('Complete card back.');
    await page.keyboard.press('Escape');
    await source.getByRole('button', { name: 'Document', exact: true }).click();
    await tools.click();
    await page.getByRole('menuitem', { name: 'Expand all', exact: true }).click();
    await expect(source.getByText('At a glance.', { exact: true })).toBeVisible();
    await source.getByRole('button', { name: 'Scene planning', exact: true }).click();
    await source.getByRole('button', { name: 'Link: Clarity NPC', exact: true }).click();
    await source.getByRole('button', { name: 'Read related: Clarity NPC', exact: true }).click();
    await expect(source.getByRole('button', { name: 'Scene planning', exact: true })).toHaveCount(
      0,
    );
    await source.getByRole('button', { name: 'Back to scene', exact: true }).click();
    await expect(
      source.getByRole('button', { name: 'Scene planning', exact: true }),
    ).toHaveAttribute('aria-pressed', 'true');
    // A saved type change invalidates planning while preserving the selected item.
    let changed = await request.put(`${base}/drafts/${scene.id}`, {
      data: {
        revision: scene.revision,
        fields: { ...scene.fields, type: 'npc' },
      },
    });
    if (changed.status() === 409) {
      const impact = await changed.json();
      expect(impact.confirmation).toBeTruthy();
      changed = await request.put(`${base}/drafts/${scene.id}`, {
        data: {
          revision: scene.revision,
          fields: { ...scene.fields, type: 'npc' },
          confirmation: impact.confirmation,
        },
      });
    }
    expect(changed.ok(), await changed.text()).toBe(true);
    await page.evaluate(() => window.dispatchEvent(new Event('focus')));
    await expect(source.getByRole('button', { name: 'Document', exact: true })).toHaveAttribute(
      'aria-pressed',
      'true',
      { timeout: 12_000 },
    );
    await page.getByRole('button', { name: 'View ▾', exact: true }).click();
    await page.getByRole('menuitem', { name: 'Session notes', exact: true }).click();
    await tools.click();
    await page.getByRole('menuitem', { name: 'Expand all', exact: true }).click();
    await page.getByLabel('Session Markdown notes').fill('Long session notes.\n'.repeat(100));
    await expect(page.getByLabel('Session save status')).toHaveText('Saved');
    for (const width of [1440, 1280, 768, 390]) {
      await page.setViewportSize({ width, height: 900 });
      await expect
        .poll(() => page.evaluate(() => document.documentElement.scrollWidth <= innerWidth))
        .toBe(true);
      const notes = page.locator('.notes-page');
      await notes.evaluate((node) => (node.scrollTop = 0));
      await source.evaluate((node) => (node.scrollTop = 120));
      expect(await source.evaluate((node) => node.scrollTop)).toBeGreaterThan(0);
      expect(await notes.evaluate((node) => node.scrollTop)).toBe(0);
      await notes.evaluate((node) => (node.scrollTop = 120));
      expect(await notes.evaluate((node) => node.scrollTop)).toBeGreaterThan(0);
      await contents.getByLabel('Find in session', { exact: true }).fill('Clarity NPC');
      await expect(
        contents.getByRole('button', { name: 'Clarity NPC', exact: true }),
      ).toBeVisible();
      await expect(
        contents.getByRole('button', { name: 'Clarity scene', exact: true }),
      ).toHaveCount(0);
      await contents.getByLabel('Find in session', { exact: true }).fill('');
      await page.screenshot({ path: info.outputPath(`prepare-${width}.png`), fullPage: true });
    }
    await sessionButton.click();
    await chooser.getByRole('button', { name: second.title, exact: true }).click();
    await expect(page.getByRole('heading', { name: second.title, exact: true })).toBeVisible();
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
