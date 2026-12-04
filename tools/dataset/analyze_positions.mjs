#!/usr/bin/env node
// Engine analysis of candidate positions with Stockfish (npm package "stockfish", WASM build).
//
// Every position is analysed with the SAME settings so results are comparable:
//   fixed depth, MultiPV, one thread, fixed hash, cleared between positions (ucinewgame).
// The raw output (engine name, settings, score and principal variation of every line) is
// written to a JSON file that build_dataset.py reads. Nothing here decides a verdict on its
// own: build_dataset.py compares the engine score with the curated verdict, and a human
// reviewer approves the result.
//
// Usage (from the repository root):
//   cd tools/dataset && npm install           # installs stockfish (GPL-3.0) locally, not committed
//   node analyze_positions.mjs --in positions.json --out engine-analysis.json --depth 20 --multipv 3
//   node analyze_positions.mjs --only lucena   # re-analyse selected ids, keep the others
//   node analyze_positions.mjs --check-lines --line-depth 18
//       also analyses the position at the END of every reference line in positions.json, so
//       build_dataset.py can check that each accepted line keeps the reference verdict.
//       Add --lines-only to skip the (slower) analysis of the positions themselves.
import { spawn } from 'node:child_process';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { createRequire } from 'node:module';
import { Chess } from 'chess.js';

const require = createRequire(import.meta.url);

function arg(name, fallback) {
  const i = process.argv.indexOf(`--${name}`);
  return i >= 0 ? process.argv[i + 1] : fallback;
}

const input = arg('in', 'positions.json');
const output = arg('out', 'engine-analysis.json');
const depth = Number(arg('depth', '20'));
const multipv = Number(arg('multipv', '3'));
const hashMb = Number(arg('hash', '64'));
const only = arg('only', null)?.split(',');
const parallel = Number(arg('parallel', '1'));
const checkLines = process.argv.includes('--check-lines');
const lineDepth = Number(arg('line-depth', '18'));
const linesOnly = process.argv.includes('--lines-only');

const enginePath = require('stockfish/scripts/findEngine.js')('single');

/** Starts one engine process and returns helpers to talk UCI with it. */
function startEngine() {
  const proc = spawn(process.execPath, [enginePath], { stdio: ['pipe', 'pipe', 'inherit'] });
  let buffer = '';
  const listeners = [];
  proc.stdout.on('data', (chunk) => {
    buffer += chunk.toString();
    let nl;
    while ((nl = buffer.indexOf('\n')) >= 0) {
      const line = buffer.slice(0, nl).trim();
      buffer = buffer.slice(nl + 1);
      for (const l of [...listeners]) l(line);
    }
  });
  const send = (cmd) => proc.stdin.write(cmd + '\n');
  const waitFor = (predicate, onLine = () => {}) =>
    new Promise((resolve) => {
      const l = (line) => {
        onLine(line);
        if (predicate(line)) {
          listeners.splice(listeners.indexOf(l), 1);
          resolve(line);
        }
      };
      listeners.push(l);
    });
  return { proc, send, waitFor };
}

/** Parses "info depth 20 ... multipv 2 score cp -35 ... pv e2e4 e7e5". */
function parseInfo(line) {
  if (!line.startsWith('info ') || !line.includes(' pv ') || !line.includes(' multipv ')) return null;
  const t = line.split(/\s+/);
  const get = (key) => t[t.indexOf(key) + 1];
  const scoreType = get('score');
  const scoreValue = Number(t[t.indexOf('score') + 2]);
  if (t.includes('lowerbound') || t.includes('upperbound')) return null;
  return {
    depth: Number(get('depth')),
    multipv: Number(get('multipv')),
    scoreCp: scoreType === 'cp' ? scoreValue : null,
    mate: scoreType === 'mate' ? scoreValue : null,
    pv: t.slice(t.indexOf('pv') + 1),
  };
}

/** Plays SAN or UCI moves with chess.js and returns the UCI list and the final position. */
function playLine(fen, moves) {
  const chess = new Chess(fen);
  const uci = [];
  for (const text of moves) {
    const m = /^[a-h][1-8][a-h][1-8][qrbn]?$/i.test(text)
      ? chess.move({ from: text.slice(0, 2).toLowerCase(), to: text.slice(2, 4).toLowerCase(), promotion: text[4]?.toLowerCase() })
      : chess.move(text);
    uci.push(m.from + m.to + (m.promotion ?? ''));
  }
  return { uci, chess };
}

/** Score of the position at the end of a reference line (White's point of view). */
async function analyseLineEnd(engine, fen, moves) {
  const { uci, chess } = playLine(fen, moves);
  const end = chess.fen();
  if (chess.isCheckmate()) {
    // the side to move is mated: the side that just moved has mated
    // sign tells who mates: White to move and mated -> Black has won
    return { moves: uci, fen: end, depth: 0, scoreCpWhite: null, mateWhite: chess.turn() === 'w' ? -1 : 1, checkmate: true };
  }
  if (chess.isDraw()) {
    return { moves: uci, fen: end, depth: 0, scoreCpWhite: 0, mateWhite: null, draw: true };
  }
  const r = await analyse(engine, end, lineDepth, 1);
  const best = r.lines[0];
  return { moves: uci, fen: end, depth: best.depth, scoreCpWhite: best.scoreCpWhite, mateWhite: best.mateWhite };
}

