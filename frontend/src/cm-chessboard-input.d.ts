// Move-input API of cm-chessboard 8.x. Merged into the declarations in cm-chessboard.d.ts.
declare module 'cm-chessboard' {
  export const INPUT_EVENT_TYPE: {
    readonly moveInputStarted: string;
    readonly validateMoveInput: string;
    readonly moveInputCanceled: string;
    readonly moveInputFinished: string;
    readonly movingOverSquare: string;
  };

  export interface Chessboard {
    /** Return true from the handler to accept a started or validated move, false to reject it. */
    enableMoveInput(
      eventHandler: (event: {
        type: string;
        squareFrom?: string;
        squareTo?: string;
      }) => boolean | void,
      color?: string,
    ): void;
    disableMoveInput(): void;
  }
}
