import { CdkDropList } from '@angular/cdk/drag-drop';
import { CdkScrollable } from '@angular/cdk/scrolling';
import { Component, computed, input, linkedSignal, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import type { SharePickerCard } from '../../api/generated';
import type { ArtworkSource } from '../shared/artwork/artwork-image';
import { PlayingCard } from '../shared/playing-card/playing-card';
import { SharingDragSource } from './sharing-gestures';

@Component({
  selector: 'prepared-card-browser',
  imports: [CdkDropList, CdkScrollable, FormsModule, MatButtonModule, PlayingCard, SharingDragSource],
  templateUrl: './prepared-card-browser.html',
  styleUrl: './prepared-card-browser.css',
})
export class PreparedCardBrowser {
  readonly session = input('');
  readonly campaign = input('');
  readonly items = input.required<SharePickerCard[]>();
  readonly busy = input(false);
  readonly dragDisabled = input(false);
  readonly artwork = input.required<(item: SharePickerCard, details?: boolean) => ArtworkSource | null>();
  readonly recipientName = input.required<(recipient: string | null) => string>();
  readonly share = output<SharePickerCard>();
  readonly reviewCopies = output<SharePickerCard>();
  private readonly identity = computed(() => this.campaign() + '/' + this.session());
  readonly title = linkedSignal({ source: this.identity, computation: () => '' });
  readonly type = linkedSignal({ source: this.identity, computation: () => '' });
  readonly types = computed(() => [...new Set(this.items().map((item) => item.visible.type))].sort());
  readonly visibleItems = computed(() => {
    const title = this.title().toLowerCase();
    const type = this.type();
    return this.items().filter(({ visible }) =>
      visible.title.toLowerCase().includes(title) && (!type || visible.type === type),
    );
  });

  clear() {
    this.title.set('');
    this.type.set('');
  }
}
