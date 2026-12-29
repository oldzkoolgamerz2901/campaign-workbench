import {
  Component,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
  ElementRef,
  afterRenderEffect,
  afterNextRender,
  HostListener,
  Injector,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NgTemplateOutlet } from '@angular/common';
import { DragDropModule, CdkDragDrop, CDK_DRAG_CONFIG } from '@angular/cdk/drag-drop';
import { CdkScrollable } from '@angular/cdk/scrolling';
import { MatMenuModule } from '@angular/material/menu';
import { MaterialActionMenu, NativeActionPopover } from '../shared/action-menu/action-menu';
import { PreparedItemData, SceneMovement, PileData } from '../../api/generated';
import { PreparedArtwork } from '../preparation/artwork-sources';
import { PlayingCard } from '../shared/playing-card/playing-card';
import { cardLocation, PlayWorkspaceState } from './workspace-state';

type Location = string;
type Pile = string;
@Component({
  selector: 'play-tabletop',
  imports: [
    FormsModule,
    NgTemplateOutlet,
    PlayingCard,
    DragDropModule,
    MatMenuModule,
    MaterialActionMenu,
    NativeActionPopover,
    CdkScrollable,
  ],
  providers: [
    {
      provide: CDK_DRAG_CONFIG,
      useValue: { dragStartThreshold: 8, dragStartDelay: { mouse: 0, touch: 180 } },
    },
  ],
  templateUrl: './tabletop.html',
  styleUrl: './tabletop.css',
})
export class Tabletop {
  private readonly injector = inject(Injector);
  readonly state = inject(PlayWorkspaceState);
  readonly artwork = inject(PreparedArtwork);
  readonly campaign = input('');
  readonly session = input('');
  readonly items = input<PreparedItemData[]>([]);
  readonly selected = input<string | null>(null);
  readonly disabled = input(false);
  readonly query = input('');
  readonly group = input('');
  readonly contentsOpen = input(true);
  readonly openDocument = output<string>();
  readonly piles = computed(() => this.state.current()?.piles ?? []);
  readonly locations = computed(() => [
    {id: 'SESSION_CARDS', title: 'Session Cards'},
    ...this.piles().map(pile => ({id: pile.id, title: pile.name})),
    {id: 'USED', title: 'Used'},
  ]);
  readonly creating = signal(false);
  readonly newName = signal('');
  private readonly table: ElementRef<HTMLElement> = inject(ElementRef);
  startCreate() {
    this.newName.set('');
    this.creating.set(true);
    afterNextRender(() => this.table.nativeElement.querySelector<HTMLInputElement>('.new-name')?.focus(), {injector: this.injector});
  }
  createPile() {
    const name = this.newName().trim();
    if (name && !this.locked()) void this.state.create(name);
  }
  cancelCreate() {
    this.creating.set(false);
    this.focusNewPileButton();
  }
  private focusNewPileButton() {
    afterNextRender(() => {
      this.table.nativeElement.querySelector<HTMLButtonElement>('.new-pile')?.focus();
    }, { injector: this.injector });
  }
  orderPile(index: number, delta: number) {
    const ids = this.piles().map(pile => pile.id);
    [ids[index], ids[index + delta]] = [ids[index + delta], ids[index]];
    void this.state.order(ids);
  }
  deletePile(pile: PileData) {
    if (pile.items.length && !window.confirm(`Delete ${pile.name} and return its ${pile.items.length} cards to Session Cards?`)) return;
    void this.state.delete(pile.id, !!pile.items.length);
  }
  readonly locked = computed(
    () =>
      this.disabled() ||
      this.state.commandBusy() ||
      this.state.status() === 'failed' ||
      this.state.overviewLoading(),
  );
  readonly filtered = computed(() => !!this.query().trim() || !!this.group());
  readonly usedOpen = signal(false);
  readonly openedPile = signal<Pile>('');
  readonly pileViewGeneration = signal(0);
  readonly pileName = signal('');
  readonly renaming = signal<Pile | null>(null);
  private pileOpener?: HTMLElement;
  private renameOpener?: HTMLElement;
  private readonly nameInput = viewChild<ElementRef<HTMLInputElement>>('pileNameInput');
  private readonly pileClose = viewChild<ElementRef<HTMLButtonElement>>('pileClose');
  readonly sceneChoice = signal('');
  readonly customize = signal(false);
  readonly choices = signal<Record<string, Location | ''>>({});
  private readonly pileDialog = viewChild<ElementRef<HTMLDialogElement>>('pileDialog');
  private readonly sceneDialog = viewChild<ElementRef<HTMLDialogElement>>('sceneDialog');
  readonly activeScene = computed(() => this.item(this.state.current()?.activeSceneItemId));
  readonly scenes = computed(() => this.items().filter((item) => this.isScene(item)));
  readonly sessionCards = computed(() =>
    this.entries(this.state.current()?.sessionCards ?? [], true),
  );
  readonly used = computed(() => this.entries(this.state.current()?.used ?? [], true));
  readonly transitionCards = computed(() => {
    const overview = this.state.overview();
    return overview
      ? this.entries([
          ...new Set([
            ...overview.workspace.piles.flatMap(pile => pile.items),
            ...overview.relatedItemIds,
          ]),
        ]).filter(
          (item) => item.id !== overview.scene && item.id !== overview.workspace.activeSceneItemId,
        )
      : [];
  });
  private readonly sessionShelf = viewChild<ElementRef<HTMLElement>>('sessionShelf');
  constructor() {
    this.state.pileChanges.pipe(takeUntilDestroyed()).subscribe(change => {
      if (change.kind === 'deleted') {
        this.focusNewPileButton();
        return;
      }
      this.creating.set(false);
      afterNextRender(() => {
        const pile = this.table.nativeElement.querySelector<HTMLElement>(`[data-pile-id="${change.id}"]`);
        pile?.scrollIntoView({ block: 'nearest', inline: 'nearest' });
        pile?.querySelector<HTMLButtonElement>('.rename-pile')?.focus({ preventScroll: true });
      }, { injector: this.injector });
    });
    afterRenderEffect(() => {
      const id = this.expandedId();
      if (id && !this.locationItems(this.openedPile()).includes(id)) this.expandedDialog()?.nativeElement.close();
    });
    afterRenderEffect(() => {
      this.renaming();
      this.nameInput()?.nativeElement.focus();
    });
    afterRenderEffect(() => {
      const selected = this.selected();
      this.sessionCards();
      const shelf = this.sessionShelf()?.nativeElement;
      const entry = Array.from(shelf?.querySelectorAll<HTMLElement>('[data-item-id]') ?? []).find(
        (node) => node.dataset['itemId'] === selected,
      );
      if (!shelf || !entry) return;
      const card = entry.getBoundingClientRect(),
        frame = shelf.getBoundingClientRect();
      if (card.left < frame.left) shelf.scrollLeft += card.left - frame.left;
      else if (card.right > frame.right) shelf.scrollLeft += card.right - frame.right;
    });
  }
  item(id: string | null | undefined) {
    return this.items().find((item) => item.id === id) ?? null;
  }
  metadata(item: PreparedItemData) {
    return item.capturedSource?.classification?.metadata;
  }
  isScene(item: PreparedItemData) {
    return (
      this.metadata(item)?.type === 'scene' &&
      !item.capturedSource?.classification?.issues?.some((issue) => issue.severity === 'error')
    );
  }
  entries(ids: string[], filter = false) {
    const query = this.query().trim().toLowerCase();
    return ids.flatMap((id) => {
      const item = this.item(id);
      return item &&
        (!filter ||
          ((!this.group() || this.metadata(item)?.type === this.group()) &&
            `${item.title} ${item.provenance.path}`.toLowerCase().includes(query)))
        ? [item]
        : [];
    });
  }
  pile(slot: Pile) {
    return this.piles().find(pile => pile.id === slot);
  }
  renamePile(slot: Pile, event: Event) {
    this.renameOpener = event.currentTarget as HTMLElement;
    this.pileName.set(this.pile(slot)?.name ?? '');
    this.renaming.set(slot);
  }
  cancelRename() {
    this.renaming.set(null);
    afterNextRender(() => this.renameOpener?.focus(), {injector: this.injector});
  }
  async savePileName(slot: Pile) {
    if (this.locked()) return;
    if (await this.state.rename(slot, this.pileName().trim())) this.cancelRename();
  }
  closeCardActions(event: Event, leaving = false) {
    (event.currentTarget as HTMLElement).closest<HTMLElement>('[popover]')?.hidePopover();
    if (leaving) this.pileClose()?.nativeElement.focus();
  }
  pileTitle(slot: Pile) {
    return this.pile(slot)?.name ?? '';
  }
  location(id: string) {
    const w = this.state.current();
    return w?.activeSceneItemId === id
      ? 'Active Scene'
      : w?.piles.find(pile => pile.items.includes(id))?.name ?? (w?.used.includes(id) ? 'Used' : 'Session Cards');
  }
  cycle(slot: Pile, delta: number) {
    const pile = this.pile(slot);
    if (!pile) return;
    const at = pile.items.indexOf(pile.cover ?? '');
    if (pile.items.length > 1)
      void this.state.cover(slot, pile.items[(at + delta + pile.items.length) % pile.items.length]);
  }
  move(id: string, location: Location) {
    if (!this.locked()) void this.state.move(id, location);
  }
  readonly placement = signal<{ id: string; title: string; source: Location } | null>(null);
  readonly placementDestination = signal<Location>('SESSION_CARDS');
  private placementOpener?: HTMLElement;
  private dragCancelled = false;
  private readonly placementDialog = viewChild<ElementRef<HTMLDialogElement>>('placementDialog');
  private readonly expandedDialog = viewChild<ElementRef<HTMLDialogElement>>('expandedDialog');
  readonly expandedId = signal('');
  private expandedOpener?: HTMLElement;

