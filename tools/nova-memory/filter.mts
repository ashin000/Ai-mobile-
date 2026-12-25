// SPDX-License-Identifier: GPL-3.0-or-later
// Standalone JSON filter for newline-free, local note search. No disk database or network.
import {readFileSync} from 'node:fs'
import {SensitiveContentPolicy} from './sensitivity.mts'
import {bm25} from './ranking.mts'

const {documents, query = '', limit = 20, recent = 0} = JSON.parse(readFileSync(0, 'utf8'))
if (!Array.isArray(documents) || documents.length > 5000 ||
    !documents.every(s => typeof s === 'string' && s.length <= 600) ||
    typeof query !== 'string' || query.length > 3000 ||
    !Number.isInteger(limit) || limit < 1 || limit > 20 ||
    !Number.isInteger(recent) || recent < 0 || recent > limit) {
  throw Error('Expected bounded JSON documents, query and limit')
}
const policy = new SensitiveContentPolicy()
const clean = documents.map((s: string, index: number) => ({s,index}))
  .filter(({s}) => policy.scrub('source_processing',s).kind === 'clean')
const scores = query ? bm25(query, clean.map(({s}) => s)) : clean.map(() => 1)
const sorted = clean.map(({index}, i) => ({index,score:scores[i]}))
  .filter(({score}) => score > 0)
  .sort((a,b) => b.score - a.score || a.index - b.index)
const indices = new Set(sorted.map(({index})=>index))
for (const item of clean.slice(0,recent)) indices.add(item.index)
process.stdout.write(JSON.stringify([...indices].slice(0,limit)))
