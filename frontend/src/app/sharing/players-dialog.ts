import { Component, ElementRef, input, output, viewChild } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { ActionMenu } from '../shared/action-menu/action-menu';
import type { CampaignPlayerData } from '../../api/generated';

@Component({
  selector: 'share-players-dialog',
  imports: [MatButtonModule, ActionMenu],
  templateUrl: './players-dialog.html',
  styleUrl: './share-admin-dialog.css',
})
export class PlayersDialog {
  readonly players = input.required<CampaignPlayerData[]>();
  readonly busy = input.required<boolean>();
  readonly canPair = input.required<boolean>();
  readonly error = input.required<string>();
  readonly nameRequested = output<CampaignPlayerData | null>();
  readonly pairRequested = output<CampaignPlayerData>();
  readonly activeRequested = output<CampaignPlayerData>();
  readonly devicesRequested = output<CampaignPlayerData>();
  readonly deleteRequested = output<CampaignPlayerData>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly closeButton = viewChild.required('closeButton', { read: ElementRef<HTMLButtonElement> });

  open() {
    this.dialog().nativeElement.showModal();
  }

  close() {
    this.dialog().nativeElement.close();
  }

  focusClose() {
    if (!this.dialog().nativeElement.open) return false;
    this.closeButton().nativeElement.focus();
    return true;
  }
}