async function analyse(engine, fen, searchDepth = depth, pvCount = multipv) {
  const whiteToMove = fen.split(' ')[1] === 'w';
  const byDepth = new Map(); // depth -> multipv -> line
  engine.send('ucinewgame');
  engine.send('isready');
  await engine.waitFor((l) => l === 'readyok');
  engine.send(`setoption name MultiPV value ${pvCount}`);
  engine.send(`position fen ${fen}`);
  engine.send(`go depth ${searchDepth}`);
  await engine.waitFor(
    (l) => l.startsWith('bestmove'),
    (l) => {
      const info = parseInfo(l);
      if (!info) return;
      if (!byDepth.has(info.depth)) byDepth.set(info.depth, new Map());
      byDepth.get(info.depth).set(info.multipv, info);
    },
  );
  // Scores are reported from the side to move; store them from White's point of view.
  const white = (info) => ({
    multipv: info.multipv,
    depth: info.depth,
    scoreCpWhite: info.scoreCp === null ? null : whiteToMove ? info.scoreCp : -info.scoreCp,
    mateWhite: info.mate === null ? null : whiteToMove ? info.mate : -info.mate,
    pv: info.pv,
  });
  const depths = [...byDepth.keys()].sort((a, b) => a - b);
  const finalDepth = depths[depths.length - 1];
  const lines = [...byDepth.get(finalDepth).values()].sort((a, b) => a.multipv - b.multipv).map(white);
  // the best line a few plies shallower, to see whether the evaluation is stable
  const earlier = depths.filter((d) => d <= finalDepth - 6).pop();
  const shallow = earlier && byDepth.get(earlier).has(1) ? white(byDepth.get(earlier).get(1)) : null;
  return { lines, shallow };
}

async function main() {
  const positions = JSON.parse(readFileSync(input, 'utf8'));
  const previous = existsSync(output) ? JSON.parse(readFileSync(output, 'utf8')) : { results: {} };
  const todo = linesOnly ? [] : positions.filter((p) => !only || only.includes(p.id));

  const engines = Array.from({ length: Math.max(1, parallel) }, startEngine);
  let engineName = 'unknown';
  for (const engine of engines) {
    engine.send('uci');
    const idLine = await engine.waitFor((l) => l === 'uciok', (l) => {
      if (l.startsWith('id name ')) engineName = l.slice('id name '.length);
    });
    void idLine;
    engine.send('setoption name Threads value 1');
    engine.send(`setoption name Hash value ${hashMb}`);
    engine.send(`setoption name MultiPV value ${multipv}`);
  }

  const results = { ...previous.results };
  const lineChecks = { ...(previous.lineChecks ?? {}) };
  let next = 0;
  await Promise.all(
    engines.map(async (engine) => {
      while (next < todo.length) {
        const p = todo[next++];
        const started = Date.now();
        results[p.id] = { fen: p.fen, ...(await analyse(engine, p.fen)) };
        const best = results[p.id].lines[0];
        console.log(
          `${p.id.padEnd(28)} depth ${best.depth} ` +
            `${best.mateWhite !== null ? 'mate ' + best.mateWhite : (best.scoreCpWhite / 100).toFixed(2)} ` +
            `${best.pv.slice(0, 6).join(' ')} (${((Date.now() - started) / 1000).toFixed(0)} s)`,
        );
      }
    }),
  );
  if (checkLines) {
    const jobs = positions
      .filter((p) => !only || only.includes(p.id))
      .flatMap((p) => (p.reference_lines ?? []).map((line, index) => ({ p, line, index })));
    for (const p of positions) if (!only || only.includes(p.id)) lineChecks[p.id] = [];
    let j = 0;
    await Promise.all(
      engines.map(async (engine) => {
        while (j < jobs.length) {
          const { p, line, index } = jobs[j++];
          const check = { index, ...(await analyseLineEnd(engine, p.fen, line.moves)) };
          lineChecks[p.id].push(check);
          console.log(`  ${p.id} line ${index + 1}: ${check.checkmate ? 'checkmate' : check.mateWhite ?? (check.scoreCpWhite / 100).toFixed(2)}`);
        }
      }),
    );
    for (const id of Object.keys(lineChecks)) lineChecks[id].sort((a, b) => a.index - b.index);
  }
  for (const engine of engines) engine.proc.kill();

  writeFileSync(
    output,
    JSON.stringify(
      {
        engine: engineName,
        package: `stockfish@${require('stockfish/package.json').version} (single-threaded WASM)`,
        settings: { depth, multipv, threads: 1, hashMb, lineDepth },
        analysedAt: new Date().toISOString(),
        results,
        lineChecks,
      },
      null,
      1,
    ),
  );
  console.log(`Wrote ${output} (${Object.keys(results).length} positions)`);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
