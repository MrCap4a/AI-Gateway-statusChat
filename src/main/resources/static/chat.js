'use strict';
const statusList = [
  {code:'RECEIVED',label:'ПРИНЯТО',tone:''},
  {code:'IN_REVIEW',label:'НА РАССМОТРЕНИИ',tone:''},
  {code:'NEEDS_DOCUMENTS',label:'НУЖНЫ ДОКУМЕНТЫ',tone:'needs'},
  {code:'APPROVED',label:'ОДОБРЕНО',tone:'approved'},
  {code:'REJECTED',label:'ОТКЛОНЕНО',tone:'rejected'}
];
const conversation = document.getElementById('conversation');
const messages = document.getElementById('messages');
const clock = document.getElementById('clock');
const restart = document.getElementById('restart');
let run = 0, selected = null, activeRequest = null, used = false;
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
function timeText(){return new Date().toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit'});}
function updateClock(){clock.textContent=timeText();}
updateClock();setInterval(updateClock,15000);
function scrollToLast(){messages.scrollTop=messages.scrollHeight;}
function createRow(sender,extra=''){
  const row=document.createElement('div');row.className='row '+sender+' '+extra;
  if(sender==='bot'){
    const avatar=document.createElement('span');avatar.className='tiny-avatar';avatar.textContent='✦';avatar.setAttribute('aria-hidden','true');row.appendChild(avatar);
  }
  const bubble=document.createElement('div');bubble.className='bubble';
  row.appendChild(bubble);conversation.appendChild(row);return {row,bubble};
}
function timestamp(bubble,sender){
  const meta=document.createElement('div');meta.className='meta';meta.textContent=timeText();
  if(sender==='user'){const check=document.createElement('span');check.className='check';check.textContent='✓✓';meta.appendChild(check);}
  bubble.appendChild(meta);
}
function message(sender,text,options={}){
  const {bubble}=createRow(sender);
  if(options.error)bubble.classList.add('error-bubble');
  bubble.appendChild(document.createTextNode(text));
  if(options.fallback){
    const note=document.createElement('div');note.className='fallback-note';note.textContent='Резервное пояснение';bubble.appendChild(note);
  }
  timestamp(bubble,sender);scrollToLast();return bubble;
}
function typing(){
  const {row,bubble}=createRow('bot','typing');
  const dots=document.createElement('div');dots.className='dots';dots.setAttribute('aria-label','Собеседник печатает');
  for(let i=0;i<3;i++)dots.appendChild(document.createElement('span'));
  bubble.appendChild(dots);scrollToLast();return row;
}
function responseForStatus(id){
  const {bubble}=createRow('bot');
  bubble.appendChild(document.createTextNode('Ваша заявка имеет статус'));
  bubble.appendChild(document.createElement('br'));
  const label=document.createElement('span');label.className='status-label '+selected.tone;label.textContent=selected.label;
  bubble.appendChild(label);
  const explain=document.createElement('button');explain.className='explain-button';explain.type='button';
  explain.innerHTML='<svg viewBox="0 0 20 20" width="16" height="16" fill="none" aria-hidden="true"><circle cx="10" cy="10" r="8" stroke="currentColor" stroke-width="1.5"/><path d="M8 7a2 2 0 1 1 3 1.8c-1 .6-1 1-1 2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/><circle cx="10" cy="13.8" r=".9" fill="currentColor"/></svg> Запросить пояснение';
  explain.addEventListener('click',()=>explainStatus(id,explain));
  bubble.appendChild(explain);timestamp(bubble,'bot');scrollToLast();
}
async function explainStatus(id,button){
  if(id!==run||used)return;
  used=true;button.disabled=true;button.textContent='Пояснение запрошено';
  const code=selected.code;
  message('user','Что означает этот статус?');
  const indicator=typing();
  const controller=new AbortController();activeRequest=controller;
  try{
    // Реальный запрос: Controller -> Service -> AiGateway -> выбранный LlmClient.
    const [response] = await Promise.all([
      fetch('/api/status/explain',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({status:code}),signal:controller.signal,cache:'no-store'}),
      delay(900)
    ]);
    if(id!==run)return;
    if(!response.ok)throw new Error('HTTP '+response.status);
    const data=await response.json();
    if(data.status!==code||typeof data.explanation!=='string'||!data.explanation.trim())throw new Error('Недопустимый ответ API');
    if(id!==run)return;
    indicator.remove();
    message('bot',data.explanation,{fallback:data.fallback===true});
  }catch(error){
    if(id!==run||error.name==='AbortError')return;
    indicator.remove();message('bot','Не удалось получить пояснение. Попробуйте начать диалог ещё раз.',{error:true});
  }finally{if(activeRequest===controller)activeRequest=null;}
}
async function startScenario(){
  const id=++run;
  if(activeRequest)activeRequest.abort();
  activeRequest=null;used=false;conversation.replaceChildren();
  messages.scrollTop=0;
  // Возможен любой из пяти статусов; не повторяем дважды подряд.
  const available=statusList.filter(item=>item.code!==selected?.code);
  selected=available[Math.floor(Math.random()*available.length)];
  document.getElementById('scenario-number').textContent='Сценарий '+String(id).padStart(2,'0');
  await delay(1800);if(id!==run)return;
  message('user','Что с моей заявкой??');
  await delay(430);if(id!==run)return;
  const indicator=typing();
  await delay(1100);if(id!==run)return;
  indicator.remove();responseForStatus(id);
}
restart.addEventListener('click',startScenario);
startScenario();

// Keep the on-demand deployment awake only while this tab is visible.
(() => {
  const base = '/AIGateway-StatusBot/';
  if (!location.pathname.startsWith(base)) return;
  const heartbeat = () => {
    if (!document.hidden) {
      fetch(base + '_keepalive', { cache: 'no-store' }).catch(() => {});
    }
  };
  document.addEventListener('visibilitychange', heartbeat);
  setInterval(heartbeat, 30_000);
  heartbeat();
})();
