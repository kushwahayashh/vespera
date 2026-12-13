const $=s=>document.querySelector(s)
const svg=(name,line=false)=>`<svg aria-hidden="true" class="${line?'line':''}" viewBox="0 0 24 24">${icons[name]}</svg>`
const mark=(content,width=70)=>`<svg aria-hidden="true" style="width:${width}%" viewBox="0 0 120 50">${content}</svg>`
const catalog=[
 ['Netflix','linear-gradient(145deg,#1b191c,#060606)',mark(`<path fill="#f50815" d="M1 43V7h5l7 20V7h5v34l-5 .6L6 23v19zM22 7h14v5h-8v8h7v5h-7v10l8-.5v5l-14 1zM39 7h16v5h-5v27h-6V12h-5zM58 7h14v5h-8v8h6v5h-6v14h-6zM75 7h6v28l8 .4v5l-14-1zM92 7h6v34l-6-.5zM101 7h6l3 10 3-10h6l-6 17 6 19-6-1-3-11-3 10.5-6-.4 6-17z"/>`,64)],
 ['YouTube','#fff',mark(`<g fill="#ff0033" transform="translate(0 4) scale(1.73)">${icons.Youtube}</g><text transform="translate(44 38) scale(.59 1)" font-size="35" font-weight="950" letter-spacing="-2" fill="#111">YouTube</text>`,73)],
 ['Prime Video','linear-gradient(135deg,#12bafa,#0564df)',mark(`<text x="60" y="26" text-anchor="middle" font-size="22" letter-spacing="-1" font-weight="750">prime video</text><path d="M28 31Q57 46 88 31Q62 53 28 31M81 31Q87 27 93 29Q93 34 88 39L90 31Z"/>`,76)],
 ['Apple TV','linear-gradient(135deg,#343437,#09090b)',svg('Appletv')],
 ['Spotify','#1ed760',mark(`<g fill="#07150c"><g transform="translate(1 9) scale(1.33)">${icons.Spotify}</g><text x="37" y="34" font-size="26" font-weight="800" letter-spacing="-1.5">Spotify</text></g>`,72)],
 ['Plex','linear-gradient(130deg,#34363a,#19191b)',mark(`<text x="12" y="39" textLength="65" lengthAdjust="spacingAndGlyphs" font-size="49" letter-spacing="-3" font-weight="680">Ple</text><path fill="#e9a72b" d="M78 13H89L98 26 89 39H78L87 26Z"/><path d="M98 26L107 13H96L92 19ZM98 26L107 39H96L92 33Z"/>`,65)],
 ['HBO Max','linear-gradient(145deg,#6540f5,#2117ac)',mark(icons.Hbomax.replace('<path','<path transform="translate(10 -25) scale(4.16)"'),82)],
 ['Twitch','linear-gradient(140deg,#a466ff,#7429e8)',svg('Twitch')],
 ['Crunchyroll','linear-gradient(145deg,#ff9a41,#f4540a)',svg('Crunchyroll')],
 ['YouTube Music','linear-gradient(145deg,#ff3147,#d20015)',svg('Youtubemusic')],
 ['VLC','#fff',`<div style="width:100%;display:flex;justify-content:center;color:#ff7900">${svg('Vlcmediaplayer')}</div>`],
 ['Google Play','linear-gradient(145deg,#283949,#111c29)',mark(`<path fill="#40bfff" d="M40 1L65 25 40 49Z"/><path fill="#38d183" d="M40 1Q42 -1 47 2L77 18 65 26Z"/><path fill="#ff4757" d="M40 49Q42 51 47 48L77 32 65 24Z"/><path fill="#ffcc35" d="M65 25L75 17 85 22Q89 25 85 28L75 33Z"/>`,60)]
]
let pref={}
try{pref=JSON.parse(localStorage.vespa||'{}')}catch{}
function save(){try{localStorage.vespa=JSON.stringify(pref)}catch{}}
let order=pref.order?.slice()||catalog.map((_,i)=>i)
const dialog=$('dialog'), grid=$('#apps'), panel=$('#panel')
// Project Gutenberg editions. Store the work ID with each quotation.
const quotes=[
 ['Above all, don’t lie to yourself.', 'Fyodor Dostoevsky',28054],
 ['Heaven is under our feet as well as over our heads.', 'Henry David Thoreau',205],
 ['To define is to limit.', 'Oscar Wilde',174],
 ['Love life more than the meaning of it?', 'Fyodor Dostoevsky',28054],
 ['And if thou gaze long into an abyss, the abyss will also gaze into thee.', 'Friedrich Nietzsche',4363]
]
function update(){
 const now=new Date(),h=now.getHours()
 $('time').textContent=(pref.full?String(h).padStart(2,'0'):h%12||12)+':'+String(now.getMinutes()).padStart(2,'0')
 $('small').textContent=pref.full?'':h>=12?'PM':'AM'
 $('#date').textContent=now.toLocaleDateString('en-US',{weekday:'long',month:'long',day:'numeric'})
 const dayNumber=Date.UTC(now.getFullYear(),now.getMonth(),now.getDate())/86400000
 const [quote,author,id]=quotes[dayNumber % quotes.length]
 $('blockquote').textContent='“'+quote+'”'
 $('blockquote').cite='https://www.gutenberg.org/files/'+id+'/'+id+'-h/'+id+'-h.htm'
 $('figcaption').textContent='— '+author
 const day=pref.auto?h>=6&&h<18:!!pref.day
 document.body.classList.toggle('day',day)
}
update()
setInterval(update,10000)
function tile(i){
 const [name,bg,logo]=catalog[i]
 return `<button class="tile" data-app="${i}" style="--bg:${bg}" aria-label="${name}">${logo}</button>`
}
const homeCount=9
const running=new Set()
let library=false, move=null, noticeTimer
const allApps=`<button class="tile" id="allApps" aria-label="View all apps"><svg aria-hidden="true" viewBox="0 0 24 24">${Array.from({length:9},(_,i)=>`<rect x="${1+i%3*8}" y="${1+Math.floor(i/3)*8}" width="6" height="6" rx="1.5"/>`).join('')}</svg></button>`

