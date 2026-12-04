import { SessionConfiguration } from '../models/session.model';

const LABELS: Record<string, string> = {
  EASY: 'Easy',
  INTERMEDIATE: 'Intermediate',
  ADVANCED: 'Advanced',
  OPENING: 'Opening',
  MIDDLEGAME: 'Middlegame',
  ENDGAME: 'Endgame',
};

/** "Tactical, Positional · Advanced · All phases" for a stored session configuration. */
export function describeConfiguration(config: SessionConfiguration | null | undefined): string {
  if (!config) return '';
  const categories = config.categories.length
    ? config.categories.map((c) => c.name).join(', ')
    : 'All categories';
  const difficulty = config.difficulty ? LABELS[config.difficulty] : 'All levels';
  const phase = config.gamePhase ? LABELS[config.gamePhase] : 'All phases';
  return `${categories} · ${difficulty} · ${phase}`;
}
