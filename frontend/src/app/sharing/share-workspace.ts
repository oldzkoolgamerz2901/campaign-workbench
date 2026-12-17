import {
  SharingGestures,
  SharingDropTarget,
  SharingDrag,
  SharingDrop,
  SharingDestination,
} from './sharing-gestures';
import {
  Component,
  OnDestroy,
  computed,
  inject,
  signal,
  viewChild,
  ElementRef,
  Injector,
  afterNextRender,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { HttpErrorResponse } from '@angular/common/http';
import { CardLifecycleControllerService } from '../../api/generated/api/cardLifecycleController.service';
import { DistributionControllerService } from '../../api/generated/api/distributionController.service';
import type {
  SharedCardData,
  SharedPile,
  OrganizeCollection,
} from '../../api/generated';
import { OrganizationControllerService } from '../../api/generated/api/organizationController.service';
import { PlayersDialog } from './players-dialog';
import { LanSettingsDialog } from './lan-settings-dialog';
import { CopyUpdateDialog } from './copy-update-dialog';
import { SharedCardTray } from './shared-card-tray';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { WorkbenchHeader, WorkbenchMode } from '../shared/workbench-header/workbench-header';
import { PreparedCardBrowser } from './prepared-card-browser';
import { DistributionDialog } from './distribution-dialog';
import { ArtworkSource } from '../shared/artwork/artwork-image';
import {
  CampaignControllerService,
  SharingControllerService,
  GatewayControllerService,
  GatewayAccessControllerService,
  Campaign,
  CampaignPlayerData,
  DeviceData,
  GatewayAccess,
  PairingInvitationData,
  SharePickerCard,
} from '../../api/generated';

@Component({
  selector: 'share-workspace',
  providers: [SharingGestures],
  imports: [
    SharingDropTarget,
    FormsModule,
    WorkbenchHeader,
    PreparedCardBrowser,
    DistributionDialog,
    MatButtonModule,
    SharedCardTray,
    CopyUpdateDialog,
    PlayersDialog,
    LanSettingsDialog,
  ],
  templateUrl: './share-workspace.html',
  styleUrl: './share-workspace.css',
})
export class ShareWorkspace implements OnDestroy {
  readonly gestures = inject(SharingGestures);
  readonly collectionDestinations = computed(() => [
    { id: 'group', name: 'Group' },
    ...this.players().map((player) => ({ id: player.id, name: this.copyRecipientName(player.id) })),
  ]);
  readonly dropDestinations = computed<SharingDestination[]>(() => [
    ...this.collectionDestinations(),
    ...(this.collection() !== 'group'
      ? this.groupPiles().map((p) => ({ id: 'group', name: 'Group · ' + p.name, pile: p.id }))
      : []),
  ]);
  acceptDestination(id: string) {
    return (source: SharingDrag) =>
      !this.busy() &&
      !this.lifecycleBusy() &&
      !!this.access() &&
      (source.kind === 'source' || (source.mode === 'INVENTORY' && source.collection !== id));
  }
  async gestureDrop(event: SharingDrop) {
    if (this.busy() || this.lifecycleBusy() || !this.access()) return;
    const { source, target } = event,
      destination = target.collection || 'group';
    if (source.kind === 'source') {
      const item = this.items().find((i) => i.id === source.id);
      if (item) await this.share(item, destination, target.pile || '');
    } else {
      const card = this.sharedCards().find((c) => c.id === source.id);
      if (!card || card.mode !== 'INVENTORY' || source.collection === destination) return;
      this.transferDestination.set(destination);
      this.transferPile.set(target.pile || '');
      await this.transferCard(card, destination, target.pile || undefined);
    }
  }
  private readonly collectionTray = viewChild(SharedCardTray);
  private async transferCard(card: SharedCardData, destination: string, pile?: string) {
    this.collectionTray()?.rememberCommand(card.id);
    await this.runLifecycle(
      () =>
        firstValueFrom(
          this.lifecycle.transferSharedCard(
            this.campaign(),
            card.id,
            {
              recipient: destination === 'group' ? null : destination,
              pile: destination === 'group' ? pile : undefined,
            },
            'body',
            false,
            this.json,
          ),
        ),
      destination,
    );
  }

  private readonly json = { httpHeaderAccept: 'application/json' as const, transferCache: false };
  private readonly api = inject(SharingControllerService);
  private readonly organization = inject(OrganizationControllerService);
  readonly sharedPiles = signal<SharedPile[]>([]);
  readonly groupPiles = signal<SharedPile[]>([]);
  readonly transferPile = signal('');
  async organize(request: OrganizeCollection) {
    if (this.collection() !== 'group' || !this.access() || this.lifecycleBusy()) return;
    await this.runLifecycle(
      () =>
        firstValueFrom(
          this.organization.organizeGroupCollection(
            this.campaign(),
            request,
            'body',
            false,
            this.json,
          ),
        ),
      undefined,
      true,
    );
  }
  private readonly lifecycle = inject(CardLifecycleControllerService);
  readonly lifecycleCard = signal<SharedCardData | null>(null);
  readonly removalDestination = computed(() => {
    const recipient = this.collection();
    const pile = this.sharedPiles().find((entry) => entry.id === this.lifecycleCard()?.pile);
    return `${this.recipientName(recipient === 'group' ? null : recipient)} · ${pile?.name ?? 'Unsorted'}`;
  });
  readonly lifecycleAction = signal('');
  readonly transferDestination = signal('group');
  readonly lifecycleBusy = signal(false);
  readonly lifecycleError = signal('');
  private readonly lifecycleDialog = viewChild<ElementRef<HTMLDialogElement>>('lifecycleDialog');
  private readonly copyUpdateDialog = viewChild(CopyUpdateDialog);
  readonly cardActions = (card: SharedCardData) => [
    'Review copy update',
    ...(!card.backRevealed ? ['Reveal back'] :
      card.visible.stats && !card.statsRevealed ? ['Reveal stats'] : []),
    ...(card.mode === 'INVENTORY'
      ? [...(this.collection() !== 'group' || this.players().length ? ['Transfer'] : []), 'Remove']
      : ['Withdraw']),
  ];
  recipientName(id: string | null) {
    return id
      ? this.players().find((player) => player.id === id)?.displayName || 'Unavailable player'
      : 'Group';
  }
  openCardCommand(event: { card: SharedCardData; action: string }) {
    if (this.lifecycleBusy() || !this.access()) return;
    if (event.action === 'Review copy update') {
      this.openCopyUpdate(event.card.id, true);
      return;
    }
    this.lifecycleCard.set(event.card);
    this.lifecycleAction.set(event.action);
    this.transferDestination.set(
      this.collection() === 'group' ? this.players()[0]?.id || '' : 'group',
    );
    this.transferPile.set('');
    void this.loadGroupPiles();
    this.lifecycleError.set('');
    this.lifecycleDialog()?.nativeElement.showModal();
  }
  openCopyUpdate(anchor: string, selectAnchor = false) {
    this.rememberFocus();
    this.copyUpdateDialog()?.open(anchor, selectAnchor);
  }
  reviewOutdatedCopies(item: SharePickerCard) {
    const anchor = item.recipients.flatMap((recipient) => recipient.copies)
      .find((copy) => copy.status === 'OUTDATED');
    if (anchor) this.openCopyUpdate(anchor.id);
  }
  async confirmCardCommand() {
    const card = this.lifecycleCard();
    if (!card || this.lifecycleBusy() || !this.access()) return;
    const action = this.lifecycleAction(),
      campaign = this.campaign();
    if (action === 'Transfer')
      await this.transferCard(card, this.transferDestination(), this.transferPile() || undefined);
    else if (action === 'Reveal back')
      await this.runLifecycle(() => firstValueFrom(
        this.lifecycle.revealSharedCardBack(campaign, card.id, 'body', false, this.json),
      ));
    else if (action === 'Reveal stats')
      await this.runLifecycle(() => firstValueFrom(
        this.lifecycle.revealSharedCardStats(campaign, card.id, 'body', false, this.json),
      ));
    else if (action === 'Remove' || action === 'Withdraw')
      await this.runLifecycle(() =>
        firstValueFrom(
          this.lifecycle.removeSharedCard(campaign, card.id, 'body', false, this.json),
        ),
      );
  }

  private async runLifecycle(
    action: () => Promise<unknown>,
    destination?: string,
    organization = false,
  ) {
    const epoch = this.epoch;
    this.lifecycleBusy.set(true);
    this.lifecycleError.set('');
    ++this.collectionRequest;
    ++this.totalsRequest;
    try {
      await action();
      if (epoch !== this.epoch) return;
      this.lifecycleDialog()?.nativeElement.close();
      if (destination && destination !== this.collection())
        this.newDestinations.update((values) => [...new Set([...values, destination])]);
      this.notice.set(organization ? 'Organization updated.' : 'Card updated.');
      await this.refreshSharedCards();
    } catch (error) {
      if (epoch !== this.epoch) return;
      this.lifecycleError.set(
        error instanceof HttpErrorResponse && error.status === 409
          ? organization
            ? 'Organization changed. Refresh and try again; a nonempty pile requires confirmation.'
            : 'This card is no longer available for that action. Close and refresh.'
          : organization && error instanceof HttpErrorResponse && error.status === 400
            ? 'Enter a pile name of 1–200 characters.'
            : 'The result could not be confirmed. Reconnect and refresh before trying again.',
      );
      this.error.set(this.lifecycleError());
      await this.refresh(true);
    } finally {
      this.lifecycleBusy.set(false);
    }
  }
  private readonly distribution = inject(DistributionControllerService);
  readonly sharedCards = signal<SharedCardData[]>([]);
  readonly destinationTotals = signal(new Map<string, number>());
  readonly totalsReady = signal(false);
  private totalsRequest = 0;

  private async refreshDestinationTotals() {
    const generation = ++this.totalsRequest;
    const epoch = this.epoch;
    const result = await firstValueFrom(
      this.distribution.getSharedDestinationTotals(this.campaign(), 'body', false, this.json),
    );
    if (epoch === this.epoch && generation === this.totalsRequest) {
      this.destinationTotals.set(new Map(result.destinations.map(({ recipient, total }) =>
        [recipient ?? 'group', total],
      )));
      this.totalsReady.set(true);
    }
  }

  private async refreshSharedCards() {
    await Promise.all([this.refreshCollection(), this.refreshPicker(), this.refreshDestinationTotals()]);
  }

  readonly newDestinations = signal<string[]>([]);
  private collectionRequest = 0;
  private readonly deliveryDialog = viewChild(DistributionDialog);
  readonly sharedArtwork = (card: SharedCardData): ArtworkSource | null =>
    card.artwork
      ? {
          key: `${this.campaign()}.${card.id}.${card.artworkKey ?? ""}`,
          load: () => this.distribution.getSharedArtwork(this.campaign(), card.id),
        }
      : null;
  readonly sharedDetailsImage = (card: SharedCardData): ArtworkSource | null => card.detailsImage ? {
    key: `shared-details:${this.campaign()}:${card.id}:${card.detailsImageKey ?? ""}`,
    load: () => this.distribution.getSharedDetailsImage(this.campaign(), card.id),
  } : null;
  async chooseCollection(value: string) {
    this.gestures.cancel();
    this.newDestinations.update((values) => values.filter((id) => id !== value));
    if (value === this.collection()) return;
    this.collection.set(value);
    this.sharedCards.set([]);
    this.sharedPiles.set([]);
    try {
      await this.refreshCollection();
      if (value !== 'group') await this.loadGroupPiles();
    } catch {
      this.error.set('Cannot refresh this collection. Retry when connected.');
    }
  }
  private async refreshCollection() {
    const generation = ++this.collectionRequest;
    const epoch = this.epoch,
      campaign = this.campaign(),
      collection = this.collection();
    const result = await firstValueFrom(
      this.distribution.getSharedCollection(
        campaign,
        collection === 'group' ? undefined : collection,
        'body',
        false,
        this.json,
      ),
    );
    if (
      epoch === this.epoch &&
      generation === this.collectionRequest &&
      collection === this.collection()
    ) {
      this.sharedCards.set(result.cards);
      this.sharedPiles.set(result.piles);
      if (collection === 'group') this.groupPiles.set(result.piles);
      if (
        this.lifecycleCard() &&
        !result.cards.some((card) => card.id === this.lifecycleCard()!.id)
      )
        this.lifecycleDialog()?.nativeElement.close();
    }
  }
  async loadGroupPiles() {
    const epoch = this.epoch;
    try {
      const data = await firstValueFrom(
        this.distribution.getSharedCollection(this.campaign(), undefined, 'body', false, this.json),
      );
      if (epoch === this.epoch) this.groupPiles.set(data.piles);
    } catch {
      if (epoch === this.epoch) this.groupPiles.set([]);
    }
  }
  async share(item: SharePickerCard, destination = this.collection(), pile = '') {
    if (!item.available) return;
    this.rememberFocus();
    await this.deliveryDialog()?.open(item.id, destination, pile);
  }

  async afterDelivery(destination: string) {
    if (destination !== this.collection())
      this.newDestinations.update((values) => [...new Set([...values, destination])]);
    this.notice.set('Card shared.');
    const epoch = this.epoch;
    try {
      await this.refreshSharedCards();
    } catch {
      if (epoch === this.epoch)
        this.error.set('Card shared; collection refresh failed. Retry refresh.');
    }
  }

  private readonly gateway = inject(GatewayControllerService);
  private readonly accessApi = inject(GatewayAccessControllerService);
  private readonly campaignsApi = inject(CampaignControllerService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  readonly campaigns = signal<Campaign[]>([]);
  readonly campaign = signal('');
  readonly players = signal<CampaignPlayerData[]>([]);
  readonly access = signal<GatewayAccess | null>(null);
  readonly address = signal('');
  readonly busy = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  readonly items = signal<SharePickerCard[]>([]);
  readonly collection = signal('group');
  readonly devices = signal<DeviceData[]>([]);
  readonly managed = signal<CampaignPlayerData | null>(null);
  readonly pairing = signal<PairingInvitationData | null>(null);
  readonly pairPlayer = signal<CampaignPlayerData | null>(null);
  readonly pairState = signal('');
  readonly qr = signal('');
  readonly now = signal(Date.now());
  readonly deleting = signal<CampaignPlayerData | null>(null);
  private readonly deleteDialog = viewChild<ElementRef<HTMLDialogElement>>('deleteDialog');
  private readonly playersDialog = viewChild(PlayersDialog);
  private readonly lanSettings = viewChild(LanSettingsDialog);
  readonly deletingDevice = signal<DeviceData | null>(null);
  private readonly deviceDeleteDialog = viewChild<ElementRef<HTMLDialogElement>>('deviceDeleteDialog');
  private readonly devicesClose = viewChild('devicesClose', { read: ElementRef<HTMLButtonElement> });
  private rosterVersion = 0;
  readonly editing = signal<CampaignPlayerData | null>(null);
  name = '';
  readonly session = signal('');
  private readonly injector = inject(Injector);
  private readonly heading = viewChild<ElementRef<HTMLElement>>('shareHeading');
  private modalTarget: HTMLElement | null = null;
  private pendingFocus = false;
  private epoch = 0;
  private pairEpoch = 0;
  private refreshing = false;
  private readonly nameDialog = viewChild<ElementRef<HTMLDialogElement>>('nameDialog');
  private readonly devicesDialog = viewChild<ElementRef<HTMLDialogElement>>('devicesDialog');
  private readonly pairDialog = viewChild<ElementRef<HTMLDialogElement>>('pairDialog');
  readonly link = computed(() => {
    const code = this.pairing(),
      port = this.access()?.gateway?.port,
      address = this.address();
    return code && port && address
      ? `http://${address}:${port}/player/pair#token=${encodeURIComponent(code.token)}`
      : '';
  });
  readonly seconds = computed(() =>
    Math.max(0, Math.ceil((Date.parse(this.pairing()?.expiresAt || '') - this.now()) / 1000)),
  );
  readonly canPair = computed(
    () =>
      !!this.access()?.gateway?.enabled &&
      this.access()?.gateway?.campaign === this.campaign() &&
      !!this.access()?.playerAssetsReady &&
      !!this.address(),
  );
  private readonly timer = setInterval(() => {
    this.now.set(Date.now());
    void this.refresh();
  }, 2000);
  private campaignParam: string | null | undefined;
  private readonly routeSubscription = this.route.queryParamMap.subscribe((params) => {
    const session = params.get('session') ?? '';
    const campaign = params.get('campaign');
    if (campaign !== this.campaignParam) {
      this.campaignParam = campaign;
      this.session.set(session);
      void this.load();
    } else if (session !== this.session()) {
      this.gestures.cancel();
      this.closeDialogs();
      this.session.set(session);
      ++this.pickerRequest;
      this.items.set([]);
      if (this.campaign()) void this.refresh(true);
    }
  });
  constructor() {
    this.lifecycle.defaultHeaders = this.lifecycle.defaultHeaders.set(
      'Content-Type',
      'application/json',
    );
    // Generated bodyless mutation methods do not set Content-Type themselves.
    this.api.defaultHeaders = this.api.defaultHeaders.set('Content-Type', 'application/json');
    this.gateway.defaultHeaders = this.gateway.defaultHeaders.set(
      'Content-Type',
      'application/json',
    );
  }
  private async load() {
    this.gestures.cancel();
    const epoch = ++this.epoch;
    this.closeDialogs();
    this.busy.set(true);
    this.error.set('');
    this.items.set([]);
    this.sharedCards.set([]);
    this.sharedPiles.set([]);
    this.newDestinations.set([]);
    this.destinationTotals.set(new Map());
    this.totalsReady.set(false);
    this.groupPiles.set([]);
    this.notice.set('');
    this.lifecycleDialog()?.nativeElement.close();
    this.collection.set('group');
    this.players.set([]);
    this.access.set(null);
    try {
      const list = await firstValueFrom(this.campaignsApi.listCampaigns('body', false, this.json));
      if (epoch !== this.epoch) return;
      this.campaigns.set(list.campaigns);
      const id = this.route.snapshot.queryParamMap.get('campaign') || list.selected || '';
      this.campaign.set(id);
      if (!id) return;
      if (list.selected !== id)
        await firstValueFrom(this.campaignsApi.selectCampaign(id, 'body', false, this.json));
      if (epoch !== this.epoch) return;
      await this.refresh(true);
    } catch {
      if (epoch === this.epoch)
        this.error.set('Cannot load sharing. Check the connection and retry.');
    } finally {
      if (epoch === this.epoch) {
        this.busy.set(false);
        this.restoreFocus();
      }
    }
  }
  async refresh(force = false) {
    if (!this.campaign() || (this.refreshing && !force)) return;
    const epoch = this.epoch,
      campaign = this.campaign();
    const rosterVersion = this.rosterVersion;
    this.refreshing = true;
    try {
      const [players, access] = await Promise.all([
        firstValueFrom(this.api.listCampaignPlayers(campaign, 'body', false, this.json)),
        firstValueFrom(this.accessApi.getGatewayAccess('body', false, this.json)),
      ]);
      if (epoch !== this.epoch) return;
      if (rosterVersion !== this.rosterVersion) return;
      this.updateRoster(players.players);
      await this.refreshSharedCards();
      if (this.collection() !== 'group') await this.loadGroupPiles();
      if (
        this.pairing() &&
        (this.access()?.gateway?.port !== access.gateway?.port ||
          this.access()?.gateway?.campaign !== access.gateway?.campaign)
      )
        this.endPairing();
      this.access.set(access);
      const addresses = access.addresses || [];
      if (!addresses.some((candidate) => candidate.address === this.address())) {
        this.endPairing();
        this.address.set(addresses[0]?.address || '');
      }
      const pairing = this.pairing(),
        player = this.pairPlayer();
      if (pairing && player && this.pairDialog()?.nativeElement.open) {
        if (!this.canPair() || !players.players.find((p) => p.id === player.id)?.active) {
          this.endPairing();
          return;
        }
        const generation = this.pairEpoch;
        const state = await firstValueFrom(
          this.api.getPlayerPairingStatus(
            campaign,
            player.id,
            pairing.id,
            'body',
            false,
            this.json,
          ),
        );
        if (epoch === this.epoch && generation === this.pairEpoch) this.pairState.set(state.state);
      }
    } catch {
      if (epoch === this.epoch) {
        this.access.set(null);
        this.error.set('Sharing connection unavailable. Retry when the application is reachable.');
        this.endPairing();
      }
    } finally {
      this.refreshing = false;
    }
  }
  private async mutate(action: () => Promise<unknown>) {
    if (this.busy()) return;
    const epoch = this.epoch;
    this.busy.set(true);
    this.error.set('');
    try {
      await action();
      if (epoch === this.epoch) await this.refresh(true);
    } catch {
      if (epoch === this.epoch)
        this.error.set('The change could not be completed. Refresh and retry.');
    } finally {
      if (epoch === this.epoch) {
        this.busy.set(false);
        this.restoreFocus();
      }
    }
  }
  async selectCampaign(id: string) {
    const epoch = this.epoch;
    await this.mutate(async () => {
      this.closeDialogs();
      await firstValueFrom(this.campaignsApi.selectCampaign(id, 'body', false, this.json));
      if (epoch === this.epoch)
        await this.router.navigate(['/share'], { queryParams: { campaign: id } });
    });
  }
  navigate(mode: WorkbenchMode) {
    const target =
      mode === 'library'
        ? '/library'
        : mode === 'write'
          ? '/writing'
          : mode === 'share'
            ? '/share'
            : '/';
    void this.router.navigate([target], {
      queryParams: { ...this.route.snapshot.queryParams, mode },
    });
  }
  openName(player: CampaignPlayerData | null = null) {
    this.rememberFocus();
    this.editing.set(player);
    this.name = player?.displayName || '';
    this.nameDialog()?.nativeElement.showModal();
  }
  async saveName() {
    const name = this.name.trim();
    if (!name || name.length > 200) return;
    const player = this.editing(),
      epoch = this.epoch;
    await this.mutate(async () => {
      if (player)
        await firstValueFrom(
          this.api.renameCampaignPlayer(
            this.campaign(),
            player.id,
            { displayName: name },
            'body',
            false,
            this.json,
          ),
        );
      else
        await firstValueFrom(
          this.api.addCampaignPlayer(
            this.campaign(),
            { displayName: name },
            'body',
            false,
            this.json,
          ),
        );
      if (epoch === this.epoch) this.nameDialog()?.nativeElement.close();
    });
  }
  private updateRoster(players: CampaignPlayerData[]) {
    this.players.set(players);
    if (this.collection() !== 'group' && !players.some((p) => p.id === this.collection())) {
      this.gestures.cancel();
      this.collection.set('group');
      this.sharedCards.set([]);
      this.sharedPiles.set([]);
    }
  }
  openDelete(player: CampaignPlayerData) {
    this.rememberFocus();
    this.deleting.set(player);
    this.deleteDialog()?.nativeElement.showModal();
  }
  async deletePlayer() {
    const player = this.deleting();
    if (!player || this.busy()) return;
    const epoch = this.epoch;
    this.notice.set('');
    await this.mutate(async () => {
      try {
        const roster = await firstValueFrom(
          this.api.deleteCampaignPlayer(this.campaign(), player.id, 'body', false, this.json),
        );
        if (epoch !== this.epoch) return;
        // Ignore roster polls that started before the deletion committed.
        ++this.rosterVersion;
        this.updateRoster(roster.players);
        this.newDestinations.update((ids) => ids.filter((id) => id !== player.id));
        this.notice.set('Player deleted.');
      } finally {
        if (epoch === this.epoch) this.deleteDialog()?.nativeElement.close();
      }
    });
  }
  async activate(player: CampaignPlayerData) {
    await this.mutate(() =>
      firstValueFrom(
        this.api.setCampaignPlayerActive(
          this.campaign(),
          player.id,
          { active: !player.active },
          'body',
          false,
          this.json,
        ),
      ),
    );
  }
  async enable() {
    await this.mutate(() => firstValueFrom(this.gateway.enableGateway('body', false, this.json)));
    this.lanSettings()?.focusClose();
  }
  async disable() {
    this.endPairing();
    await this.mutate(() => firstValueFrom(this.gateway.disableGateway('body', false, this.json)));
    this.lanSettings()?.focusClose();
  }
  async manage(player: CampaignPlayerData) {
    this.rememberFocus();
    const epoch = this.epoch;
    await this.mutate(async () => {
      const result = await firstValueFrom(
        this.api.listPlayerDevices(this.campaign(), player.id, 'body', false, this.json),
      );
      if (epoch === this.epoch) {
        this.managed.set(player);
        this.devices.set(result.devices);
        this.devicesDialog()?.nativeElement.showModal();
      }
    });
  }
  openDeviceDelete(device: DeviceData) {
    this.error.set('');
    this.deletingDevice.set(device);
    this.deviceDeleteDialog()?.nativeElement.showModal();
  }
  async deleteDevice() {
    const player = this.managed();
    const device = this.deletingDevice();
    if (!player || !device) return;
    const campaign = this.campaign();
    const epoch = this.epoch;
    await this.mutate(async () => {
      const result = await firstValueFrom(
        this.api.deletePlayerDevice(campaign, player.id, device.id, 'body', false, this.json),
      );
      if (epoch !== this.epoch) return;
      ++this.rosterVersion;
      this.devices.set(result.devices);
      this.deviceDeleteDialog()?.nativeElement.close();
    });
  }
  deviceDeleteClosed() {
    const selected = this.deletingDevice();
    this.deletingDevice.set(null);
    if (selected && !this.devices().some((device) => device.id === selected.id))
      this.devicesClose()?.nativeElement.focus();
  }
  async pair(player: CampaignPlayerData, replace = false) {
    if (!this.canPair() || !player.active || this.busy()) return;
    if (!this.pairDialog()?.nativeElement.open) this.rememberFocus();
    const epoch = this.epoch,
      generation = ++this.pairEpoch,
      previous = replace ? this.pairing() : null;
    this.busy.set(true);
    this.error.set('');
    this.qr.set('');
    this.pairing.set(null);
    this.pairPlayer.set(player);
    this.pairState.set('preparing');
    if (!this.pairDialog()?.nativeElement.open) this.pairDialog()?.nativeElement.showModal();
    try {
      const result = previous
        ? await firstValueFrom(
            this.api.replacePlayerPairing(
              this.campaign(),
              player.id,
              previous.id,
              'body',
              false,
              this.json,
            ),
          )
        : await firstValueFrom(
            this.api.issuePlayerPairing(this.campaign(), player.id, 'body', false, this.json),
          );
      if (epoch !== this.epoch || generation !== this.pairEpoch) return;
      this.pairing.set(result);
      this.pairState.set('pending');
      this.now.set(Date.now());
      const qrModule = await import('qrcode');
      // CommonJS interop exposes only the default export in the development build.
      const QR = qrModule.default ?? qrModule;
      const data = await QR.toDataURL(this.link(), {
        width: 320,
        margin: 4,
        errorCorrectionLevel: 'M',
      });
      if (epoch === this.epoch && generation === this.pairEpoch) this.qr.set(data);
    } catch {
      if (epoch === this.epoch && generation === this.pairEpoch) {
        this.pairState.set('failed');
        this.error.set('Cannot prepare a pairing code. Close and retry.');
      }
    } finally {
      if (epoch === this.epoch) {
        this.busy.set(false);
        this.restoreFocus();
      }
    }
  }
  endPairing() {
    ++this.pairEpoch;
    this.pairDialog()?.nativeElement.close();
    this.pairing.set(null);
    this.qr.set('');
    this.pairPlayer.set(null);
  }
  private rememberFocus() {
    this.modalTarget =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;
  }
  private anyDialogOpen() {
    return [this.deleteDialog(), this.nameDialog(), this.devicesDialog(), this.pairDialog()].some(
      (dialog) => dialog?.nativeElement.open,
    ) || this.deliveryDialog()?.isOpen();
  }
  dialogClosed() {
    if (this.anyDialogOpen()) return;
    this.pendingFocus = true;
    this.restoreFocus();
  }
  pairClosed() {
    if (this.pairDialog()?.nativeElement.open) return;
    this.endPairing();
    this.dialogClosed();
  }
  private restoreFocus() {
    if (!this.pendingFocus || this.busy()) return;
    this.pendingFocus = false;
    const target = this.modalTarget;
    afterNextRender(
      () => {
        if (this.anyDialogOpen() || this.busy()) return;
        if (target?.isConnected && !target.matches(':disabled')) target.focus();
        else if (!this.playersDialog()?.focusClose()) this.heading()?.nativeElement.focus();
      },
      { injector: this.injector },
    );
  }
  private closeDialogs() {
    this.copyUpdateDialog()?.close();
    this.deviceDeleteDialog()?.nativeElement.close();
    this.playersDialog()?.close();
    this.lanSettings()?.close();
    this.deleteDialog()?.nativeElement.close();
    this.deliveryDialog()?.close();
    this.endPairing();
    this.nameDialog()?.nativeElement.close();
    this.devicesDialog()?.nativeElement.close();
  }
  private pickerRequest = 0;
  private async refreshPicker() {
    const session = this.session();
    if (!session) return;
    const generation = ++this.pickerRequest;
    const epoch = this.epoch;
    const result = await firstValueFrom(
      this.distribution.getSharePicker(this.campaign(), session, 'body', false, this.json),
    );
    if (epoch === this.epoch && generation === this.pickerRequest && session === this.session())
      this.items.set(result.items);
  }
  readonly artwork = (item: SharePickerCard, details = false): ArtworkSource | null => {
    const campaign = this.campaign(),
      session = this.session(),
      hash = details ? item.detailsImage : item.artwork;
    return hash && session
      ? {
          key: `${campaign}.${session}.${item.id}.${details}.${hash}`,
          load: () => this.distribution.getShareSourceImage(campaign, session, item.id, hash, details),
        }
      : null;
  }
  readonly copyRecipientName = (id: string | null) => {
    const player = this.players().find((candidate) => candidate.id === id);
    return player && !player.active ? `${player.displayName} (inactive)` : this.recipientName(id);
  }
  ngOnDestroy() {
    ++this.epoch;
    this.closeDialogs();
    clearInterval(this.timer);
    this.routeSubscription.unsubscribe();
  }
}
