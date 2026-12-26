(() => {
  const host = document.createElement('aside');
  document.body.append(host);
  const root = host.attachShadow({mode:'open'});
  root.innerHTML = `
  <style>
    :host{position:fixed;bottom:16px;right:16px;z-index:1000;font:15px/1.45 system-ui,sans-serif;color:#10264e;text-align:left}
    *{box-sizing:border-box}
    button,input{font:inherit;color:inherit}
    button,a{cursor:pointer;border:none;font-weight:600}
    button:hover,a:hover{filter:brightness(.92)}
    button:disabled{opacity:.6;cursor:wait}
    #toggle,form button{background:#1247bb;color:white;border-radius:24px;padding:12px 18px}
    #toggle{float:right;box-shadow:0 5px 20px #122f6940}
    section{width:min(378px,calc(100vw - 32px));max-height:calc(100dvh - 34px);display:flex;flex-direction:column;background:white;border:1px solid #ceddf2;border-radius:22px;box-shadow:0 16px 60px #10264e40;overflow:auto}
    [hidden]{display:none!important}
    header,form,nav{display:flex;gap:8px;align-items:center;padding:12px}
    header{background:#103e9a;color:white}
    header strong{flex:1}
    header button{background:transparent;color:white;font-size:14px;padding:5px}
    #close{font-size:23px;line-height:1}
    #log{height:min(285px,40dvh);min-height:95px;overflow:auto;background:#f5f8ff;padding:14px;overscroll-behavior:contain}
    p{width:fit-content;max-width:92%;white-space:pre-wrap;overflow-wrap:anywhere;background:white;margin:0 0 10px;border-radius:14px 14px 14px 2px;padding:10px 13px}
    .mine{margin-left:auto;color:white;background:#006a4c;border-radius:14px 14px 2px}
    #typing{animation:pulse .8s ease-in-out infinite alternate}
    @keyframes pulse{from{opacity:.5}to{opacity:1}}
    @media(prefers-reduced-motion:reduce){#typing{animation:none}}
    nav{flex-wrap:wrap;gap:6px}
    nav button,a{background:#eaf2ff;color:#1646a2;padding:7px 11px;font-size:13px;border-radius:16px;text-decoration:none}
    a{display:block;margin-top:8px;color:#006a4c;background:#dff5ec}
    label,small{display:block;font-size:12px;padding:0 14px 5px;color:#52607c}
    form input{flex:1;min-width:0;border-radius:20px;padding:10px 12px;border:1px solid #b7c6de;font-size:16px}
    form button{padding:10px 14px}
  </style>
  <button id="toggle" aria-controls="panel" aria-expanded="false">Chat with FindX</button>
  <section id="panel" aria-label="FindX Assistant" hidden>
    <header><strong>FindX Assistant</strong><button id="clear">Clear</button><button id="close" aria-label="Close chat">×</button></header>
    <div id="log" role="log" aria-live="polite"></div>
    <nav aria-label="Quick questions">
      <button>Lost item</button><button>Found item</button><button>Claim</button>
      <button>My status</button><button>Wall of Honesty</button><button>Sign up</button>
    </nav>
    <label hidden><input type="checkbox"> I am 18+ and want Gemini replies. Google may review my question, topic and reply for training.</label>
    <small>Keep passwords, contact details and IDs out of chat.</small>
    <form><input maxlength="500" aria-label="Message" placeholder="Ask in English, हिंदी or Hinglish" required><button>Send</button></form>
  </section>`;
  const el = s => root.querySelector(s);
  const log = el('#log'), input = el('form input'), toggle = el('#toggle'), ai = el('label input');
  const actions = {
    LOST:['Report lost item','/User/report-lost'], FOUND:['Report found item','/User/report-found'],
    WALL:['See Wall of Honesty','/home#wall'], LOGIN:['Sign in','/api/login'],
    SIGNUP:['Create account','/api/register'], CLAIM:['View matched items','/my-reports'],
    MATCH:['My reports','/my-reports'], STATUS:['My reports','/my-reports']
  };
  let topic = null, pending;
  function bubble(text, kind='', action) {
    const p = document.createElement('p');
    p.className = kind;
    p.textContent = text;
    if (action) {
      const a = document.createElement('a');
      [a.textContent,a.href] = action;
      p.append(a);
    }
    log.append(p);
    while (log.children.length > 40) log.firstChild.remove();
    log.scrollTop = log.scrollHeight;
    return p;
  }
  function reset() {
    pending?.abort();
    topic = null;
    ai.checked = false;
    input.value = '';
    log.replaceChildren();
    bubble('Hi! How can I help? Aap Hindi ya Hinglish mein bhi pooch sakte hain.');
  }
  function open(show) {
    toggle.hidden = show;
    toggle.setAttribute('aria-expanded',String(show));
    el('#panel').hidden = !show;
    (show ? input : toggle).focus();
  }
  toggle.onclick = () => open(true);
  el('#close').onclick = () => open(false);
  el('#clear').onclick = reset;
  root.addEventListener('keydown', e => { if (e.key === 'Escape') open(false); });
  window.addEventListener('pagehide', reset);
  reset();
  async function ask(message) {
    if (!message || pending) return;
    pending = new AbortController();
    const signal = pending.signal;
    const timeout = setTimeout(() => pending?.abort('timeout'), 15000);
    const buttons = root.querySelectorAll('nav button, form button');
    buttons.forEach(b => b.disabled = true);
    bubble(message,'mine');
    const typing = bubble('FindX is typing…');
    typing.id = 'typing';
    try {
      const res = await fetch('/api/chatbot', {
        method:'POST', headers:{'Content-Type':'application/json'}, signal,
        body:JSON.stringify({message,topic,useGemini:ai.checked})
      });
      if (!res.ok) throw Error();
      const data = await res.json();
      if (signal.aborted) return;
      topic = data.topic;
      el('label').hidden = !data.geminiAvailable;
      bubble((data.generated ? 'Gemini · ' : '') + data.answer,'',actions[topic]);
    } catch {
      if (!signal.aborted || signal.reason === 'timeout') bubble('FindX is taking longer than usual. Please try again.');
    } finally {
      clearTimeout(timeout);
      typing.remove();
      pending = null;
      buttons.forEach(b => b.disabled = false);
      log.scrollTop = log.scrollHeight;
    }
  }
  el('form').onsubmit = e => {
    e.preventDefault();
    if (!pending && input.value.trim()) { ask(input.value.trim()); input.value = ''; }
  };
  el('nav').onclick = e => { if (e.target.tagName === 'BUTTON') ask(e.target.textContent); };
})();
