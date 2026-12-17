import { drag } from './sharing-drag';
import { test, expect, APIRequestContext } from '@playwright/test';
import { mkdtemp, rm, readFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';
async function seed(request: APIRequestContext, root: string, illustrated = false) {
  const campaign = await (
    await request.post('/api/campaigns', { data: { name: 'Sharing onboarding', directory: root } })
  ).json();
  const created = await (
    await request.post(`/api/campaigns/${campaign.id}/drafts`, {
      data: { type: 'npc', template: false },
    })
  ).json();
  let draft = await (
    await request.put(`/api/campaigns/${campaign.id}/drafts/${created.id}`, {
      data: {
        revision: created.revision,
        fields: {
          ...created.fields,
          title: 'Harbour guide',
          summary: 'Knows the harbour.',
          quote: 'Every visitor has a story.',
          backText: illustrated
            ? 'LONG_BACK_MARKER ' + 'Complete frozen back text. '.repeat(8)
            : 'A useful contact.',
          body: '# Guide\nDM_PRIVATE_SOURCE_MARKER',
          path: 'guide.md',
        },
      },
    })
  ).json();
  if (illustrated) {
    const response = await request.post(
      `/api/campaigns/${campaign.id}/drafts/${draft.id}/artwork`,
      {
        multipart: {
          metadata: {
            name: 'metadata.json',
            mimeType: 'application/json',
            buffer: Buffer.from(
              JSON.stringify({
                revision: draft.revision,
                fields: draft.fields,
                imageAction: 'replace',
              }),
            ),
          },
          image: {
            name: 'card.webp',
            mimeType: 'image/webp',
            buffer: await readFile(resolve('../backend/src/test/resources/images/lossless.webp')),
          },
        },
      },
    );
    expect(response.ok(), await response.text()).toBe(true);
    draft = await response.json();
  }
  let session = await (
    await request.post(`/api/campaigns/${campaign.id}/sessions`, {
      data: { title: 'Harbour session', objective: '' },
    })
  ).json();
  const entries = await (await request.get(`/api/campaigns/${campaign.id}/cards`)).json();
  const entry = entries.entries.find((e: any) => e.draft === draft.id);
  const add = await request.post(`/api/campaigns/${campaign.id}/sessions/${session.id}/library`, {
    data: {
      revision: session.revision,
      key: entry.key,
      capture: null,
      draft: draft.id,
      draftRevision: entry.revision,
    },
  });
  expect(add.ok(), await add.text()).toBe(true);
  session = (await add.json()).session;
  return { campaign: campaign.id, session: session.id, item: session.items[0].id };
}

test('G3.2 confirmed distribution, private collections, HTTP reading and stable reconnect', async ({
  page,
  request,
  browser,
}, info) => {
  test.setTimeout(120000);
  const root = await mkdtemp(join(tmpdir(), 'sharing-distribution-'));
  const tabletContext = await browser.newContext({ viewport: { width: 800, height: 1280 }, hasTouch: true });
  try {
    const { campaign, session, item } = await seed(request, root);
    const player = await (
      await request.post(`/api/campaigns/${campaign}/sharing/players`, {
        data: { displayName: 'Mira' },
      })
    ).json();
    const stranger = await (
      await request.post(`/api/campaigns/${campaign}/sharing/players`, {
        data: { displayName: 'Other' },
      })
    ).json();
    await page.setViewportSize({ width: 1440, height: 900 });
    await page.goto(`/share?campaign=${campaign}&session=${session}`);
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    let dialog = page.getByRole('dialog', { name: 'Share card', exact: true });
    await expect(dialog.locator('playing-card')).toHaveCount(1);
    await expect(dialog.getByRole('button', { name: 'Confirm sharing' })).toBeDisabled();
    await dialog.getByRole('button', { name: 'Cancel', exact: true }).click();
    expect(
      (await (await request.get(`/api/campaigns/${campaign}/sharing/collection`)).json()).cards,
    ).toHaveLength(0);
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    await dialog.getByRole('radio', { name: /^Handout/ }).check();
    await dialog.getByRole('radio', { name: 'Front and back', exact: true }).check();
    await dialog.getByRole('button', { name: 'Confirm sharing' }).click();
    await expect(dialog).not.toBeVisible();
    const dmFront = page.getByRole('img', { name: 'Card front: Harbour guide', exact: true })
      .and(page.locator('shared-card-tray card-layout-renderer svg'));
    await expect(dmFront).toBeVisible();
    await page.screenshot({ path: info.outputPath('share-populated-1440.png'), fullPage: true });
    await page.setViewportSize({ width: 1280, height: 800 });
    await page.screenshot({ path: info.outputPath('share-populated-1280.png'), fullPage: true });
    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const invite = await (
      await request.post(`/api/campaigns/${campaign}/sharing/players/${player.id}/pairing`, {
        data: {},
      })
    ).json();
    const tablet = await tabletContext.newPage();
    // Force the same SHA-256 path used by non-secure LAN origins, even at loopback.
    await tablet.addInitScript(() =>
      Object.defineProperty(window.crypto, 'subtle', { value: undefined }),
    );
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    await expect(tablet.locator('shared-card-tray .entry')).toHaveCount(1, { timeout: 12000 });
    const card = tablet.locator('shared-card-tray .entry playing-card');
    await expect(card.locator('card-layout-renderer svg')).toHaveCSS('visibility', 'visible');
    await expect(tablet.getByRole('button', { name: 'Open full document' })).toHaveCount(0);
    await expect(card.locator('svg [data-field="quote"]')).toContainText(['Every visitor has a story.']);
    await card.getByRole('button', { name: 'Hide text', exact: true }).tap();
    await expect(card.locator('card-layout-renderer svg')).toBeHidden();
    await expect(dmFront).toBeVisible();
    await expect(tablet.getByRole('dialog', { name: 'Expanded card', exact: true })).not.toBeVisible();
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await expect(card.locator('article')).toHaveAttribute('data-side', 'back');
    await expect(card.locator('card-layout-renderer svg')).toContainText('A useful contact.');
    await expect(card.locator('article')).toHaveAttribute('data-side', 'back', { timeout: 7000 });
    await card.locator('article').click();
    const expanded = tablet.getByRole('dialog', { name: 'Expanded card', exact: true });
    await expect(expanded).toBeVisible();
    await expect(expanded.getByRole('button', { name: 'Hide text', exact: true })).toBeVisible();
    await expect(tablet.locator('body')).toHaveCSS('overflow', 'hidden');
    await expanded.getByRole('button', { name: 'Flip to back' }).click();
    await expect(expanded.locator('article')).toHaveAttribute('data-side', 'back');
    const preview = await (
      await request.post(`/api/campaigns/${campaign}/sharing/preview`, { data: { session, item } })
    ).json();
    const deliver = async (recipient: string | null) => {
      const response = await request.post(`/api/campaigns/${campaign}/sharing/cards`, {
        data: {
          operation: crypto.randomUUID(),
          session,
          item,
          fingerprint: preview.fingerprint,
          mode: 'INVENTORY',
          recipient,
        },
      });
      expect(response.ok(), await response.text()).toBe(true);
      return response.json();
    };
    await deliver(player.id);
    const hidden = await deliver(stranger.id);
    await expect(tablet.getByRole('button', { name: /My Cards.*New/ })).toBeVisible({
      timeout: 12000,
    });
    await expect(expanded).toBeVisible();
    await expect(expanded.locator('article')).toHaveAttribute('data-side', 'back');
    await tabletContext.setOffline(true);
    await expect(tablet.getByRole('status').filter({ hasText: 'Connection lost' })).toBeVisible({
      timeout: 12000,
    });
    await expanded.getByRole('button', { name: 'Flip to front' }).click();
    await expect(expanded.locator('article')).toHaveAttribute('data-side', 'front');
    await tabletContext.setOffline(false);
    await expect(
      tablet.getByRole('status', { name: '' }).filter({ hasText: 'Connected' }),
    ).toBeVisible({ timeout: 12000 });
    await expanded.press('Escape');
    await tablet.getByRole('button', { name: /My Cards/ }).click();
    await expect(tablet.locator('shared-card-tray .entry')).toHaveCount(1);
    await tablet.reload();
    await expect(tablet.locator('shared-card-tray .entry')).toHaveCount(1, { timeout: 12000 });
    const credential = await tablet.evaluate(() => {
      const s = JSON.parse(localStorage.getItem('workbench.player.credentials.v1')!);
      return s.credentials[s.last];
    });
    const payload = await (
      await request.get(`http://127.0.0.1:${gateway.port}/player-api/collections`, {
        headers: { Authorization: `Bearer ${credential}` },
      })
    ).text();
    expect(payload).not.toContain('DM_PRIVATE_SOURCE_MARKER');
    expect(payload).not.toContain('provenance');
    expect(payload).not.toContain(hidden.id);
    expect(
      (
        await request.get(`http://127.0.0.1:${gateway.port}/player-api/cards/${hidden.id}/layout`, {
          headers: { Authorization: `Bearer ${credential}` },
        })
      ).status(),
    ).toBe(404);
    for (const [width, height] of [
      [800, 1280],
      [1280, 800],
      [390, 844],
    ]) {
      await tablet.setViewportSize({ width, height });
      await tablet.screenshot({
        path: info.outputPath(`player-populated-${width}.png`),
        fullPage: true,
      });
      expect(await tablet.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
        true,
      );
    }
    await request.put(`/api/campaigns/${campaign}/sharing/players/${player.id}/active`, {
      data: { active: false },
    });
    await expect(tablet.locator('shared-card-tray')).toHaveCount(0, { timeout: 12000 });
  } finally {
    await request.post('/api/gateway/disable', { data: {} });
    await tabletContext.close();
    await rm(root, { recursive: true, force: true });
  }
});

test('G3.2 illustrated preview, lost delivery response, source deletion and complete side reading', async ({
  page,
  request,
  browser,
}, info) => {
  test.setTimeout(120000);
  const root = await mkdtemp(join(tmpdir(), 'sharing-illustrated-'));
  const tabletContext = await browser.newContext({ viewport: { width: 800, height: 1280 } });
  try {
    const { campaign, session } = await seed(request, root, true);
    await page.goto(`/share?campaign=${campaign}&session=${session}`);
    await page.route('**/sharing/preview/artwork', (route) => route.abort());
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    const dialog = page.getByRole('dialog', { name: 'Share card', exact: true });
    await dialog.getByRole('radio', { name: /^Handout/ }).check();
    await dialog.getByRole('radio', { name: 'Front and back', exact: true }).check();
    await expect(dialog.getByRole('button', { name: 'Artwork unavailable · Retry' })).toBeVisible();
    await expect(dialog.getByRole('button', { name: 'Confirm sharing' })).toBeDisabled();
    await page.unroute('**/sharing/preview/artwork');
    await dialog.getByRole('button', { name: 'Artwork unavailable · Retry' }).click();
    await expect(dialog.locator('artwork-image img')).toHaveAttribute('src', /^blob:/);
    await expect(dialog.getByRole('button', { name: 'Confirm sharing' })).toBeEnabled();
    await page.screenshot({
      path: info.outputPath('illustrated-confirmation.png'),
      fullPage: true,
    });
    await page.route('**/sharing/cards', async (route) => {
      await route.fetch();
      await route.abort();
    });
    await dialog.getByRole('button', { name: 'Confirm sharing' }).click();
    await expect(dialog.getByRole('button', { name: 'Retry delivery' })).toBeVisible();
    await expect(dialog.getByRole('radio', { name: /^Handout/ })).toBeDisabled();
    await expect(dialog.getByRole('radio', { name: 'Front and back', exact: true })).toBeDisabled();
    await expect(dialog.getByRole('radio', { name: 'Front and back', exact: true })).toBeChecked();
    await dialog.getByRole('button', { name: 'Cancel', exact: true }).click();
    await page.unroute('**/sharing/cards');
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    await dialog.getByRole('button', { name: 'Retry delivery' }).click();
    await expect(dialog).not.toBeVisible();
    expect(
      (await (await request.get(`/api/campaigns/${campaign}/sharing/collection`)).json()).cards,
    ).toHaveLength(1);
    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const player = await (
      await request.post(`/api/campaigns/${campaign}/sharing/players`, {
        data: { displayName: 'Illustrated reader' },
      })
    ).json();
    const invite = await (
      await request.post(`/api/campaigns/${campaign}/sharing/players/${player.id}/pairing`, {
        data: {},
      })
    ).json();
    const tablet = await tabletContext.newPage();
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    const card = tablet.locator('shared-card-tray .entry playing-card');
    await expect(card.locator('artwork-image img')).toHaveAttribute('src', /^blob:/, {
      timeout: 12000,
    });
    await tabletContext.setOffline(true);
    await expect(tablet.getByRole('status').filter({ hasText: 'Connection lost' })).toBeVisible({
      timeout: 12000,
    });
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await expect(card.locator('article')).toHaveAttribute('data-side', 'back');
    await card.getByRole('button', { name: 'Flip to front' }).click();
    await expect(card.locator('artwork-image img')).toHaveAttribute('src', /^blob:/, {
      timeout: 3000,
    });
    await tabletContext.setOffline(false);
    await expect(tablet.getByRole('status').filter({ hasText: 'Connected' })).toBeVisible({
      timeout: 12000,
    });
    const before = await (
      await request.get(`/api/campaigns/${campaign}/sessions/${session}`)
    ).json();
    const removed = await request.put(`/api/campaigns/${campaign}/sessions/${session}`, {
      data: {
        revision: before.revision,
        title: before.title,
        objective: before.objective,
        notes: before.notes,
        items: [],
      },
    });
    expect(removed.ok(), await removed.text()).toBe(true);
    // Layout service loss must still permit complete frozen-side reading.
    await tablet.route('**/player-api/cards/*/layout', (route) => route.abort());
    await tablet.reload();
    await expect(card.locator('artwork-image img')).toHaveAttribute('src', /^blob:/, {
      timeout: 12000,
    });
    await card.locator('article').focus();
    await tablet.keyboard.press('Enter');
    const expanded = tablet.getByRole('dialog', { name: 'Expanded card', exact: true });
    await expanded.getByRole('button', { name: 'Flip to back' }).click();
    await expanded.getByRole('button', { name: 'Details' }).click();
    const reader = tablet.getByRole('dialog', { name: 'Card details', exact: true });
    await expect(reader).toContainText('LONG_BACK_MARKER');
    expect(await reader.locator('[data-details-back]').textContent()).toBe(
      'LONG_BACK_MARKER ' + 'Complete frozen back text. '.repeat(8),
    );
    await reader.getByRole('button', { name: 'Close details' }).click();
    await expect(expanded).toBeVisible();
    await expanded.press('Escape');
    await expect(card.locator('article')).toBeFocused();
  } finally {
    await request.post('/api/gateway/disable', { data: {} });
    await tabletContext.close();
    await rm(root, { recursive: true, force: true });
  }
});

test('CD3 front-only review and delivery withhold back data until the DM reveals the same instance', async ({ page, request, browser }, info) => {
  test.setTimeout(120000);
  const root = await mkdtemp(join(tmpdir(), 'sharing-disclosure-'));
  const tabletContext = await browser.newContext({ viewport: { width: 800, height: 1100 }, hasTouch: true });
  try {
    const { campaign, session } = await seed(request, root);
    const prefix = `/api/campaigns/${campaign}/sharing`;
    const player = await (await request.post(`${prefix}/players`, { data: { displayName: 'Disclosure reader' } })).json();
    await page.goto(`/share?campaign=${campaign}&session=${session}`);
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    const review = page.getByRole('dialog', { name: 'Share card', exact: true });
    const revealChoice = review.getByRole('radio', { name: 'Front and back', exact: true });
    await expect(revealChoice).not.toBeChecked();
    await review.getByRole('radio', { name: /^Handout/ }).check();
    await review.getByRole('button', { name: 'Flip to back', exact: true }).click();
    await expect(review.locator('playing-card card-layout-renderer svg')).toContainText('Back not revealed');
    await expect(review.locator('playing-card')).not.toContainText('A useful contact.');
    await page.route('**/sharing/cards', async (route) => { await route.fetch(); await route.abort(); });
    await review.getByRole('button', { name: 'Confirm sharing' }).click();
    await expect(review.getByRole('button', { name: 'Retry delivery' })).toBeVisible();
    await expect(revealChoice).toBeDisabled();
    await expect(revealChoice).not.toBeChecked();
    await review.getByRole('button', { name: 'Cancel', exact: true }).click();
    await page.unroute('**/sharing/cards');
    await page.getByRole('button', { name: 'Share Harbour guide', exact: true }).click();
    await review.getByRole('button', { name: 'Retry delivery' }).click();
    await expect(review).toBeHidden();
    const original = (await (await request.get(`${prefix}/collection`)).json()).cards[0];
    expect(original.backRevealed).toBe(false);
    expect(original.visible.backText).toBe('A useful contact.');
    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const invite = await (await request.post(`${prefix}/players/${player.id}/pairing`, { data: {} })).json();
    const tablet = await tabletContext.newPage();
    const responsePromise = tablet.waitForResponse((response) => response.url().endsWith('/player-api/collections') && response.ok());
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    const response = await responsePromise;
    const wire = await response.text();
    expect(wire).not.toContain('A useful contact.');
    expect(wire).not.toContain('Knows the harbour.');
    expect(wire).not.toContain('DM_PRIVATE_SOURCE_MARKER');
    const authorization = await response.request().headerValue('authorization');
    const layout = await tablet.request.get(`http://127.0.0.1:${gateway.port}/player-api/cards/${original.id}/layout`, { headers: { Authorization: authorization! } });
    expect(await layout.text()).not.toContain('A useful contact.');
    const card = tablet.locator('shared-card-tray .entry playing-card');
    await card.getByRole('button', { name: 'Flip to back', exact: true }).tap();
    await expect(card.locator('card-layout-renderer svg')).toContainText('Back not revealed');
    await expect(card.getByRole('button', { name: 'Details', exact: true })).toHaveCount(0);
    await expect(tablet.locator('body')).not.toContainText('A useful contact.');
    await expect(tablet.getByRole('button', { name: 'Reveal back', exact: true })).toHaveCount(0);
    await tablet.screenshot({ path: info.outputPath('unrevealed-back.png'), fullPage: true });
    await page.locator('shared-card-tray .entry').getByRole('button', { name: 'Reveal back', exact: true }).press('Enter');
    const confirm = page.getByRole('dialog', { name: 'Reveal back card', exact: true });
    await confirm.getByRole('button', { name: 'Reveal back now', exact: true }).press('Enter');
    await expect(confirm).toBeHidden();
    await expect(page.locator('shared-card-tray .entry').getByRole('button', { name: 'Reveal back', exact: true })).toHaveCount(0);
    // Polling closes obsolete reading and refreshes the cached hidden layout.
    await expect(card.locator('article')).toHaveAttribute('data-side', 'front', { timeout: 12000 });
    await card.getByRole('button', { name: 'Flip to back', exact: true }).tap();
    await expect(card.locator('card-layout-renderer svg')).toContainText('A useful contact.');
    await expect(card.locator('card-layout-renderer svg')).not.toContainText('Back not revealed');
    const after = (await (await request.get(`${prefix}/collection`)).json()).cards;
    expect(after).toHaveLength(1);
    expect(after[0].id).toBe(original.id);
    expect(after[0].pile).toBe(original.pile);
    expect(after[0].backRevealed).toBe(true);
    await tablet.reload();
    await card.getByRole('button', { name: 'Flip to back', exact: true }).tap();
    await expect(card.locator('card-layout-renderer svg')).toContainText('A useful contact.');
  } finally {
    await request.post('/api/gateway/disable', { data: {} });
    await tabletContext.close();
    await rm(root, { recursive: true, force: true });
  }
});

test('C9 shows current Library content and copy status across sessions and recipients', async ({ page, request }) => {
  const root = await mkdtemp(join(tmpdir(), 'sharing-c9-'));
  try {
    const { campaign, session } = await seed(request, root, true);
    const api = `/api/campaigns/${campaign}`;
    const sharing = `${api}/sharing`;
    const entry = (await (await request.get(`${api}/cards`)).json()).entries[0];
    const draftUrl = `${api}/drafts/${entry.draft}`;
    let draft = await (await request.get(draftUrl)).json();
    const save = async (fields: Record<string, unknown>) => {
      const result = await request.put(draftUrl, { data: { revision: draft.revision, fields: { ...draft.fields, ...fields } } });
      expect(result.ok(), await result.text()).toBe(true);
      draft = await result.json();
    };
    const second = await (await request.post(`${api}/sessions`, {
      data: { title: 'Second harbour session', objective: '' },
    })).json();
    const add = await request.post(`${api}/sessions/${second.id}/library`, {
      data: { revision: second.revision, key: entry.key, capture: null, draft: draft.id, draftRevision: draft.revision },
    });
    expect(add.ok(), await add.text()).toBe(true);
    const player = await (await request.post(`${sharing}/players`, { data: { displayName: 'Mira' } })).json();
    const open = (id: string) => page.goto(`/share?campaign=${campaign}&session=${id}`);
    const source = page.locator('.source-entry');
    const status = source.locator('.copy-status');
    const share = async (recipient: string) => {
      await source.getByRole('button', { name: 'Share Harbour guide' }).click();
      const dialog = page.getByRole('dialog', { name: 'Share card', exact: true });
      const quote = 'Every visitor has a story.';
      await expect(source.locator('svg [data-field="quote"]')).toContainText(quote);
      await expect(dialog.locator('svg [data-field="quote"]')).toContainText(quote);
      await dialog.getByLabel('Recipient', { exact: true }).selectOption(recipient);
      await dialog.getByRole('radio', { name: /^Inventory/ }).check();
      await dialog.getByRole('button', { name: 'Confirm sharing' }).click();
      await expect(dialog).toBeHidden();
    };

    await request.post('/api/gateway/disable', { data: {} });
    await open(session);
    await expect(page.getByText('LAN sharing: Disabled', { exact: true })).toBeVisible();
    const collections = page.getByRole('navigation', { name: 'Collections' });
    const mine = collections.getByRole('button', { name: 'Mira', exact: true });
    await mine.click();
    const filter = page.getByRole('textbox', { name: 'Find card' });
    await filter.fill('Harbour');
    const viewport = page.viewportSize()!;
    await page.setViewportSize({ width: viewport.width, height: 460 });
    await page.evaluate(() => window.scrollTo(0, 180));
    await expect.poll(() => page.evaluate(() => window.scrollY)).toBeGreaterThan(100);
    const scrollPosition = await page.evaluate(() => window.scrollY);
    await expect(page.getByText('LAN sharing: Disabled', { exact: true })).toBeInViewport();
    const players = page.getByRole('button', { name: 'Players (1)', exact: true });
    await players.click();
    await expect(page.getByRole('button', { name: 'Close players' })).toBeFocused();
    await page.keyboard.press('Escape');
    await expect(players).toBeFocused();
    const lan = page.getByRole('button', { name: 'LAN settings', exact: true });
    await lan.click();
    await expect(page.getByRole('button', { name: 'Close LAN settings' })).toBeFocused();
    await page.keyboard.press('Escape');
    await expect(lan).toBeFocused();
    expect(await page.evaluate(() => window.scrollY)).toBe(scrollPosition);
    await page.setViewportSize(viewport);
    await expect(mine).toHaveAttribute('aria-pressed', 'true');
    await expect(filter).toHaveValue('Harbour');
    expect(new URL(page.url()).searchParams.get('session')).toBe(session);
    await share('group');
    await open(second.id);
    await share(player.id);
    await expect(status.locator('summary')).toHaveText('2 copies');
    await expect(collections.getByRole('button', { name: 'Group', exact: true })).toContainText('1 card');
    await expect(mine).toContainText('1 card');
    await status.locator('summary').click();
    await expect(status.getByText('Group · 1', { exact: false })).toBeVisible();
    await expect(status.getByText('Mira · 1', { exact: false })).toBeVisible();
    await expect(status.getByText('Harbour guide (Inventory) · Current')).toHaveCount(2);

    await save({ body: 'A new private document body.' });
    await open(session);
    await expect(status.locator('summary')).toHaveText('2 copies');
    await status.locator('summary').click();
    await expect(status.getByText('Harbour guide (Inventory) · Current')).toHaveCount(2);

    await save({ quote: 'New harbour news.' });
    await expect(status.locator('summary')).toHaveText('2 copies · 2 outdated');
    await expect(source.locator('svg [data-field="quote"]')).toContainText('New harbour news.');
    await expect(page.locator('shared-card-tray svg [data-field="quote"]')).toContainText('Every visitor has a story.');
    await open(second.id);
    await expect(status.locator('summary')).toHaveText('2 copies · 2 outdated');
    await status.locator('summary').click();
    await expect(status.getByText('Harbour guide (Inventory) · Outdated')).toHaveCount(2);

    const group = await (await request.get(`${sharing}/collection`)).json();
    const id = group.cards[0].id;
    const transfer = await request.post(`${sharing}/cards/${id}/transfer`, { data: { recipient: player.id } });
    expect(transfer.ok(), await transfer.text()).toBe(true);
    await expect(status.getByText('Mira · 2 · 2 outdated', { exact: false })).toBeVisible();
    await expect(mine).toContainText('2 cards');
    await expect(collections.getByRole('button', { name: 'Group', exact: true })).toContainText('0 cards');
    await expect(status.getByText('Group · 1', { exact: false })).toHaveCount(0);
    const remove = await request.post(`${sharing}/cards/${id}/remove`, { data: {} });
    expect(remove.ok(), await remove.text()).toBe(true);
    await expect(status.locator('summary')).toHaveText('1 copy · 1 outdated');
    const personal = await (await request.get(`${sharing}/collection?recipient=${player.id}`)).json();
    expect((await request.post(`${sharing}/cards/${personal.cards[0].id}/remove`, { data: {} })).ok()).toBe(true);
    await expect(status).toHaveCount(0);
    await expect(mine).toContainText('0 cards');
  } finally {
    await rm(root, { force: true, recursive: true });
  }
});

test('C10 reviews recipient-specific previews and updates selected or all copies in place', async ({ page, request, browser }) => {
  test.setTimeout(120000);
  const root = await mkdtemp(join(tmpdir(), 'sharing-c10-'));
  const tabletContext = await browser.newContext({ viewport: { width: 800, height: 1280 }, hasTouch: true });
  try {
    const { campaign, session, item } = await seed(request, root, true);
    const api = `/api/campaigns/${campaign}`;
    const sharing = `${api}/sharing`;
    const entry = (await (await request.get(`${api}/cards`)).json()).entries[0];
    const draftUrl = `${api}/drafts/${entry.draft}`;
    let draft = await (await request.get(draftUrl)).json();
    const save = async (quote: string) => {
      const result = await request.put(draftUrl, { data: { revision: draft.revision, fields: { ...draft.fields, quote } } });
      expect(result.ok(), await result.text()).toBe(true);
      draft = await result.json();
    };
    const replaceImage = async (details: boolean, fixture: string) => {
      const result = await request.post(`${draftUrl}/${details ? 'details-image' : 'artwork'}`, {
        multipart: {
          metadata: {
            name: 'metadata.json', mimeType: 'application/json',
            buffer: Buffer.from(JSON.stringify({
              revision: draft.revision, fields: draft.fields,
              imageAction: details ? 'keep' : 'replace', ...(details ? { detailsImageAction: 'replace' } : {}),
            })),
          },
          image: { name: fixture, mimeType: 'image/webp', buffer: await readFile(resolve('../backend/src/test/resources/images', fixture)) },
        },
      });
      expect(result.ok(), await result.text()).toBe(true);
      draft = await result.json();
    };
    const addPlayer = async (displayName: string) =>
      (await request.post(`${sharing}/players`, { data: { displayName } })).json();
    const [mira, finn] = [await addPlayer('Mira'), await addPlayer('Finn')];
    const preview = await (await request.post(`${sharing}/preview`, { data: { session, item } })).json();
    const deliver = async (recipient: string | null, revealBack: boolean) => {
      const result = await request.post(`${sharing}/cards`, {
        data: { operation: crypto.randomUUID(), session, item, fingerprint: preview.fingerprint, mode: 'INVENTORY', recipient, revealBack },
      });
      expect(result.ok(), await result.text()).toBe(true);
      return result.json();
    };
    const [group, personal, another] = [await deliver(null, false), await deliver(mira.id, true), await deliver(finn.id, false)];
    const getCards = async (recipient?: string) =>
      (await (await request.get(`${sharing}/collection${recipient ? '?recipient=' + recipient : ''}`)).json()).cards;
    const allCards = async () => [...await getCards(), ...await getCards(mira.id), ...await getCards(finn.id)];
    const existing = await allCards();
    await save('Fresh harbour news.');
    await page.goto(`/share?campaign=${campaign}&session=${session}`);
    const status = page.locator('.source-entry .copy-status');
    await expect(status.locator('summary')).toHaveText('3 copies · 3 outdated');
    await status.locator('summary').click();
    const dialog = page.getByRole('dialog', { name: 'Review copy updates' });
    const open = async () => {
      const review = status.getByRole('button', { name: 'Review outdated copies' });
      if (!(await status.evaluate((node: HTMLDetailsElement) => node.open))) await status.locator('summary').click();
      await review.click();
      await expect(dialog.getByRole('group', { name: 'Outdated copies' })).toBeVisible();
    };
    const card = dialog.locator('playing-card');
    const confirm = (count: number) => dialog.getByRole('button', { name: `Update ${count} ${count === 1 ? 'copy' : 'copies'}`, exact: true });
    const all = dialog.getByRole('button', { name: 'Select all eligible copies' });
    await open();
    await expect(card.locator('svg [data-field="quote"]')).toContainText('Fresh harbour news.');
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await expect(card.locator('card-layout-renderer svg')).toContainText('Back not revealed');
    expect(await card.locator('card-layout-renderer svg').textContent()).not.toContain('Complete frozen back text');
    await dialog.getByRole('button', { name: 'Preview for Mira' }).click();
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await expect(card.locator('card-layout-renderer svg')).toContainText('LONG_BACK_MARKER');
    await all.click();
    await dialog.getByRole('button', { name: 'Cancel' }).click();
    expect(await allCards()).toEqual(existing);

    await open();
    await dialog.getByRole('checkbox', { name: 'Mira · Inventory' }).check();
    await confirm(1).click();
    await expect(dialog).toBeHidden();
    expect((await getCards(mira.id))[0]).toMatchObject({ id: personal.id, visible: { quote: 'Fresh harbour news.' }, backRevealed: true });
    expect((await getCards())[0]).toEqual(group);
    expect((await getCards(finn.id))[0]).toEqual(another);

    await open();
    await all.click();
    const transfer = await request.post(`${sharing}/cards/${another.id}/transfer`, { data: { recipient: mira.id } });
    expect(transfer.ok(), await transfer.text()).toBe(true);
    await confirm(2).click();
    await expect(dialog.getByRole('alert')).toContainText('Review again');
    expect((await getCards())[0]).toEqual(group);
    expect((await getCards(mira.id)).find((copy: { id: string }) => copy.id === another.id).visible.quote).toBe('Every visitor has a story.');
    await dialog.getByRole('button', { name: 'Reload review' }).click();
    await all.click();
    await page.route('**/sharing/copy-updates/confirm', async (route) => {
      const response = await route.fetch();
      expect(response.status()).toBe(204);
      await route.abort();
    }, { times: 1 });
    await confirm(2).click();
    await dialog.getByRole('button', { name: 'Retry update' }).click();
    await expect(dialog).toBeHidden();
    await expect(status.locator('summary')).toHaveText('3 copies');
    expect((await allCards()).map((copy) => copy.id).sort()).toEqual(existing.map((copy) => copy.id).sort());

    // The tablet already has the front artwork cached when a Details-only update arrives.
    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const invite = await (await request.post(`${sharing}/players/${mira.id}/pairing`, { data: {} })).json();
    const tablet = await tabletContext.newPage();
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    const groupCard = tablet.locator('shared-card-tray .entry playing-card').first();
    const front = groupCard.locator('artwork-image img');
    await expect(front).toHaveAttribute('src', /^blob:/);
    const firstFront = await front.getAttribute('src');
    await replaceImage(true, 'transparent.webp');
    await open();
    await all.click();
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    await expect(card.locator('.details-image img')).toBeVisible();
    await card.getByRole('button', { name: 'Close details' }).click();
    await confirm(3).click();
    await expect(dialog).toBeHidden();
    const details = groupCard.getByRole('button', { name: 'Details', exact: true });
    await expect(details).toBeVisible();
    await expect(front).toHaveAttribute('src', firstFront!);
    await details.tap();
    await expect(groupCard.locator('.details-image img')).toBeVisible();
    await groupCard.getByRole('button', { name: 'Close details' }).tap();

    await replaceImage(false, 'lossy.webp');
    await open();
    await all.click();
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    await expect(card.locator('.details-image img')).toBeVisible();
    await card.getByRole('button', { name: 'Close details' }).click();
    await confirm(3).click();
    await expect(dialog).toBeHidden();
    await expect.poll(async () => {
      const current = await front.getAttribute('src');
      return current?.startsWith('blob:') && current !== firstFront;
    }).toBe(true);

    const latestSession = await (await request.get(`${api}/sessions/${session}`)).json();
    const removed = await request.put(`${api}/sessions/${session}`, { data: {
      revision: latestSession.revision, title: latestSession.title, objective: latestSession.objective, notes: latestSession.notes, items: [],
    } });
    expect(removed.ok(), await removed.text()).toBe(true);
    await save('News after membership removal.');
    await page.reload();
    await expect(status).toHaveCount(0);
    await page.getByRole('article', { name: 'Read: Expand Harbour guide' }).click();
    await page.getByRole('dialog', { name: 'Expanded card' }).getByRole('button', { name: 'Review copy update' }).click();
    await expect(dialog.getByRole('checkbox', { name: 'Group · Inventory' })).toBeChecked();
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    await expect(card.locator('.details-image img')).toBeVisible();
    await card.getByRole('button', { name: 'Close details' }).click();
    await confirm(1).click();
    await expect(dialog).toBeHidden();
    expect((await getCards())[0]).toMatchObject({ id: group.id, visible: { quote: 'News after membership removal.' } });
    expect((await getCards(mira.id))[0].visible.quote).toBe('Fresh harbour news.');
  } finally {
    await request.post('/api/gateway/disable', { data: {} }).catch(() => undefined);
    await tabletContext.close();
    await rm(root, { force: true, recursive: true });
  }
});

test('C12 combines and resets viewer filters while preserving destination totals and move anchors', async ({
  page, request, browser,
}) => {
  const root = await mkdtemp(join(tmpdir(), 'sharing-c12-'));
  const playerContext = await browser.newContext({ viewport: { width: 900, height: 1100 } });
  try {
    const { campaign, session, item } = await seed(request, root);
    const api = `/api/campaigns/${campaign}`;
    const sharing = `${api}/sharing`;
    const created = await (await request.post(`${api}/drafts`, {
      data: { type: 'item', template: false },
    })).json();
    const saved = await request.put(`${api}/drafts/${created.id}`, {
      data: { revision: created.revision, fields: {
        ...created.fields, title: 'Harbour key', summary: 'A brass key.',
        backText: 'Fits the sea gate.', path: 'key.md',
      } },
    });
    expect(saved.ok(), await saved.text()).toBe(true);
    const key = (await (await request.get(`${api}/cards`)).json()).entries.find(
      (entry: { draft: string }) => entry.draft === created.id,
    );
    const current = await (await request.get(`${api}/sessions/${session}`)).json();
    const added = await request.post(`${api}/sessions/${session}/library`, {
      data: { revision: current.revision, key: key.key, capture: null, draft: created.id, draftRevision: key.revision },
    });
    expect(added.ok(), await added.text()).toBe(true);
    const keyItem = (await added.json()).session.items.find((entry: { id: string }) => entry.id !== item).id;
    const second = await (await request.post(`${api}/sessions`, {
      data: { title: 'Second shift', objective: '' },
    })).json();
    const player = await (await request.post(`${sharing}/players`, { data: { displayName: 'Mira' } })).json();
    const inactive = await (await request.post(`${sharing}/players`, { data: { displayName: 'Neri' } })).json();
    expect((await request.put(`${sharing}/players/${inactive.id}/active`, { data: { active: false } })).ok()).toBe(true);
    const organized = await request.post(`${sharing}/organization`, { data: { kind: 'CREATE', name: 'Clues' } });
    expect(organized.ok(), await organized.text()).toBe(true);
    const pile = (await organized.json()).piles[0].id;

    const send = async (itemId: string, mode: string, revealBack: boolean, placement?: string) => {
      const review = await (await request.post(`${sharing}/preview`, { data: { session, item: itemId } })).json();
      const response = await request.post(`${sharing}/cards`, { data: {
        operation: crypto.randomUUID(), session, item: itemId, fingerprint: review.fingerprint,
        mode, revealBack, recipient: null, pile: placement,
      } });
      expect(response.ok(), await response.text()).toBe(true);
      return (await response.json()).id as string;
    };
    const hiddenFirst = await send(item, 'HANDOUT', false, pile);
    const matchingFirst = await send(keyItem, 'INVENTORY', true, pile);
    const hiddenSecond = await send(item, 'INVENTORY', false, pile);
    const matchingLast = await send(keyItem, 'INVENTORY', true, pile);
    const unsorted = await send(keyItem, 'INVENTORY', true);

    await page.setViewportSize({ width: 1680, height: 1050 });
    await page.goto(`/share?campaign=${campaign}&session=${session}`);
    const prepared = page.locator('prepared-card-browser');
    const title = prepared.getByRole('textbox', { name: 'Find card' });
    const type = prepared.getByLabel('Card type');
    const preparedCount = prepared.locator('.filters').getByRole('status');
    await expect(preparedCount).toHaveText('2 of 2 cards');
    expect((await prepared.boundingBox())!.width).toBeGreaterThan(1500);
    expect((await prepared.locator('.source-entry').first().boundingBox())!.width).toBe(320);
    const sourceOrder = await prepared.locator('.source-entry button').filter({ hasText: /^Share / }).allTextContents();
    await title.fill('bOuR');
    await type.selectOption('item');
    await expect(preparedCount).toHaveText('1 of 2 cards');
    await title.fill('missing');
    await expect(preparedCount).toHaveText('0 of 2 cards');
    await prepared.getByRole('button', { name: 'Reset filters' }).click();
    expect(await prepared.locator('.source-entry button').filter({ hasText: /^Share / }).allTextContents()).toEqual(sourceOrder);
    await title.fill('bOuR');
    await type.selectOption('item');

    const destinations = page.getByRole('navigation', { name: 'Collections' });
    const group = destinations.getByRole('button', { name: 'Group', exact: true });
    const mine = destinations.getByRole('button', { name: 'Mira', exact: true });
    await expect(group).toContainText('5 cards');
    await expect(destinations.getByRole('button', { name: 'Neri (inactive)', exact: true })).toContainText('0 cards');
    const delivery = page.getByRole('dialog', { name: 'Share card', exact: true });
    const clues = page.locator('shared-card-tray').getByRole('region', { name: 'Clues' });
    await drag(page, prepared.locator('.source-entry'), clues);
    await expect(delivery.getByLabel('Recipient')).toHaveValue('group');
    await expect(delivery.getByLabel('Group pile')).toHaveValue(pile);
    await delivery.getByRole('button', { name: 'Cancel' }).click();
    await mine.click();
    await prepared.getByRole('button', { name: 'Share Harbour key' }).click();
    await expect(delivery.getByLabel('Recipient')).toHaveValue(player.id);
    await expect(delivery.getByLabel('Group pile')).toHaveCount(0);
    await expect(delivery.getByRole('radio', { name: 'Front only' })).toBeChecked();
    await expect(delivery.getByRole('radio', { name: 'Front, back and stats' })).toHaveCount(0);
    await expect(delivery.getByRole('button', { name: 'Confirm sharing' })).toBeDisabled();
    await delivery.getByRole('radio', { name: /^Handout/ }).check();
    await delivery.getByRole('radio', { name: 'Front and back', exact: true }).check();
    const draft = await saved.json();
    const edited = await request.put(`${api}/drafts/${created.id}`, {
      data: { revision: draft.revision, fields: { ...draft.fields, quote: 'Turn the key twice.' } },
    });
    expect(edited.ok(), await edited.text()).toBe(true);
    await delivery.getByRole('button', { name: 'Confirm sharing' }).click();
    await expect(delivery.getByRole('alert')).toContainText('Prepared card changed');
    await expect(mine).toContainText('0 cards');
    await delivery.getByRole('button', { name: 'Review again' }).click();
    await expect(delivery.getByRole('radio', { name: 'Front only' })).toBeChecked();
    await expect(delivery.locator('svg [data-field="quote"]')).toContainText('Turn the key twice.');
    await delivery.getByRole('button', { name: 'Confirm sharing' }).click();
    await expect(mine).toContainText('1 card');
    await expect(title).toHaveValue('bOuR');
    await expect(type).toHaveValue('item');
    const personal = await (await request.get(`${sharing}/collection?recipient=${player.id}`)).json();
    expect(personal.cards.map((card: { pile?: string | null }) => card.pile ?? null)).toEqual([null]);
    await group.click();

    const filterTray = async (viewer: typeof page) => {
      const tray = viewer.locator('shared-card-tray');
      await tray.getByText('Collection filters', { exact: true }).click();
      await tray.getByLabel('Find shared card').fill('UR KEY');
      await tray.getByLabel('Shared card type').selectOption('item');
      await tray.getByLabel('Sharing mode').selectOption('INVENTORY');
      await tray.getByLabel('Back disclosure').selectOption('revealed');
      await tray.getByText(/Collection filters.*Active/).click();
      await expect(tray.getByText(/Collection filters.*Active/)).toBeVisible();
      await expect(tray.getByLabel('Find shared card')).toBeHidden();
      await expect(tray.locator(`.tray [data-shared-card="${unsorted}"]`)).toBeVisible();
      return tray;
    };
    const tray = await filterTray(page);
    await expect(group).toContainText('5 cards');
    await page.getByRole('button', { name: /Players \(/ }).click();
    await page.keyboard.press('Escape');
    await expect(tray.getByText(/Collection filters.*Active/)).toBeVisible();
    await expect(clues).toContainText('2 of 4 cards');
    await clues.getByRole('button', { name: 'Next cover in Clues' }).click();
    await expect(clues.locator(`[data-shared-card="${matchingLast}"]`)).toBeVisible();
    await clues.getByRole('button', { name: 'Show all' }).click();
    const all = page.getByRole('dialog', { name: 'Show all cards' });
    await expect(all.locator('[data-shared-card]')).toHaveCount(2);
    await drag(page, all.locator(`[data-shared-card="${matchingLast}"]`), all.locator(`[data-shared-card="${matchingFirst}"]`));
    await expect.poll(async () => {
      const collection = await (await request.get(`${sharing}/collection`)).json();
      return collection.cards.filter((card: { pile: string }) => card.pile === pile).map((card: { id: string }) => card.id);
    }).toEqual([hiddenFirst, matchingLast, matchingFirst, hiddenSecond]);
    await all.getByRole('button', { name: 'Close pile' }).click();

    await page.getByLabel('Current session').selectOption(second.id);
    await expect(title).toHaveValue('');
    await expect(type).toHaveValue('');
    await expect(tray.getByText(/Collection filters.*Active/)).toBeVisible();
    await page.getByLabel('Current session').selectOption(session);
    await title.fill('guide');
    await mine.click();
    await expect(tray.getByText('Collection filters', { exact: true })).toBeVisible();
    await expect(title).toHaveValue('guide');

    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const invite = await (await request.post(`${sharing}/players/${player.id}/pairing`, { data: {} })).json();
    const tablet = await playerContext.newPage();
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    const playerTray = await filterTray(tablet);
    await expect(playerTray.getByRole('region', { name: 'Clues' })).toContainText('2 of 4 cards');
    await playerTray.getByText(/Collection filters.*Active/).click();
    await playerTray.getByLabel('Find shared card').fill('Fits the sea gate');
    await expect(playerTray.getByText('No shared cards match.')).toBeVisible();
    await playerTray.getByRole('button', { name: 'Reset filters' }).click();
    await playerTray.getByLabel('Back disclosure').selectOption('hidden');
    await expect(playerTray.getByRole('region', { name: 'Clues' })).toContainText('2 of 4 cards');
    await tablet.getByRole('button', { name: /My Cards/ }).click();
    await expect(playerTray.getByText('Collection filters', { exact: true })).toBeVisible();
    await playerTray.getByText('Collection filters', { exact: true }).click();
    await expect(playerTray.getByLabel('Back disclosure')).toHaveValue('');
    await playerTray.getByLabel('Sharing mode').selectOption('INVENTORY');
    await expect(playerTray.getByText('No shared cards match.')).toBeVisible();
    await tablet.getByRole('button', { name: /Group Cards/ }).click();
    await expect(playerTray.getByText('Collection filters', { exact: true })).toBeVisible();
    const privateTotals = await tablet.request.get(`http://127.0.0.1:${gateway.port}${sharing}/destination-totals`);
    expect(privateTotals.status()).toBe(404);
  } finally {
    await request.post('/api/gateway/disable', { data: {} });
    await playerContext.close();
    await rm(root, { force: true, recursive: true });
  }
});
