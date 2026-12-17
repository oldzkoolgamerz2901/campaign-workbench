import { DOCUMENT } from '@angular/common';
import { DestroyRef, Directive, ElementRef, Injectable, inject } from '@angular/core';
import { MatMenuTrigger } from '@angular/material/menu';

interface OpenMenu {
  contains(event: Event): boolean;
  dismiss(restoreFocus: boolean): void;
  native?: boolean;
}

@Injectable({ providedIn: 'root' })
class ActionMenuCoordinator {
  private readonly document = inject(DOCUMENT);
  private active?: OpenMenu;
  private listeners?: AbortController;

  open(menu: OpenMenu) {
    if (this.active === menu) return;
    this.active?.dismiss(false);
    this.active = menu;
    this.listeners = new AbortController();
    const options = { capture: true, signal: this.listeners.signal };
    this.document.addEventListener('pointerdown', this.outside, options);
    this.document.addEventListener('click', this.outside, options);
    this.document.addEventListener('keydown', this.escape, options);
  }

  closed(menu: OpenMenu) {
    if (this.active !== menu) return;
    this.active = undefined;
    this.listeners?.abort();
  }

  private readonly outside = (event: Event) => {
    const menu = this.active;
    if (menu && !menu.native && !menu.contains(event)) menu.dismiss(false);
  };

  private readonly escape = (event: KeyboardEvent) => {
    const menu = this.active;
    if (!menu || menu.native || event.key !== 'Escape' || event.defaultPrevented) return;
    event.preventDefault();
    event.stopPropagation();
    menu.dismiss(true);
  };
}

@Directive({
  selector: 'details[workbenchActionMenu]',
  exportAs: 'workbenchActionMenu',
  host: { '(click)': 'toggleFromSummary($event)' },
})
export class ActionMenu {
  private readonly details = inject<ElementRef<HTMLDetailsElement>>(ElementRef).nativeElement;
  private readonly coordinator = inject(ActionMenuCoordinator);
  private readonly menu: OpenMenu = {
    contains: (event) => event.composedPath().includes(this.details),
    dismiss: (restoreFocus) => this.close(restoreFocus),
  };

  constructor() {
    inject(DestroyRef).onDestroy(() => this.coordinator.closed(this.menu));
  }

  toggleFromSummary(event: MouseEvent) {
    const summary = this.details.querySelector('summary');
    if (!summary || !event.composedPath().includes(summary)) return;
    event.preventDefault();
    if (this.details.open) {
      this.close(false);
    } else {
      this.coordinator.open(this.menu);
      this.details.open = true;
    }
  }

  select() {
    this.close(true);
  }

  private close(restoreFocus: boolean) {
    this.details.open = false;
    this.coordinator.closed(this.menu);
    if (restoreFocus) this.details.querySelector('summary')?.focus({ preventScroll: true });
  }
}

@Directive({ selector: '[matMenuTriggerFor][workbenchActionMenu]' })
export class MaterialActionMenu {
  private readonly trigger = inject(MatMenuTrigger, { self: true });
  private readonly button = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly coordinator = inject(ActionMenuCoordinator);
  private readonly menu: OpenMenu = {
    contains: (event) => {
      const path = event.composedPath();
      const panelId = this.trigger.menu?.panelId;
      return path.includes(this.button) || (!!panelId && path.some(
        (target) => target instanceof HTMLElement && target.id === panelId,
      ));
    },
    dismiss: (restoreFocus) => {
      const previous = this.trigger.restoreFocus;
      this.trigger.restoreFocus = restoreFocus;
      this.trigger.closeMenu();
      this.trigger.restoreFocus = previous;
    },
  };

  constructor() {
    const opened = this.trigger.menuOpened.subscribe(() => this.coordinator.open(this.menu));
    const closed = this.trigger.menuClosed.subscribe(() => this.coordinator.closed(this.menu));
    inject(DestroyRef).onDestroy(() => {
      opened.unsubscribe();
      closed.unsubscribe();
      this.coordinator.closed(this.menu);
    });
  }
}

@Directive({
  selector: '[popover][workbenchActionPopover]',
  host: { '(beforetoggle)': 'toggle($event)' },
})
export class NativeActionPopover {
  private readonly popover = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly coordinator = inject(ActionMenuCoordinator);
  private readonly menu: OpenMenu = {
    contains: () => false,
    dismiss: () => this.popover.hidePopover(),
    native: true,
  };

  constructor() {
    inject(DestroyRef).onDestroy(() => this.coordinator.closed(this.menu));
  }

  toggle(event: ToggleEvent) {
    if (event.newState === 'open') this.coordinator.open(this.menu);
    else this.coordinator.closed(this.menu);
  }
}
