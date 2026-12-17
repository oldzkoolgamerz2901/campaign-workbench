import {
  Component,
  ElementRef,
  afterRenderEffect,
  effect,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { LibraryState } from './library-state';

@Component({
  selector: 'campaign-controls',
  imports: [FormsModule, MatButtonModule],
  templateUrl: './campaign-controls.html',
  styleUrl: './campaign-controls.css',
})
export class CampaignControls {
  readonly state = inject(LibraryState);
  readonly ready = input(true);
  readonly opened = input.required<boolean>();
  readonly close = output<void>();
  readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  readonly view = signal<'management' | 'registration' | 'rules'>('management');
  readonly busy = signal(false);
  readonly problem = signal('');
  readonly registeredCampaign = signal<string | null>(null);
  name = '';
  directory = '';
  includes = '';
  excludes = '';

  constructor() {
    let previousView = this.view();
    afterRenderEffect({
      write: () => {
        const dialog = this.dialog().nativeElement;
        const view = this.view();
        if (this.opened()) {
          if (!dialog.open) dialog.showModal();
          if (view !== previousView) {
            const target = view === 'management'
              ? '[data-open="' + previousView + '"]'
              : view === 'registration' ? '[name="name"]' : '[name="includes"]';
            dialog.querySelector<HTMLElement>(target)?.focus();
          }
        } else if (dialog.open) {
          dialog.close();
        }
        previousView = view;
      },
    });
    let selectedId: string | undefined;
    effect(() => {
      const id = this.state.selected()?.id;
      if (id !== selectedId) {
        if (this.view() === 'rules') this.showManagement();
        selectedId = id;
      }
    });
  }

  showManagement() {
    this.problem.set('');
    this.view.set('management');
  }

  closed() {
    this.showManagement();
    this.close.emit();
  }

  openRegistration() {
    this.problem.set('');
    this.registeredCampaign.set(null);
    this.name = '';
    this.directory = '';
    this.view.set('registration');
  }

  async register() {
    if (!this.ready() || this.busy() || !this.name.trim() || !this.directory.trim()) return;
    this.busy.set(true);
    this.problem.set('');
    try {
      const registered = this.registeredCampaign();
      const result = registered
        ? { campaign: null, problem: await this.state.selectRegistered(registered) }
        : await this.state.register(this.name.trim(), this.directory.trim());
      if (result.campaign) this.registeredCampaign.set(result.campaign.id);
      if (result.problem) this.problem.set(result.problem);
      else this.showManagement();
    } finally {
      this.busy.set(false);
    }
  }

  editRules() {
    const campaign = this.state.selected();
    if (!campaign || !this.ready()) return;
    this.includes = campaign.includes.join('\n');
    this.excludes = campaign.excludes.join('\n');
    this.problem.set('');
    this.view.set('rules');
  }

  async saveRules() {
    if (!this.ready() || this.busy()) return;
    this.busy.set(true);
    this.problem.set('');
    try {
      await this.state.configure(this.includes, this.excludes);
      this.problem.set(this.state.error());
    } finally {
      this.busy.set(false);
    }
  }
}