  private locationItems(location: Location): string[] {
    const workspace = this.state.current();
    if (!workspace) return [];
    if (location === 'SESSION_CARDS') return workspace.sessionCards;
    if (location === 'USED') return workspace.used;
    return this.pile(location)?.items ?? [];
  }

  locationTitle(location: Location) {
    return this.locations().find((entry) => entry.id === location)?.title;
  }

  openOverlayPlacement(item: PreparedItemData, source: Location, actionId: string, expanded: boolean, event: Event) {
    const dialog = expanded ? this.expandedDialog() : this.pileDialog();
    const opener = dialog?.nativeElement.querySelector<HTMLButtonElement>(`[popovertarget="${actionId}"]`);
    if (opener) this.openPlacement(item, source, opener, event);
  }

  openPlacement(item: PreparedItemData, source: Location | 'SCENE', opener: HTMLElement, event?: Event) {
    if (source === 'SCENE' || this.locked()) return;
    if (event) this.closeCardActions(event);
    this.placementOpener = opener;
    opener.focus({ preventScroll: true });
    this.placement.set({ id: item.id, title: item.title, source });
    this.placementDestination.set(this.locations().find((entry) => entry.id !== source)!.id);
    afterNextRender(() => this.placementDialog()?.nativeElement.showModal(), { injector: this.injector });
  }

