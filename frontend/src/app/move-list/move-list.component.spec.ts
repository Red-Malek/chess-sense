import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MoveListComponent } from './move-list.component';

describe('MoveListComponent', () => {
  let fixture: ComponentFixture<MoveListComponent>;

  // Angular strips the whitespace between the cells, so join the cell texts explicitly.
  const rows = () =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('li.row')).map((li) =>
      Array.from(li.querySelectorAll('span'))
        .map((cell) => (cell.textContent ?? '').trim())
        .filter(Boolean)
        .join(' '),
    );

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [MoveListComponent] }).compileComponents();
    fixture = TestBed.createComponent(MoveListComponent);
  });

  it('shows the empty text when there are no moves', async () => {
    fixture.componentRef.setInput('emptyText', 'Make a move.');
    await fixture.whenStable();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Make a move.');
    expect(rows()).toEqual([]);
  });

  it('pairs White and Black moves per row', async () => {
    fixture.componentRef.setInput('moves', ['e4', 'e5', 'Nf3']);
    await fixture.whenStable();
    expect(rows()).toEqual(['1. e4 e5', '2. Nf3']);
  });

  it('starts with a placeholder when Black moves first, numbered from the given move', async () => {
    fixture.componentRef.setInput('moves', ['Qxd4', 'Nc3']);
    fixture.componentRef.setInput('blackFirst', true);
    fixture.componentRef.setInput('firstMoveNumber', 12);
    await fixture.whenStable();
    expect(rows()).toEqual(['12. … Qxd4', '13. Nc3']);
  });

  it('highlights only the last move', async () => {
    fixture.componentRef.setInput('moves', ['e4', 'e5', 'Nf3']);
    await fixture.whenStable();
    const last = (fixture.nativeElement as HTMLElement).querySelectorAll('.ply.last');
    expect(last).toHaveLength(1);
    expect(last[0].textContent?.trim()).toBe('Nf3');
  });
});