function draw(index=0){
 const expanded=library||!!move
 main.classList.toggle('library',expanded)
 $('header').hidden=expanded
 $('#appTitle').textContent=move?'Move '+catalog[move.id][0]:library?'All apps':'My apps'
 $('#leaveLibrary').hidden=!expanded
 $('#leaveLibrary').textContent=move?'Cancel':'← Back'
 $('#moveHint').hidden=!move
 grid.innerHTML=expanded?order.map(tile).join(''):order.slice(0,homeCount).map(tile).join('')+allApps
 for(const button of grid.children){
  if(button.id==='allApps'){
   button.onclick=()=>{library=true;draw()}
   continue
  }
  const id=Number(button.dataset.app)
  if(move?.id===id)button.classList.add('moving')
  button.onclick=()=>{if(!dialog.open)move?place(id):launch(id,button)}
  button.oncontextmenu=e=>{
   e.preventDefault()
   if(!move&&!dialog.open)options(button)
  }
 }
 grid.children[index].focus({preventScroll:true})
}
function notify(message){
 clearTimeout(noticeTimer)
 $('#notice').textContent=message
 $('#notice').hidden=false
 noticeTimer=setTimeout(()=>$('#notice').hidden=true,1800)
}
function options(button){
 cancelHold()
 const id=Number(button.dataset.app), name=catalog[id][0]
 button.focus()
 dialog.classList.add('compact')
 show(name,`<button id="moveApp">Move</button><button id="closeApp">Close app</button>`)
 $('#moveApp').onclick=()=>{
  dialog.close()
  move={id,original:order.slice()}
  draw(order.indexOf(id))
 }
 $('#closeApp').onclick=()=>{
  dialog.close()
  notify(name+(running.delete(id)?' closed':' is already closed'))
 }
}
function swapWith(target){
 const from=order.indexOf(move.id)
 order[from]=order[target]
 order[target]=move.id
}
function place(id){
 const target=order.indexOf(id)
 swapWith(target)
 move=null
 pref.order=order.slice()
 save()
 draw(library?target:Math.min(target,homeCount))
 notify('App order saved')
}
function leaveLibrary(){
 if(move){
  order=move.original
  const index=order.indexOf(move.id)
  move=null
  draw(index)
 }else{
  library=false
  draw(homeCount)
 }
}
$('#leaveLibrary').onclick=leaveLibrary