  savePlacement() {
    const edit = this.placement();
    const destination = this.placementDestination();
    if (!edit || destination === edit.source || this.locked() || !this.locationItems(edit.source).includes(edit.id))
      return;
    this.move(edit.id, destination);
    this.placementDialog()?.nativeElement.close();
  }

  placementClosed() {
    this.placementOpener?.focus({ preventScroll: true });
    this.placementOpener = undefined;
    this.placement.set(null);
  }

  beginDrag() {
    this.dragCancelled = false;
  }

  @HostListener('document:keydown.escape')
  cancelDrag() {
    this.dragCancelled = true;
  }

  drop(event: CdkDragDrop<unknown>, destination: Location) {
    if (
      this.dragCancelled ||
      event.event.type === 'touchcancel' ||
      !event.isPointerOverContainer ||
      event.previousContainer !== event.container ||
      event.previousIndex === event.currentIndex ||
      this.locked() ||
      (this.filtered() && (destination === 'SESSION_CARDS' || destination === 'USED'))
    ) return;
    const ids = [...this.locationItems(destination)];
    const [item] = ids.splice(event.previousIndex, 1);
    if (!item || item !== event.item.data) return;
    ids.splice(event.currentIndex, 0, item);
    void this.state.reorder(destination, ids);
  }
  showPile(slot: Pile, event: Event) {
    this.pileOpener = event.currentTarget as HTMLElement;
    this.pileViewGeneration.update((value) => value + 1);
    this.openedPile.set(slot);
    this.pileDialog()?.nativeElement.showModal();
  }
  closePile() {
    const dialog = this.pileDialog()?.nativeElement;
    if (!dialog?.open) return;
    this.expandedDialog()?.nativeElement.close();
    dialog.close();
    this.pileOpener?.focus();
  }
  expand(id: string) {
    this.expandedOpener = this.pileDialog()?.nativeElement.querySelector<HTMLElement>(
      `[data-item-id="${id}"] playing-card article`,
    ) ?? undefined;
    this.expandedId.set(id);
    afterNextRender(() => {
      const dialog = this.expandedDialog()?.nativeElement;
      if (this.pileDialog()?.nativeElement.open && dialog && !dialog.open) dialog.showModal();
    }, { injector: this.injector });
  }

