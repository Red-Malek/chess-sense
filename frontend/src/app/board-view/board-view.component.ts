import {
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  effect,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { COLOR, Chessboard, INPUT_EVENT_TYPE } from 'cm-chessboard';

interface MoveInputEvent {
  type: string;
  squareFrom?: string;
  squareTo?: string;
}

@Component({
  selector: 'app-board-view',
  templateUrl: './board-view.component.html',
  styleUrl: './board-view.component.css',
})
export class BoardViewComponent {
  readonly fen = input.required<string>();
  readonly orientation = input<'white' | 'black'>('white');
  /** When true the player can move pieces; every move is checked by tryMove. */
  readonly interactive = input(false);
  /**
   * Called with the squares of a move the player tries. It must return true when the move is
   * legal and has been applied (the parent then passes the new FEN back in), false to reject it.
   */
  readonly tryMove = input<(from: string, to: string) => boolean>(() => false);

  private readonly host = viewChild.required<ElementRef<HTMLElement>>('host');
  private board?: Chessboard;
  private inputEnabled = false;

  private readonly onMoveInput = (event: MoveInputEvent): boolean | undefined => {
    switch (event.type) {
      case INPUT_EVENT_TYPE.moveInputStarted:
        return true;
      case INPUT_EVENT_TYPE.validateMoveInput:
        return (
          !!event.squareFrom && !!event.squareTo && this.tryMove()(event.squareFrom, event.squareTo)
        );
      default:
        return undefined;
    }
  };

  constructor() {
    afterNextRender(() => {
      this.board = new Chessboard(this.host().nativeElement, {
        position: this.fen(),
        orientation: this.colorOf(this.orientation()),
        assetsUrl: '/assets/cm-chessboard/',
        style: { showCoordinates: true, pieces: { file: 'pieces/standard.svg' } },
      });
      this.syncInput(this.interactive());
    });

    effect(() => {
      const fen = this.fen();
      void this.board?.setPosition(fen);
    });

    effect(() => {
      const orientation = this.orientation();
      void this.board?.setOrientation(this.colorOf(orientation));
    });

    effect(() => {
      this.syncInput(this.interactive());
    });

    inject(DestroyRef).onDestroy(() => this.board?.destroy());
  }

  private syncInput(interactive: boolean): void {
    if (!this.board || interactive === this.inputEnabled) return;
    if (interactive) {
      this.board.enableMoveInput(this.onMoveInput);
    } else {
      this.board.disableMoveInput();
    }
    this.inputEnabled = interactive;
  }

  private colorOf(orientation: 'white' | 'black'): string {
    return orientation === 'white' ? COLOR.white : COLOR.black;
  }
}
