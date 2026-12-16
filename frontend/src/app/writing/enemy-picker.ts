import {
  AfterViewInit,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { EnemySummary, WritingControllerService } from '../../api/generated';

@Component({
  selector: 'enemy-picker',
  imports: [MatButtonModule],
  template: `
    <dialog #dialog aria-labelledby="enemy-title" (close)="cancelled.emit()">
      <h2 id="enemy-title">Enemy library</h2>
      <input
        type="search"
        autofocus
        aria-label="Search enemies"
        placeholder="Search by name…"
        (input)="search($any($event.target).value)"
      />
      @if (failed()) {
        <p role="alert">Could not load the enemy library. Close and reopen it to retry.</p>
      } @else if (!enemies()) {
        <p role="status">Loading enemies…</p>
      } @else if (!matches().length) {
        <p role="status">No names match your search.</p>
      } @else {
        <select size="9" aria-label="Enemies" (change)="selected.set($any($event.target).value)">
          @for (enemy of matches(); track enemy.id) {
            <option [value]="enemy.id" [selected]="selected() === enemy.id">
              {{ enemy.name }}
            </option>
          }
        </select>
      }
      <footer>
        <button matButton type="button" (click)="dialog.close()">Cancel</button>
        <button matButton="filled" type="button" [disabled]="!selected()" (click)="choose()">
          Select
        </button>
      </footer>
    </dialog>
  `,
  styles: `
    dialog {
      width: min(25rem, 80vw);
      background: var(--panel);
      color: var(--ink);
      border: 1px solid var(--line);
      border-radius: 0.75rem;
      padding: 1.25rem;
    }
    dialog::backdrop {
      background: #08160fba;
    }
    h2 {
      font:
        1.5rem Georgia,
        serif;
      margin: 0 0 1rem;
    }
    input,
    select {
      width: 100%;
    }
    select {
      margin-top: 0.75rem;
      padding: 0.25rem;
      height: min(20rem, 48dvh);
    }
    option {
      padding: 0.45rem;
      cursor: pointer;
    }
    option:checked {
      background: #45614c;
      color: white;
    }
    footer {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
      margin-top: 1rem;
    }
  `,
})
export class EnemyPicker implements AfterViewInit {
  readonly campaign = input.required<string>();
  readonly chosen = output<EnemySummary>();
  readonly cancelled = output<void>();
  readonly enemies = signal<EnemySummary[] | null>(null);
  readonly selected = signal('');
  readonly failed = signal(false);
  private readonly query = signal('');
  readonly matches = computed(() =>
    (this.enemies() ?? []).filter((e) => e.name.toLowerCase().includes(this.query())),
  );
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly api = inject(WritingControllerService);
  private readonly destroy = inject(DestroyRef);

  ngAfterViewInit() {
    this.dialog().nativeElement.showModal();
    this.api
      .listEnemies(this.campaign(), 'body', false, { httpHeaderAccept: 'application/json' })
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: (result) => this.enemies.set(result.enemies),
        error: () => this.failed.set(true),
      });
  }
  search(value: string) {
    this.selected.set('');
    this.query.set(value.trim().toLowerCase());
  }
  choose() {
    const enemy = this.matches().find((e) => e.id === this.selected());
    if (enemy) {
      this.dialog().nativeElement.close();
      this.chosen.emit(enemy);
    }
  }
}
