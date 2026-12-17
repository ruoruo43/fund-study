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
    settings:"M4 7h16M4 17h16M9 3v8M15 13v8",menu:"M3 6h18M3 12h18M3 18h18",close:"M5 5l14 14M19 5 5 19",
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
  // Edition and course are part of the storage key/destination. Keep a typed screen
  // and its exact ID together so a restart never silently substitutes the first card.
  const positions=Object.create(null);
  for(const c of data.courses) {
    const raw=saved.positions?.[c.id], legacy=c.cards.find(x=>x.code===saved.last?.[c.id]);
    const prior=typeof raw==="string"?raw.slice(2):"";
    if(typeof raw==="string" && raw.startsWith("c:") && c.cards.some(x=>x.code===prior)) positions[c.id]=raw;
    else if(typeof raw==="string" && raw.startsWith("s:") && c.diagrams.some(x=>x.section===prior)) positions[c.id]=raw;
    else if(legacy) positions[c.id]=(c.cards.find(x=>x.section===legacy.section)===legacy?"s:"+legacy.section:"c:"+legacy.code);
  }
  const resumeCard=c=>{
    const position=positions[c.id], id=position?.slice(2);
    return (position?.startsWith("c:")?c.cards.find(x=>x.code===id):c.cards.find(x=>x.section===id))||c.cards[0];
  };
  let card=resumeCard(book);
  let scene=book.diagrams.find(x=>x.section===card.section);
  let mode="home", focus=0, read=!!saved.read, dark=saved.dark??matchMedia("(prefers-color-scheme: dark)").matches;
  let revealed=false, rated=false, openNote=false, round=null, lab=null, ticks=[], query="", filter="全部";
  let toggles=new Set(), drafts=new Map(), extras=new Set(), timer;
  const marked=c=>marks[c.id]||{};
  const isDue=c=>marked(c).lastDay>=0 && marked(c).dueDay<=day();
  const plan=()=>StudyEngine.route(book,marks,day());
  const bookLabs=()=>Array.from(new Set(book.cards.map(c=>c.experiment).filter(Boolean))).map(id=>labs.get(id));
  const inSection=s=>book.cards.filter(c=>c.section===s.section);
  const chapter=()=>book.chapters[Number(scene.section.split(".")[0])-1];
  const showStatus=()=>{$("#status").textContent=persistent?"":"当前浏览器不允许保存。本次记录仅在这个窗口打开期间有效。"};
  function save() {
    if(!persistent)return;
    try{localStorage.setItem(storageKey,JSON.stringify({course:book.id, marks, positions, read, dark}))}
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
    const nav=[["home","map","学习首页"],["labs","lab","图解实验"],["library","cards","考点卡片"]];
    $("#menu").innerHTML=`
      <div id="logo">
        ${art("sail","mark")}<span class="wordmark">知屿</span>
        ${tool("menu","close","收起目录","","mobile-only")}
      </div>
      <div class="menu-switch" aria-label="切换科目">${data.courses.map(c=>button("course",c.id,h(c.label),c===book?"chosen":"",`aria-pressed="${c===book}"`)).join("")}</div>
      <nav id="nav" aria-label="学习入口">${nav.map(([id,symbol,title])=>button("mode",id,icon(symbol)+title,mode===id?"active":"",mode===id?'aria-current="page"':"")).join("")}</nav>
      <div class="menu-label">章节</div>
      <div id="chapters">
        ${book.chapters.map(ch=>{
          const diagrams=book.diagrams.filter(d=>d.section.startsWith(ch.number+"."));
          const on=section===ch.number && mode==="map";
          return button("section",diagrams[0].section,`<span class="num">${ch.number}</span><b>${h(ch.label)}</b>${icon("chevron")}`,"chapter "+(on?"active":""))+
            (on?`<div class="children">${diagrams.map(d=>button("section",d.section,`<span class="num">${d.section}</span>${h(d.title)}`,"section "+(d===scene?"selected":""),d===scene?'aria-current="step"':"")).join("")}</div>`:"")
        }).join("")}
      </div>`;
    $("#chapters").scrollTop=previous;
    const active=$("#chapters .selected");
    if(active && innerWidth>1020)active.scrollIntoView({block:"nearest"});
  }
  function topbar() {
    $("#top").innerHTML=`
      <div class="crumbs">${tool("menu","menu","打开目录","","mobile-only")}
        <strong>${h(book.label)}</strong>
        ${mode==="home"?"":button("mode","home","学习首页","textbtn top-home mobile-only")}
      </div>
      <div class="row">
        ${tool("search","find","搜索考点和笔记","","","aria-keyshortcuts='Control+k'")}
        ${tool("settings","settings","设置")}
      </div>`;
    showStatus();
  }
  const fold=(id,title,open,body,sub="")=>`
    <section class="plainfold">
      ${button("fold",id,`<span><b>${h(title)}</b>${sub?` <small>${h(sub)}</small>`:""}</span>${icon("chevron")}`,
        "fold-head",`aria-expanded="${open}" aria-controls="fold-${id}"`)}
      <div id="fold-${id}"${open?"":" hidden"}>${open?body():""}</div>
    </section>`;
  const quiet=(a,v,title,detail="",symbol="")=>button(a,v,`${symbol?icon(symbol):""}<span><b>${h(title)}</b>${detail?`<small>${h(detail)}</small>`:""}</span>${icon("chevron")}`,"quiet-line");
  function homeView() {
    const p=plan();
    return `<div class="focus-page landing">
      <header class="focus-title"><h1>学习</h1><p>${h(book.name)}</p></header>
      <section class="start-card">
        <div class="between"><div><small>${positions[book.id]?"上次学到":"从这里开始"}</small>
          <h2>${h(positions[book.id]?.startsWith("c:")?card.title:scene.title)}</h2>
          <p>${positions[book.id]?.startsWith("c:")?"考点卡 · "+h(card.code):"第 "+chapter().number+" 章 · "+h(scene.section)}</p></div>
          ${art("sail")}</div>
        ${button("resume","","继续学习","primary")}
      </section>
      <div class="plain-list">
        ${p.batch.length?quiet("begin","","回忆 "+p.batch.length+" 张",p.due.length?p.due.length+" 张已到期":"","repeat"):""}
        <div class="mobile-only">${quiet("mode","labs","图解实验","","lab")}</div>
      </div>
      ${fold("records","我的记录",extras.has("records"),()=>`
        ${quiet("filter","已收藏","我的收藏","","star")}${quiet("filter","我的笔记","我的笔记","","note")}
        ${quiet("filter","待回忆","待回忆",p.due.length+" 张")}
        <div id="mastery"><small>已自评 ${p.reviewed} / ${book.cards.length}</small>${track(p.reviewed,book.cards.length)}</div>`)}
    </div>`;
  }
  // All scene state is local to this view; it never enters marks, quiz statistics or backups.
  const visual = JSON.parse($("#art").textContent);
  const uid=()=>book.id+"/"+scene.section;
  const task=()=>visual.cases[uid()];
  let picked=-1, pair=[0,1], live=false;
  const defs=Object.entries(visual.pictures).map(([id,a])=>
    `<symbol id="pic-${h(id)}" viewBox="0 0 ${a.w} ${a.h}">
      ${a.layers.map(([c,s,d])=>`<path d="${h(d)}" ${s?`fill="none" stroke="#${h(c)}" stroke-width="${s}" stroke-linecap="round" stroke-linejoin="round"`:`fill="#${h(c)}"`}/>`).join("")}
    </symbol>`).join("");
  document.body.insertAdjacentHTML("afterbegin",`<svg aria-hidden="true" width="0" height="0" style="position:absolute;pointer-events:none"><defs>${defs}</defs></svg>`);
  const art=(id,cls="")=>`<svg aria-hidden="true" viewBox="0 0 ${visual.pictures[id].w} ${visual.pictures[id].h}" preserveAspectRatio="xMidYMid slice" class="art ${cls}"><use href="#pic-${h(id)}"/></svg>`;
  const imageAt=(id,x,y,w,hgt=w)=>`<use href="#pic-${h(id)}" x="${x}" y="${y}" width="${w}" height="${hgt}"/>`;
  const pressed=(on)=>`aria-pressed="${on}"`;
  function thought() {
    const t=task(), ok=picked===t.answer;
    return `<section class="thinking">
      <p>${h(t.prompt)}</p>
      <div class="pick">${t.choices.map((label,i)=>{
        const yes=picked!==-1 && i===t.answer, no=picked===i && !yes;
        return button("case",i,`<span>${yes?icon("check"):no?icon("close"):i===0?"A":"B"}</span>${h(label)}`,
          yes?"yes":no?"no":"",pressed(picked===i));
      }).join("")}</div>
      <small>不计入做题次数</small>
      <div class="why" aria-live="polite">${picked>=0?`<strong>${ok?"对了。":"再想一步："}</strong>${h(t.why)}`:""}</div>
      </section>`;
  }
  function trade() {
    const sale=focus===1;
    const money=sale?"98 元":"100 元", payer=sale?"买家小周":"认购人小林", payee=sale?"卖家小林":"发行企业";
    const summary=sale?"小林收到 98 元":"企业收到 100 元";
    const reason=sale?"小林把原来的债券卖给小周。这次买卖没有发行新债，企业不再收款。":
      "小林认购新发行的债券，钱进了企业。企业融资，小林拥有债权。";
    const skin="#074b55", rust="#983f0c";
    const txt=(str,x,y,size,ink=skin)=>`<text x="${x}" y="${y}" font-size="${size}" font-weight="750" text-anchor="middle" fill="${ink}">${h(str)}</text>`;
    const chip=(str,x,w,light="#f8fffa",ink=skin)=>`<rect rx="12" x="${x-w/2}" y="149" width="${w}" height="24" fill="${light}"/>${txt(str,x,166,13,ink)}`;
    const arrow=(d,ink)=>`<g fill="none" stroke-linecap="round" stroke-linejoin="round"><path stroke="#ffffffc7" stroke-width="5.8" d="${d}"/><path stroke="${ink}" stroke-width="3" d="${d}"/></g>`;
    const token=(id,y)=>`<g class="token ${id}"><circle cx="180" cy="${y}" r="18" fill="#fffdf4"/>${imageAt(id,165,y-15,30)}</g>`;
    return `<div class="voyage-bar between">
      <div class="switch-stage">${["首次发行","二级转手"].map((t,i)=>button("focus",i,t,focus===i?"current":"",pressed(focus===i))).join("")}</div>
      ${button("play","",icon("repeat")+"重播","textbtn")}</div>
      <svg viewBox="0 0 360 206" class="harbor ${live?"play":""}" role="img" aria-label="${payer}付${money}给${payee}，${payee}将 1 张债券交给${payer}。">
        ${imageAt("harbor",0,0,360,206)}
        ${imageAt(sale?"buyer":"investor",3,35,110)}
        ${imageAt(sale?"investor":"issuer",247,35,110)}
        ${arrow("M106 75Q180 27 254 75 M250 61L254 75 240 77",skin)}
        ${arrow("M254 103Q180 151 106 103 M120 101L106 103 110 117",rust)}
        ${txt(money,180,25,17)}
        ${chip(payer,58,87)}${chip(payee,302,87)}
        ${chip("1 张债券",180,77,"#fff2d8",rust)}
        ${token("coins",51)}${token("certificate",127)}
      </svg>
      <div class="explain" aria-live="polite">
        <div class="between"><h3>${summary}</h3><small>示例价格，不计利息与费用</small></div>
        <p>${reason}</p>
      </div>`;
  }
  function compare() {
    const special=uid()==="3/1.1", nodes=scene.nodes, images=task().images;
    const values=special?[
      ["issuer","非上市股权",["股东权益","分红与退出价差","退出时点通常不确定","需要寻找买方与议价"][focus]],
      ["certificate","贷款",["对借款人的债权","按约收取本息","通常有约定到期日","转让也受合同及规则限制"][focus]]
    ]:pair.map(i=>[images[i],nodes[i].label,nodes[i].text]);
    const lenses=nodes.map((n,i)=>{
      const on=special?focus===i:pair.includes(i);
      return button(special?"focus":"pair",i,(special?"":art(images[i]))+h(n.label),
        on?(special||pair[0]===i?"current":"gold"):"",pressed(on));
    }).join("");
    return `<div class="lens">
      ${special?`<div class="switch-stage">${lenses}</div>`:""}
      <div class="two-sides">
        ${values.map(([image,title,detail],i)=>button("toggle",i,`${art(image)}<b>${h(title)}</b><span>${toggles.has(i)?"点击揭晓":h(detail)}</span>`,
          "side",pressed(toggles.has(i)))).join("")}
        <span class="versus">VS</span>
      </div>
      <small>点击图案遮住解释，${special?"切换上方维度试着复述。":"点击下方项目换一组对照。"}</small>
      ${special?"":`<div class="pair-options">${lenses}</div>`}
    </div>`;
  }
  function checkpoints() {
    return `<div class="checklist">
    <div class="between"><h3>核对思路</h3><small>已核对 ${toggles.size} / ${scene.nodes.length} 步</small></div>
    ${scene.nodes.map((n,i)=>button("toggle",i,`${art(task().images[i])}<div><b>${i+1}.　${h(n.label)}</b>
        <p>${h(n.text)}</p></div><span>${toggles.has(i)?icon("check"):""}</span>`,
      toggles.has(i)?"chosen":"",`role="checkbox" aria-checked="${toggles.has(i)}"`)).join("")}</div>`;
  }
  function illustratePath() {
    const list=scene.nodes, images=task().images;
    const footer=`<div class="explain row" aria-live="polite">
       <div><strong class="brand">${focus+1} / ${list.length}　${h(list[focus].label)}</strong>
       <p>${h(list[focus].text)}</p></div>${tool("focus","next","下一个节点",(focus+1)%list.length)}</div>`;
    const nodes=list.map((n,i)=>button("focus",i,`<span>${art(images[i])}</span><b>${h(n.label)}</b>`,
       "node"+(focus===i?" chosen":""),pressed(focus===i))).join("");
    if (scene.type==="Roles"){
      const lines=list.length===3?"M25 21Q25 50 50 50Q75 50 75 21M50 50V79":
        "M25 21Q25 50 50 50Q75 50 75 21 M25 79Q25 50 50 50Q75 50 75 79";
      return `<div class="constellation">
        <svg aria-hidden="true" class="lines" viewBox="0 0 100 100" preserveAspectRatio="none"><path d="${lines}" vector-effect="non-scaling-stroke"/></svg>
        ${nodes}<b class="axis">${h(scene.title)}</b></div>${footer}`;
    }
    if (scene.type==="Time"){
      return `<div class="timeline">
        <div class="mile">${art(images[focus])}<div><small>${uid()==="1/2.3"?"行业里程碑":"阶段 "+(focus+1)}</small>
          <h3>${h(list[focus].label)}</h3></div></div>
        <div class="events">${list.map((n,i)=>button("focus",i,`<i></i><b>${h(n.label)}</b>`,
          "event "+(focus>i?"passed":focus===i?"here":""),pressed(focus===i))).join("")}</div>
        </div>${footer}`;
    }
    const track=list.length===3?"M16.66 36C33 36 33 64 50 64S66 36 83.33 36":
      "M12.5 36C25 36 25 64 37.5 64S50 36 62.5 36S75 64 87.5 64";
    return `<div class="voyage">
      ${art("harbor","coast")}
      <svg class="lines" role="presentation" viewBox="0 0 100 100" preserveAspectRatio="none">
        <path d="${track}" vector-effect="non-scaling-stroke"/>
      </svg>${nodes}</div>${footer}`;
  }
  function mapGraphic() {
    const list=scene.nodes;
    if(read) return `<div class="reading-path">${list.map((n,i)=>`<p>${i+1}. <strong>${h(n.label)}</strong>：${h(n.text)}${/[。！？]$/.test(n.text)?'':'。'}</p>`).join("")}
      ${inSection(scene).map(c=>`<details><summary>${h(c.code)} · ${h(c.title)}</summary><p><b>${h(c.question)}</b></p><p>${h(c.answer)}</p></details>`).join("")}</div>`;
    const graphic=uid()==="1/1.1"?trade():scene.type==="Compare"?compare():
        scene.type==="Check"?checkpoints():illustratePath();
    live=false;
    return graphic+fold("case","情境练习",extras.has("case"),thought);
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
      ${!revealed?button("reveal","","查看思路","primary full")+`<small>自评不计入做题次数。</small>`:
        `<div class="answer" aria-live="polite"><strong>参考思路</strong><p>${h(card.answer)}</p></div>
        ${supplement?`<details><summary>${h(supplement.title)}</summary><p>${h(supplement.text)}</p></details>`:""}
        ${rated?`<div class="between"><strong class="good">自评已保存 · ${next(card)}</strong>${button("another","","下一张 "+icon("next"),"textbtn")}</div>`:voteButtons("没想起的卡片会留在待回忆里。提前复习不推迟原定日期。")}`}
      ${openNote?`<div class="note-edit stack narrow-gap"><label for="my-note" class="label">我的笔记 · 仅在本机浏览器保存</label>
        <textarea maxlength="600" rows="4" id="my-note" placeholder="用自己的话记下关键区别…">${h(text)}</textarea>
        <div class="between">${button("discard","","放弃修改","textbtn")}${button("save","","保存笔记","secondary")}</div></div>`:
        m.note&&revealed?`<p class="note">${h(m.note)}</p>`:""}
      ${m.lastDay>=0?`<small>${next(card)}</small>`:""}
      <details class="sources"><summary>核对来源 · ${card.references.length} 条</summary>${card.references.map(r=>source(r.title,r.url)).join("")}</details>
    </section>`;
  }
  const cueList=cards=>`<section class="cue-list" aria-label="本节考点">${cards.map(c=>button("card",c.code,`<span class="code num">${h(c.code)}</span><strong>${h(c.title)}</strong>${c.experiment?icon("lab"):""}<span class="ability">${isDue(c)?"待回忆":h(c.ability)}</span>`,"cue-row "+(card===c?"active":""),`aria-pressed="${card===c}"`)).join("")}</section>`;
  function mapView() {
    const list=inSection(scene);
    const linked=book.diagrams.find(s=>s.section===scene.related);
    const index=book.diagrams.indexOf(scene);
    const experiments=Array.from(new Set(list.filter(c=>c.experiment).map(c=>c.experiment)));
    return `<div class="focus-page lesson">
      <div class="headline between"><h1>${h(scene.section)}　${h(scene.title)}</h1>
        ${button("reading",read?"0":"1",read?"返回图解":"顺序阅读","textbtn")}</div>
      <article class="card diagram">
        <div class="intro"><h2>${h(scene.focus)}</h2></div>
        <div id="visual">${mapGraphic()}</div>
      </article>
      ${fold("recap","本节回顾",extras.has("recap"),()=>`<div class="recap-body stack">
        ${button("begin","section","本节回忆 · "+Math.min(list.length,5)+" 张","secondary")}
        ${read?"":cueList(list)}${extras.has("cue")?cue():""}
      </div>`,read?"":list.length+" 个考点")}
      <nav class="between next-links" aria-label="图解顺序">
        ${button("offset",-1,icon("prev")+"上一节","textbtn",index===0?"disabled":"")}
        ${button("offset",1,"下一节"+icon("next"),"textbtn",index===book.diagrams.length-1?"disabled":"")}
      </nav>
      ${fold("related","相关内容",extras.has("related"),()=>`
        ${experiments.map(id=>quiet("lab",id,labs.get(id).title,"图解实验","lab")).join("")}
        ${quiet("section",linked.section,linked.section+"　"+linked.title,"关联图解")}
        <p class="source-line">${source("核对协会考纲（PDF）",book.source)}</p>`)}
    </div>`;
  }

  const fmt=StudyEngine.fmt;
  const labIcons={"UnitValue":"fund","Exposure":"shield","PriceEarnings":"issuer","Weight":"scales","Units":"certificate","Redemption":"coins","Equity":"bank","Discount":"clock","Ownership":"partners","Timing":"calendar","Returns":"chart","Waterfall":"ledger"};
  const swatches=["#027572","#ec9b35","#527fbd","#215661"];
  const unitText=(k,n)=>fmt(n/k.scale)+k.unit;
  function splitRing(points,spec) {
    const total=points.reduce((s,n)=>s+n,0);
    let angle=0;
    const segments=points.map((n,i)=>{
      if(!n||!total)return "";
      const span=100*n/total;
      const path=`<circle cx="60" cy="60" r="49" pathLength="100" stroke="${swatches[i]}" stroke-width="15"
        fill="none" stroke-dasharray="${span} ${100-span}" stroke-dashoffset="${-angle}" transform="rotate(-90 60 60)"/>`;
      angle+=span;
      return path;
    });
    const legend=points.map((n,i)=>`<div><i style="background:${swatches[i]}"></i>${h(spec.labels[i])}
      <strong>${fmt(n)}${h(spec.unit)}</strong></div>`).join("");
    return `<div class="plot break-down">
      <svg viewBox="0 0 120 120" class="donut" aria-hidden="true">
        <circle cx="60" cy="60" r="49" fill="none" stroke="var(--edge)" stroke-width="15"/>
        ${segments.join("")}${imageAt(labIcons[lab.id],31,31,58)}
      </svg>
      <div class="break-keys">${legend}${total?"":"<small>各部分均为 0，暂无占比。</small>"}</div>
    </div>`;
  }
  function plot(result) {
    const spec=lab.presets[0].reading.plot;
    const {points,focus:i}=result;
    if(spec.type==="parts")return splitRing(points,spec);
    const svg=body=>`<svg aria-hidden="true" class="chart-svg" viewBox="0 0 502 178" preserveAspectRatio="xMidYMid meet">${body}</svg>`;
    const line=(x1,y1,x2,y2,dash="")=>`<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="currentColor" stroke-opacity="${dash ? .32 : .51}" stroke-width="1" stroke-dasharray="${dash||"none"}"/>`;
    const label=(pos,y,value,where="middle")=>`<text x="${pos}" y="${y}" text-anchor="${where}" font-size="13" font-weight="600" fill="var(--muted)">${h(value)}</text>`;
    const scale=numbers=>{
      const low=Math.min(...numbers,0),high=Math.max(...numbers,0);
      const y=n=>high===low?76:143-126*(n-low)/(high-low);
      const axis=(high===low?[0]:[low,(low+high)/2,high]).map(n=>
        label(55,y(n)+4,fmt(n)+spec.unit,"end")+line(66,y(n),489,y(n),n?"4 5":"")).join("");
      return {y,axis};
    };
    if (spec.type==="bridge") {
      const [a,b,,d]=points;
      const spans=[[0,a],[a,a+b],[a+b,d],[0,d]];
      const {y,axis}=scale(spans.flat());
      const body=spans.map(([start,stop],j)=>{
        const x=79+104*j;
        const fill=points[j]<0?"var(--rose)":swatches[j];
        return `<rect x="${x}" y="${Math.min(y(start),y(stop))}" width="76" height="${Math.abs(y(start)-y(stop))}" rx="5" fill="${fill}"/>`+
          (j<3?line(x+76,y(stop),x+104,y(stop),"4 3"):"")+label(x+38,167,spec.labels[j]);
      }).join("");
      return `<div class="plot">${svg(axis+body)}
        <div class="plot-legend">${points.map((n,j)=>`<span>${h(spec.labels[j])}<b>${fmt(n)}${h(spec.unit)}</b></span>`).join("")}</div></div>`;
    }
    const last=points.length-1, x=j=>69+416*j/last;
    const {y,axis}=scale(points);
    const stroke=points.map((n,j)=>x(j)+","+y(n)).join(" ");
    const color=points[i]<0?"var(--rose)":"var(--brand)";
    const tag=j=>`${j+spec.first} ${h(spec.xUnit)} · ${fmt(points[j])}${h(spec.unit)}`;
    const view=svg(axis+line(x(i),9,x(i),151,"5 4")+
      `<defs><linearGradient id="wave" x1="0" x2="0" y1="0" y2="1"><stop stop-color="${color}" stop-opacity=".22"/><stop offset="1" stop-color="${color}" stop-opacity=".03"/></linearGradient></defs>
      <polygon points="69,${y(0)} ${stroke} 485,${y(0)}" fill="url(#wave)"/>
      <polyline points="${stroke}" fill="none" stroke="${color}" stroke-width="3" stroke-linejoin="round"/>
      <circle cx="${x(i)}" cy="${y(points[i])}" r="12" fill="${color}" opacity=".2"/>
      ${points.map((n,j)=>`<circle cx="${x(j)}" cy="${y(n)}" r="${i===j?7:3.4}" stroke="var(--card)" stroke-width="${i===j?2:1.3}" fill="${color}"/>`+
        ((j===0||j===last||((j+1)%(last<12?2:6)===0))?label(x(j),166,(j+spec.first)+spec.xUnit):"")+
        `<rect data-point="${j}" x="${x(j)-208/last}" y="6" width="${416/last}" height="146" fill="transparent" style="cursor:pointer"><title>${tag(j)}</title></rect>`).join("")}`);
    const arrow=lab.id==="Timing"?`<div class="money-story">
      <div><small>今天投入</small><b>100 万</b></div>
      <div class="flow-duration"><strong>${ticks[1]} 年</strong>
        <div>${Array.from({length:ticks[1]},()=>"<i></i>").join("")}<span>›</span></div></div>
      <div><small>到期收回</small><b>${ticks[0]} 万</b></div>
      </div>`:"";
    return `<div class="plot">${arrow}
      <div class="between"><small>点曲线切换${h(spec.xLabel)}</small><b style="color:${color}">当前 ${tag(i)}</b></div>
      ${view}
      <details><summary>逐点读数</summary><div class="read-points">${points.map((n,j)=>button("point",j,tag(j),j===i?"secondary":"",pressed(j===i))).join("")}</div></details>
    </div>`;
  }
  function labReport() {
    const result=StudyEngine.calculate(lab,ticks);
    $("#lab-report").innerHTML=`
      <div class="between lab-head">
        <div><small>${h(lab.presets[0].reading.label)}</small><div class="lab-result${result.value.startsWith("-")?" loss":""}" role="status">${h(result.value)}</div></div>

      </div>
      ${plot(result)}`;
    const explanation=$("#lab-explain");
    if(explanation)explanation.innerHTML=`<p>${h(result.meaning)}</p><p class="calc">${h(result.formula)}</p><small>${h(lab.assumption)} · ${source("查阅依据",lab.source)}</small>`;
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
    return `<div class="focus-page">
      <div class="headline between"><h1>${h(lab.title)}</h1>${button("preset","0","重置","textbtn")}</div>
      ${fold("labs","切换实验",extras.has("labs"),()=>`<nav class="lab-list" aria-label="实验场景">${bookLabs().map(l=>
        button("lab",l.id,`<b>${h(l.title)}</b>${icon("chevron")}`, "quiet-line lab-link"+(l===lab?" active":""),
          l===lab?'aria-current="step"':"")).join("")}</nav>`)}
      <section class="card pad stack">
        <h2>${h(lab.prompt)}</h2>
        <div id="lab-report"></div>
        <div class="preset">${lab.presets.map((preset,i)=>button("preset",i,h(preset.title))).join("")}</div>
        <div class="inputs">${lab.controls.map((k,i)=>`<div class="knob">
          <label for="knob${i}">${h(k.label)}</label>
          <input type="range" id="knob${i}" min="${k.min}" max="${k.max}" step="1" value="${ticks[i]}" data-knob="${i}">
          <output id="out${i}" for="knob${i}"></output></div>`).join("")}</div>
      </section>
      ${fold("reason","原理与计算",extras.has("reason"),()=>`<div id="lab-explain"></div>`)}
      ${fold("labcards","对应考点",extras.has("labcards"),()=>related.map(c=>quiet("card",c.code,c.title,c.code)).join(""))}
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
          <div class="between flex-wrap"><div class="row flex-wrap">${["全部","待回忆","已收藏","我的笔记"].map(name=>button("filter",name,h(name),filter===name?"secondary":"textbtn",`aria-pressed="${filter===name}"`)).join("")}</div>
            <span class="label" role="status" id="result-count"></span>
          </div>
          ${fold("filters","其他筛选",extras.has("filters"),()=>`<div class="row flex-wrap">${["没评过","考纲变化","有实验"].map(name=>button("filter",name,h(name),filter===name?"secondary":"textbtn",`aria-pressed="${filter===name}"`)).join("")}</div>`)}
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

  const settings=$("#settings");
  function paintSettings() {
    settings.innerHTML=`<div class="stack"><div class="between"><h2>设置</h2>${tool("closeSettings","close","关闭设置")}</div>
      ${quiet("tone","",dark?"切换到浅色":"切换到深色","",dark?"sun":"moon")}
      ${quiet("backup","","图解记录备份","","cards")}
      <details><summary>关于图解课堂</summary><p>本机记录与 Android 分开保存，可用备份互转。图解不是协会原题，不计入做题次数。点击来源链接才会打开外部网站。</p></details>
    </div>`;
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
  function choose(c, screen="s") {
    if (!c) return;
    if(dialog.open){round=null;dialog.close()}
    const different=scene.section!==c.section;
    if(different){ extras.delete("case"); extras.delete("recap"); extras.delete("cue"); extras.delete("related"); }
    card=c;
    scene=book.diagrams.find(s=>s.section===card.section);
    if(screen==="c")positions[book.id]="c:"+c.code;
    if(screen==="s")positions[book.id]="s:"+c.section;
    if(different){focus=0;picked=-1;pair=[0,1];live=false;toggles.clear();}
    revealed=false;rated=false;openNote=drafts.has(c.id);
    mode="map";
    save();
  }
  function openLab(item) {
    if(lab!==item){extras.delete("reason");extras.delete("labcards");}
    lab=item||bookLabs()[0];
    ticks=[...lab.presets[0].ticks];
    mode="labs";
  }
  function render() {
    document.documentElement.dataset.tone=dark?"dark":"light";
    rail();topbar();
    $("#content").innerHTML=mode==="home"?homeView():mode==="map"?mapView():mode==="labs"?labView():libraryView();
    if(mode==="labs"){
      labReport();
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
      case "settings":paintSettings();return settings.showModal();
      case "closeSettings":return settings.close();
      case "fold":
        if(extras.has(value))extras.delete(value);else extras.add(value);
        if(value==="case"){ $("#visual").innerHTML=mapGraphic(); }
        else render();
        $(`[data-a="fold"][data-v="${value}"]`)?.focus({preventScroll:true});
        return;
      case "backup":if(settings.open)settings.close();return openBackup();
      case "import":return chooser.click();
      case "export":return exportBackup();
      case "cancelBackup":return exchange.close();
      case "confirmBackup":return importBackup();
      case "course":
        book=data.courses.find(c=>c.id===Number(value));
        query="";filter="全部";lab=null;extras.clear();focus=0;picked=-1;pair=[0,1];live=false;toggles.clear();
        choose(resumeCard(book),null);
        mode="home";
        break;
      case "resume":
        if(positions[book.id]?.startsWith("c:")){
          choose(resumeCard(book),"c");extras.add("recap");extras.add("cue");target="#cue";
        } else choose(resumeCard(book),"s");
        break;
      case "section":
        choose(book.cards.find(c=>c.section===value),"s");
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
      case "lab":openLab(labs.get(value));extras.delete("labs");break;
      case "point": {
        const spec=lab.presets[0].reading.plot, n=Number(value);
        const axis={Timing:1,Discount:2,PriceEarnings:0}[lab.id];
        if (axis==null || !Number.isInteger(n) || n<0 || n>=spec.points.length)return;
        const open=$("#lab-report details")?.open;
        ticks[axis]=n+spec.first;
        labReport();
        if(open){$("#lab-report details").open=true; $("button[data-a=point][aria-pressed=true]")?.focus({preventScroll:true})}
        return;
      }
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
        topbar();if(settings.open)paintSettings();return;
      case "toggle":
      case "focus":
      case "pair":
      case "play":
      case "case": {
        const i=Number(value);
        if (action==="focus") {
          focus=i;
          live=true;
          if(scene.type==="Compare")toggles.clear();
        } else if (action==="pair") {
          if(i===pair[1])pair.reverse();
          else if(i!==pair[0])pair=[pair[1],i];
          toggles.clear();
        } else if (action==="play")live=true;
        else if (action==="case")picked=i;
        else if(toggles.has(i))toggles.delete(i);else toggles.add(i);
        $("#visual").innerHTML=mapGraphic();
        $(`#visual [data-a="${action}"][data-v="${value}"]`)?.focus({preventScroll:true});
        return;
      }
      case "reading":read=value==="1";save();scroll=false;break;
      case "card":
        choose(book.cards.find(c=>c.code===value),"c");extras.add("recap");extras.add("cue");target="#cue";break;
      case "another":
        choose(book.cards[(book.cards.indexOf(card)+1)%book.cards.length],"c");extras.add("recap");extras.add("cue");target="#cue";break;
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
    if(target==="#cue")$("#cue")?.scrollIntoView({block:"start"});
    else if (scroll && target!=="#my-note")window.scrollTo(0,0);
  }
  document.addEventListener("click",event=>{
    const point=event.target.closest("[data-point]");
    if(point)return dispatch("point",point.dataset.point);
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
    if(dialog.open||exchange.open||settings.open)return;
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
