import { test, expect } from '@playwright/test';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('EN-08 to EN-11 imported NPC preview, delivery retry and independent stats choices', async ({
  page,
  request,
  browser,
}) => {
  test.setTimeout(90000);
  const root = await mkdtemp(join(tmpdir(), 'enemy-share-'));
  const player = await browser.newContext({
    hasTouch: true,
    viewport: { width: 800, height: 1100 },
  });
  try {
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'Enemy sharing', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    const draft = await (
      await request.post(base + '/drafts', {
        data: { type: 'npc', template: false, enemyId: 'mages--archmage' },
      })
    ).json();
    const session = await (
      await request.post(base + '/sessions', { data: { title: 'Enemies', objective: '' } })
    ).json();
    const entry = (await (await request.get(base + '/cards')).json()).entries.find(
      (e: any) => e.draft === draft.id,
    );
    const added = await request.post(base + '/sessions/' + session.id + '/library', {
      data: {
        revision: session.revision,
        key: entry.key,
        capture: null,
        draft: draft.id,
        draftRevision: draft.revision,
      },
    });
    expect(added.ok(), await added.text()).toBe(true);
    await page.goto(`/share?campaign=${campaign.id}&session=${session.id}`);
    const share = page.getByRole('button', { name: 'Share Archmage', exact: true });
    const review = page.getByRole('dialog', { name: 'Share card', exact: true });
    const front = review.getByRole('radio', { name: 'Front only' });
    const back = review.getByRole('radio', { name: 'Front and back' });
    const full = review.getByRole('radio', { name: 'Front, back and stats' });
    const confirm = review.getByRole('button', { name: 'Confirm sharing' });
    const preview = review.locator('playing-card');
    const flip = preview.getByRole('button', { name: 'Flip to back' });
    const mode = review.getByRole('radio', { name: /^Handout/ });
    await share.click();
    await expect(front).toBeChecked();
    await full.check();
    await flip.click();
    await expect(preview.locator('svg text[data-field="stats.key"]').first()).toContainText('AC:');
    await back.check();
    await flip.click();
    await expect(preview.locator('card-layout-renderer svg')).toContainText('No back information');
    await expect(preview.getByRole('button', { name: 'Details', exact: true })).toHaveCount(0);
    await mode.check();
    await page.route(
      '**/sharing/cards',
      async (route) => {
        await route.fetch();
        await route.abort();
      },
      { times: 1 },
    );
    await confirm.click();
    await expect(review.getByRole('button', { name: 'Retry delivery' })).toBeVisible();
    await expect(back).toBeChecked();
    await expect(full).toBeDisabled();
    await review.getByRole('button', { name: 'Retry delivery' }).click();
    await expect(review).toBeHidden();
    await share.click();
    await expect(front).toBeChecked();
    await full.check();
    await mode.check();
    await confirm.click();
    await expect(review).toBeHidden();
    const prefix = base + '/sharing';
    const cards = (await (await request.get(prefix + '/collection')).json()).cards;
    expect(cards.map((c: any) => [c.backRevealed, c.statsRevealed])).toEqual([
      [true, false],
      [true, true],
    ]);
    const reader = await (
      await request.post(prefix + '/players', { data: { displayName: 'Reader' } })
    ).json();
    const gateway = await (await request.post('/api/gateway/enable', { data: {} })).json();
    const invite = await (
      await request.post(prefix + '/players/' + reader.id + '/pairing', { data: {} })
    ).json();
    const tablet = await player.newPage();
    const response = tablet.waitForResponse(
      (r) => r.url().endsWith('/player-api/collections') && r.ok(),
    );
    await tablet.goto(`http://127.0.0.1:${gateway.port}/player/pair#token=${invite.token}`);
    const wire = (await (await response).json()).group.cards;
    expect(wire[0].visible).not.toHaveProperty('stats');
    expect(wire[1].visible.stats).toEqual(draft.fields.stats);
    expect(JSON.stringify(wire)).not.toContain('statsRevealed');
    const hidden = tablet.locator(`[data-shared-card="${cards[0].id}"]`);
    await hidden.getByRole('button', { name: 'Flip to back' }).tap();
    await expect(hidden.locator('card-layout-renderer svg')).toContainText('No back information');
    await expect(hidden.getByRole('button', { name: 'Details', exact: true })).toHaveCount(0);
    await expect(tablet.getByRole('button', { name: 'Reveal stats' })).toHaveCount(0);
    const visible = tablet.locator(`[data-shared-card="${cards[1].id}"]`);
    await visible.getByRole('button', { name: 'Details', exact: true }).tap();
    await expect(tablet.getByRole('dialog', { name: 'Card details', exact: true })).toContainText(
      'Mind Blank (cast before combat)',
    );
  } finally {
    await request.post('/api/gateway/disable', { data: {} });
    await player.close();
    await rm(root, { recursive: true, force: true });
  }
});
