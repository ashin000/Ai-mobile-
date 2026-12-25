// SPDX-License-Identifier: GPL-3.0-or-later
// AURA, 2026-12-25. Extracted the lexical ranking section of
// NovaPersonalAgent runtime/src/memory-substrate/retrieval.ts, without ledger/SQL.
const segmenter=new Intl.Segmenter(undefined,{granularity:'word'})
function tokens(text:string):string[]{return [...segmenter.segment(text.normalize('NFKC').toLowerCase())].filter(part=>part.isWordLike).map(part=>part.segment)}
/** BM25 lexical ranking shares the hybrid retrieval path; tokens rank candidates, never decide intent or identity. */
export function bm25(query:string,documents:readonly string[]):number[]{
 const terms=[...new Set(tokens(query))].slice(0,24),docs=documents.map(tokens)
 const average=docs.reduce((sum,doc)=>sum+doc.length,0)/(docs.length||1)||1
 const frequencies=new Map(terms.map(term=>[term,docs.filter(doc=>doc.includes(term)).length]))
 return docs.map(doc=>terms.reduce((score,term)=>{
  const frequency=doc.filter(token=>token===term).length
  if(!frequency)return score
  const found=frequencies.get(term)!
  const idf=Math.log(1+(docs.length-found+0.5)/(found+0.5))
  return score+idf*frequency*2.2/(frequency+1.2*(0.25+0.75*doc.length/average))
 },0))
}
