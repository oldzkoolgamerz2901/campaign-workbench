import { Injectable, inject } from '@angular/core';
import { DisplayItem } from './live-content';
import { PreparedArtworkControllerService, ArtworkControllerService } from '../../api/generated';
import { ArtworkSource } from '../shared/artwork/artwork-image';

@Injectable({ providedIn: 'root' })
export class PreparedArtwork {
  private readonly drafts = inject(ArtworkControllerService);
  private readonly api = inject(PreparedArtworkControllerService);
  item(
    campaign: string,
    session: string,
    item: DisplayItem,
    variant: 'DISPLAY' | 'THUMBNAIL' = 'DISPLAY',
  ): ArtworkSource | null {
    return item.image && campaign && session
      ? {
          key: `prepared:${campaign}:${session}:${item.id}:${item.image.hash}:${variant}`,
          load: () =>
            item.workingDraft
              ? this.drafts.getDraftArtwork(campaign, item.workingDraft, variant)
              : this.api.getPreparedArtwork(campaign, session, item.id, variant),
        }
      : null;
  }
  details(campaign: string, session: string, item: DisplayItem): ArtworkSource | null {
    return item.detailsImage && campaign && session
      ? {
          key: `prepared-details:${campaign}:${session}:${item.id}:${item.detailsImage.hash}`,
          load: () =>
            item.workingDraft
              ? this.drafts.getDraftDetailsImage(campaign, item.workingDraft, 'DISPLAY')
              : this.api.getPreparedDetailsImage(campaign, session, item.id, 'DISPLAY'),
        }
      : null;
  }
}
