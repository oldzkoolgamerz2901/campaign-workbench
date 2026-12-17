import { CdkScrollable } from '@angular/cdk/scrolling';
import { CdkDropList } from '@angular/cdk/drag-drop';
import {
  Component,
  ElementRef,
  computed,
  effect,
  input,
  linkedSignal,
  output,
  signal,
  viewChild,
  OnDestroy,
  untracked,
} from '@angular/core';
import {
  SharingGestures,
  SharingDragSource,
  SharingDropTarget,
  SharingDrag,
  SharingDrop,
} from './sharing-gestures';
import { inject } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActionMenu } from '../shared/action-menu/action-menu';
import { PlayingCard } from '../shared/playing-card/playing-card';
import { ArtworkSource } from '../shared/artwork/artwork-image';
import type { SharedCardData } from '../../api/generated/model/sharedCardData';
import type { SharedPile, OrganizeCollection } from '../../api/generated';

export function playerVisibility(card: SharedCardData) {
  if (!card.backRevealed) return 'Front only';
  return card.statsRevealed ? 'Front, back and stats' : 'Front and back';
}

@Component({
  selector: 'shared-card-tray',
  imports: [
    CdkScrollable,
    CdkDropList,
    PlayingCard,
    ActionMenu,
    NgTemplateOutlet,
    FormsModule,
    SharingDragSource,
    SharingDropTarget,
  ],
  template: `
    <div #tray tabindex="-1" aria-label="Shared cards">
      <details #filtersPanel class="collection-filters">
        <summary>Collection filters @if (filtersActive()) { · Active }</summary>
        <div class="filter-controls">
          <label>Find shared card
            <input type="search" [ngModel]="titleFilter()" (ngModelChange)="titleFilter.set($event)" />
          </label>
          <label>Shared card type
            <select [ngModel]="typeFilter()" (ngModelChange)="typeFilter.set($event)">
              <option value="">All types</option>
              @if (typeFilter() && !types().includes(typeFilter())) {
                <option [value]="typeFilter()" disabled>{{ typeFilter() }} (no cards)</option>
              }
              @for (type of types(); track type) { <option [value]="type">{{ type }}</option> }
            </select>
          </label>
          <label>Sharing mode
            <select [ngModel]="modeFilter()" (ngModelChange)="modeFilter.set($event)">
              <option value="">All modes</option>
              <option value="HANDOUT">Handout</option>
              <option value="INVENTORY">Inventory</option>
            </select>
          </label>
          <label>Back disclosure
            <select [ngModel]="backFilter()" (ngModelChange)="backFilter.set($event)">
              <option value="">Any back</option>
              <option value="hidden">Hidden</option>
              <option value="revealed">Revealed</option>
            </select>
          </label>
          <button type="button" [disabled]="!filtersActive()" (click)="clearFilters()">Clear filters</button>
        </div>
      </details>
      @if (filtersActive() && !matchingCards().length) {
        <p>No shared cards match. <button type="button" (click)="clearFilters()">Reset filters</button></p>
      }

      <div class="heading">
        <h3>Piles</h3>
        @if (organizer()) {
          <button type="button" [disabled]="disabled()" (click)="edit('CREATE')">New pile</button>
        }
      </div>
      <div class="piles">
        @for (pile of piles(); track pile.id; let i = $index) {
          <section
            class="pile"
            [attr.aria-label]="pile.name"
          >
            <header class="pile-heading">
              <div class="pile-name">
                <h4 [title]="pile.name">
                  {{ pile.name }}{{ arrivals()[pile.id] ? ' · New' : '' }}
                </h4>
                @if (organizer()) {
                  <button
                    type="button"
                    aria-label="Rename pile"
                    [disabled]="disabled()"
                    (click)="edit('RENAME', pile)"
                  >
                    ✎
                  </button>
                }
              </div>
              <span
                >
                @if (filtersActive()) { {{ visibleMembers(pile.id).length }} of }
                {{ members(pile.id).length }} {{ members(pile.id).length === 1 ? 'card' : 'cards' }}
              </span
              >
              @if (!playerView()) {
                <button class="show-pile" type="button" (click)="show(pile.id)">Show all</button>
              }
              @if (organizer()) {
                <details class="pile-menu" workbenchActionMenu #menu="workbenchActionMenu">
                  <summary [attr.aria-label]="'Actions for pile ' + pile.name">⋯</summary>
                  <div class="pile-options">
                    <button
                      type="button"
                      [disabled]="disabled() || i === 0"
                      (click)="menu.select(); order(pile, i - 1)"
                    >
                      Move pile earlier
                    </button>
                    <button
                      type="button"
                      [disabled]="disabled() || i === piles().length - 1"
                      (click)="menu.select(); order(pile, i + 1)"
                    >
                      Move pile later
                    </button>
                    <button type="button" [disabled]="disabled()" (click)="menu.select(); removePile(pile)">
                      Delete pile
                    </button>
                  </div>
                </details>
              }
            </header>
            <div class="pile-display">
              <button
                class="cover-arrow"
                type="button"
                [attr.aria-label]="'Previous cover in ' + pile.name"
                [disabled]="visibleMembers(pile.id).length < 2 || (organizer() && disabled())"
                (click)="cycle(pile, -1)"
              >
                ‹
              </button>
              @if (cover(pile); as card) {
                <div class="pile-cover" [class.stacked]="visibleMembers(pile.id).length > 1">
                  <ng-container
                    *ngTemplateOutlet="surface; context: { $implicit: card, pile: pile.id }"
                  />
                </div>
              } @else {
                <div class="pile-cover">
                  <small class="card-mode" aria-hidden="true">&nbsp;</small>
                  <button
                    class="empty-pile"
                    type="button"
                    [attr.aria-label]="(filtersActive() && members(pile.id).length ? 'Open filtered pile ' : 'Open empty pile ') + pile.name"
                    (click)="show(pile.id)"
                  ></button>
                </div>
              }
              <button
                class="cover-arrow"
                type="button"
                [attr.aria-label]="'Next cover in ' + pile.name"
                [disabled]="visibleMembers(pile.id).length < 2 || (organizer() && disabled())"
                (click)="cycle(pile, 1)"
              >
                ›
              </button>
            </div>
          </section>
        } @empty {
          <p>No named piles.</p>
        }
      </div>
      <h3>Unsorted</h3>
      <div
        class="tray"
        cdkScrollable
      >
        @for (card of visibleMembers(null); track card.id) {
          <div
            class="entry"
            [sharingTarget]="{
              collection: collection(),
              pile: card.pile || null,
              before: card.id,
            }"
            [accepts]="acceptOrder(card)"
            (dropped)="drop($event)"
          >
            <ng-container *ngTemplateOutlet="surface; context: { $implicit: card }" />
          </div>
        } @empty {
          <p>{{ filtersActive() && members(null).length ? 'No matching cards in Unsorted.' : 'No shared cards in Unsorted.' }}</p>
        }
      </div>
    </div>
    <dialog #all cdkScrollable aria-label="Show all cards" (close)="allClosed()">
      <div class="heading">
        <h3>{{ shownPile()?.name }}</h3>
        <button type="button" (click)="all.close()">Close pile</button>
      </div>
      @if (shownPile()) {
        <div class="grid">
          @for (card of visibleMembers(shown()); track card.id) {
            <div
              class="entry"
              [sharingTarget]="{
                collection: collection(),
                pile: card.pile || null,
                before: card.id,
              }"
              [accepts]="acceptOrder(card)"
              (dropped)="drop($event)"
            >
              <ng-container *ngTemplateOutlet="surface; context: { $implicit: card }" />
            </div>
          } @empty {
            <div class="empty-pile" [attr.aria-label]="filtersActive() && members(shown()).length ? 'No matching cards in this pile' : 'Empty pile'"></div>
          }
        </div>
      }
    </dialog>
    <dialog #expanded aria-label="Expanded card" (close)="closed()" (click)="outside($event)">
      @if (current(); as card) {
        @if (commandError()) { <p role="status">{{ commandError() }}</p> }
        @if (!playerView() && card.visible.stats) {
          <small class="card-mode">Players see {{ playerVisibility(card) }}</small>
        }
        <playing-card
          [title]="card.visible.title"
          [type]="card.visible.type"
          [summary]="card.visible.summary"
          [quote]="card.visible.quote ?? ''"
          [tags]="card.visible.tags"
          [backText]="card.visible.backText" [stats]="card.visible.stats ?? null"
          [backRevealed]="!playerView() || card.backRevealed"
          [context]="card.id"
          [artwork]="artwork()(card)"
          [detailsImage]="detailsImage()(card)"
          [documentAvailable]="false"
          [selectable]="true"
          [selectionLabel]="card.visible.title"
          (select)="close()"
        >
          <div cardActions><ng-container *ngTemplateOutlet="cardMenu; context: { $implicit: card }" /></div>
          <div cardFooterActions><ng-container *ngTemplateOutlet="claim; context: { $implicit: card }" /></div>
          @if (revealAction(card); as action) {
            <button cardFooterActions class="reveal-back" type="button" [disabled]="disabled()"
              (click)="invoke(card, action)">{{ action }}</button>
          }
          @if (!playerView() && actions()(card).includes('Review copy update')) {
            <button cardFooterActions class="reveal-back" type="button" [disabled]="disabled()"
              (click)="invoke(card, 'Review copy update')">Review copy update</button>
          }
        </playing-card>
      }
    </dialog>
    <dialog #editor [class.move-editor]="editing() === 'MOVE'" [attr.aria-label]="editing() === 'MOVE' ? 'Move card' : 'Organize collection'" (close)="editorClosed()">
      <h3>
        {{
          editing() === 'CREATE'
            ? 'New pile'
            : editing() === 'RENAME'
              ? 'Rename pile'
              : editing() === 'DELETE'
                ? 'Delete pile'
                : 'Move card'
        }}
      </h3>
      @if (editing() === 'CREATE' || editing() === 'RENAME') {
        <label>Pile name <input aria-label="Pile name" maxlength="200" [(ngModel)]="name" /></label>
      }
      @if (editing() === 'DELETE') {
        <p>Delete {{ editPile()?.name }}? Its cards return to Unsorted.</p>
      }
      @if (editing() === 'MOVE' && editCard(); as card) {
        <p class="move-card-title">{{ card.visible.title }}</p>
        <fieldset class="move-destinations">
          <legend>Destination</legend>
          @for (option of moveDestinations(card); track option.id) {
            <label>
              <input type="radio" name="move-destination" [value]="option.id" [(ngModel)]="destination" />
              <span>{{ option.name }}</span>
            </label>
          }
        </fieldset>
      }
      <div class="editor-buttons">
        <button type="button" (click)="editor.close()">Cancel</button>
        <button
          type="button"
          class="editor-save"
          [disabled]="disabled() ||
            ((editing() === 'CREATE' || editing() === 'RENAME') && !name.trim()) ||
            (editing() === 'MOVE' && destination === null)"
          (click)="save()"
        >
          {{ editing() === 'DELETE' ? 'Confirm pile deletion' : editing() === 'MOVE' ? 'Move' : 'Save organization' }}
        </button>
      </div>
    </dialog>
    <ng-template #cardMenu let-card>
      @if (canMoveCard(card) || menuActions(card).length) {
        <details class="pile-menu shared-card-menu" workbenchActionMenu #menu="workbenchActionMenu">
          <summary aria-label="Card actions">⋯</summary>
          <div class="pile-options">
            @if (canMoveCard(card)) {
              <button type="button" [disabled]="disabled()" (click)="menu.select(); moveCard(card)">Move to…</button>
            }
            @for (action of menuActions(card); track action) {
              <button type="button" [disabled]="disabled()" (click)="menu.select(); invoke(card, action)">
                {{ action === 'Return to Group' ? action : action + '…' }}
              </button>
            }
          </div>
        </details>
      }
    </ng-template>
    <ng-template #claim let-card>
      @if (claimable() && actions()(card).includes('Claim')) {
        <button class="claim-card" type="button" [disabled]="disabled()" (click)="invoke(card, 'Claim')">Claim to My Cards</button>
      }
    </ng-template>
    <ng-template #surface let-card let-pile="pile">
      <small class="card-mode">
        {{ card.mode === 'HANDOUT' ? 'Handout' : 'Inventory' }}
        @if (!playerView() && card.visible.stats) { · {{ playerVisibility(card) }} }
      </small>
      <div cdkDropList cdkDropListAutoScrollDisabled [cdkDropListSortingDisabled]="true">
        <div
          [sharingDrag]="dragSource(card)"
          [dragDisabled]="disabled() || !!pile || !canMove()"
          [attr.data-shared-card]="card.id"
        >
          <playing-card
            [title]="card.visible.title"
            [type]="card.visible.type"
            [summary]="card.visible.summary"
            [quote]="card.visible.quote ?? ''"
            [tags]="card.visible.tags"
            [backText]="card.visible.backText" [stats]="card.visible.stats ?? null"
            [backRevealed]="!playerView() || card.backRevealed"
            [context]="card.id"
            [artwork]="artwork()(card)"
          [detailsImage]="detailsImage()(card)"
            [documentAvailable]="false"
            [selectable]="true"
            [selectionLabel]="pile ? 'Show all cards in pile' : 'Expand ' + card.visible.title"
            (select)="pile ? show(pile) : open(card.id)"
          >
            <div cardActions>
              @if (!pile || visibleMembers(pile).length === 1) {
                <ng-container *ngTemplateOutlet="cardMenu; context: { $implicit: card }" />
              }
            </div>
            <div cardFooterActions>
              @if (!pile || visibleMembers(pile).length === 1) {
                <ng-container *ngTemplateOutlet="claim; context: { $implicit: card }" />
              }
            </div>
            @if (revealAction(card); as action) {
              <button cardFooterActions class="reveal-back" type="button" [disabled]="disabled()"
                (click)="invoke(card, action)">{{ action }}</button>
            }
            @if (shownPile() && !playerView() && actions()(card).includes('Review copy update')) {
              <button cardFooterActions class="reveal-back" type="button" [disabled]="disabled()"
                (click)="invoke(card, 'Review copy update')">Review copy update</button>
            }
          </playing-card>
        </div>
      </div>
    </ng-template>
  `,
  styles: `
    .collection-filters { margin-block: 0.4rem; }
    .collection-filters summary { cursor: pointer; min-height: 36px; width: fit-content; }
    .filter-controls { display: flex; flex-wrap: wrap; align-items: end; gap: 0.5rem; }
    .filter-controls label { display: grid; gap: 0.2rem; }
    .filter-controls input, .filter-controls select { max-width: 100%; }
    .heading,
    .arrows {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 0.5rem;
    }
    h3,
    h4 {
      overflow-wrap: anywhere;
    }
    h4 {
      margin: 0.5rem 0;
    }
    .tray {
      display: flex;
      gap: 1rem;
      overflow: auto;
      padding: 1rem 0;
      align-items: start;
    }
    .piles,
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(243px, 100%), 243px));
      gap: 1.4rem;
      align-items: start;
    }
    .pile-heading {
      display: flex;
      flex-wrap: nowrap;
      align-items: center;
      gap: 0.25rem;
    }
    .pile-name {
      flex: 1;
      min-width: 0;
      display: flex;
      align-items: center;
      gap: 0.25rem;
    }
    .pile-heading h4 {
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .pile-heading > span {
      white-space: nowrap;
      font-size: 0.72rem;
    }
    .pile-heading button {
      margin: 0;
      padding: 0.25rem;
      white-space: nowrap;
      flex-shrink: 0;
    }
    .pile-heading .show-pile {
      font-size: 0.72rem;
    }
    .empty-pile {
      width: 100%;
      aspect-ratio: 243 / 420;
      border: 1px dashed var(--line);
      border-radius: 12px;
      margin: 0;
    }
    .pile-display {
      display: grid;
      grid-template-columns: 32px minmax(0, 1fr) 32px;
      align-items: center;
      gap: 0.25rem;
    }
    .pile-cover {
      --playing-card-controls-space: 48px;
      min-width: 0;
      position: relative;
      isolation: isolate;
      margin: 0 6px 8px 0;
    }
    .cover-arrow {
      padding: 0.2rem;
    }
    .pile-menu {
      position: relative;
      z-index: 4;
    }
    .pile-menu summary {
      cursor: pointer;
      list-style: none;
      display: grid;
      place-items: center;
      min-width: 44px;
    }
    .shared-card-menu summary {
      border: 1px solid var(--line);
      border-radius: 6px;
      background: var(--panel);
      font-size: 1rem;
    }
    .shared-card-menu .pile-options {
      inset-inline: 0 auto;
    }
    .claim-card {
      margin: 0;
      background: #304b39;
      color: #f5efde;
    }
    .move-editor {
      width: min(390px, calc(100vw - 1rem));
      padding: clamp(0.75rem, 3vw, 1.25rem);
    }
    .move-card-title {
      margin: 0.3rem 0 1rem;
      color: var(--muted);
      overflow-wrap: anywhere;
    }
    .move-destinations {
      display: grid;
      gap: 0.35rem;
      min-width: 0;
      padding: 0;
      margin: 0;
      border: 0;
    }
    .move-destinations legend {
      margin-bottom: 0.4rem;
      font-size: 0.875rem;
      font-weight: 600;
    }
    .move-destinations label {
      display: flex;
      align-items: center;
      gap: 0.65rem;
      min-height: 44px;
      padding: 0.25rem 0.65rem;
      margin: 0;
      border: 1px solid var(--line);
      border-radius: 8px;
      cursor: pointer;
      overflow-wrap: anywhere;
    }
    .move-destinations label:has(:checked) {
      background: color-mix(in srgb, #4b6042 35%, var(--panel));
      border-color: #aa9567;
    }
    .move-destinations input {
      min-height: unset;
      flex: none;
      accent-color: #627d56;
    }
    .editor-buttons {
      display: flex;
      justify-content: flex-end;
      gap: 0.5rem;
    }
    .move-editor .editor-buttons {
      margin-top: 0.75rem;
    }
    .move-editor .editor-save {
      background: #304b39;
      color: #f5efde;
      min-width: 5rem;
    }
    .pile-options {
      position: absolute;
      right: 0;
      z-index: 3;
      width: 180px;
      padding: 0.5rem;
      background: var(--panel);
      border: 1px solid var(--line);
      border-radius: 8px;
    }
    .pile-options button {
      width: 100%;
    }
    .pile {
      min-width: 0;
      padding: 0.5rem;
      border: 1px solid var(--line);
      border-radius: 12px;
    }
    .piles {
      grid-template-columns: repeat(auto-fit, minmax(min(330px, 100%), 330px));
    }
    .entry {
      flex: 0 0 243px;
      width: 243px;
      max-width: 100%;
    }
    .pile-cover.stacked::before,
    .pile-cover.stacked::after {
      content: '';
      position: absolute;
      inset: calc(1.35rem + var(--playing-card-controls-space)) 0 auto;
      box-sizing: border-box;
      aspect-ratio: 243 / 420;
      z-index: -1;
      border: 1px solid #aa9567;
      border-radius: 1rem;
      background: #304b39;
      pointer-events: none;
    }
    .pile-cover.stacked::before {
      transform: translate(3px, 4px) rotate(1deg);
    }
    .pile-cover.stacked::after {
      transform: translate(5px, 7px) rotate(2deg);
    }
    .card-mode {
      margin: 0 0 0.35rem;
      line-height: 1rem;
      font-size: 0.72rem;
      text-align: left;
      letter-spacing: 0.03em;
    }
    small {
      display: block;
      margin-top: 0.4rem;
      color: var(--muted);
    }
    dialog {
      box-sizing: border-box;
      width: min(440px, calc(100vw - 2rem));
      max-height: 90dvh;
      overflow: auto;
      padding: 1rem;
      background: var(--panel);
      color: var(--ink);
      border: 1px solid var(--line);
      border-radius: 12px;
    }
    dialog[aria-label='Show all cards'] {
      width: min(1100px, calc(100vw - 2rem));
    }
    dialog::backdrop {
      background: #000b;
    }
    button,
    summary,
    select,
    input {
      min-height: 44px;
    }
    button {
      background: transparent;
      color: var(--ink);
      border: 1px solid var(--line);
      border-radius: 6px;
      padding: 0.3rem 0.6rem;
      margin-top: 0.4rem;
    }
    .reveal-back {
      color: #28352b;
      background: #f2efdc;
      font-size: 12px;
      min-height: 32px;
      padding: 0.3rem 0.5rem;
      margin: 0;
    }
    label {
      display: block;
      margin: 0.8rem 0;
    }
    input,
  linkedSignal,
    select {
      max-width: 100%;
      box-sizing: border-box;
    }
    @media (max-width: 450px) {
      .entry {
        flex-basis: 220px;
        width: 220px;
      }
    }
  `,
})
export class SharedCardTray implements OnDestroy {
  readonly gestures = inject(SharingGestures);
  readonly collection = input('group');
  readonly claimable = input(false);
  dragSource(card: SharedCardData): SharingDrag {
    return {
      id: card.id,
      collection: this.collection(),
      pile: card.pile || null,
    };
  }
  acceptOrder(card: SharedCardData) {
    return (source: SharingDrag) =>
      !this.disabled() && this.canMove() && source.id !== card.id &&
      source.collection === this.collection() && source.pile === (card.pile || null);
  }
  readonly playerVisibility = playerVisibility;
  revealAction(card: SharedCardData) {
    if (this.playerView()) return;
    return this.actions()(card).find(action => action === 'Reveal back' || action === 'Reveal stats');
  }
  menuActions(card: SharedCardData) {
    return this.actions()(card).filter(action => ['Transfer', 'Remove', 'Withdraw', 'Return to Group'].includes(action));
  }
  drop(event: SharingDrop) {
    const { source, target, after } = event;
    if (this.disabled() || !this.canMove() || source.collection !== this.collection() ||
        target.collection !== source.collection || source.pile !== target.pile) return;
    const ids = this.members(source.pile).map(card => card.id);
    const from = ids.indexOf(source.id);
    if (from < 0 || !target.before || !ids.includes(target.before)) return;
    ids.splice(from, 1);
    const index = ids.indexOf(target.before) + (after ? 1 : 0);
    if (from === index) return;
    this.emit({
      kind: 'MOVE',
      card: source.id,
      source: source.pile || undefined,
      pile: source.pile || undefined,
      before: ids[index],
    });
  }

