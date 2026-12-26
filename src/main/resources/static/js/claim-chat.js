export function verifyClaim(item, report) {
  return new Promise(resolve => {
    const dialog = document.createElement('dialog');
    dialog.setAttribute('aria-label', 'FindX claim verification');
    dialog.style.cssText = 'width:min(440px,94vw);max-height:90dvh;padding:0;border:0;border-radius:21px;margin:auto;background:white;box-shadow:0 20px 80px #081b4866';
    const root = document.createElement('div');
    dialog.append(root);
    const view = root.attachShadow({mode:'open'});
    view.innerHTML = `
      <style>
        *{box-sizing:border-box}
        form{background:#f2f6ff;color:#10264e;font:15px/1.5 system-ui,sans-serif}
        header,footer{display:flex;align-items:center;justify-content:space-between;gap:8px}
        header{background:#1246ac;color:white;padding:14px 20px;font-weight:700}
        button{cursor:pointer;font:inherit;font-weight:650;border:0;border-radius:12px;padding:10px 16px;background:white;color:#1646a2}
        #cancel{background:transparent;color:white;font-size:23px;padding:0 6px}
        main{padding:18px;overflow-wrap:anywhere}
        small{display:block;color:#425478}
        p{max-width:95%;background:white;padding:12px 14px;border-radius:14px 14px 14px 2px;margin:12px 0}
        .answer{margin-left:auto;background:#00684d;color:white;border-radius:14px 14px 2px 14px}
        textarea{width:100%;padding:12px;border:1px solid #a1b8da;border-radius:12px;font:16px system-ui;resize:vertical}
        #error{color:#8b1b32}
        footer{margin-top:14px}
        #send{background:#00684d;color:white;margin-left:auto}
      </style>
      <form>
        <header>FindX · Claim verification<button type="button" id="cancel" aria-label="Cancel claim">×</button></header>
        <main>
          <strong></strong><small id="report"></small>
          <div role="log" aria-live="polite"></div>
          <textarea rows="3" maxlength="240" autocomplete="off" placeholder="Type your answer…" aria-label="Your answer"></textarea>
          <small id="error" role="alert"></small>
          <small>Only share item details. Never enter passwords, OTPs, card numbers or personal IDs.</small>
          <footer><button type="button" id="back">Back</button><button id="send">Continue →</button></footer>
        </main>
      </form>`;
    const el = selector => view.querySelector(selector);
    el('strong').textContent = item;
    el('#report').textContent = 'Your report: ' + report;
    const questions = [
      'What makes this item yours? Describe a mark, accessory or detail someone else might miss.',
      'Where and roughly when did you last have it? Include a nearby landmark if you can.'
    ];
    const answers = ['', ''];
    const input = el('textarea');
    let step = 0;
    let result = null;
    function bubble(text, mine) {
      const p = document.createElement('p');
      p.textContent = text;
      if (mine) p.className = 'answer';
      el('[role=log]').append(p);
    }
    function render() {
      el('[role=log]').replaceChildren();
      el('#error').textContent = '';
      for (let i = 0; i < step; i++) {
        bubble(questions[i]);
        bubble(answers[i], true);
      }
      const review = step === questions.length;
      bubble(review ? 'Ready to submit? FindX will compare these details with the reports. An admin will review your answers before approving collection.' : questions[step]);
      input.hidden = review;
      input.value = answers[step] || '';
      el('#back').hidden = !step;
      el('#send').textContent = review ? 'Submit claim' : step ? 'Review answers' : 'Continue →';
      (review ? el('#send') : input).focus();
      dialog.scrollTop = dialog.scrollHeight;
    }
    el('#back').onclick = () => {
      if (step < questions.length) answers[step] = input.value;
      step--;
      render();
    };
    el('#cancel').onclick = () => dialog.close();
    dialog.onclose = () => { dialog.remove(); resolve(result); };
    el('form').onsubmit = event => {
      event.preventDefault();
      if (step === questions.length) {
        result = {detail:answers[0], circumstances:answers[1]};
        dialog.close();
        return;
      }
      const value = input.value.trim().replace(/\s+/g,' ');
      if (value.length < 8 || !/[\p{L}\p{N}\p{M}]{3}/u.test(value)) {
        el('#error').textContent = 'Please give a specific detail in at least 8 characters.';
        return;
      }
      if (step && value.toLowerCase() === answers[0].toLowerCase()) {
        el('#error').textContent = 'Please describe where and when in a different answer.';
        return;
      }
      answers[step++] = value;
      render();
    };
    document.body.append(dialog);
    dialog.showModal();
    render();
  });
}

document.querySelectorAll('[data-verify]').forEach(button => {
  const form = button.form;
  form.addEventListener('submit', event => {
    if (!form.querySelector('input[name=detail]')) {
      event.preventDefault();
      button.click();
    }
  });
  button.onclick = async () => {
    if (!form.reportValidity()) return;
    const select = form.elements.namedItem('lostId');
    const proof = await verifyClaim(button.dataset.item, select.selectedOptions[0].textContent);
    if (!proof) return;
    for (const [name, value] of Object.entries(proof)) {
      const field = document.createElement('input');
      Object.assign(field, {type:'hidden', name, value});
      form.append(field);
    }
    button.disabled = true;
    form.requestSubmit();
    form.querySelectorAll('input[name=detail],input[name=circumstances]').forEach(field => field.remove());
    button.disabled = false;
  };
});
