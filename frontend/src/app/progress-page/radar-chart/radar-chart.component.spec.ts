import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RadarAxis } from './radar-axes';
import { RadarChartComponent } from './radar-chart.component';

const axis = (label: string, accuracy: number | null, confidence: number | null, count: number): RadarAxis => ({
  label,
  accuracy,
  confidence,
  count,
});

describe('RadarChartComponent', () => {
  let fixture: ComponentFixture<RadarChartComponent>;
  const el = () => fixture.nativeElement as HTMLElement;

  async function show(axes: RadarAxis[], minimumPerGroup = 5) {
    fixture.componentRef.setInput('axes', axes);
    fixture.componentRef.setInput('minimumPerGroup', minimumPerGroup);
    await fixture.whenStable();
  }

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [RadarChartComponent] });
    fixture = TestBed.createComponent(RadarChartComponent);
  });

  it('draws one spoke, label and dot per group', async () => {
    await show([axis('Tactical', 70, 80, 10), axis('Positional', 50, 60, 8), axis('Defensive', 90, 85, 6)]);

    expect(el().querySelectorAll('line.spoke').length).toBe(3);
    expect(el().querySelectorAll('.axis-name').length).toBe(3);
    expect(el().querySelectorAll('circle.dot').length).toBe(3);
    expect(el().querySelectorAll('polygon.ring').length).toBe(4);
    expect(el().textContent).toContain('Tactical');
    expect(el().textContent).toContain('70% right · 10 answers');
  });

  it('places a 100% value on the outer ring and 0% at the centre', async () => {
    await show([axis('A', 100, 100, 9), axis('B', 0, 0, 9), axis('C', 0, 0, 9)]);

    const dot = el().querySelector('circle.dot')!;
    // the first spoke points straight up from the centre (220, 190), 120 units long
    expect(Number(dot.getAttribute('cx'))).toBeCloseTo(220, 1);
    expect(Number(dot.getAttribute('cy'))).toBeCloseTo(70, 1);
  });

  it('draws no dot for a group without answers and fades groups with few answers', async () => {
    await show([axis('A', 80, 90, 10), axis('B', null, null, 0), axis('C', 40, 70, 2)]);

    expect(el().querySelectorAll('circle.dot').length).toBe(2);
    expect(el().querySelectorAll('circle.dot.thin').length).toBe(1);
    expect(el().textContent).toContain('no answers yet');
    expect(el().textContent).toContain('2 answers');
  });

  it('asks for more groups when fewer than three exist', async () => {
    await show([axis('A', 80, 90, 10), axis('B', 60, 70, 9)]);

    expect(el().querySelector('svg')).toBeNull();
    expect(el().textContent).toContain('at least three different groups');
  });

  it('describes the data for screen readers', async () => {
    await show([axis('A', 80, 90, 10), axis('B', null, null, 0), axis('C', 40, 70, 7)]);

    const label = el().querySelector('svg')!.getAttribute('aria-label')!;
    expect(label).toContain('A: 80% right, 90% confident');
    expect(label).toContain('B: no answers');
  });
});
