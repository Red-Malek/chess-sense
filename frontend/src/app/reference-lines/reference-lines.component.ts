import { Component, computed, input, output } from '@angular/core';
import { LineStatus, ReferenceLineView } from '../models/session.model';
import { MoveListComponent } from '../move-list/move-list.component';

/**
 * Shows the outcome of the player's line and the accepted reference lines, revealed after
 * submission. Selecting a line asks the parent to preview it on the board.
 */
@Component({
  selector: 'app-reference-lines',
  imports: [MoveListComponent],
  templateUrl: './reference-lines.component.html',
  styleUrl: './reference-lines.component.css',
})
export class ReferenceLinesComponent {
  readonly status = input.required<LineStatus>();
  readonly lines = input<readonly ReferenceLineView[]>([]);
  readonly matchedIndex = input<number | null>(null);
  readonly firstMoveNumber = input(1);
  readonly blackFirst = input(false);
  /** Index of the line currently previewed on the board, or null for the player's own line. */
  readonly selected = input<number | null>(null);

  /** Emits a reference line index to preview, or null to go back to the player's line. */
  readonly preview = output<number | null>();

  protected readonly statusText = computed(() => {
    switch (this.status()) {
      case 'ACCEPTED':
        return `Your line matches accepted line ${(this.matchedIndex() ?? 0) + 1}.`;
      case 'NOT_ACCEPTED':
        return 'Your line does not match any accepted reference line.';
      default:
        return 'You did not submit a calculation line.';
    }
  });

  protected sans(line: ReferenceLineView): string[] {
    return line.moves.map((m) => m.san);
  }

  protected toggle(index: number): void {
    this.preview.emit(this.selected() === index ? null : index);
  }
}
