import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router } from '@angular/router';
import { LibraryState } from '../campaigns/library-state';
import { PreparedArtwork } from './artwork-sources';
import { SessionState } from './session-state';
import { Workspace } from './workspace';
import { DisplayItem, displaySession } from './live-content';
import { CurrentSession, SessionData } from '../../api/generated';

describe('Prepare presentation', () => {
  const scene = {
    id: 'scene',
    capturedSource: { classification: { metadata: { type: 'scene' } } },
  } as DisplayItem;
  const npc = {
    id: 'npc',
    capturedSource: { classification: { metadata: { type: 'npc' } } },
  } as DisplayItem;
  const plain = { id: 'plain' } as DisplayItem;
  let component: Workspace;
  let selected: ReturnType<typeof signal<string | null>>;
  let display: ReturnType<typeof signal<SessionData>>;
  beforeEach(() => {
    selected = signal<string | null>('scene');
    display = signal({ id: 's', campaign: 'c', items: [scene, npc, plain] } as SessionData);
    TestBed.configureTestingModule({
      providers: [
        {
          provide: SessionState,
          useValue: {
            display,
            current: display,
            selectedItem: selected,
            selectItem: (id: string) => selected.set(id),
            mutating: () => false,
            transferBusy: () => false,
            checkingRemoval: () => false,
          },
        },
        { provide: LibraryState, useValue: { initialize: () => new Promise(() => {}) } },
        { provide: PreparedArtwork, useValue: {} },
        { provide: Router, useValue: {} },
        { provide: ActivatedRoute, useValue: {} },
      ],
    }).overrideComponent(Workspace, { set: { template: '', imports: [] } });
    component = TestBed.createComponent(Workspace).componentInstance;
  });
  it('falls back when live content invalidates planning and does not restore it on a later update', () => {
    component.prepareMode.set('planning');
    expect(component.presentation()).toBe('planning');
    display.set({
      ...display(),
      items: [{ ...scene, capturedSource: npc.capturedSource }, npc, plain],
    });
    expect(component.presentation()).toBe('document');
    TestBed.tick();
    display.set({ ...display(), items: [scene, npc, plain] });
    expect(component.presentation()).toBe('document');
  });
  it('keeps the chooser open when a guarded session switch is cancelled', async () => {
    component.sessionsOpen.set(true);
    vi.spyOn(component, 'navigate').mockResolvedValue(false);
    await component.openSession('other');
    expect(component.sessionsOpen()).toBe(true);
  });
  it('uses Document for an untyped card or removed selection', () => {
    selected.set('plain');
    component.prepareMode.set('card');
    expect(component.presentation()).toBe('document');
    selected.set('missing');
    expect(component.presentation()).toBe('document');
  });
  it('inspects in Document and returns to Scene planning without changing notes scope', () => {
    component.notesScope.set('session');
    component.prepareMode.set('planning');
    component.inspectSceneCard('npc');
    expect(selected()).toBe('npc');
    expect(component.presentation()).toBe('document');
    component.backToScene();
    expect(selected()).toBe('scene');
    expect(component.presentation()).toBe('planning');
    expect(component.notesScope()).toBe('session');
  });
  it('opens captured links in Document even when starting in planning', () => {
    component.prepareMode.set('planning');
    component.followCaptured('@npc');
    expect(selected()).toBe('npc');
    expect(component.presentation()).toBe('document');
  });
});

describe('Saved session copy explanation', () => {
  const item = { id: 'i', provenance: { path: 'old.md', section: null } } as DisplayItem;
  const session = { items: [item] } as SessionData;
  const project = (state: string, candidate?: object, incomplete = false) =>
    displaySession(
      {
        ...session,
        items: [
          {
            ...item,
            capturedSource: {
              classification: { issues: incomplete ? [{ code: 'session.incomplete' }] : [] },
            },
          },
        ],
      } as SessionData,
      { members: [{ id: 'i', state, candidate }], cards: {} } as CurrentSession,
    ).items[0] as DisplayItem;
  it.each([undefined, { title: 'Possible match' }])(
    'explains retained content with candidate %j',
    (candidate) => {
      expect(project('RETAINED', candidate).contentWarning).toBe(
        "This session uses a saved copy. Library edits won't update it.",
      );
      expect(project('RETAINED', candidate).candidate).toEqual(candidate);
    },
  );
  it('keeps unresolved and incomplete warnings distinct', () => {
    expect(project('UNRESOLVED').contentWarning).toContain('Library card unavailable');
    expect(project('RETAINED', undefined, true).contentWarning).toContain('Incomplete saved card');
  });
});