  dismissExpanded(event: MouseEvent) {
    if (event.target !== event.currentTarget) return;
    const dialog = this.expandedDialog()?.nativeElement;
    if (!dialog) return;
    const rect = dialog.getBoundingClientRect();
    if (event.clientX < rect.left || event.clientX > rect.right ||
        event.clientY < rect.top || event.clientY > rect.bottom) dialog.close();
  }

  expandedClosed() {
    if (this.expandedDialog()?.nativeElement.open) return;
    if (this.pileDialog()?.nativeElement.open) {
      const target = this.expandedOpener?.isConnected ? this.expandedOpener : this.pileClose()?.nativeElement;
      target?.focus({ preventScroll: true });
    }
    this.expandedOpener = undefined;
  }

  read(id: string) {
    this.closePile();
    this.openDocument.emit(id);
  }
  async showScene(id?: string) {
    this.customize.set(false);
    this.choices.set({});
    this.state.closeOverview();
    this.sceneChoice.set(
      id ?? this.state.current()?.activeSceneItemId ?? this.scenes()[0]?.id ?? '',
    );
    this.sceneDialog()?.nativeElement.showModal();
    if (this.sceneChoice()) await this.state.loadOverview(this.sceneChoice());
  }
  async chooseScene(id: string) {
    this.sceneChoice.set(id);
    this.choices.set({});
    await this.state.loadOverview(id);
  }
  closeScene() {
    this.state.closeOverview();
    this.sceneDialog()?.nativeElement.close();
  }
  choice(id: string, location: Location | '') {
    this.choices.update((values) => ({ ...values, [id]: location }));
  }
  async confirmScene(keep: boolean) {
    const overview = this.state.overview();
    if (!overview || overview.scene !== this.sceneChoice() || this.locked()) return;
    const movements: SceneMovement[] = keep
      ? []
      : Object.entries(this.choices()).flatMap(([item, destination]) =>
          destination ? [{ item, destination: cardLocation(destination) }] : [],
        );
    if (
      await this.state.transition({
        preparationRevision: overview.preparationRevision,
        scene: overview.scene,
        movements,
      })
    )
      this.closeScene();
  }
  async deactivate() {
    const w = this.state.current();
    if (!w || !w.activeSceneItemId || this.locked()) return;
    await this.state.loadOverview(w.activeSceneItemId);
    const overview = this.state.overview();
    if (overview)
      await this.state.transition({
        preparationRevision: overview.preparationRevision,
        scene: null,
        movements: [],
      });
  }
}
