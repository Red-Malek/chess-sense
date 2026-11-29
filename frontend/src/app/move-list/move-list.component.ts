import { Component, computed, input } from '@angular/core';

interface MoveRow {
  number: number;
  white: string;
  black: string | null;
  whiteIsLast: boolean;
  blackIsLast: boolean;
}

/** Shows a line in standard notation, two plies per row, with the last move highlighted. */
@Component({
  selector: 'app-move-list',
  templateUrl: './move-list.component.html',
  styleUrl: './move-list.component.css',
})
export class MoveListComponent {
  /** Moves in standard algebraic notation, in order. */
  readonly moves = input<readonly string[]>([]);
  readonly firstMoveNumber = input(1);
  /** True when the first move in the list is Black's. */
  readonly blackFirst = input(false);
  readonly emptyText = input('No moves yet.');

  protected readonly rows = computed<MoveRow[]>(() => {
    const sans = this.moves();
    const rows: MoveRow[] = [];
    let number = this.firstMoveNumber();
    let i = 0;
    if (this.blackFirst() && sans.length > 0) {
      rows.push({
        number: number++,
        white: '…',
        black: sans[0],
        whiteIsLast: false,
        blackIsLast: sans.length === 1,
      });
      i = 1;
    }
    for (; i < sans.length; i += 2) {
      rows.push({
        number: number++,
        white: sans[i],
        black: sans[i + 1] ?? null,
        whiteIsLast: i === sans.length - 1,
        blackIsLast: i + 1 === sans.length - 1,
      });
    }
    return rows;
  });
}
