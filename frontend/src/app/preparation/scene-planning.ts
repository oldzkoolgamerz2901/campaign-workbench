import { Component, computed, inject, input, output } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import {
  PreparedItemData,
  SessionData,
} from '../../api/generated';
import { SessionState } from './session-state';

@Component({
  selector: 'preparation-planning',
  imports: [MatButtonModule],
  template: `
    @if (state.error()) {
      <button matButton [disabled]="disabled()" (click)="state.reload()">
        Reload saved session
      </button>
    }
    @if (planning() && validScene()) {
      <section aria-label="Scene planning">
        <h3>Related prepared cards</h3>
        <p>Link cards already in this session. They appear in preparation order during Play.</p>
        @for (card of session().items; track card.id) {
          @if (card.id !== item().id) {
            <div class="scene-target">
              <button
                matButton
                [disabled]="disabled()"
                [attr.aria-pressed]="linked(card.id)"
                (click)="state.changeSceneLink(item().id, card.id, !linked(card.id))"
              >
                {{ linked(card.id) ? 'Unlink: ' : 'Link: ' }}{{ card.title }}
              </button>
              @if (linked(card.id)) {
                <button matButton (click)="inspect.emit(card.id)">
                  Read related: {{ card.title }}
                </button>
              }
            </div>
          }
        }
        @if (session().items.length < 2) {
          <p>Add other cards from Library before linking them.</p>
        }
      </section>
    }
  `,
  styles: `
    :host {
      display: block;
    }
    .scene-target {
      display: flex;
      flex-wrap: wrap;
      gap: 0.4rem;
      border-bottom: 1px solid #94896c;
      padding: 0.4rem 0;
    }
    [aria-pressed='true'] {
      background: #d4ceb7;
    }
  `,
})
export class ScenePlanning {
  readonly state = inject(SessionState);
  readonly session = input.required<SessionData>();
  readonly item = input.required<PreparedItemData>();
  readonly planning = input(false);
  readonly disabled = input(false);
  readonly inspect = output<string>();
  readonly validScene = computed(
    () =>
      this.item().capturedSource?.classification?.metadata?.type === 'scene' &&
      !this.item().capturedSource?.classification?.issues?.some((i) => i.severity === 'error'),
  );
  linked(id: string) {
    return this.session().sceneLinks.some((l) => l.scene === this.item().id && l.item === id);
  }
}