  readonly cards = input.required<SharedCardData[]>();
  readonly piles = input<SharedPile[]>([]);
  readonly organizer = input(false);
  readonly playerView = input(false);
  readonly movable = input(false);
  readonly canMove = computed(() => this.organizer() || this.movable());
  readonly detailsImage = input<(card: SharedCardData) => ArtworkSource | null>(() => null);
  readonly artwork = input.required<(card: SharedCardData) => ArtworkSource | null>();
  readonly identity = input('');
  private readonly filtersPanel = viewChild<ElementRef<HTMLDetailsElement>>('filtersPanel');
  readonly titleFilter = linkedSignal({ source: this.identity, computation: () => '' });
  readonly typeFilter = linkedSignal({ source: this.identity, computation: () => '' });
  readonly modeFilter = linkedSignal({ source: this.identity, computation: () => '' });
  readonly backFilter = linkedSignal({ source: this.identity, computation: () => '' });
  readonly types = computed(() => [...new Set(this.cards().map((card) => card.visible.type))].sort());
  readonly filtersActive = computed(() =>
    !!(this.titleFilter() || this.typeFilter() || this.modeFilter() || this.backFilter()),
  );
  readonly matchingCards = computed(() => {
    const title = this.titleFilter().toLowerCase();
    const type = this.typeFilter();
    const mode = this.modeFilter();
    const back = this.backFilter();
    return this.cards().filter((card) =>
      card.visible.title.toLowerCase().includes(title) &&
      (!type || card.visible.type === type) &&
      (!mode || card.mode === mode) &&
      (!back || card.backRevealed === (back === 'revealed')),
    );
  });
  private readonly filteredCovers = linkedSignal({
    source: () => [this.identity(), this.titleFilter(), this.typeFilter(), this.modeFilter(), this.backFilter()],
    computation: (): Record<string, string> => ({}),
  });

