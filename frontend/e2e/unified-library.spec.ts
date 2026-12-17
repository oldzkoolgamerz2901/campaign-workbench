import { test, expect, APIRequestContext } from '@playwright/test';
import { mkdtemp, mkdir, writeFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { randomUUID } from 'node:crypto';
test.use({ actionTimeout: 10_000 });
const card = (title: string, id = randomUUID()) =>
  `---\nworkbench:\n  schema: 1\n  id: ${id}\n  title: ${title}\n  type: npc\n  purpose: session\n  status: current\n  tags: [reef]\n  summary: Authored ${title} summary.\n---\n# ${title}\nLibrary needle. [Next passage](card-1.md#passage-20)\n${Array.from({ length: 45 }, (_, i) => `\n## Passage ${i}\nLong reading passage ${i}.`).join('\n')}`;
async function fixture(request: APIRequestContext) {
  const root = await mkdtemp(join(tmpdir(), 'workbench-uw4-'));
  for (let i = 0; i < 35; i++)
    await writeFile(join(root, `card-${i}.md`), card(`Card ${String(i).padStart(2, '0')}`));
  await writeFile(join(root, 'legacy.md'), '# Incomplete legacy\nNeeds card metadata.');
  const collision = randomUUID();
  await writeFile(join(root, 'collision-a.md'), card('Collision A', collision));
  await writeFile(join(root, 'collision-b.md'), card('Collision B', collision));
  const campaign = await (
    await request.post('/api/campaigns', { data: { name: 'UW4 Library', directory: root } })
  ).json();
  await request.post(`/api/campaigns/${campaign.id}/sources/refresh`);
  const sessions = [];
  for (const title of ['First destination', 'Second destination'])
    sessions.push(
      await (
        await request.post(`/api/campaigns/${campaign.id}/sessions`, {
          data: { title, objective: '' },
        })
      ).json(),
    );
  return { root, campaign, sessions, url: `/library?campaign=${campaign.id}` };
}

test('unified Source Add, explicit destination, duplicate status, edit reuse and shared navigation', async ({
  page,
  request,
}) => {
  test.setTimeout(60_000);
  const f = await fixture(request);
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  try {
    await page.goto(f.url);
    await expect(page.getByLabel('Current session')).toHaveValue('');
    await page.getByRole('button', { name: 'Card 00 npc', exact: false }).click();
    await expect(reader.getByText('Long reading passage 0.', { exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Create document', exact: true })).toHaveCount(0);
    await reader.getByRole('button', { name: 'Add to session…', exact: true }).click();
    await page
      .getByLabel('Choose destination session')
      .getByRole('button', { name: 'First destination', exact: true })
      .click();
    await expect(page.getByLabel('Current session')).toHaveValue(f.sessions[0].id);
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    await expect(
      reader.getByRole('button', { name: 'View in Prepare', exact: true }),
    ).toBeVisible();
    const endpoint = `/api/campaigns/${f.campaign.id}/sessions/${f.sessions[0].id}`;
    expect((await (await request.get(endpoint)).json()).items).toHaveLength(1);
    await page.getByLabel('Current session').selectOption(f.sessions[1].id);
    await expect(reader.getByRole('button', { name: 'Add to session', exact: true })).toBeVisible();
    await expect(
      reader.getByRole('heading', { name: 'Card 00', exact: true, level: 2 }),
    ).toBeVisible();
    await page.getByLabel('Current session').selectOption('');
    await expect(
      reader.getByRole('button', { name: 'Add to session…', exact: true }),
    ).toBeVisible();
    await page.getByLabel('Current session').selectOption(f.sessions[0].id);
    await reader.getByRole('button', { name: 'View in Prepare', exact: true }).click();
    await expect(page.getByLabel('Current session')).toHaveValue(f.sessions[0].id);
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Library', exact: true })
      .click();
    await expect(
      reader.getByRole('heading', { name: 'Card 00', exact: true, level: 2 }),
    ).toBeVisible();
    await reader.getByRole('button', { name: 'Reload selected document', exact: true }).click();
    await reader.getByRole('button', { name: 'Edit in Write', exact: true }).click();
    await expect(page).toHaveURL(/\/writing\?.*draft=/);
    await expect(page.getByLabel('Current session')).toHaveValue(f.sessions[0].id);
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Library', exact: true })
      .click();
    const catalogue = await (await request.get(`/api/campaigns/${f.campaign.id}/cards`)).json();
    expect(catalogue.entries.filter((e: { title: string }) => e.title === 'Card 00')).toHaveLength(
      1,
    );
    expect((await (await request.get(endpoint)).json()).items).toHaveLength(1);
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('Library layout, independent scrolling, card geometry, diagnostics and stale reload', async ({
  page,
  request,
}, info) => {
  test.setTimeout(60_000);
  const f = await fixture(request);
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  try {
    await page.goto(f.url);
    const firstCard = page.getByRole('button', { name: 'Card 00 npc', exact: false });
    await firstCard.focus();
    await firstCard.press('Enter');
    await expect(reader.getByText('Long reading passage 0.', { exact: true })).toBeVisible();
    await page.getByLabel('Search Library', { exact: true }).fill('needle');
    await page.getByRole('button', { name: 'Search', exact: true }).click();
    // Inclusive search also returns the conflicting identity whose saved body matches.
    await expect(page.locator('.catalogue-row')).toHaveCount(36);
    await reader.getByRole('link', { name: 'Next passage', exact: true }).click();
    await expect(reader.getByRole('heading', { name: 'Passage 20', exact: true })).toBeFocused();
    await page.getByRole('button', { name: 'Clear search', exact: true }).click();
    await firstCard.click();
    await expect(
      reader.getByRole('heading', { name: 'Card 00', exact: true, level: 2 }),
    ).toBeVisible();
    await expect(reader.getByText('Long reading passage 0.', { exact: true })).toBeVisible();
    for (const size of [
      { width: 1280, height: 800 },
      { width: 1440, height: 900 },
      { width: 390, height: 844 },
    ]) {
      await page.setViewportSize(size);
      await expect(
        reader.getByRole('heading', { name: 'Card 00', exact: true, level: 2 }),
      ).toBeVisible();
      const dimensions = await page.evaluate(() => {
        const catalogue = document.querySelector('.catalogue') as HTMLElement;
        const reader = document.querySelector('.document-reader') as HTMLElement;
        catalogue.scrollTop = 130;
        reader.scrollTop = 180;
        return {
          page: document.documentElement.scrollWidth,
          width: innerWidth,
          catalogue: catalogue.scrollTop,
          reader: reader.scrollTop,
          a: catalogue.getBoundingClientRect().toJSON(),
          b: reader.getBoundingClientRect().toJSON(),
        };
      });
      expect(dimensions.page).toBeLessThanOrEqual(size.width);
      expect(dimensions.catalogue).toBeGreaterThan(0);
      expect(dimensions.reader).toBeGreaterThan(0);
      if (size.width > 750) expect(dimensions.a.right).toBeLessThanOrEqual(dimensions.b.left + 1);
      await reader.evaluate((node) => (node.scrollTop = 0));
      await page.screenshot({ path: info.outputPath(`uw4-${size.width}.png`), fullPage: true });
    }
    await reader.getByRole('button', { name: 'Card', exact: true }).click();
    const cardBounds = await reader.locator('playing-card article').boundingBox();
    expect(cardBounds!.width / cardBounds!.height).toBeCloseTo(243 / 420, 2);
    await reader.getByRole('button', { name: 'Open full document', exact: false }).click();
    await page.setViewportSize({ width: 1280, height: 800 });
    await writeFile(join(f.root, 'card-0.md'), card('Changed source'));
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await expect(
      reader.getByRole('button', { name: 'Reload selected document', exact: true }),
    ).toBeVisible();
    await expect(reader.getByRole('button', { name: 'Edit in Write', exact: true })).toBeDisabled();
    await reader.getByRole('button', { name: 'Reload selected document', exact: true }).click();
    // The fixture deliberately changes identity; choose the replacement explicitly.
    await page.getByRole('button', { name: 'Changed source npc', exact: false }).click();
    await expect(
      reader.getByRole('heading', { name: 'Changed source', exact: true, level: 2 }),
    ).toBeVisible();
    await page.getByRole('button', { name: 'legacy.md Unclassified', exact: false }).click();
    const warning = reader.getByRole('region', { name: 'Preparation blocked' });
    await expect(warning).toContainText('Preparation blocked.');
    await expect(warning).toContainText('Valid card metadata is required');
    await expect(reader.getByRole('button', { name: 'Edit in Write', exact: true })).toBeEnabled();
    await page.getByRole('button', { name: /collision-a.md Unclassified/ }).click();
    await expect(reader.getByText('Details', { exact: true })).toHaveCount(0);
    await warning.getByRole('button', { name: 'Inspect collision-a.md', exact: true }).click();
    await expect(reader.getByRole('button', { name: 'Edit in Write', exact: true })).toBeDisabled();
    await expect(
      reader.getByRole('button', { name: 'Add to session…', exact: true }),
    ).toBeDisabled();
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('failed Add retries safely and a delayed Add keeps its captured destination', async ({
  page,
  request,
}) => {
  test.setTimeout(60_000);
  const f = await fixture(request);
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  try {
    await page.goto(`${f.url}&session=${f.sessions[0].id}`);
    await page.getByRole('button', { name: 'Card 01 npc', exact: false }).click();
    const endpoint = `/api/campaigns/${f.campaign.id}/sessions/${f.sessions[0].id}`;
    const pattern = `**${endpoint}/library`;
    await page.route(pattern, (route) =>
      route.request().method() === 'POST'
        ? route.fulfill({
            status: 503,
            contentType: 'application/problem+json',
            body: JSON.stringify({ detail: 'Temporary Add failure.' }),
          })
        : route.continue(),
    );
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect(page.getByRole('alert')).toHaveText('Temporary Add failure.');
    await expect(
      reader.getByRole('heading', { name: 'Card 01', exact: true, level: 2 }),
    ).toBeVisible();
    expect((await (await request.get(endpoint)).json()).items).toHaveLength(0);
    await page.unroute(pattern);
    let release!: () => void;
    const gate = new Promise<void>((resolve) => (release = resolve));
    let dispatched = false;
    await page.route(pattern, async (route) => {
      if (route.request().method() === 'POST') {
        dispatched = true;
        await gate;
      }
      await route.continue();
    });
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect.poll(() => dispatched).toBe(true);
    await page.getByLabel('Current session').selectOption(f.sessions[1].id);
    await expect(
      page.getByLabel('Current session'),
    ).toHaveValue(f.sessions[1].id);
    await expect(reader.getByText(/^Destination:/)).toHaveCount(0);
    await expect(reader.getByRole('button', { name: 'Choose another session' })).toHaveCount(0);
    release();
    await expect
      .poll(async () => (await (await request.get(endpoint)).json()).items.length)
      .toBe(1);
    await expect(page.getByLabel('Current session')).toHaveValue(f.sessions[1].id);
    await expect(
      reader.getByRole('heading', { name: 'Card 01', exact: true, level: 2 }),
    ).toBeVisible();
    await expect(reader.getByText('In session', { exact: true })).toHaveCount(0);
    expect(
      (
        await (
          await request.get(`/api/campaigns/${f.campaign.id}/sessions/${f.sessions[1].id}`)
        ).json()
      ).items,
    ).toHaveLength(0);
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('Draft precedence, update direction, changed/missing originals and deletion fallback', async ({
  page,
  request,
}) => {
  test.setTimeout(60_000);
  const f = await fixture(request);
  const base = `/api/campaigns/${f.campaign.id}`;
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  try {
    const catalogue = await (await request.get(`${base}/cards`)).json();
    const source = catalogue.entries.find((e: { title: string }) => e.title === 'Card 00');
    let associated = await (
      await request.post(`${base}/cards/edit-source`, {
        data: { capture: catalogue.capture, path: source.sources[0].path },
      })
    ).json();
    expect(associated.id).toBeTruthy();
    associated = await (
      await request.put(`${base}/drafts/${associated.id}`, {
        data: {
          revision: associated.revision,
          fields: {
            ...associated.fields,
            title: 'Associated revision',
            body: '# Associated revision\nSaved Draft wins.',
            status: 'current',
          },
        },
      })
    ).json();
    let independent = await (
      await request.post(`${base}/drafts`, { data: { type: 'npc', template: false } })
    ).json();
    independent = await (
      await request.put(`${base}/drafts/${independent.id}`, {
        data: {
          revision: independent.revision,
          fields: {
            ...independent.fields,
            title: 'Independent document',
            path: 'independent.md',
            body: '# Independent document\nDraft-only text.',
            status: 'current',
          },
        },
      })
    ).json();
    await page.goto(`${f.url}&session=${f.sessions[0].id}`);
    await page.getByRole('button', { name: /Associated revision npc/ }).click();
    await expect(reader.getByText('Saved Draft wins.', { exact: true })).toBeVisible();
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    associated = await (
      await request.put(`${base}/drafts/${associated.id}`, {
        data: {
          revision: associated.revision,
          fields: { ...associated.fields, body: '# Associated revision\nNewer saved revision.' },
        },
      })
    ).json();
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    await expect(reader.getByRole('button', { name: 'Add to session', exact: true })).toHaveCount(
      0,
    );
    await writeFile(join(f.root, 'card-0.md'), card('Changed original', source.card));
    const reload = reader.getByRole('button', { name: 'Reload selected document', exact: true });
    await expect(reload).toBeEnabled();
    let release!: () => void;
    const gate = new Promise<void>((resolve) => (release = resolve));
    const refreshPath = `**${base}/sources/refresh`;
    await page.route(
      refreshPath,
      async (route) => {
        await gate;
        await route.continue();
      },
      { times: 1 },
    );
    try {
      const requestStarted = page.waitForRequest(refreshPath);
      await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
      await requestStarted;
      await expect(reload).toBeDisabled();
    } finally {
      release();
    }
    await reload.click();
    await expect(reader.getByText('Newer saved revision.', { exact: true })).toBeVisible();
    await rm(join(f.root, 'card-0.md'));
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await reader.getByRole('button', { name: 'Reload selected document', exact: true }).click();
    await expect(reader.getByText('Newer saved revision.', { exact: true })).toBeVisible();
    await expect(reader.getByText('Source file missing · card-0.md')).toBeVisible();
    await reader.getByRole('button', { name: 'Document tools' }).click();
    await page.getByRole('menuitem', { name: 'Document outline' }).click();
    await expect(reader.getByRole('navigation', { name: 'Document outline' })).toBeVisible();
    await page.getByRole('button', { name: /Independent document npc/ }).click();
    await expect(reader.getByText('Draft-only text.', { exact: true })).toBeVisible();
    // Restore the original Source and confirm removal of the linked membership.
    await writeFile(join(f.root, 'card-0.md'), card('Restored Source', source.card));
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    const deletion = `${base}/drafts/${associated.id}?revision=${associated.revision}`;
    const review = await request.delete(deletion);
    expect(review.status()).toBe(409);
    const impact = await review.json();
    expect(impact.detail).toContain('First destination');
    expect((await request.delete(deletion + '&confirmation=' + impact.confirmation)).status()).toBe(
      204,
    );
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await page.getByRole('button', { name: /Restored Source npc/ }).click();
    await expect(
      reader.getByRole('heading', { name: 'Restored Source', exact: true, level: 2 }),
    ).toBeVisible();
    expect(
      (await (await request.get(`${base}/sessions/${f.sessions[0].id}`)).json()).items,
    ).toHaveLength(0);
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('Library navigation retains failed Writing edits until successful save and clears cross-campaign destination', async ({
  page,
  request,
}) => {
  const f = await fixture(request);
  try {
    const base = `/api/campaigns/${f.campaign.id}`;
    const draft = await (
      await request.post(`${base}/drafts`, { data: { type: 'npc', template: false } })
    ).json();
    await page.goto(
      `/writing?campaign=${f.campaign.id}&draft=${draft.id}&session=${f.sessions[0].id}`,
    );
    const pattern = `**${base}/drafts/${draft.id}`;
    await page.route(pattern, (route) =>
      route.request().method() === 'PUT'
        ? route.fulfill({
            status: 503,
            contentType: 'application/problem+json',
            body: JSON.stringify({ detail: 'Temporary Writing save failure.' }),
          })
        : route.continue(),
    );
    await page
      .getByLabel('Markdown body', { exact: true })
      .fill('# Keep local edits\nDo not lose this text.');
    await expect(page.getByLabel('Card save status')).toHaveText('Save failed');
    page.once('dialog', (dialog) => dialog.dismiss());
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Library', exact: true })
      .click();
    await expect(page).toHaveURL(/\/writing\?/);
    await expect(page.getByLabel('Markdown body', { exact: true })).toHaveValue(
      '# Keep local edits\nDo not lose this text.',
    );
    await page.unroute(pattern);
    await page.getByRole('button', { name: 'Retry save', exact: true }).click();
    await expect(page.getByLabel('Card save status')).toHaveText('Saved');
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Library', exact: true })
      .click();
    await expect(page).toHaveURL(/\/library\?/);
    await expect(page.getByLabel('Current session')).toHaveValue(f.sessions[0].id);
    const otherDirectory = join(f.root, 'other-campaign');
    await mkdir(otherDirectory);
    const otherResponse = await request.post('/api/campaigns', {
      data: { name: 'Other UW4 campaign', directory: otherDirectory },
    });
    expect(otherResponse.ok(), await otherResponse.text()).toBe(true);
    const another = await otherResponse.json();
    // Reload the app's campaign list, then explicitly change campaign in the shared header.
    await page.reload();
    await page.getByLabel('Campaign', { exact: true }).selectOption(another.id);
    await expect(page.getByLabel('Current session')).toHaveValue('');
    await expect(page).not.toHaveURL(/session=/);
    await page
      .getByRole('navigation', { name: 'Workspace mode' })
      .getByRole('button', { name: 'Play', exact: true })
      .click();
    await expect(page.getByLabel('Current session')).toHaveValue('');
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('C2 reviews captured Markdown, cancels, updates in place, keeps local work and rejects stale review', async ({
  page,
  request,
}) => {
  test.setTimeout(90000);
  const f = await fixture(request);
  const base = `/api/campaigns/${f.campaign.id}`;
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  const dialog = page.getByRole('dialog', { name: 'Review Markdown changes' });
  const review = reader.getByRole('button', { name: 'Review changes' });
  const refresh = page.getByRole('button', { name: 'Refresh Markdown', exact: true });
  const update = dialog.getByRole('button', { name: 'Update from Markdown' });
  try {
    await page.goto(`${f.url}&session=${f.sessions[0].id}`);
    await page.getByRole('button', { name: /Card 00 npc/ }).click();
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    const catalogue = await (await request.get(`${base}/cards`)).json();
    const row = catalogue.entries.find((e: { title: string }) => e.title === 'Card 00');
    const current = async () => (await request.get(`${base}/drafts/${row.draft}`)).json();
    const file = join(f.root, 'card-0.md');
    const changed = card('Card 00', row.card)
      .replace('  summary: Authored Card 00 summary.\n', '')
      .replace('Long reading passage 30.', 'A new fact about the harbour.');
    await writeFile(file, changed);
    await refresh.click();
    await review.click();
    await expect(dialog.getByText('Will be removed')).toBeVisible();
    await expect(dialog.getByText(/Used in First destination/)).toBeVisible();
    await expect(dialog.getByText(/A new fact/).first()).toBeVisible();
    await dialog.getByText('Show full document').click();
    await expect(dialog.getByText(/Passage 44/).first()).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(dialog).toBeHidden();
    expect((await current()).revision).toBe(row.revision);
    await review.click();
    await update.click();
    await expect(page.getByText('Card updated from Markdown.')).toBeVisible();
    await expect(reader.getByText('A new fact about the harbour.', { exact: true })).toBeVisible();
    const saved = await current();
    expect(saved).toMatchObject({
      id: row.draft,
      card: row.card,
      revision: row.revision + 1,
      fields: { summary: '' },
    });
    await writeFile(file, card('External', row.card));
    await refresh.click();
    await review.click();
    await expect(update).toBeVisible();
    expect(
      (
        await request.put(`${base}/drafts/${row.draft}`, {
          data: {
            revision: saved.revision,
            fields: { ...saved.fields, title: 'Local' },
          },
        })
      ).ok(),
    ).toBeTruthy();
    await update.click();
    await expect(dialog.getByRole('alert')).toContainText('changed');
    await dialog.getByRole('button', { name: 'Close' }).click();
    await reader.getByRole('button', { name: 'Reload selected document' }).click();
    await expect(reader.getByText('Card and Markdown both changed')).toBeVisible();
    await review.click();
    await dialog.getByRole('button', { name: 'Keep my card' }).click();
    await expect(page.getByText('Saved card kept. Markdown file unchanged.')).toBeVisible();
    await refresh.click();
    await expect(page.getByText(/Markdown refreshed/)).toBeVisible();
    await expect(review).toHaveCount(0);
    expect((await current()).fields.title).toBe('Local');
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('C3 refresh, search, safe selection, distinct session count and partial results', async ({
  page,
  request,
}) => {
  test.setTimeout(60_000);
  const f = await fixture(request);
  const base = `/api/campaigns/${f.campaign.id}`;
  const reader = page.getByRole('article', { name: 'Selected Library document' });
  const refresh = page.getByRole('button', { name: 'Refresh Markdown', exact: true });
  const changes = page.getByRole('dialog');
  try {
    await page.goto(`${f.url}&session=${f.sessions[0].id}`);
    for (const n of [0, 1]) {
      await page.getByRole('button', { name: new RegExp('^Card 0' + n + ' npc') }).click();
      await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
      await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    }
    const catalogue = await (await request.get(base + '/cards')).json();
    const draftIds: string[] = [];
    for (const n of [0, 1, 2, 3]) {
      const row = catalogue.entries.find((e: { title: string }) => e.title === 'Card 0' + n);
      const path = 'card-' + n + '.md';
      const draft = await (
        await request.post(base + '/cards/edit-source', {
          data: { capture: catalogue.capture, path },
        })
      ).json();
      draftIds.push(draft.id);
      if (n === 2)
        expect(
          (
            await request.put(base + '/drafts/' + draft.id, {
              data: { revision: draft.revision, fields: { ...draft.fields, quote: 'Local' } },
            })
          ).ok(),
        ).toBe(true);
      if (n === 3) await rm(join(f.root, path));
      else await writeFile(join(f.root, path), card('Changed ' + n, row.card));
    }
    await page.getByLabel('Search Library', { exact: true }).fill('Card 09');
    await page.getByRole('button', { name: 'Search', exact: true }).click();
    await expect(page.locator('.catalogue-row')).toHaveCount(1);
    await refresh.click();
    await expect(page.getByRole('status').filter({ hasText: /2 markdown changed/ })).toBeVisible();
    const reviewChanges = page.locator('markdown-updates').getByRole('button', { name: 'Review changes' });
    await expect(reviewChanges.getByText('Pending')).toBeVisible();
    await expect(page.locator('.catalogue-row')).toHaveCount(1);
    await page.getByRole('button', { name: 'Clear search', exact: true }).click();
    await page.locator('markdown-updates').getByRole('button', { name: 'Review changes' }).click();
    await changes.getByRole('button', { name: /Issues/ }).click();
    await expect(changes.getByText('File missing', { exact: true })).toBeVisible();
    await expect(changes.getByText('Both changed', { exact: true })).toBeVisible();
    await expect(changes.getByText('Conflict', { exact: true }).first()).toBeVisible();
    await expect(changes.getByRole('checkbox')).toHaveCount(0);
    await changes.getByRole('button', { name: /Markdown changes/ }).click();
    const search = changes.getByLabel('Search Markdown changes');
    await search.fill('card-0.md');
    await changes.getByRole('checkbox').check();
    await search.fill('');
    await changes.getByText('Select all safe updates').click();
    await expect(changes.getByRole('checkbox', { checked: true })).toHaveCount(2);
    await changes.getByRole('button', { name: 'Review selected (2)' }).click();
    await expect(changes.getByText(/2 selected · Used in 1 session/)).toBeVisible();
    await changes.getByRole('button', { name: 'Back' }).click();
    await page.keyboard.press('Escape');
    await expect(changes).toBeHidden();
    await expect(reviewChanges.getByText('Pending')).toBeVisible();
    const read = async (n: number) => (await request.get(base + '/drafts/' + draftIds[n])).json();
    expect((await read(0)).fields.title).toBe('Card 00');
    await page.locator('markdown-updates').getByRole('button', { name: 'Review changes' }).click();
    await expect(changes.getByRole('checkbox', { checked: true })).toHaveCount(0);
    await changes.getByText('Select all safe updates').click();
    await changes.getByRole('button', { name: 'Review selected (2)' }).click();
    await expect(changes.getByText(/2 selected/)).toBeVisible();
    const second = await read(1);
    expect(
      (
        await request.put(base + '/drafts/' + second.id, {
          data: { revision: second.revision, fields: { ...second.fields, title: 'Concurrent' } },
        })
      ).ok(),
    ).toBe(true);
    await changes.getByRole('button', { name: 'Update selected cards' }).click();
    await expect(changes.getByText('1 updated · 1 unresolved')).toBeVisible();
    await expect(changes.getByText(/captured file changed/)).toBeVisible();
    await changes.getByText('Done', { exact: true }).click();
    expect((await read(0)).fields.title).toBe('Changed 0');
    expect((await read(1)).fields.title).toBe('Concurrent');
    expect((await read(2)).fields.quote).toBe('Local');
    await page.route('**/sources/refresh', (route) =>
      route.fulfill({ status: 422, json: { detail: 'Cannot read campaign folder' } }),
    );
    await refresh.click();
    await expect(page.getByRole('alert')).toContainText('Cannot read campaign folder');
    await page.getByRole('button', { name: /^Changed 0 npc/ }).click();
    await expect(
      reader.getByRole('heading', { name: 'Changed 0', exact: true }).first(),
    ).toBeVisible();
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});

test('C6 Markdown type changes require confirmation before clearing an active Scene', async ({
  page,
  request,
}) => {
  const f = await fixture(request);
  try {
    const base = `/api/campaigns/${f.campaign.id}`;
    const endpoint = base + '/sessions/' + f.sessions[0].id;
    const file = join(f.root, 'card-0.md');
    const original = card('Harbour');
    await writeFile(file, original.replace('type: npc', 'type: scene'));
    await request.post(base + '/sources/refresh');
    await page.goto(`${f.url}&session=${f.sessions[0].id}`);
    const reader = page.getByRole('article', { name: 'Selected Library document' });
    await page.getByRole('button', { name: /Harbour scene/ }).click();
    await reader.getByRole('button', { name: 'Add to session', exact: true }).click();
    await expect(reader.getByText('In session', { exact: true })).toBeVisible();
    const session = await (await request.get(endpoint)).json();
    const layout = async () => (await request.get(endpoint + '/workspace')).json();
    const scene = session.items[0].id;
    const activated = await request.post(endpoint + '/workspace/scene', {
      data: {
        revision: (await layout()).revision,
        preparationRevision: session.revision,
        scene,
        movements: [],
      },
    });
    expect(activated.ok()).toBe(true);
    await writeFile(file, original);
    await page.getByRole('button', { name: 'Refresh Markdown', exact: true }).click();
    await reader.getByRole('button', { name: 'Review changes' }).click();
    const dialog = page.getByRole('dialog', { name: 'Review Markdown changes' });
    const update = dialog.getByRole('button', { name: 'Update from Markdown' });
    page.once('dialog', (d) => d.dismiss());
    await update.click();
    await expect(update).toBeEnabled();
    expect((await layout()).activeSceneItemId).toBe(scene);
    page.once('dialog', async (d) => {
      expect(d.message()).toContain('First destination');
      expect(d.message()).toContain('active Scene');
      await d.accept();
    });
    await update.click();
    await expect(page.getByText('Card updated from Markdown.')).toBeVisible();
    expect((await layout()).sessionCards).toEqual([scene]);
  } finally {
    await rm(f.root, { recursive: true, force: true });
  }
});
