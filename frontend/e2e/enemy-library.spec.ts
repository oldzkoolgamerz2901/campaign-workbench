import { test, expect } from '@playwright/test';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('EN-01 to EN-07 NPC creation, stats replacement, Details, preparation and recovery', async ({
  page,
  request,
}) => {
  test.setTimeout(60000);
  const root = await mkdtemp(join(tmpdir(), 'enemy-library-'));
  try {
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'Bestiary', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}`;
    await page.goto(`/writing?campaign=${campaign.id}`);
    const picker = page.getByRole('dialog', { name: 'Enemy library' });
    const search = picker.getByLabel('Search enemies');
    const choices = picker.getByLabel('Enemies', { exact: true });
    const select = picker.getByRole('button', { name: 'Select', exact: true });
    const create = page.getByRole('button', { name: 'New NPC from enemy library' });
    const editor = page.locator('stats-editor');
    const load = editor.getByRole('button', { name: 'Load from enemy library' });
    const title = page.getByLabel('Title', { exact: true });
    const card = page.locator('writing-workspace playing-card');
    const details = page.getByRole('dialog', { name: 'Card details', exact: true });
    async function choose(label: string) {
      await choices.selectOption({ label });
      await select.click();
    }
    await page.locator('.new-draft > summary').click();
    await create.click();
    await expect(choices.locator('option')).toHaveCount(186);
    await search.fill('mErFoLk');
    await expect(choices.locator('option')).toHaveText([
      'Merfolk Skirmisher',
      'Merfolk Wavebender',
    ]);
    await search.fill('sAhUaGiN');
    await expect(choices.locator('option')).toHaveText([
      'Sahuagin Baron',
      'Sahuagin Priest',
      'Sahuagin Warrior',
    ]);
    await search.fill('gObLiN ');
    await expect(choices.locator('option')).toHaveText([
      'Goblin Boss',
      'Goblin Hexer',
      'Goblin Minion',
      'Goblin Warrior',
      'Hobgoblin Captain',
      'Hobgoblin Warlord',
      'Hobgoblin Warrior',
    ]);
    await choices.selectOption({ label: 'Goblin Boss' });
    await search.fill('no matching creature');
    await expect(select).toBeDisabled();
    await picker.getByRole('button', { name: 'Cancel' }).click();
    await expect(picker).toBeHidden();
    expect((await (await request.get(base + '/drafts')).json()).drafts).toHaveLength(0);
    await create.click();
    const creation = page.waitForResponse(
      (r) => r.url().endsWith('/drafts') && r.request().method() === 'POST',
    );
    await choose('Ancient Red Dragon');
    const draft = await (await creation).json();
    await expect(title).toHaveValue('Ancient Red Dragon');
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    await expect(details).toContainText('91 (26d6)');
    await expect(details).toContainText('Legendary Action Uses');
    await details.press('Escape');
    await title.fill('Captain Mira');
    await editor.locator('summary').click();
    await load.click();
    page.once('dialog', (d) => d.dismiss());
    await choose('Archmage');
    await expect(editor.getByLabel('HP', { exact: true })).toHaveValue(draft.fields.stats.hp);
    await load.click();
    page.once('dialog', (d) => d.accept());
    await choose('Archmage');
    await expect(editor.getByLabel('HP', { exact: true })).not.toHaveValue(draft.fields.stats.hp);
    await expect(title).toHaveValue('Captain Mira');
    const saved = page.waitForResponse(
      async (r) =>
        r.url().endsWith('/drafts/' + draft.id) &&
        r.request().method() === 'PUT' &&
        r.ok() &&
        (await r.json()).fields.stats.hp === '123',
    );
    await editor.getByLabel('HP', { exact: true }).fill('123');
    const updated = await (await saved).json();
    expect(updated.fields).toEqual({
      ...draft.fields,
      title: 'Captain Mira',
      stats: updated.fields.stats,
    });
    await page.goto(`/writing?campaign=${campaign.id}&draft=${draft.id}`);
    await page.getByRole('navigation', { name: 'Editing tabs' }).getByRole('button', { name: 'Card', exact: true }).click();
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await card.getByRole('button', { name: 'Details', exact: true }).click();
    await expect(details).toContainText('Mind Blank (cast before combat)');
    await expect(details).toContainText('123');
    await details.press('Escape');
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
        draftRevision: updated.revision,
      },
    });
    expect(added.ok(), await added.text()).toBe(true);
    expect((await added.json()).session.items[0].stats).toEqual(updated.fields.stats);
    const bytes = await (
      await request.get(`/api/writing-recovery/campaigns/${campaign.id}/archive`)
    ).body();
    expect(JSON.parse(bytes.toString()).drafts[0].fields.stats).toEqual(updated.fields.stats);
    const restored = await request.post('/api/writing-recovery', {
      data: bytes,
      headers: { 'Content-Type': 'application/octet-stream' },
    });
    expect(restored.ok(), await restored.text()).toBe(true);
    await page.locator('.new-draft > summary').click();
    await page.getByLabel('New card type').selectOption('scene');
    await page.getByRole('button', { name: 'Create document', exact: true }).click();
    await expect(title).toHaveValue('');
    await expect(load).toHaveCount(0);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});

test('EN-04 EN-12 loading onto an ordinary NPC preserves authored fields across failure and retry', async ({
  page,
  request,
}) => {
  const root = await mkdtemp(join(tmpdir(), 'enemy-retry-'));
  try {
    const campaign = await (
      await request.post('/api/campaigns', { data: { name: 'Enemy retry', directory: root } })
    ).json();
    const base = `/api/campaigns/${campaign.id}/drafts`;
    const draft = await (
      await request.post(base, { data: { type: 'npc', template: true } })
    ).json();
    const fields = {
      ...draft.fields,
      title: '',
      quote: 'A promise.',
      backText: 'A private history.',
      tags: ['crew'],
      summary: 'First mate',
    };
    const url = base + '/' + draft.id;
    const original = await (
      await request.put(url, { data: { revision: draft.revision, fields } })
    ).json();
    await page.goto(`/writing?campaign=${campaign.id}&draft=${draft.id}`);
    await page.getByRole('navigation', { name: 'Editing tabs' }).getByRole('button', { name: 'Card', exact: true }).click();
    const editor = page.locator('stats-editor');
    await editor.locator('summary').click();
    const picker = page.getByRole('dialog', { name: 'Enemy library' });
    const load = editor.getByRole('button', { name: 'Load from enemy library' });
    async function importStats() {
      await load.click();
      await picker.getByLabel('Enemies', { exact: true }).selectOption({ label: 'Goblin Minion' });
      await picker.getByRole('button', { name: 'Select', exact: true }).click();
    }
    await load.click();
    await expect(picker.getByLabel('Search enemies')).toBeFocused();
    await page.keyboard.press('Escape');
    await expect(picker).toBeHidden();
    await page.route(
      '**/drafts/enemies/goblins--goblin-minion',
      (route) => route.fulfill({ status: 422, json: { detail: 'Enemy unavailable.' } }),
      { times: 1 },
    );
    await importStats();
    await expect(page.getByText('Stats unchanged. Enemy unavailable.')).toBeVisible();
    expect(await (await request.get(url)).json()).toEqual(original);
    const saved = page.waitForResponse(
      (r) => r.url().endsWith(url) && r.request().method() === 'PUT' && r.ok(),
    );
    await importStats();
    const updated = await (await saved).json();
    expect(updated.fields.stats.ac).toBe('12');
    expect(updated.fields).toEqual({ ...original.fields, stats: updated.fields.stats });
    await expect(page.getByText('Stats unchanged. Enemy unavailable.')).toHaveCount(0);
  } finally {
    await rm(root, { recursive: true, force: true });
  }
});
