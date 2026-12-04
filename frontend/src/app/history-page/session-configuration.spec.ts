import { describeConfiguration } from './session-configuration';

describe('describeConfiguration', () => {
  it('describes open filters', () => {
    expect(describeConfiguration({ categories: [], difficulty: null, gamePhase: null })).toBe(
      'All categories · All levels · All phases',
    );
  });

  it('lists chosen filters', () => {
    expect(
      describeConfiguration({
        categories: [
          { id: 1, name: 'Positional', description: null },
          { id: 2, name: 'Tactical', description: null },
        ],
        difficulty: 'ADVANCED',
        gamePhase: 'ENDGAME',
      }),
    ).toBe('Positional, Tactical · Advanced · Endgame');
  });

  it('is empty without a configuration', () => {
    expect(describeConfiguration(undefined)).toBe('');
  });
});