// Delay keyboard activation until release so holding OK never opens the app.
let hold=null
function cancelHold(){
 clearTimeout(hold?.timer)
 hold=null
}
function startHold(button,key){
 cancelHold()
 hold={button,key,timer:setTimeout(()=>{
  cancelHold()
  options(button)
 },600)}
}
grid.addEventListener('pointerdown',e=>{
 const button=e.target.closest('[data-app]')
 if(button&&!move&&e.button===0&&e.isPrimary)startHold(button,null)
})
grid.addEventListener('pointerout',e=>{
 if(hold&&!hold.key&&!hold.button.contains(e.relatedTarget))cancelHold()
})
window.addEventListener('pointerup',cancelHold)
window.addEventListener('pointercancel',cancelHold)
window.addEventListener('blur',cancelHold)
document.addEventListener('keyup',e=>{
 if(hold&&hold.key===e.key){
  const button=hold.button
  cancelHold()
  if(document.activeElement===button)button.click()
 }
})
function show(title,content){
 $('h2').textContent=title
 panel.innerHTML=content
 if(!dialog.open)dialog.showModal()
 panel.querySelector('button,a')?.focus()
}
const main=$('main'), systemHome=$('#system'), splash=$('#splash')
let previousTile
function launch(i,button){
 const [name,bg,logo]=catalog[i]
 running.add(i)
 previousTile=button
 button.closest('main,section#system').hidden=true
 splash.style.background=bg
 splash.setAttribute('aria-label',name)
 $('#brand').innerHTML=logo
 splash.hidden=false
 $('#back').focus()
}
$('#back').onclick=()=>{
 splash.hidden=true
 previousTile.closest('main,section#system').hidden=false
 previousTile.focus()
}
icons.Exit='<path d="M10 4H4v16h6m-1-8h12m-5-5 5 5-5 5"/>'
$('#exit').innerHTML=svg('Exit',true)
$('#exit').onclick=()=>{
 main.hidden=true
 systemHome.hidden=false
 $('#vespa').focus()
}
$('#vespa').onclick=()=>{
 systemHome.hidden=true
 main.hidden=false
 grid.firstChild.focus()
}
const favorites=$('#favorites')
favorites.insertAdjacentHTML('beforeend',order.slice(0,5).map(tile).join(''))
;[...favorites.children].slice(1).forEach((button,i)=>button.onclick=()=>launch(+button.dataset.app,button))
$('#close').innerHTML=svg('X',true)
$('#close').onclick=()=>dialog.close()
dialog.onclick=e=>{const r=dialog.getBoundingClientRect();if(e.target===dialog&&(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom))dialog.close()}
$('#settings').innerHTML=svg('Settings',true)
let updateTimer
dialog.addEventListener('close',()=>{
 clearTimeout(updateTimer)
 dialog.classList.remove('compact')
})
$('#settings').onclick=()=>{
 dialog.classList.add('compact')
 show('Settings',`<button id="auto">Auto day/night <b>${pref.auto?'On':'Off'}</b></button><button id="format">24-hour clock <b>${pref.full?'On':'Off'}</b></button><button id="reset">Reset app order</button>`)
 for(const [id,key] of [['auto','auto'],['format','full']])$('#'+id).onclick=()=>{
  pref[key]=!pref[key];save();update();$('#'+id+' b').textContent=pref[key]?'On':'Off'
 }
 $('#reset').onclick=()=>{order=catalog.map((_,i)=>i);pref.order=order.slice();save();dialog.close();draw()}
}
const sourceButton=$('#source')
const sources=['Home','HDMI 1','HDMI 2','HDMI 3']
icons.Input='<path d="M5 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-2M2 12h13m-4-4 4 4-4 4"/>'
function showSource(){
 sourceButton.innerHTML=svg('Input',true)+(sources[pref.source] && pref.source ? sources[pref.source] : 'Inputs')
}
showSource()
sourceButton.onclick=()=>{
 const current=sources[pref.source]?pref.source:0
 show('Select input',sources.map((name,i)=>
  `<button aria-pressed="${i===current}">${name}${i===current?'<span class="tick">✓</span>':''}</button>`
 ).join(''))
 ;[...panel.children].forEach((button,i)=>button.onclick=()=>{
  pref.source=i
  save()
  showSource()
  dialog.close()
  sourceButton.focus()
 })
 panel.children[current].focus()
}
let returnTile=0, lastNav=0
document.addEventListener('keyup',e=>{
 if(['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].includes(e.key)) lastNav=0
})
document.addEventListener('keydown',e=>{
 const key=e.key,active=document.activeElement
 if(['Enter',' '].includes(key)){
  if(e.repeat){e.preventDefault();return}
  if(!dialog.open&&!move&&grid.contains(active)&&active.hasAttribute('data-app')){
   e.preventDefault()
   startHold(active,key)
  }
  return
 }
 cancelHold()
 if(['Escape','Backspace','GoBack'].includes(key)){
  e.preventDefault()
  if(e.repeat)return
  if(dialog.open)dialog.close()
  else if(!splash.hidden)$('#back').click()
  else if(!systemHome.hidden)$('#vespa').click()
  else if(move||library)leaveLibrary()
  else grid.firstChild?.focus()
  return
 }
 const dir=['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].indexOf(key)
 if(dir<0)return
 e.preventDefault()
 const now=performance.now()
 if(e.repeat&&now-lastNav<180)return
 lastNav=now
 const step=dir%2?1:-1
 if(dialog.open){
  if(dir<2)return
  const items=[...panel.querySelectorAll('button,a')]
  if(!items.length)return
  const idx=items.indexOf(active)
  const target=idx<0?0:Math.max(0,Math.min(items.length-1,idx+step))
  items[target].focus()
  return
 }
 if(!splash.hidden)return
 if(!systemHome.hidden){
  const buttons=[...favorites.children]
  const columns=getComputedStyle(favorites).gridTemplateColumns.split(' ').length
  buttons[buttons.indexOf(active)+step*(dir<2?1:columns)]?.focus()
  return
 }
 const top=library||move?[$('#leaveLibrary')]:[...document.querySelectorAll("nav button")]
 const t=top.indexOf(active)
 if(t>=0){
  if(dir===3)grid.children[returnTile]?.focus()
  else if(dir<2)top[t+step]?.focus()
  return
 }
 const i=[...grid.children].indexOf(active), cols=getComputedStyle(grid).gridTemplateColumns.split(' ').length
 if(i<0)return grid.firstChild.focus()
 const next=i+step*(dir<2?1:cols)
 if(next<0&&dir===2){returnTile=i;return top[Math.max(0,i-cols+top.length)].focus()}
 if(!grid.children[next]||dir<2&&Math.floor(i/cols)!==Math.floor(next/cols))return
 if(move){swapWith(next);draw(next)}
 else grid.children[next].focus()
})
draw()