  readonly actions = input<(card: SharedCardData) => string[]>(() => []);
  readonly disabled = input(false);
  readonly commandError = input('');
  readonly command = output<{ card: SharedCardData; action: string }>();
  readonly organize = output<OrganizeCollection>();
  private readonly selected = signal('');
  private readonly movingFromExpanded = signal<SharedCardData | null>(null);
  private readonly commandCard = signal('');
  readonly current = computed(() => this.cards().find((card) => card.id === this.selected()));
  readonly shown = signal<string | null>(null);
  readonly shownPile = computed(() => this.piles().find((p) => p.id === this.shown()));
  readonly arrivals = signal<Record<string, boolean>>({});
  private previousCards: SharedCardData[] | null = null;
  private previousIdentity = '';
  private readonly browsed = signal<Record<string, string>>({});
  readonly editing = signal('');
  readonly editPile = signal<SharedPile | null>(null);
  readonly editCard = signal<SharedCardData | null>(null);
  name = '';
  destination: string | null = null;
  private readonly expanded = viewChild<ElementRef<HTMLDialogElement>>('expanded');
  private readonly all = viewChild<ElementRef<HTMLDialogElement>>('all');
  private readonly editor = viewChild<ElementRef<HTMLDialogElement>>('editor');
  private readonly tray = viewChild<ElementRef<HTMLElement>>('tray');
  private target: HTMLElement | null = null;
  private allTarget: HTMLElement | null = null;
  private editorTarget: HTMLElement | null = null;
  private previousOverflow: string | null = null;
  constructor() {
    effect(() => {
      this.identity();
      this.gestures.cancel();
      this.commandCard.set('');
      this.close();
      this.all()?.nativeElement.close();
      this.editor()?.nativeElement.close();
      this.browsed.set({});
      untracked(() => this.filtersPanel()?.nativeElement.removeAttribute('open'));
    });
    effect(() => {
      const cards = this.cards(),
        identity = this.identity(),
        ps = this.piles();
      untracked(() => {
        if (this.previousIdentity !== identity || this.previousCards === null) {
          this.previousIdentity = identity;
          this.previousCards = cards;
          this.arrivals.set({});
          this.browsed.set(
            Object.fromEntries(
              ps.map((pile) => [
                pile.id,
                pile.cover || cards.find((c) => c.pile === pile.id)?.id || '',
              ]),
            ),
          );
          return;
        }
        const previous = this.previousCards;
        const local = { ...this.browsed() },
          arrivals = { ...this.arrivals() };
        for (const pile of ps) {
          const members = cards.filter((c) => c.pile === pile.id),
            old = previous.filter((c) => c.pile === pile.id);
          if (!local[pile.id]) local[pile.id] = pile.cover || members[0]?.id || '';
          if (local[pile.id] && !members.some((c) => c.id === local[pile.id])) {
            const index = old.findIndex((c) => c.id === local[pile.id]);
            const next = [...old.slice(index + 1), ...old.slice(0, index)].find((c) =>
              members.some((m) => m.id === c.id),
            );
            local[pile.id] = next?.id || pile.cover || '';
          }
          if (this.shown() !== pile.id && members.some((c) => !previous.some((p) => p.id === c.id)))
            arrivals[pile.id] = true;
        }
        this.browsed.set(local);
        this.arrivals.set(arrivals);
        this.previousCards = cards;
      });
    });
    effect(() => {
      const card = this.current();
      const move = this.movingFromExpanded();
      if (!card || (move && (card.pile ?? null) !== (move.pile ?? null))) this.close();
      if (move && !this.disabled()) this.movingFromExpanded.set(null);
    });
    effect(() => {
      if (this.shown() && !this.shownPile()) this.all()?.nativeElement.close();
    });
    effect(() => {
      const id = this.commandCard();
      if (id && !this.cards().some((c) => c.id === id)) {
        this.commandCard.set('');
        queueMicrotask(() => this.focusFallback());
      }
    });
  }
  members(pile: string | null) {
    return this.cards().filter((c) => (c.pile || null) === pile);
  }
  clearFilters() {
    this.titleFilter.set('');
    this.typeFilter.set('');
    this.modeFilter.set('');
    this.backFilter.set('');
  }
  visibleMembers(pile: string | null) {
    return this.matchingCards().filter((card) => (card.pile || null) === pile);
  }
  cover(pile: SharedPile) {
    const cards = this.visibleMembers(pile.id);
    const local = this.organizer() ? pile.cover : this.browsed()[pile.id] || pile.cover;
    const preferred = this.filtersActive() ? this.filteredCovers()[pile.id] || local : local;
    return cards.find((card) => card.id === preferred) ||
      cards.find((card) => card.id === pile.cover) || cards[0];
  }
  cycle(pile: SharedPile, delta: number) {
    const cards = this.visibleMembers(pile.id);
    const current = this.cover(pile);
    if (!current) return;
    const card = cards[(cards.indexOf(current) + delta + cards.length) % cards.length];
    if (this.filtersActive())
      this.filteredCovers.update((value) => ({ ...value, [pile.id]: card.id }));
    else if (this.organizer()) this.emit({ kind: 'COVER', pile: pile.id, card: card.id });
    else this.browsed.update((value) => ({ ...value, [pile.id]: card.id }));
  }
  order(pile: SharedPile, index: number) {
    const remaining = this.piles().filter((p) => p.id !== pile.id);
    this.emit({ kind: 'ORDER', pile: pile.id, before: remaining[index]?.id || undefined });
  }
  edit(kind: string, pile: SharedPile | null = null) {
    this.editorTarget = this.active();
    this.editing.set(kind);
    this.editPile.set(pile);
    this.name = pile?.name || '';
    this.editor()?.nativeElement.showModal();
  }
  removePile(pile: SharedPile) {
    if (this.members(pile.id).length) this.edit('DELETE', pile);
    else this.emit({ kind: 'DELETE', pile: pile.id });
  }
  moveDestinations(card: SharedCardData) {
    return [{ id: '', name: 'Unsorted' }, ...this.piles()]
      .filter((destination) => destination.id !== (card.pile || ''));
  }
  canMoveCard(card: SharedCardData) {
    return this.canMove() && this.moveDestinations(card).length > 0;
  }
  moveCard(card: SharedCardData) {
    this.editCard.set(card);
    this.destination = this.moveDestinations(card)[0]?.id ?? null;
    this.edit('MOVE');
  }
  save() {
    const kind = this.editing();
    if (kind === 'MOVE') {
      const card = this.cards().find((candidate) => candidate.id === this.editCard()?.id);
      if (!card || (card.pile ?? null) !== (this.editCard()?.pile ?? null) ||
          !this.moveDestinations(card).some((option) => option.id === this.destination)) return;
      if (this.selected() === card.id) this.movingFromExpanded.set(card);
      this.emit({ kind, card: card.id, source: card.pile, pile: this.destination || undefined });
    } else {
      this.emit({ kind, pile: this.editPile()?.id, name: this.name, confirmed: kind === 'DELETE' });
    }
    this.editor()?.nativeElement.close();
  }
  private emit(request: OrganizeCollection) {
    if (!this.disabled() && (this.organizer() || (this.canMove() && request.kind === 'MOVE')))
      this.organize.emit(request);
  }
  rememberCommand(id: string) {
    this.commandCard.set(id);
  }
  invoke(card: SharedCardData, action: string) {
    this.rememberCommand(card.id);
    this.command.emit({ card, action });
  }
  show(id: string) {
    this.allTarget = this.active();
    this.shown.set(id);
    this.arrivals.update((value) => ({ ...value, [id]: false }));
    this.lock();
    this.all()?.nativeElement.showModal();
  }
  allClosed() {
    this.gestures.cancel();
    this.shown.set(null);
    if (!this.expanded()?.nativeElement.open) this.restoreScroll();
    if (!this.expanded()?.nativeElement.open) this.returnFocus(this.allTarget);
  }
  open(id: string) {
    this.target = this.active();
    this.selected.set(id);
    this.lock();
    this.expanded()?.nativeElement.showModal();
  }
  outside(event: MouseEvent) {
    if (event.target !== event.currentTarget) return;
    const rect = this.expanded()!.nativeElement.getBoundingClientRect();
    if (
      event.clientX < rect.left ||
      event.clientX > rect.right ||
      event.clientY < rect.top ||
      event.clientY > rect.bottom
    )
      this.close();
  }
  close() {
    this.expanded()?.nativeElement.close();
  }
  closed() {
    this.selected.set('');
    this.movingFromExpanded.set(null);
    if (!this.all()?.nativeElement.open) this.restoreScroll();
    this.returnFocus(this.target);
  }
  editorClosed() {
    this.editCard.set(null);
    this.returnFocus(this.editorTarget);
  }
  private active() {
    return document.activeElement instanceof HTMLElement ? document.activeElement : null;
  }
  private focusFallback() {
    (this.all()?.nativeElement.open
      ? this.all()?.nativeElement
      : this.tray()?.nativeElement
    )?.focus({ preventScroll: true });
  }
  private returnFocus(target: HTMLElement | null) {
    if (target?.isConnected) target.focus({ preventScroll: true });
    else this.focusFallback();
  }
  private lock() {
    if (this.previousOverflow === null) this.previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
  }
  private restoreScroll() {
    if (this.previousOverflow !== null) {
      document.body.style.overflow = this.previousOverflow;
      this.previousOverflow = null;
    }
  }
  ngOnDestroy() {
    this.gestures.cancel();
    this.restoreScroll();
  }
}
