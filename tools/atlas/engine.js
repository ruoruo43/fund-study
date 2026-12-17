/* Offline companion. verify.js checks every built-in scenario plus generated parity cases
 * from AtlasContractTest. Keep finance values in the same units as AtlasExperiment.kt. */
"use strict";
const StudyEngine = (() => {
  const number = new Intl.NumberFormat("en-US", {maximumFractionDigits:2});
  const fmt = n => number.format(n === 0 ? 0 : n);
  const series = (n, f) => Array.from({length:n}, (_,i)=>f(i+1));

  function calculate(lab, ticks) {
    if (!Array.isArray(ticks) || ticks.length!==lab.controls.length ||
        !lab.controls.every((k,i)=>Number.isInteger(ticks[i]) && ticks[i]>=k.min && ticks[i]<=k.max)) {
      throw new RangeError("实验参数越界");
    }
    const [a,b,c] = ticks.map((v,i)=>v/lab.controls[i].scale);
    const plain = lab.presets[0].reading;
    let points, value, formula, focus, meaning=plain.meaning;
    switch (lab.id) {
      case "UnitValue":
        points=[a-b,b];
        value=fmt((a-b)/c)+" 元";
        formula="("+a+" − "+b+") ÷ "+c;
        break;
      case "Exposure": {
        const impact=100*(a/100*.2+(1-a/100)*b/100);
        points=[100-impact, a*.2, (100-a)*b/100];
        value=fmt(impact)+"%";
        formula=a+"% × 20% + "+(100-a)+"% × "+b+"%";
        if (b===20) meaning=lab.presets[1].reading.meaning;
        break;
      }
      case "PriceEarnings":
        points=series(24,n=>n*b);
        value=fmt(a*b)+" 万元";
        formula=a+" × "+b+" = "+fmt(a*b);
        focus=a-1;
        break;
      case "Weight": {
        const share=100*(a/100*(b/100));
        points=[share,Math.max(0,a-share),100-a];
        value=fmt(share)+"%";
        formula=a+"% × "+b+"% = "+value;
        break;
      }
      case "Units": {
        const net=10100/(1+b/100);
        points=[net,10100-net];
        value=fmt(net/a)+" 份";
        formula="10,100 ÷ (1 + "+fmt(b)+"%) ÷ "+fmt(a);
        break;
      }
      case "Redemption": {
        const gross=8000*a,fee=gross*(b/100);
        points=[gross-fee,fee];
        value=fmt(points[0])+" 元";
        formula="8,000 × "+fmt(a)+" × (1 − "+fmt(b)+"%)";
        meaning="赎回总额 "+fmt(gross)+" 元。扣掉赎回费才是到账金额；份额数量本身不是金额。";
        break;
      }
      case "Equity":
        points=[a,-b,c,a-b+c];
        value=fmt(points[3])+" 万元";
        formula=a+" − "+b+" + "+c+" = "+fmt(points[3]);
        meaning=lab.presets[points[3]<0?2:b<c?1:0].reading.meaning;
        break;
      case "Discount":
        points=series(10,n=>a/Math.pow(1+b/100,n));
        focus=c-1;
        value=fmt(points[focus])+" 万元";
        formula=a+" ÷ (1 + "+b+"%) ^ "+c;
        if (b===0) meaning=lab.presets[2].reading.meaning;
        break;
      case "Ownership": {
        const pct=100*(b/(a+b));
        points=[pct,100-pct];
        value=fmt(pct)+"%";
        formula=b+" ÷ ("+a+" + "+b+") = "+value;
        meaning="投后估值 "+(a+b)+" 万元。增资款进入公司，旧股东持股合计变成 "+fmt(100-pct)+"%。";
        break;
      }
      case "Timing":
        points=series(10,n=>100*(Math.pow(a/100,1/n)-1));
        focus=b-1;
        value=fmt(points[focus])+"%";
        formula="("+a+" ÷ 100) ^ (1 ÷ "+b+") − 1";
        meaning="总回报 "+(a-100)+"%。"+(a===100?"恰好返本，换一个年数，年化结果仍为零。":
          a<100?"年数拉长，每年的折算跌幅变小，但总损失没有减少。":"年数拉长，年化收益率降低，但本例的累计回款不变。");
        break;
      case "Returns": {
        points=[b/a,c/a];
        const multiple=new Intl.NumberFormat("en-US",{minimumFractionDigits:2, maximumFractionDigits:2}).format(points[0]+points[1]);
        value=multiple+" 倍";
        formula="("+b+" + "+c+") ÷ "+a+" = "+multiple;
        break;
      }
      case "Waterfall": {
        const principal=Math.min(a,b), profit=b-principal, carry=profit*(c/100);
        points=[principal,profit-carry,carry];
        value=fmt(carry)+" 万元";
        formula="max("+b+" − "+a+", 0) × "+c+"%";
        meaning=b<a?"还有 "+(a-b)+" 万元本金未能收回，本例没有可分成的超额。":
          b===a?"全部用于返本，没有利润可分。":"先返还本金，再分剩余的 "+(b-a)+" 万元。不要直接按全部回款计算分成。";
        break;
      }
      default: throw new Error("无法识别的实验");
    }
    return {points, focus, value, formula, meaning};
  }

  function rate(previous, known, day, schedule) {
    const mark={level:0, lastDay:-1, dueDay:-1, misses:0, ...previous};
    if (!known) return {...mark, level:0,lastDay:day,dueDay:day,misses:mark.misses+1};
    if (mark.lastDay>=0 && mark.dueDay>day && mark.level>0) return {...mark,lastDay:day};
    const level=Math.min(schedule.length,mark.level+1);
    return {...mark,lastDay:day,dueDay:day+schedule[level-1],level};
  }
  function route(course, marks, day) {
    const m=c=>marks[c.id]||{};
    const reviewed=course.cards.filter(c=>m(c).lastDay>=0);
    const due=reviewed.filter(c=>m(c).dueDay<=day).sort((a,b)=>(m(a).dueDay-m(b).dueDay)||(m(b).misses-m(a).misses));
    const fresh=course.cards.filter(c=>!(m(c).lastDay>=0)).sort((a,b)=>Number(!!m(b).pinned)-Number(!!m(a).pinned));
    return {reviewed:reviewed.length, today:reviewed.filter(c=>m(c).lastDay===day).length,
      due, batch:due.concat(fresh).slice(0,5)};
  }
  function focused(items, marks, day) {
    const rank=card=>{
      const m=marks[card.id]||{};
      if (m.lastDay>=0) return m.dueDay<=day?0:3;
      return m.pinned?1:2;
    };
    return items.slice().sort((a,b)=>rank(a)-rank(b)||
      (marks[a.id]?.dueDay??-1)-(marks[b.id]?.dueDay??-1)).slice(0,5);
  }

  const transferSchema="app.lumos.fund.recall/v1";
  const hasRecord=m=>!!m&&(m.lastDay>=0||m.pinned||!!m.note);
  const cardsOf=data=>data.courses.flatMap(c=>c.cards);
  function backup(data,marks) {
    const records=cardsOf(data).filter(c=>hasRecord(marks[c.id])).map(c=>{
      const {level=0,lastDay=-1,dueDay=-1,misses=0,pinned=false,note=""}=marks[c.id];
      return {id:c.id,level,lastDay,dueDay,misses,pinned,note};
    });
    return {schema:transferSchema,edition:data.edition,records};
  }
  function readBackup(data,text,today) {
    const check=ok=>{if(!ok) throw Error("不是适用的图解记录备份")};
    check(typeof text==="string" && new TextEncoder().encode(text).length<=1048576);
    const doc=JSON.parse(text);
    check(doc && Object.keys(doc).length===3 && doc.schema===transferSchema && doc.edition===data.edition);
    const ids=new Set(cardsOf(data).map(c=>c.id));
    check(Array.isArray(doc.records) && doc.records.length>0 && doc.records.length<=ids.size);
    return doc.records.map(row=>{
      check(row && Object.keys(row).length===7);
      const {id,level,lastDay,dueDay,misses,pinned,note}=row;
      check(ids.delete(id) && [level,lastDay,dueDay,misses].every(Number.isSafeInteger));
      check(level>=0 && level<=5 && lastDay>=-1 && lastDay<=today+1 && misses>=0 && misses<=1000000);
      check(typeof pinned==="boolean" && typeof note==="string" && note.length<=600 &&
        !/[\u0000-\u0008\u000b\u000c\u000e-\u001f\ud800-\udfff]/u.test(note) && hasRecord(row));
      if(lastDay<0) check(level===0 && dueDay===-1 && misses===0);
      else if(!level) check(dueDay===lastDay && misses>0);
      else check(dueDay>lastDay && dueDay-lastDay<=data.intervalDays[level-1]);
      return {id,level,lastDay,dueDay,misses,pinned,note};
    });
  }
  const newEntries=(incoming,marks)=>incoming.filter(row=>!hasRecord(marks[row.id]));
  return {calculate,rate,route,fmt,focused,backup,readBackup,newEntries};
})();
if (typeof module==="object" && module.exports) module.exports=StudyEngine;
