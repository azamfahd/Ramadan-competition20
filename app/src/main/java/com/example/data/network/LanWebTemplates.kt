package com.example.data.network

object LanWebTemplates {

    fun portalHtml(): String = """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>بوابة المسابقة الرمضانية</title>
          <style>
            * { box-sizing: border-box; font-family: system-ui, -apple-system, 'Segoe UI', Tahoma, sans-serif; }
            body {
              margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
              background: linear-gradient(160deg, #063d2c 0%, #0b6e4f 55%, #124e3c 100%);
              color: #fff; padding: 20px;
            }
            .card {
              width: 100%; max-width: 460px; background: rgba(255,255,255,0.1);
              border: 1px solid rgba(244, 196, 48, 0.45); border-radius: 22px; padding: 28px;
              backdrop-filter: blur(10px); text-align: center;
            }
            h1 { margin: 0 0 8px; color: #f4c430; font-size: 26px; }
            p { margin: 0 0 24px; color: #e2f5ee; font-size: 15px; line-height: 1.6; }
            .btn {
              display: block; width: 100%; padding: 16px 20px; margin-bottom: 12px;
              border-radius: 14px; text-decoration: none; font-weight: 700; font-size: 18px;
              transition: transform 0.15s ease;
            }
            .btn:active { transform: scale(0.98); }
            .btn-tv { background: #f4c430; color: #052e21; }
            .btn-team { background: #ffffff; color: #0b6e4f; }
            .btn-cert { display: none; margin-top: 8px; background: rgba(255,255,255,0.14); color: #f8faf9; font-size: 14px; border: 1px solid rgba(255,255,255,0.3); }
          </style>
        </head>
        <body>
          <div class="card">
            <h1>المسابقة الرمضانية</h1>
            <p id="protoHint">شبكة محلية متزامنة بدون إنترنت. اختر نوع الشاشة للاتصال بالمسابقة:</p>
            <a class="btn btn-tv" href="/tv">📺 شاشة التلفاز / العرض الجماهيري</a>
            <a class="btn btn-team" href="/team">📱 هاتف رئيس الفريق (الجرس والإجابة)</a>
            <a id="certLink" class="btn btn-cert" href="/cert.crt">🔒 تنزيل شهادة الأمان المحلية (.crt)</a>
          </div>
          <script>
            if (location.protocol === 'https:') {
              document.getElementById('protoHint').textContent = 'اتصال محلي مشفر (HTTPS / WSS) بدون إنترنت. اختر نوع الشاشة:';
              document.getElementById('certLink').style.display = 'block';
            }
          </script>
        </body>
        </html>
    """.trimIndent()

