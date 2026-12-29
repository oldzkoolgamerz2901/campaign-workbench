import { historicalSourceItem, importHistoricalSession } from './preparation-fixtures';
import { test, expect } from '@playwright/test';
import { mkdtemp, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

test('C5 refreshes mixed Prepare and active Play while preserving portable evidence', async ({
  page,
  request,
}, info) => {
  const root = await mkdtemp(join(tmpdir(), 'authored-preparation-'));
  const other = await mkdtemp(join(tmpdir(), 'authored-destination-'));
  try {
    await writeFile(join(root, 'scene.md'), '# Scene\nA source scene.');
    const campaign = await (
      await request.post('/api/campaigns', {
        data: { name: 'Authored preparation', directory: root },
      })
    ).json();
    const destination = await (
      await request.post('/api/campaigns', {
        data: { name: 'Authored destination', directory: other },
      })
    ).json();
    const capture = (
      await (await request.post(`/api/campaigns/${campaign.id}/sources/refresh`)).json()
    ).capture;
    const sourceCapture = capture;
    const created = await (
      await request.post(`/api/campaigns/${campaign.id}/drafts`, {
        data: { type: 'npc', template: false },
      })
    ).json();
    const fields = {
      ...created.fields,
      title: 'Captain Mira',
      summary: 'A watchful captain.',
      tags: ['harbour'],
      path: 'mira.md',
      body:
        '# Captain Mira\n\n## Quick reference\nProtect the crew.\n\n[Scene](scene.md#scene)\n\n' +
        'A long readable scene. '.repeat(180),
    };
    const draft = await (
      await request.put(`/api/campaigns/${campaign.id}/drafts/${created.id}`, {
        data: { revision: created.revision, fields },
      })
    ).json();
    let session = await (
      await request.post(`/api/campaigns/${campaign.id}/sessions`, {
        data: { title: 'Mixed voyage', objective: '' },
      })
    ).json();
    const sourceItems = [];
    for (let i = 0; i < 2; i++)
      sourceItems.push(
        await historicalSourceItem(request, campaign.id, {
          capture: sourceCapture,
          path: 'scene.md',
          section: null,
        }),
      );
    session = await importHistoricalSession(request, campaign.id, session, sourceItems);
    await page.goto(`/?campaign=${campaign.id}&session=${session.id}&view=prepare`);
    await page.getByRole('button', { name: 'Add material', exact: true }).click();
    const chooser = page.getByRole('region', { name: 'Session Library', exact: true });
    await chooser.getByRole('button', { name: 'Captain Mira · npc', exact: true }).click();
    await expect(chooser.getByLabel('Playing card preview')).toContainText('Captain Mira');
    await expect(chooser.getByLabel('Playing card preview')).toContainText('A watchful captain.');
    await chooser
      .getByRole('button', { name: 'Add selected card to session', exact: true })
      .click();
    await expect(page.getByLabel('Session outline')).toContainText('Captain Mira');
    await chooser.getByRole('button', { name: 'View prepared card', exact: true }).click();
    await expect(page.locator('.source-page')).toContainText('Protect the crew.');
    const saving = page.waitForResponse(
      (response) =>
        response.request().method() === 'PUT' &&
        response.url().endsWith(`/sessions/${session.id}`) &&
        response.request().postDataJSON().items[1]?.notes === 'Session-specific secret.',
    );
    await page.getByRole('button', { name: 'Move up: Captain Mira', exact: true }).click();
    await page.getByLabel('Item Markdown notes').fill('Session-specific secret.');
    expect((await saving).ok()).toBe(true);
    await expect(page.getByLabel('Session save status')).toHaveText('Saved');
    const saved = await (
      await request.get(`/api/campaigns/${campaign.id}/sessions/${session.id}`)
    ).json();
    expect(saved.items.map((i: { title: string }) => i.title)).toEqual([
      'scene.md',
      'Captain Mira',
      'scene.md',
    ]);
    expect(saved.items[1].capturedSource.classification.metadata.status).toBe('draft');
    const independent = await (
      await request.post(`/api/campaigns/${campaign.id}/sessions/export`, {
        data: { sessions: [session.id] },
      })
    ).json();
    const copy = (
      await (
        await request.post(`/api/campaigns/${campaign.id}/sessions/import`, {
          data: independent,
        })
      ).json()
    ).sessions[0];
    const change = async (revision: number, title: string, body: string) => {
      const result = await request.put(`/api/campaigns/${campaign.id}/drafts/${draft.id}`, {
        data: {
          revision,
          fields: {
            ...fields,
            title,
            summary: 'Changed summary',
            quote: 'New tide',
            stats: { ac: '19' },
            body,
          },
        },
      });
      expect(result.ok(), await result.text()).toBe(true);
      return result.json();
    };
    const changed = await change(draft.revision, 'Changed captain', '# Changed');
    const copyData = await (
      await request.get(`/api/campaigns/${campaign.id}/sessions/${copy.id}`)
    ).json();
    const review = await page.context().newPage();
    await review.goto(
      `/?campaign=${campaign.id}&session=${copy.id}&view=prepare&item=${copyData.items[1].id}`,
    );
    await expect(review.locator('.source-page')).toContainText('Protect the crew.');
    await review.getByText('Review Library link').click();
    const link = review.getByRole('button', { name: 'Link to Library card' });
    review.once('dialog', (dialog) => dialog.dismiss());
    await link.click();
    await expect(link).toBeVisible();
    review.once('dialog', (dialog) => dialog.accept());
    await link.click();
    await expect(review.getByLabel('Session outline')).toContainText('Changed captain');
    await expect(review.getByLabel('Item Markdown notes')).toHaveValue('Session-specific secret.');
    await review.close();
    await page.bringToFront();
    await expect(page.getByLabel('Session outline')).toContainText('Changed captain', {
      timeout: 12000,
    });
    await page.locator('.source-page').getByRole('button', { name: 'Card', exact: true }).click();
    await expect(page.locator('.source-page playing-card')).toContainText('Changed summary');
    await expect(page.getByLabel('Item Markdown notes')).toHaveValue('Session-specific secret.');
    await page.getByRole('button', { name: 'Play', exact: true }).click();
    await expect(page.locator('play-tabletop')).toBeVisible();
    const workspace = async () =>
      (await request.get(`/api/campaigns/${campaign.id}/sessions/${session.id}/workspace`)).json();
    const before = await workspace();
    const card = page.locator('play-tabletop playing-card').filter({ hasText: 'New tide' }).first();
    await expect(card).toBeVisible();
    await card.getByRole('button', { name: 'Flip to back' }).click();
    await expect(
      page.locator('play-tabletop svg text[data-field="stats.key"]').first(),
    ).toContainText('AC: 19');
    await change(changed.revision, '', 'Latest unfinished body. [Scene](scene.md#scene)');
    await expect(page.locator('.source-page')).toContainText('Latest unfinished body.', {
      timeout: 12000,
    });
    await expect(page.locator('.source-page')).toContainText('Incomplete card');
    await expect(page.locator('play-tabletop')).toContainText('Incomplete card');
    expect(await workspace()).toEqual(before);
    const refreshed = await (
      await request.get(`/api/campaigns/${campaign.id}/sessions/${session.id}`)
    ).json();
    expect(refreshed.revision).toBe(saved.revision);
    expect(refreshed.items[1].id).toBe(saved.items[1].id);
    expect(refreshed.items[1].markdown).toContain('Latest unfinished body.');
    await page.screenshot({ path: info.outputPath('authored-session-card.png') });
    await page.getByRole('button', {name: 'Show Notes / Document panel'}).click();
    await page
      .getByRole('navigation', { name: 'Play supporting panel' })
      .getByRole('button', { name: 'Document', exact: true })
      .click();
    await page.locator('.source-page').getByRole('link', { name: 'Scene', exact: true }).click();
    await expect(page.locator('.source-page')).toContainText('outside captured material');
    await page
      .locator('play-tabletop')
      .getByRole('article', { name: 'Read: scene.md', exact: true })
      .first()
      .click();
    await expect(page.locator('.source-page')).toContainText('A source scene.');
    const archive = await (
      await request.post(`/api/campaigns/${campaign.id}/sessions/export`, {
        data: { sessions: [session.id] },
      })
    ).json();
    expect(archive.version).toBe(15);
    expect(archive.sessions[0].items[1].stats.ac).toBe('19');
    expect(archive.sessions[0].items[1].capturedSource.classification.metadata.quote).toBe(
      'New tide',
    );
    const imported = await (
      await request.post(`/api/campaigns/${destination.id}/sessions/import`, { data: archive })
    ).json();
    await page.goto(
      `/?campaign=${destination.id}&session=${imported.sessions[0].id}&view=prepare&mode=read`,
    );
    await page
      .locator('play-tabletop')
      .getByRole('article', { name: 'Read: Untitled card', exact: true })
      .click();
    await expect(page.locator('.source-page')).toContainText('Latest unfinished body.');
    await expect(page.locator('.source-page')).toContainText('Incomplete saved card');
    await page
      .getByRole('navigation', { name: 'Play supporting panel', exact: true })
      .getByRole('button', { name: 'Notes', exact: true })
      .click();
    await page
      .locator('play-notes')
      .getByRole('navigation', { name: 'Notes views' })
      .getByRole('button', { name: 'Preparation', exact: true })
      .click();
    await expect(
      page.getByRole('region', { name: 'Preparation references', exact: true }),
    ).toContainText('Session-specific secret.');
  } finally {
    await rm(root, { recursive: true, force: true });
    await rm(other, { recursive: true, force: true });
  }
});
