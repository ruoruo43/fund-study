"use strict";
(() => {
  const $ = selector => document.querySelector(selector);
  const data = JSON.parse($("#atlas").textContent);
  const labs = new Map(data.experiments.map(item=>[item.id,item]));
  const h = value => String(value ?? "").replace(/[&<>"']/g, ch=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[ch]));
  const icons = {
    map:"M3 5l6-2 6 2 6-2v16l-6 2-6-2-6 2z M9 3v16 M15 5v16",
    lab:"M5 19V9 M12 19V3 M19 19v-6",
    cards:"M4 6h13v14H4z M8 3h12v13",
    star:"M6 4q0-1 1-1h10q1 0 1 1v17l-6-4-6 4z",
    chevron:"M9 5l7 7-7 7",next:"M4 12h16m-7-7 7 7-7 7",prev:"M20 12H4m7 7-7-7 7-7",
    find:"M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-2 6 6 6",
    moon:"M20 15A9 9 0 0 1 9 3a9 9 0 1 0 11 12Z",
    sun:"M17 12a5 5 0 1 1-10 0 5 5 0 1 1 10 0ZM12 1v2m0 18v2M1 12h2m18 0h2M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
    menu:"M3 6h18M3 12h18M3 18h18",close:"M5 5l14 14M19 5 5 19",
    note:"M14 5H5q-2 0-2 2v12q0 2 2 2h12q2 0 2-2v-6M11 11l8-8 3 3-8 8-4 1z",
    check:"M4 12l5 5L20 6",repeat:"M20 7a9 9 0 1 0 1 9M20 2v6h-6",
    spark:"M11 3l2 7 7 2-7 2-2 7-2-7-7-2 7-2zM19 2v5M16.5 4.5h5",
    external:"M8 16 20 4M9 4h11v11M5 7H3v14h14v-2"
  };
  const icon=(name,cls="")=>`<svg aria-hidden="true" viewBox="0 0 24 24" class="icon ${cls}"><path d="${icons[name]}"/></svg>`;
  const button=(action,value,label,classes="",extra="")=>`<button type="button" class="${classes}" data-a="${h(action)}" data-v="${h(value)}" ${extra}>${label}</button>`;
  const tool=(action,symbol,label,value="",classes="",extra="")=>button(action,value,icon(symbol),"icon-only "+classes,`title="${h(label)}" aria-label="${h(label)}" ${extra}`);
  const source=(title,url)=>`<a href="${h(url)}" target="_blank" rel="noopener noreferrer">${h(title)} ↗</a>`;
  const flag=(title,color="soft")=>`<span class="pill ${color}">${h(title)}</span>`;
  const storageKey="zhiyu-atlas/v1/"+data.edition;
  const day=()=>{const d=new Date();return Math.floor(Date.UTC(d.getFullYear(),d.getMonth(),d.getDate())/86400000)};
  let persistent=true, saved={};
  try {
    saved=JSON.parse(localStorage.getItem(storageKey)||"{}")||{};
    localStorage.setItem(storageKey,JSON.stringify(saved));
  } catch { persistent=false; }
  const marks=Object.create(null);
  for (const c of data.courses) for (const item of c.cards) {
    const entry=saved.marks?.[item.id];
    if(!entry || typeof entry!=="object") continue;
    const clean={pinned:entry.pinned===true,note:typeof entry.note==="string"?entry.note.slice(0,600):""};
    if ([entry.lastDay,entry.dueDay,entry.level,entry.misses].every(Number.isSafeInteger) &&
        entry.level>=0 && entry.level<=5 && entry.dueDay>=entry.lastDay && entry.dueDay<1000000 && entry.lastDay>=0)
      Object.assign(clean,{level:entry.level,dueDay:entry.dueDay,lastDay:entry.lastDay,misses:entry.misses});
    marks[item.id]=clean;
  }
  let book=data.courses.find(c=>c.id===saved.course)||data.courses[0];
  const last=Object.create(null);
  for(const c of data.courses) last[c.id]=c.cards.find(x=>x.code===saved.last?.[c.id])?.code||c.cards[0].code;
  let card=book.cards.find(x=>x.code===last[book.id]);
  let scene=book.diagrams.find(x=>x.section===card.section);
  let mode="map", focus=0, read=!!saved.read, dark=saved.dark??matchMedia("(prefers-color-scheme: dark)").matches;
  let revealed=false, rated=false, openNote=false, round=null, lab=null, ticks=[], query="", filter="全部";
  let toggles=new Set(), drafts=new Map(), timer;
  const marked=c=>marks[c.id]||{};
  const isDue=c=>marked(c).lastDay>=0 && marked(c).dueDay<=day();
  const plan=()=>StudyEngine.route(book,marks,day());
  const bookLabs=()=>Array.from(new Set(book.cards.map(c=>c.experiment).filter(Boolean))).map(id=>labs.get(id));
  const inSection=s=>book.cards.filter(c=>c.section===s.section);
  const chapter=()=>book.chapters[Number(scene.section.split(".")[0])-1];
  const showStatus=()=>{$("#status").textContent=persistent?"":"当前浏览器不允许保存。本次记录仅在这个窗口打开期间有效。"};
  function save() {
    if(!persistent)return;
    try{localStorage.setItem(storageKey,JSON.stringify({course:book.id, marks, last, read, dark}))}
    catch{persistent=false;showStatus()}
  }
  function toast(message) {
    clearTimeout(timer);$("#toast").textContent=message;
    timer=setTimeout(()=>{$("#toast").textContent=""},2300);
  }
  function next(c) {
    const m=marked(c);
    if(!(m.lastDay>=0))return "还没自评";
    if(isDue(c))return "待回忆";
    if(m.dueDay===day()+1)return "明天回忆";
    const d=new Date(m.dueDay*86400000);
    return (d.getUTCMonth()+1)+" 月 "+d.getUTCDate()+" 日回忆";
  }
  const track=(n,total)=>`<div class="track" role="progressbar" aria-label="已自评" aria-valuemin="0" aria-valuenow="${n}" aria-valuemax="${total}"><i style="width:${Math.min(100,100*n/Math.max(total,1))}%"></i></div>`;
  function rail() {
    const previous=$("#chapters")?.scrollTop||0;
    const section=chapter().number;
    const p=plan();
    const nav=[["map","map","学习地图",book.diagrams.length],["labs","lab","图解实验",bookLabs().length],["library","cards","考点卡片",book.cards.length]];
    $("#menu").innerHTML=`
      <div id="logo">
        <svg class="mark" role="img" aria-label="知屿标志" viewBox="0 0 40 40"><rect width="40" height="40" rx="12" fill="#535bde"/><path d="M6 12Q14 11 18.6 17V31Q13 26 6 27Z" fill="#dfe4ff"/><path d="M34 12Q26 11 21.4 17V31Q27 26 34 27Z" fill="white"/><circle cx="20" cy="9.5" r="3" fill="#ffd265"/></svg>
        <span class="wordmark">知屿</span><span class="muted">学习地图</span>
        ${tool("menu","close","收起目录","","mobile-only")}
      </div>
      <div class="menu-switch">${data.courses.map(c=>button("course",c.id,h(c.label),c===book?"chosen":"",`aria-pressed="${c===book}"`)).join("")}</div>
      ${button("search","",icon("find")+"搜索考点、笔记、编号","menu-search","aria-keyshortcuts='Control+k'")}
      <nav id="nav" aria-label="视图">${nav.map(([id,symbol,title,n])=>button("mode",id,icon(symbol)+title+`<span class="num">${n}</span>`,mode===id?"active":"",mode===id?'aria-current="page"':"")).join("")}</nav>
      <div class="menu-label">章节路径</div>
      <div id="chapters">
        ${book.chapters.map(ch=>{
          const diagrams=book.diagrams.filter(d=>d.section.startsWith(ch.number+"."));
          const on=section===ch.number && mode==="map";
          return button("section",diagrams[0].section,`<span class="num">${String(ch.number).padStart(2,"0")}</span><b style="flex:1">${h(ch.label)}</b>${icon("chevron")}`,"chapter "+(on?"active":""))+
            (on?`<div class="children">${diagrams.map(d=>button("section",d.section,`<span class="num">${d.section}</span>${h(d.title)}`,"section "+(d===scene?"selected":""),d===scene?'aria-current="step"':"")).join("")}</div>`:"")
        }).join("")}
      </div>
      <div id="mastery">
        <div class="between"><b class="label">自评进度</b><small class="num">${p.reviewed} / ${book.cards.length}</small></div>
        ${track(p.reviewed,book.cards.length)}
        <div class="between"><small>今天已评 ${p.today} 张</small>${button("filter","待回忆","待回忆 "+p.due.length,"textbtn")}</div>
        ${button("backup","",icon("cards")+" 图解记录备份","textbtn full")}
      </div>`;
    $("#chapters").scrollTop=previous;
    const active=$("#chapters .selected");
    if(active && innerWidth>1020)active.scrollIntoView({block:"nearest"});
  }
  function topbar() {
    const p=plan();
    const nextBatch=p.batch.length>0;
    $("#top").innerHTML=`
      <div class="crumbs">${tool("menu","menu","打开目录","","mobile-only")}
        <strong>${h(book.label)}</strong>${icon("chevron")}<small>${h(book.name)}</small><small class="sep">·</small><small>${data.edition} 年考纲</small>
      </div>
      <div class="row">
        ${tool("search","find","搜索","","mobile-only")}
        ${tool("tone",dark?"sun":"moon",dark?"浅色模式":"深色模式")}
        ${button(nextBatch?"begin":"mode",nextBatch?"":"library",icon("repeat")+(nextBatch?"回忆 "+p.batch.length+" 张":"自由回看"),"primary")}
      </div>`;
    showStatus();
  }
  function mapGraphic() {
    const list=scene.nodes;
    if(read) return `<div class="reading-path">${list.map((n,i)=>`<p>${i+1}. <strong>${h(n.label)}</strong>：${h(n.text)}${/[。！？]$/.test(n.text)?'':'。'}</p>`).join("")}
      ${inSection(scene).map(c=>`<details><summary>${h(c.code)} · ${h(c.title)}</summary><p><b>${h(c.question)}</b></p><p>${h(c.answer)}</p></details>`).join("")}</div>`;
    const colors=["soft","mint","cream","lilac"];
    let html="";
    if(scene.type==="Time"){
      html=`<div class="timeline">${list.map(n=>`<div class="event"><span class="dot"></span><div><b>${h(n.label)}</b><p>${h(n.text)}</p></div></div>`).join("")}</div>`;
    } else if(scene.type==="Compare"){
      html=`<div class="compare">${list.map((n,i)=>button("toggle",i,`<b>${h(n.label)}</b><p>${toggles.has(i)?"点击揭晓":h(n.text)}</p>`,colors[i],`aria-pressed="${toggles.has(i)}"`)).join("")}</div><small>点击任意一格遮住要点，再用自己的话说出区别。</small>`;
    } else if(scene.type==="Check"){
      html=`<div class="checkpoint">${list.map((n,i)=>button("toggle",i,`<span>${toggles.has(i)?icon("check"):i+1}</span><div><b>${h(n.label)}</b><p>${h(n.text)}</p></div>`,toggles.has(i)?"chosen":"",`role="checkbox" aria-checked="${toggles.has(i)}"`)).join("")}<small>已核对 ${toggles.size} / ${list.length} 个判断环节。此处勾选不记为自评。</small></div>`;
    } else {
      const flow=scene.type==="Flow",three=list.length===3;
      const lines=three?"M24 25V35H76V25M50 35V75":"M24 25V35H76V25M50 35V65M24 75V65H76V75";
      const connectors=flow?(three?"":icon("next","arr a")+icon("next","arr b")+icon("next","arr c")):
        `<svg class="connector" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true"><path d="${lines}" vector-effect="non-scaling-stroke"/></svg><span class="axis">${h(scene.title)}</span>`;
      html=`<div class="${flow?"flow":"roles"} ${three?"three":""}">
        ${list.map((n,i)=>button("focus",i,`<span class="node-index num">0${i+1}</span><b>${h(n.label)}</b>`,"node "+(focus===i?"chosen":""),`aria-pressed="${focus===i}"`)).join("")}${connectors}
      </div><div class="focus-detail"><div class="between"><strong class="brand">${focus+1} / ${list.length}　${h(list[focus].label)}</strong>${tool("focus","next","下一个节点",(focus+1)%list.length)}</div>
      <p aria-live="polite">${h(list[focus].text)}</p></div>`;
    }
    return `<div class="board">${html}</div>`;
  }
  function voteButtons(label) {
    return `<div class="vote">${button("vote","0","还没想起","secondary")}${button("vote","1","能说清","primary")}</div><small>${label}</small>`;
  }
  function cue() {
    const m=marked(card);
    const text=drafts.get(card.id)??m.note??"";
    const supplement=card.supplement;
    return `<section class="card pad stack" id="cue" aria-label="当前考点">
      <div class="between">
        <div class="row">${flag(card.code)}${flag(card.ability,"mint")}${card.change?flag(card.change,"cream"):""}</div>
        <div class="row">${tool("note","note",m.note?"编辑笔记":"写笔记","",m.note?"saved":"")}
          ${tool("pin",m.pinned?"check":"star",m.pinned?"取消收藏":"收藏考点","",m.pinned?"saved":"",`aria-pressed="${!!m.pinned}"`)}
        </div>
      </div>
      <div class="stack narrow-gap"><h3 class="prompt-title">${h(card.title)}</h3><p class="ask">${h(card.question)}</p></div>
      ${!revealed?button("reveal","","查看思路","primary full")+`<small>先试着回答。翻看不计次数，自评不会改变题库成绩。</small>`:
        `<div class="answer" aria-live="polite"><strong>参考思路</strong><p>${h(card.answer)}</p></div>
        ${supplement?`<details><summary>${h(supplement.title)}</summary><p>${h(supplement.text)}</p></details>`:""}
        ${rated?`<div class="between"><strong class="good">自评已保存 · ${next(card)}</strong>${button("another","","下一张 "+icon("next"),"textbtn")}</div>`:voteButtons("没想起的卡片会留在待回忆里。提前复习不推迟原定日期。")}`}
      ${openNote?`<div class="note-edit stack narrow-gap"><label for="my-note" class="label">我的笔记 · 仅在本机浏览器保存</label>
        <textarea maxlength="600" rows="4" id="my-note" placeholder="用自己的话记下关键区别…">${h(text)}</textarea>
        <div class="between">${button("discard","","放弃修改","textbtn")}${button("save","","保存笔记","secondary")}</div></div>`:
        m.note&&revealed?`<p class="note">${h(m.note)}</p>`:""}
      <div class="between"><small>${next(card)}</small>
        ${button("note","",m.note?"编辑笔记":"写笔记","textbtn")}</div>
      <details class="sources"><summary>核对来源 · ${card.references.length} 条</summary>${card.references.map(r=>source(r.title,r.url)).join("")}</details>
    </section>`;
  }
  const cueList=cards=>`<section class="card cue-list"><h3>本节考点 <small>${cards.length} 项</small></h3>${cards.map(c=>button("card",c.code,`<span class="code num">${h(c.code)}</span><strong>${h(c.title)}</strong>${c.experiment?icon("lab"):""}<span class="ability">${isDue(c)?"待回忆":h(c.ability)}</span>`,"cue-row "+(card===c?"active":""),`aria-pressed="${card===c}"`)).join("")}</section>`;
  function mapView() {
    const list=inSection(scene);
    const linked=book.diagrams.find(s=>s.section===scene.related);
    const index=book.diagrams.indexOf(scene);
    const experiments=Array.from(new Set(list.filter(c=>c.experiment).map(c=>c.experiment)));
    const arrows=tool("offset","prev","上一节",-1,"",index===0?"disabled":"")+tool("offset","next","下一节",1,"",index===book.diagrams.length-1?"disabled":"");
    return `<div class="headline between">
      <div><small>第 ${chapter().number} 章　${h(chapter().label)}</small><h1>${h(scene.section)}　${h(scene.title)}</h1></div>
      <div class="row"><small class="next-label">${index+1} / ${book.diagrams.length}</small>${arrows}</div>
      </div>
      <div class="grid">
        <div class="stack">
          <article class="card diagram">
            <div class="intro"><div class="between">
              ${flag(scene.label,scene.type==="Time"?"lilac":"soft")}
              <div class="toggle">${button("reading","0","图解",read?"":"on",`aria-pressed="${!read}"`)}${button("reading","1","顺序阅读",read?"on":"",`aria-pressed="${read}"`)}</div>
            </div><h2>${h(scene.focus)}</h2></div>
            <div id="visual">${mapGraphic()}</div>
          </article>
          ${experiments.map(id=>button("lab",id,`<span class="tile mint">${icon("lab")}</span><div><small>图解实验 · 滑动参数</small><b>${h(labs.get(id).title)}</b></div>${icon("next")}`,"card jump")).join("")}
          ${button("section",linked.section,`<span class="tile soft">${icon("map")}</span><div><small>串起来学</small><b>${linked.section}　${h(linked.title)}</b><small>${h(linked.focus)}</small></div>${icon("chevron")}`,"card jump")}
          <div class="between flex-small">${source("协会考纲（PDF）",book.source)}${button("begin","section","本节回忆 · "+Math.min(list.length,5)+" 张","secondary")}</div>
        </div>
        <div class="stack">${cue()}${cueList(list)}</div>
      </div>`;
  }


  const fmt=StudyEngine.fmt;
  const swatches=["#5260df","#16a689","#e9993b","#9567d5"];
  function plot(result) {
    const spec=lab.presets[0].reading.plot;
    const {points,focus:i}=result;
    const leg=(label,value,j)=>`<span><i style="background:${swatches[j]}"></i>${h(label)} <b>${fmt(value)}${h(spec.unit)}</b></span>`;
    if (spec.type==="parts") {
      const total=points.reduce((s,n)=>s+n,0);
      return `<div class="plot">
        <div class="plot-parts" aria-hidden="true">${points.map((n,j)=>`<i style="background:${swatches[j]};width:${total?100*n/total:0}%"></i>`).join("")}</div>
        <div class="plot-legend">${points.map((n,j)=>leg(spec.labels[j],n,j)).join("")}</div>
        ${total?"":"<small>各部分均为 0，暂无占比。</small>"}
      </div>`;
    }
    const svg=body=>`<svg aria-hidden="true" class="chart-svg" viewBox="0 0 492 163" preserveAspectRatio="xMidYMid meet">${body}</svg>`;
    const line=(x1,y1,x2,y2,dash="")=>`<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="currentColor" stroke-opacity=".44" stroke-width="1.3" stroke-dasharray="${dash||"none"}"/>`;
    const scale=numbers=>{
      const min=Math.min(...numbers,0),max=Math.max(...numbers,0);
      return n=>max===min?80:145-130*(n-min)/(max-min);
    };
    if (spec.type==="bridge") {
      const [a,b,,d]=points;
      const spans=[[0,a],[a,a+b],[a+b,d],[0,d]];
      const y=scale(spans.flat());
      const body=spans.map(([start,stop],j)=>{
        const x=18+120*j;
        return `<rect x="${x}" y="${Math.min(y(start),y(stop))}" width="91" height="${Math.abs(y(start)-y(stop))}" rx="6" fill="${swatches[j]}"/>`+
          (j<3?line(x+91,y(stop),x+120,y(stop),"4 4"):"");
      }).join("");
      return `<div class="plot">${svg(line(3,y(0),490,y(0))+body)}
        <div class="plot-legend">${points.map((n,j)=>leg(spec.labels[j],n,j)).join("")}</div></div>`;
    }
    const last=points.length-1, x=j=>12+468*j/last;
    const y=scale(points);
    const stroke=points.map((n,j)=>x(j)+","+y(n)).join(" ");
    const view=svg(line(0,y(0),492,y(0))+line(x(i),8,x(i),152,"5 4")+
      `<polygon points="12,${y(0)} ${stroke} 480,${y(0)}" fill="var(--brand)" opacity=".09"/>
       <polyline points="${stroke}" fill="none" stroke="var(--brand)" stroke-width="3.2" stroke-linejoin="round"/>
       ${points.map((n,j)=>`<circle cx="${x(j)}" cy="${y(n)}" r="${i===j?7:3}" stroke="var(--card)" stroke-width="${i===j?3:1}" fill="var(--brand)"/>`).join("")}`);
    const tag=j=>`${j+spec.first} ${h(spec.xUnit)} · ${fmt(points[j])}${h(spec.unit)}`;
    return `<div class="plot"><div class="between"><small>横轴：${h(spec.xLabel)}</small><b class="brand">当前 ${tag(i)}</b></div>
      ${view}<div class="plot-axis"><span>${tag(0)}</span><span>${tag(last)}</span></div>
      <details><summary>逐点读数</summary><ol>${points.map((n,j)=>`<li>${j===i?"当前：":""}${tag(j)}</li>`).join("")}</ol></details>
    </div>`;
  }
  const unitText=(k,n)=>fmt(n/k.scale)+k.unit;
  function labReport() {
    const result=StudyEngine.calculate(lab,ticks);
    $("#lab-report").innerHTML=`
      <div class="between lab-head">
        <div><small>${h(lab.presets[0].reading.label)}</small><div class="lab-result" role="status">${h(result.value)}</div></div>
        <div class="calc">${h(result.formula)}</div>
      </div>
      ${plot(result)}
      <div class="guide"><strong>怎么理解</strong><p>${h(result.meaning)}</p></div>`;
    document.querySelectorAll(".preset button").forEach((el,i)=>{
      const chosen=lab.presets[i].ticks.every((n,j)=>n===ticks[j]);
      el.classList.toggle("on",chosen);
      el.setAttribute("aria-pressed",String(chosen));
    });
    lab.controls.forEach((k,i)=>{
      const input=$("#knob"+i);
      input.value=ticks[i];
      input.setAttribute("aria-valuetext",unitText(k,ticks[i]));
      $("#out"+i).textContent=unitText(k,ticks[i]);
    });
  }
  function labView() {
    const related=book.cards.filter(c=>c.experiment===lab.id);
    return `<div class="headline between"><div><small>图解实验　/　${bookLabs().length} 个场景</small><h1>${h(lab.title)}</h1></div>
        ${button("preset","0",icon("repeat")+"重置","secondary")}</div>
      <div class="labgrid">
        <nav class="card labnav" aria-label="实验场景">
          ${bookLabs().map((l,i)=>button("lab",l.id,`<span class="num">${String(i+1).padStart(2,"0")}</span>
            <div><b>${h(l.title)}</b><small>${h(l.presets[0].reading.label)}</small></div>`,
            "lab-link "+(l===lab?"active":""),l===lab?'aria-current="step"':"")).join("")}
        </nav>
        <div class="stack">
          <section class="card pad stack">
            <h2>${h(lab.prompt)}</h2>
            <div class="preset">${lab.presets.map((preset,i)=>button("preset",i,h(preset.title))).join("")}</div>
            <div class="inputs">${lab.controls.map((k,i)=>`<div class="knob">
              <label for="knob${i}">${h(k.label)}</label>
              <input type="range" id="knob${i}" min="${k.min}" max="${k.max}" step="1" value="${ticks[i]}" data-knob="${i}">
              <output id="out${i}" for="knob${i}"></output></div>`).join("")}</div>
            <div id="lab-report"></div>
            <small>情景假设：${h(lab.assumption)}　${source("查阅依据",lab.source)}</small>
          </section>
          ${related.map(c=>button("card",c.code,`<span class="tile soft">${icon("cards")}</span><div><small>关联考点 · ${h(c.code)}</small><b>${h(c.title)}</b></div>${icon("next")}`,"card jump")).join("")}
        </div>
      </div>`;
  }
  const filters={
    "全部":()=>true,"待回忆":isDue,"没评过":c=>!(marked(c).lastDay>=0),
    "已收藏":c=>marked(c).pinned,"我的笔记":c=>marked(c).note,"考纲变化":c=>c.change,"有实验":c=>c.experiment
  };
  const normalize=t=>t.normalize("NFKC").trim().toLocaleLowerCase().replace(/\s+/g,"");
  function searchResults() {
    const terms=query.split(/\s+/).map(normalize).filter(Boolean);
    const list=book.cards.filter(c=>{
      const s=book.diagrams.find(d=>d.section===c.section);
      return filters[filter](c) && terms.every(q=>[c.code,c.title,c.question,c.answer,c.change,c.ability,
        s.title,s.focus,marked(c).note,c.supplement?.title,c.supplement?.text,labs.get(c.experiment)?.title]
        .some(t=>t&&normalize(t).includes(q)));
    });
    $("#result-count").textContent=book.label+" · "+list.length+" 个考点";
    $("#result-list").innerHTML=list.map(c=>{
      const m=marked(c);
      return button("card",c.code,`<div class="between"><span class="row">${flag(c.code)}${flag(c.ability,"mint")}</span>
        <span class="row">${m.pinned?icon("star","brand"):""}${c.experiment?icon("lab","brand"):""}<small>${next(c)}</small></span></div>
        <h3>${h(c.title)}</h3><p>${h(c.question)}</p>${m.note?`<span class="note">${h(m.note)}</span>`:""}`,
        "card result-card");
    }).join("")||`<div class="card empty stack"><b>这个范围内没有考点</b><p>可以换个关键词，或切换到另一科。</p>${button("search","","清空筛选","textbtn")}</div>`;
  }
  function libraryView() {
    return `<div class="headline between"><h1>考点卡片</h1><small>按考纲顺序排列</small></div>
      <section class="stack">
        <div class="card pad stack">
          <input type="search" id="find" placeholder="输入关键词、考点编号或笔记…" aria-label="搜索本科考点、编号和笔记" value="${h(query)}">
          <div class="between flex-wrap"><div class="row flex-wrap">${Object.keys(filters).map(name=>button("filter",name,h(name),filter===name?"primary":"secondary",`aria-pressed="${filter===name}"`)).join("")}</div>
            <span class="label" role="status" id="result-count"></span>
          </div>
        </div>
        <div class="shelf" id="result-list"></div>
      </section>`;
  }


  const exchange=$("#exchange"), chooser=$("#backup-file");
  let incoming=[];
  function openBackup() {
    const count=StudyEngine.backup(data,marks).records.length;
    incoming=[];
    exchange.innerHTML=`<div class="stack">
      <div class="between"><h2>图解记录备份</h2>${tool("cancelBackup","close","关闭")}</div>
      <p>两科共 <b>${count}</b> 张卡有记录。导出内容含自评进度、收藏和图解笔记，不含题库、做题记录或 AI 设置。</p>
      <p>这是未加密的个人文件，请选自己的本机文件夹。仅导入你信任的备份，可与 Android 版互转。</p>
      <small>浏览器记录可能因移动网页文件、更换浏览器或清除数据丢失。建议定期备份。</small>
      ${button("export","","导出图解记录","primary",count?"":"disabled")}
      ${button("import","","选择备份文件","secondary")}
      <div id="transfer-status" role="alert" class="muted"></div>
    </div>`;
    exchange.showModal();
  }
  function exportBackup() {
    try {
      const text=JSON.stringify(StudyEngine.backup(data,marks));
      StudyEngine.readBackup(data,text,day());
      const url=URL.createObjectURL(new Blob([text],{type:"application/json"}));
      const link=document.createElement("a");
      link.download="知屿-图解记录-"+new Date(day()*86400000).toISOString().slice(0,10)+".json";
      link.href=url;
      document.body.appendChild(link);
      link.click();
      link.remove();
      setTimeout(()=>URL.revokeObjectURL(url),15000);
      $("#transfer-status").textContent="请在浏览器的下载记录里确认文件是否已保存。";
    } catch {
      $("#transfer-status").textContent="导出失败。请检查本机日期和笔记内容。";
    }
  }
  chooser.addEventListener("change",async()=>{
    const file=chooser.files[0];
    if(!file || !exchange.open)return;
    chooser.value="";
    const stage=$("#transfer-status");
    stage.textContent="正在检查文件内容…";
    try{
      if(file.size>1048576)throw Error();
      const text=new TextDecoder("utf-8",{fatal:true}).decode(await file.arrayBuffer());
      if(!stage.isConnected || !exchange.open)return;
      incoming=StudyEngine.readBackup(data,text,day());
      const fresh=StudyEngine.newEntries(incoming,marks);
      const law=fresh.filter(r=>r.id.startsWith("1/")).length;
      exchange.innerHTML=`<div class="stack">
        <h2>${fresh.length?"确认导入图解记录？":"没有可新增的记录"}</h2>
        <p>将新增科目一 ${law} 张、科目三 ${fresh.length-law} 张。已有记录的 ${incoming.length-fresh.length} 张全部跳过，不覆盖已有笔记、收藏或复习日期。</p>
        ${!persistent?"<strong>当前浏览器不允许保存。导入只在本窗口打开期间有效。</strong>":""}
        ${fresh.length?button("confirmBackup","","确认导入","primary"):""}
        ${button("cancelBackup","",fresh.length?"取消":"关闭","secondary")}
      </div>`;
      exchange.querySelector("button").focus();
    } catch {
      stage.textContent="无法读取。请选择本年版的图解记录 JSON（不超过 1 MiB）。";
    }
  });
  exchange.addEventListener("close",()=>{incoming=[]});
  function importBackup() {
    const rows=StudyEngine.newEntries(incoming,marks);
    for(const {id,...entry} of rows) marks[id]=entry;
    save();exchange.close();render();
    toast("已新增 "+rows.length+" 张卡的图解记录"+(persistent?"":"，仅本窗口内有效"));
  }

  const dialog=$("#round");
  function startRound(queue) {
    if (!queue.length) return;
    round={queue,index:0,open:false,missed:[]};
    paintRound();
    if (!dialog.open) dialog.showModal();
  }
  function paintRound() {
    const {queue,index,open,missed}=round;
    const c=queue[index];
    const count=queue.length;
    const head=`<div class="between"><strong>${h(book.label)} · ${c?"回忆 "+(index+1)+" / "+count:"本轮小结"}</strong>
      ${tool("close","close","结束本轮")}</div>${track(index,count)}`;
    dialog.innerHTML=`<div class="stack">${head}${c?`
      <div class="row">${flag(c.code)}${flag(c.ability,"mint")}</div>
      <h2>${h(c.title)}</h2><p class="ask">${h(c.question)}</p>
      ${open?`<div class="answer"><strong>参考思路</strong><p>${h(c.answer)}</p></div>
        ${marked(c).note?`<p class="note">${h(marked(c).note)}</p>`:""}
        ${voteButtons("每张自评单独保存，退出也不会丢失已评的卡片。")}`:
        button("reveal","","查看思路","primary full")+"<small>先试着用自己的话回答，再核对思路。</small>"}
      `:`
        <h2>${count-missed.length} 张能说清，${missed.length} 张需要回看</h2>
        ${missed.length?`<small>选一张回到对应图解，或只再试没想起来的内容。</small>
          ${missed.map(item=>button("card",item.code,h(item.code)+"　"+h(item.title)+icon("next"),"secondary")).join("")}
          ${button("retry","","再试 "+missed.length+" 张","primary")}`:
          `<p>能说清的卡片会按各自的复习日期再出现。也可以随时自由回看。</p>`}
        ${button("close","","返回学习",missed.length?"textbtn":"primary")}
      `}</div>`;
    dialog.scrollTop=0;
    if(dialog.open)(dialog.querySelector('[data-a="reveal"]')||dialog.querySelector('[data-a="vote"]')||
      dialog.querySelector('[data-a="retry"]')||dialog.querySelector('[data-a="close"]')).focus({preventScroll:true});
  }
  function finish() {
    round=null;
    dialog.close();
    render();
  }
  function vote(known) {
    if((round && !round.open)||(!round && (!revealed||rated)))return;
    const c=round?round.queue[round.index]:card;
    if(!c)return;
    marks[c.id]=StudyEngine.rate(marked(c),known,day(),data.intervalDays);
    save();
    if(round){
      if(!known)round.missed.push(c);
      round.index++;round.open=false;
      paintRound();
    } else {
      rated=true;
      render();
    }
  }
  function choose(c) {
    if (!c) return;
    if(dialog.open){round=null;dialog.close()}
    card=c;
    scene=book.diagrams.find(s=>s.section===card.section);
    last[book.id]=c.code;
    focus=0;toggles.clear();revealed=false;rated=false;openNote=drafts.has(c.id);
    mode="map";
    save();
  }
  function openLab(item) {
    lab=item||bookLabs()[0];
    ticks=[...lab.presets[0].ticks];
    mode="labs";
  }
  function render() {
    document.documentElement.dataset.tone=dark?"dark":"light";
    rail();topbar();
    $("#content").innerHTML=mode==="map"?mapView():mode==="labs"?labView():libraryView();
    if(mode==="labs"){
      labReport();
      const active=$(".labnav .active");
      if(active) active.parentNode.scrollLeft=active.offsetLeft-active.parentNode.offsetLeft-12;
    }
    if(mode==="library")searchResults();
  }
  function menu(show) {
    $("#shell").classList.toggle("expanded",show);
    $("#main").inert=show && innerWidth<=1020;
    if(show)$("#menu .chosen").focus();
    else $('#top [data-a="menu"]').focus({preventScroll:true});
  }
  function dispatch(action,value) {
    let scroll=true, target="";
    const expanded=$("#shell").classList.contains("expanded");
    if (action==="menu")return menu(!expanded);
    if (expanded)menu(false);
    switch (action) {
      case "backup":return openBackup();
      case "import":return chooser.click();
      case "export":return exportBackup();
      case "cancelBackup":return exchange.close();
      case "confirmBackup":return importBackup();
      case "course":
        book=data.courses.find(c=>c.id===Number(value));
        query="";filter="全部";lab=null;
        choose(book.cards.find(c=>c.code===last[book.id]));
        break;
      case "section":
        choose(book.cards.find(c=>c.section===value));
        break;
      case "offset": {
        const to=book.diagrams[book.diagrams.indexOf(scene)+Number(value)];
        if (to) choose(inSection(to)[0]);
        break;
      }
      case "mode":
        if(value==="labs" && !lab)openLab();
        else mode=value;
        break;
      case "lab":openLab(labs.get(value));break;
      case "preset":
        ticks=[...lab.presets[Number(value)].ticks];labReport();return;
      case "search":mode="library";query="";filter="全部";target="#find";break;
      case "filter":
        if(mode!=="library")query="";
        filter=value;mode="library";
        break;
      case "tone":
        dark=!dark;save();
        document.documentElement.dataset.tone=dark?"dark":"light";
        topbar();return;
      case "toggle":
      case "focus": {
        const i=Number(value);
        if(action==="focus")focus=i;
        else if(toggles.has(i))toggles.delete(i);else toggles.add(i);
        $("#visual").innerHTML=mapGraphic();
        $(`#visual [data-a="${action}"][data-v="${i}"]`)?.focus({preventScroll:true});
        return;
      }
      case "reading":read=value==="1";save();scroll=false;break;
      case "card":
        choose(book.cards.find(c=>c.code===value));target="#cue";break;
      case "another":
        choose(book.cards[(book.cards.indexOf(card)+1)%book.cards.length]);target="#cue";break;
      case "pin":
        marks[card.id]={...marked(card),pinned:!marked(card).pinned};
        save();toast(marked(card).pinned?"已收藏":"已取消收藏");
        scroll=false;break;
      case "note":openNote=true;target="#my-note";break;
      case "save":
        marks[card.id]={...marked(card),note:$("#my-note").value.trim().slice(0,600)};
        save();toast(marked(card).note?(persistent?"笔记已保存":"本次窗口内已记录"):"笔记已清空");
        // falls through
      case "discard":drafts.delete(card.id);openNote=false;target="#cue";break;
      case "reveal":
        if(round){round.open=true;return paintRound()}
        revealed=true;scroll=false;break;
      case "vote":return vote(value==="1");
      case "begin":return startRound(value==="section"?StudyEngine.focused(inSection(scene),marks,day()):plan().batch);
      case "retry":return startRound(round.missed);
      case "close":return finish();
      default:return;
    }
    render();
    if(action==="reveal")$('#cue [data-a="vote"]')?.focus({preventScroll:true});
    if(target==="#find" || target==="#my-note")$(target).focus();
    if(target==="#cue" && innerWidth<=795)$("#cue").scrollIntoView({block:"start"});
    else if (scroll && target!=="#my-note")window.scrollTo(0,0);
  }
  document.addEventListener("click",event=>{
    const b=event.target.closest("button[data-a]");
    if(b && !b.disabled)dispatch(b.dataset.a,b.dataset.v);
  });
  document.addEventListener("input",event=>{
    const el=event.target;
    if(el.id==="my-note") drafts.set(card.id,el.value);
    if(el.id==="find"){query=el.value;searchResults()}
    if(el.dataset.knob!==undefined) {
      ticks[Number(el.dataset.knob)]=Number(el.value);
      labReport();
    }
  });
  document.addEventListener("keydown",event=>{
    if(dialog.open||exchange.open)return;
    if(event.key==="Escape" && $("#shell").classList.contains("expanded"))menu(false);
    if((event.ctrlKey||event.metaKey) && event.key.toLowerCase()==="k"){
      event.preventDefault();dispatch("search","");
    }
  });
  dialog.addEventListener("cancel",event=>{event.preventDefault();finish()});
  window.addEventListener("resize",()=>{
    if(innerWidth>1020 && $("#shell").classList.contains("expanded"))menu(false);
  });
  window.addEventListener("beforeunload",event=>{
    if(drafts.size){event.preventDefault();event.returnValue=""}
  });
  render();
})();