    fun tvDisplayHtml(): String = """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>شاشة التلفاز - المسابقة الرمضانية</title>
          <style>
            * { box-sizing: border-box; font-family: system-ui, -apple-system, 'Segoe UI', Tahoma, sans-serif; }
            body {
              margin: 0; min-height: 100vh; background: radial-gradient(circle at top, #0d5c43 0%, #06281d 85%);
              color: #f8faf9; padding: 24px; display: flex; flex-direction: column; gap: 18px;
            }
            .header {
              display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px;
              background: rgba(255,255,255,0.08); border: 1px solid rgba(244,196,48,0.35);
              border-radius: 18px; padding: 16px 24px;
            }
            .title { font-size: 28px; font-weight: 800; color: #f4c430; }
            .sub { font-size: 17px; color: #d1fae5; margin-top: 4px; }
            .timer {
              font-size: 32px; font-weight: 900; padding: 10px 22px; border-radius: 14px;
              background: #b8860b; color: #fff; min-width: 110px; text-align: center;
            }
            .timer.danger { background: #dc2626; animation: pulse 0.8s infinite; }
            @keyframes pulse { 0%, 100% { transform: scale(1); } 50% { transform: scale(1.06); } }
            .scores { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16px; }
            .team-card {
              background: rgba(255,255,255,0.09); border-radius: 18px; padding: 18px;
              text-align: center; border: 2px solid rgba(255,255,255,0.16);
            }
            .team-card.active { border-color: #f4c430; background: rgba(244,196,48,0.16); }
            .team-name { font-size: 24px; font-weight: 700; }
            .team-pts { font-size: 48px; font-weight: 900; margin-top: 6px; color: #f4c430; }
            .buzzer-banner {
              display: none; background: #f4c430; color: #052e21; border-radius: 14px;
              padding: 12px 20px; text-align: center; font-size: 24px; font-weight: 800;
            }
            .question-box {
              flex: 1; background: rgba(255,255,255,0.97); color: #111827; border-radius: 24px;
              padding: 32px; display: flex; flex-direction: column; align-items: center;
              justify-content: center; text-align: center; gap: 16px;
              box-shadow: 0 18px 40px rgba(0,0,0,0.35);
            }
            .hints { display: flex; gap: 10px; flex-wrap: wrap; justify-content: center; }
            .pill {
              background: #e6f4ef; color: #0b6e4f; padding: 6px 14px; border-radius: 999px;
              font-weight: 700; font-size: 16px;
            }
            .q-text { font-size: 36px; font-weight: 800; line-height: 1.45; max-width: 960px; }
            .options {
              width: 100%; max-width: 860px; display: grid; grid-template-columns: repeat(2, 1fr);
              gap: 12px; margin-top: 8px;
            }
            @media (max-width: 680px) { .options { grid-template-columns: 1fr; } .q-text { font-size: 26px; } }
            .opt {
              background: #f3f4f6; border: 2px solid #d1d5db; border-radius: 14px;
              padding: 14px 18px; font-size: 22px; font-weight: 700; text-align: right;
            }
            .answer-box {
              display: none; width: 100%; max-width: 860px; background: #dcfce7;
              border: 2px solid #16a34a; color: #14532d; border-radius: 16px;
              padding: 16px 22px; font-size: 26px; font-weight: 800;
            }
            .footer { text-align: center; color: rgba(255,255,255,0.7); font-size: 14px; }
          </style>
        </head>
        <body>
          <div class="header">
            <div>
              <div id="compName" class="title">المسابقة الرمضانية</div>
              <div id="daySec" class="sub">اليوم 1</div>
            </div>
            <div id="timer" class="timer">30 ث</div>
          </div>

          <div id="scores" class="scores"></div>
          <div id="buzzerBanner" class="buzzer-banner"></div>

          <div class="question-box">
            <div id="hints" class="hints"></div>
            <div id="qText" class="q-text">بانتظار عرض السؤال التالي...</div>
            <div id="options" class="options"></div>
            <div id="answerBox" class="answer-box"></div>
          </div>

          <div id="organizer" class="footer"></div>

          <script>
            function render(s) {
              document.getElementById('compName').textContent = s.competitionName || 'المسابقة الرمضانية';
              document.getElementById('organizer').textContent = 'إدارة وتنظيم: ' + (s.organizerName || '');

              if (s.isLive === false) {
                document.getElementById('daySec').textContent = 'غير متصل حالياً — بانتظار بدء البث';
                document.getElementById('timer').textContent = '--';
                document.getElementById('timer').className = 'timer';
                document.getElementById('scores').innerHTML = '';
                document.getElementById('buzzerBanner').style.display = 'none';
                document.getElementById('hints').innerHTML = '<span class="pill">⏳ البث المباشر غير نشط</span>';
                document.getElementById('qText').textContent = 'البث لم يتم بعد — بانتظار تشغيل مدير المسابقة للبث المباشر';
                document.getElementById('options').innerHTML = '';
                document.getElementById('answerBox').style.display = 'none';
                return;
              }

              document.getElementById('daySec').textContent = 'اليوم ' + s.dayId + ' • الفقرة ' + s.sectionNumber + ': ' + (s.sectionName || '');

              const tEl = document.getElementById('timer');
              tEl.textContent = (s.timerSecondsLeft || 0) + ' ث';
              tEl.className = 'timer' + (s.timerSecondsLeft > 0 && s.timerSecondsLeft <= 5 ? ' danger' : '');

              const scoresEl = document.getElementById('scores');
              scoresEl.innerHTML = '';
              (s.teams || []).slice(0, 2).forEach(t => {
                const div = document.createElement('div');
                div.className = 'team-card' + (s.activeTeamName === t.name ? ' active' : '');
                const nameEl = document.createElement('div');
                nameEl.className = 'team-name';
                nameEl.textContent = t.name || '';
                const ptsEl = document.createElement('div');
                ptsEl.className = 'team-pts';
                ptsEl.textContent = String(t.totalPoints ?? 0);
                div.appendChild(nameEl);
                div.appendChild(ptsEl);
                scoresEl.appendChild(div);
              });

              const bz = document.getElementById('buzzerBanner');
              if (s.buzzerWinner) {
                bz.style.display = 'block';
                bz.textContent = '🔔 أسرع جرس: ' + s.buzzerWinner.teamName;
              } else {
                bz.style.display = 'none';
              }

              const hints = document.getElementById('hints');
              hints.innerHTML = '';
              if (s.requiredLetter) {
                const p1 = document.createElement('span');
                p1.className = 'pill';
                p1.textContent = 'الحرف المطلوب: ' + s.requiredLetter;
                hints.appendChild(p1);
              }
              if (s.surahHint) {
                const p2 = document.createElement('span');
                p2.className = 'pill';
                p2.textContent = '📖 ' + s.surahHint;
                hints.appendChild(p2);
              }

              document.getElementById('qText').textContent = s.questionText || 'بانتظار عرض السؤال التالي...';

              const optsEl = document.getElementById('options');
              optsEl.innerHTML = '';
              (s.options || []).forEach((o, i) => {
                const d = document.createElement('div');
                d.className = 'opt';
                d.textContent = (i + 1) + '. ' + o;
                optsEl.appendChild(d);
              });

              const ansEl = document.getElementById('answerBox');
              if (s.showAnswer && s.revealedAnswer) {
                ansEl.style.display = 'block';
                ansEl.textContent = '✓ الإجابة الصحيحة: ' + s.revealedAnswer;
              } else {
                ansEl.style.display = 'none';
              }
            }

            let ws = null;
            async function poll() {
              try {
                const res = await fetch('/api/state');
                if (res.ok) render(await res.json());
              } catch (_) {}
            }

            function connectRealtime() {
              try {
                const wsProto = location.protocol === 'https:' ? 'wss://' : 'ws://';
                ws = new WebSocket(wsProto + location.host + '/api/ws');
                ws.onmessage = e => { try { render(JSON.parse(e.data)); } catch (_) {} };
                ws.onclose = () => { ws = null; setTimeout(connectRealtime, 2500); };
                ws.onerror = () => { try { ws.close(); } catch (_) {} };
              } catch (_) {}
            }

            poll();
            connectRealtime();
            setInterval(() => { if (!ws || ws.readyState !== 1) poll(); }, 1500);
            try {
              const es = new EventSource('/api/events');
              es.onmessage = e => { try { render(JSON.parse(e.data)); } catch (_) {} };
            } catch (_) {}
          </script>
        </body>
        </html>
    """.trimIndent()

