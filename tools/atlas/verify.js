// node tools/atlas/verify.js app/build/reports/study/testReleaseUnitTest
"use strict";
const fs = require("node:fs");
const assert = require("node:assert/strict");
const { calculate, route, rate } = require("./engine.js");
const folder = process.argv[2] || "app/build/reports/study/testDebugUnitTest";
const read = name => JSON.parse(fs.readFileSync(folder + "/" + name, "utf8"));
const data = read("atlas-v1.json");
const tables = read("parity-cases.json");
let cases = 0;
for (const item of data.experiments) {
  const table = tables.find(t => t.experiment === item.id);
  assert.ok(table && table.cases.length >= 30);
  for (const {ticks, reading} of [...item.presets, ...table.cases]) {
    const out = calculate(item, ticks);
    const msg = item.id + " " + ticks.join(",");
    assert.equal(out.points.length, reading.plot.points.length, msg);
    out.points.forEach((value, n) => assert.ok(Math.abs(value - reading.plot.points[n]) < 1e-8, msg + " #" + n));
    assert.equal(out.focus, reading.plot.focus, msg);
    assert.equal(out.value, reading.value, msg);
    assert.ok(out.formula && out.meaning, msg);
    cases++;
  }
  assert.throws(() => calculate(item, []));
  assert.throws(() => calculate(item, item.controls.map(k => k.max + 1)));
}
const [a,b] = data.courses;
const [one,two,three] = a.cards;
const marks = {};
marks[one.id] = rate({pinned:true, note:"测试"}, true, 80, data.intervalDays);
assert.equal(marks[one.id].dueDay,81);
assert.deepEqual(rate(marks[one.id],true,80,data.intervalDays),marks[one.id]);
marks[two.id] = rate({},false,77,data.intervalDays);
marks[three.id] = {pinned:true};
assert.deepEqual(route(a,marks,80).batch.slice(0,2).map(c=>c.id),[two.id,three.id]);
assert.deepEqual(route(a,marks,81).batch.slice(0,3).map(c=>c.id),[two.id,one.id,three.id]);
assert.equal(route(b,marks,90).reviewed,0);
let mark=marks[one.id];
for (const interval of [3,7,14,30,30]) {
  const day=mark.dueDay;
  mark=rate(mark,true,day,data.intervalDays);
  assert.equal(mark.dueDay,day+interval);
}
assert.equal(mark.note,"测试");
assert.equal(mark.pinned,true);
assert.equal(rate(mark,false,100,data.intervalDays).level,0);
console.log(cases+" chart cases match the Android implementation, and review routing is isolated by course.");

const {focused, backup, readBackup, newEntries} = require("./engine.js");
const selected=a.cards.slice(0,7);
assert.deepEqual(focused(selected,marks,80).map(c=>c.id),
  [two.id,three.id,selected[3].id,selected[4].id,selected[5].id]);
const sample={...marks, [b.cards[0].id]:{note:"两个科目各自保留🌴"},[selected[5].id]:{pinned:false}};
const exported=backup(data,sample);
assert.equal(exported.records.length,4);
const restored=readBackup(data,JSON.stringify(exported),80);
assert.equal(restored.length,4);
assert.equal(newEntries(restored,sample).length,0);
assert.equal(newEntries(restored,{[one.id]:{note:"本机备忘"}}).length,3);
assert.equal(newEntries(restored,{[one.id]:{note:""}}).length,4);
for(const fields of [{level:6},{pinned:1},{unknown:true},{misses:-2},{lastDay:-1},
  {dueDay:999},{note:"字".repeat(601)},{note:"\ud800"},{note:"\u0001"},{id:"2/1.1.a"}]){
  const changed={...exported.records[0], ...fields};
  assert.throws(()=>readBackup(data,JSON.stringify({...exported,records:[exported.records[1],changed]}),80));
}
for(const fields of [{edition:"2026"},{records:[]},{records:exported.records.concat(exported.records)},
  {schema:"app.lumos.fund.atlas/v1"},{meta:123}]){
  assert.throws(()=>readBackup(data,JSON.stringify({...exported,...fields}),80));
}
console.log("Review transfers: strict edition, record IDs, chronology, note length, duplicate and conflict checks passed.");
