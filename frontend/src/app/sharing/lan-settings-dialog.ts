import { Component, ElementRef, input, output, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import type { GatewayAccess } from '../../api/generated';

@Component({
  selector: 'share-lan-settings-dialog',
  imports: [FormsModule, MatButtonModule],
  templateUrl: './lan-settings-dialog.html',
  styleUrl: './share-admin-dialog.css',
})
export class LanSettingsDialog {
  readonly access = input.required<GatewayAccess | null>();
  readonly address = input.required<string>();
  readonly busy = input.required<boolean>();
  readonly error = input.required<string>();
  readonly enable = output<void>();
  readonly disable = output<void>();
  readonly addressChanged = output<string>();
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly closeButton = viewChild.required('closeButton', { read: ElementRef<HTMLButtonElement> });

  open() {
    this.dialog().nativeElement.showModal();
  }

  close() {
    this.dialog().nativeElement.close();
  }

  focusClose() {
    if (this.dialog().nativeElement.open) this.closeButton().nativeElement.focus();
  }
}