    fun teamLeaderHtml(): String = """
        <!DOCTYPE html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
          <title>رئيس الفريق - المسابقة الرمضانية</title>
          <style>
            * { box-sizing: border-box; font-family: system-ui, -apple-system, 'Segoe UI', Tahoma, sans-serif; }
            body {
              margin: 0; min-height: 100vh; background: #f3f7f5; color: #0f172a; padding: 14px;
              display: flex; flex-direction: column; gap: 12px; max-width: 560px; margin-inline: auto;
            }
            .card {
              background: #fff; border-radius: 18px; padding: 16px; border: 1px solid #e2e8f0;
              box-shadow: 0 4px 12px rgba(0,0,0,0.04);
            }
            .header { background: #0b6e4f; color: #fff; border: none; display: flex; justify-content: space-between; align-items: center; }
            .timer { background: #f4c430; color: #052e21; padding: 6px 14px; border-radius: 10px; font-weight: 800; font-size: 18px; }
            .timer.danger { background: #dc2626; color: #fff; }
            .scores { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; }
            .score-pill { background: #fff; border: 1px solid #cbd5e1; border-radius: 14px; padding: 10px; text-align: center; }
            .score-pill.mine { border: 2px solid #0b6e4f; background: #ecfdf5; }
            .pts { font-size: 24px; font-weight: 800; color: #0b6e4f; }
            label { display: block; font-weight: 700; margin-bottom: 6px; font-size: 14px; }
            input, select {
              width: 100%; padding: 12px; border-radius: 12px; border: 1px solid #cbd5e1;
              font-size: 16px; margin-bottom: 12px; background: #fff;
            }
            .btn {
              width: 100%; padding: 14px; border: none; border-radius: 14px; font-size: 17px;
              font-weight: 800; cursor: pointer;
            }
            .btn-primary { background: #0b6e4f; color: #fff; }
            .buzzer-btn {
              width: 100%; min-height: 112px; border: none; border-radius: 22px; font-size: 24px;
              font-weight: 900; color: #fff; background: linear-gradient(135deg, #d97706, #b45309);
              box-shadow: 0 10px 24px rgba(180,83,9,0.35); cursor: pointer;
            }
            .buzzer-btn:disabled { background: #94a3b8; box-shadow: none; cursor: not-allowed; }
            .buzzer-btn.won { background: #16a34a; }
            .opt-btn {
              width: 100%; text-align: right; padding: 14px; border-radius: 12px;
              border: 1.5px solid #cbd5e1; background: #f8fafc; font-size: 16px; font-weight: 700;
              margin-bottom: 8px; cursor: pointer;
            }
            .opt-btn.picked { border-color: #0b6e4f; background: #d1fae5; color: #064e3b; }
            .status-msg { font-size: 14px; font-weight: 700; color: #0b6e4f; margin-top: 8px; text-align: center; }
            .err-msg { color: #dc2626; }
          </style>
        </head>
        <body>
          <div class="card header">
            <div>
              <div id="compName" style="font-weight:800;font-size:18px">هاتف رئيس الفريق</div>
              <div id="secInfo" style="font-size:13px;opacity:0.9">بانتظار الاتصال...</div>
            </div>
            <div id="timer" class="timer">30 ث</div>
          </div>

          <div id="joinCard" class="card">
            <label>اختر الفريق:</label>
            <select id="teamSelect"></select>
            <label>رمز الجلسة (PIN) الظاهر لدى المنظم:</label>
            <input id="pinInput" type="number" inputmode="numeric" placeholder="أدخل الرمز المكون من 6 أرقام غير مكررة" />
            <button class="btn btn-primary" onclick="joinSession()">دخول للجلسة</button>
            <div id="joinMsg" class="status-msg err-msg"></div>
          </div>

          <div id="consoleArea" style="display:none;flex-direction:column;gap:12px;">
            <div id="scores" class="scores"></div>

            <div class="card">
              <div style="font-size:12px;color:#64748b;margin-bottom:4px" id="qHint">السؤال الحالي</div>
              <div id="qText" style="font-size:19px;font-weight:800;line-height:1.5">بانتظار عرض السؤال...</div>
            </div>

            <button id="buzzerBtn" class="buzzer-btn" onclick="pressBuzzer()">🔔 اضغط الجرس (السرعة)</button>
            <div id="buzzerMsg" class="status-msg"></div>

            <div class="card">
              <label>إرسال الإجابة للمنظم:</label>
              <div id="mcqArea"></div>
              <div id="textAnswerArea">
                <input id="answerInput" type="text" placeholder="اكتب إجابة فريقك هنا..." />
                <button class="btn btn-primary" onclick="sendTextAnswer()">إرسال الإجابة</button>
              </div>
              <div id="answerMsg" class="status-msg"></div>
            </div>
          </div>

          <script>
            let myPin = sessionStorage.getItem('rm_pin') || '';
            let myTeamId = Number(sessionStorage.getItem('rm_team')) || 0;
            let joined = false;
            let lastQuestionText = '';

            if (myPin) document.getElementById('pinInput').value = myPin;

            async function joinSession() {
              const pin = document.getElementById('pinInput').value.trim();
              const teamId = Number(document.getElementById('teamSelect').value);
              const msg = document.getElementById('joinMsg');
              msg.textContent = '';
              try {
                const res = await fetch('/api/join', {
                  method: 'POST',
                  headers: {'Content-Type': 'application/json'},
                  body: JSON.stringify({pin, teamId, deviceName: 'متصفح الهاتف'})
                });
                const data = await res.json();
                if (!res.ok) {
                  msg.textContent = data.error || 'تعذر الدخول، تأكد من الرمز';
                  return;
                }
                myPin = pin;
                myTeamId = teamId;
                sessionStorage.setItem('rm_pin', myPin);
                sessionStorage.setItem('rm_team', String(myTeamId));
                joined = true;
                document.getElementById('joinCard').style.display = 'none';
                document.getElementById('consoleArea').style.display = 'flex';
              } catch (e) {
                msg.textContent = 'فشل الاتصال بالشبكة المحلية';
              }
            }

            async function pressBuzzer() {
              const bMsg = document.getElementById('buzzerMsg');
              try {
                const res = await fetch('/api/buzz', {
                  method: 'POST',
                  headers: {'Content-Type': 'application/json'},
                  body: JSON.stringify({pin: myPin, teamId: myTeamId})
                });
                const data = await res.json();
                if (res.ok) {
                  bMsg.textContent = data.isFirst ? '🎉 فريقك الأسرع!' : 'تم تسجيل الضغط بالترتيب رقم ' + data.rank;
                } else {
                  bMsg.textContent = data.error || 'تعذر تسجيل الجرس';
                }
              } catch (_) {}
            }

            async function sendOption(idx, text) {
              await submitAnswerPayload(text, idx);
            }

            async function sendTextAnswer() {
              const txt = document.getElementById('answerInput').value.trim();
              if (!txt) return;
              await submitAnswerPayload(txt, null);
            }

            async function submitAnswerPayload(answerText, optionIndex) {
              const aMsg = document.getElementById('answerMsg');
              try {
                const res = await fetch('/api/answer', {
                  method: 'POST',
                  headers: {'Content-Type': 'application/json'},
                  body: JSON.stringify({pin: myPin, teamId: myTeamId, answerText, optionIndex})
                });
                const data = await res.json();
                aMsg.textContent = res.ok ? '✓ تم إرسال الإجابة للمنظم: ' + answerText : (data.error || 'فشل الإرسال');
              } catch (_) {
                aMsg.textContent = 'تعذر الإرسال';
              }
            }

            function render(s) {
              document.getElementById('compName').textContent = s.competitionName || 'المسابقة الرمضانية';
              document.getElementById('secInfo').textContent = 'اليوم ' + s.dayId + ' • ' + (s.sectionName || '');
              const tEl = document.getElementById('timer');
              tEl.textContent = (s.timerSecondsLeft || 0) + ' ث';
              tEl.className = 'timer' + (s.timerSecondsLeft > 0 && s.timerSecondsLeft <= 5 ? ' danger' : '');

              const sel = document.getElementById('teamSelect');
              if (sel.options.length === 0 && (s.teams || []).length > 0) {
                s.teams.forEach(t => {
                  const opt = document.createElement('option');
                  opt.value = t.id;
                  opt.textContent = t.name;
                  if (t.id === myTeamId) opt.selected = true;
                  sel.appendChild(opt);
                });
              }

              if (!joined) return;

              const scoresEl = document.getElementById('scores');
              scoresEl.innerHTML = '';
              (s.teams || []).slice(0, 2).forEach(t => {
                const d = document.createElement('div');
                d.className = 'score-pill' + (t.id === myTeamId ? ' mine' : '');
                const n = document.createElement('div');
                n.style.fontWeight = '700';
                n.textContent = t.name || '';
                const p = document.createElement('div');
                p.className = 'pts';
                p.textContent = String(t.totalPoints ?? 0);
                d.appendChild(n);
                d.appendChild(p);
                scoresEl.appendChild(d);
              });

              document.getElementById('qText').textContent = s.questionText || 'بانتظار عرض السؤال التالي...';
              document.getElementById('qHint').textContent = [s.surahHint, s.requiredLetter ? ('حرف: ' + s.requiredLetter) : ''].filter(Boolean).join(' • ') || 'السؤال الحالي';

              if (s.questionText !== lastQuestionText) {
                lastQuestionText = s.questionText || '';
                document.getElementById('answerInput').value = '';
                document.getElementById('answerMsg').textContent = '';
                document.getElementById('buzzerMsg').textContent = '';
              }

              const bzBtn = document.getElementById('buzzerBtn');
              const winner = s.buzzerWinner;
              const alreadyPressed = (s.buzzerQueue || []).some(p => p.teamId === myTeamId);
              if (winner && winner.teamId === myTeamId) {
                bzBtn.disabled = true;
                bzBtn.className = 'buzzer-btn won';
                bzBtn.textContent = '✓ فريقك هو الأسرع!';
              } else if (alreadyPressed) {
                bzBtn.disabled = true;
                bzBtn.className = 'buzzer-btn';
                bzBtn.textContent = 'تم تسجيل الضغط';
              } else if (s.buzzerLocked && winner) {
                bzBtn.disabled = true;
                bzBtn.className = 'buzzer-btn';
                bzBtn.textContent = 'سبقكم: ' + winner.teamName;
              } else {
                bzBtn.disabled = false;
                bzBtn.className = 'buzzer-btn';
                bzBtn.textContent = '🔔 اضغط الجرس (السرعة)';
              }

              const mySub = (s.teamSubmissions || []).find(sub => sub.teamId === myTeamId);
              const mcqEl = document.getElementById('mcqArea');
              const txtArea = document.getElementById('textAnswerArea');
              const opts = s.options || [];
              if (opts.length > 0) {
                txtArea.style.display = 'none';
                mcqEl.innerHTML = '';
                opts.forEach((o, i) => {
                  const b = document.createElement('button');
                  b.className = 'opt-btn' + (mySub && mySub.optionIndex === i ? ' picked' : '');
                  b.textContent = (i + 1) + '. ' + o;
                  b.onclick = () => sendOption(i, o);
                  mcqEl.appendChild(b);
                });
              } else {
                mcqEl.innerHTML = '';
                txtArea.style.display = 'block';
              }
            }

            let ws = null;
            async function poll() {
              try {
                const res = await fetch('/api/state');
                if (res.ok) render(await res.json());
              } catch (_) {}
            }

            function connectRealtime() {
              try {
                const wsProto = location.protocol === 'https:' ? 'wss://' : 'ws://';
                ws = new WebSocket(wsProto + location.host + '/api/ws');
                ws.onmessage = e => { try { render(JSON.parse(e.data)); } catch (_) {} };
                ws.onclose = () => { ws = null; setTimeout(connectRealtime, 2500); };
                ws.onerror = () => { try { ws.close(); } catch (_) {} };
              } catch (_) {}
            }

            poll();
            connectRealtime();
            setInterval(() => { if (!ws || ws.readyState !== 1) poll(); }, 1200);
            try {
              const es = new EventSource('/api/events');
              es.onmessage = e => { try { render(JSON.parse(e.data)); } catch (_) {} };
            } catch (_) {}
          </script>
        </body>
        </html>
    """.trimIndent()
}
