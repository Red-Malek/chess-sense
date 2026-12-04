import { Directive, ElementRef, afterNextRender, inject, input } from '@angular/core';

/** Focuses its element once it is rendered, e.g. the first field of a form: <input appAutofocus>. */
@Directive({ selector: '[appAutofocus]' })
export class AutofocusDirective {
  /** Set to false to switch the behaviour off: [appAutofocus]="false". */
  readonly appAutofocus = input<boolean | ''>(true);

  constructor() {
    const element = inject<ElementRef<HTMLElement>>(ElementRef);
    afterNextRender(() => {
      if (this.appAutofocus() !== false) element.nativeElement.focus();
    });
  }
}
