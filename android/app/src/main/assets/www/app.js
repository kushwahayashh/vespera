const $=s=>document.querySelector(s)
const native=window.VesperaNative||null
const svg=(name,line=false)=>`<svg aria-hidden="true" class="${line?'line':''}" viewBox="0 0 24 24">${icons[name]}</svg>`
const mark=(content,width=70)=>`<svg aria-hidden="true" style="width:${width}%" viewBox="0 0 120 50">${content}</svg>`

const brandArt={
 'com.netflix.ninja':['linear-gradient(145deg,#1b191c,#060606)',mark(`<path fill="#f50815" d="M1 43V7h5l7 20V7h5v34l-5 .6L6 23v19zM22 7h14v5h-8v8h7v5h-7v10l8-.5v5l-14 1zM39 7h16v5h-5v27h-6V12h-5zM58 7h14v5h-8v8h6v5h-6v14h-6zM75 7h6v28l8 .4v5l-14-1zM92 7h6v34l-6-.5zM101 7h6l3 10 3-10h6l-6 17 6 19-6-1-3-11-3 10.5-6-.4 6-17z"/>`,64)],
 'com.google.android.youtube.tv':['#fff',mark(`<g fill="#ff0033" transform="translate(0 4) scale(1.73)">${icons.Youtube}</g><text transform="translate(44 38) scale(.59 1)" font-size="35" font-weight="950" letter-spacing="-2" fill="#111">YouTube</text>`,73)],
 'com.amazon.amazonvideo.livingroom':['linear-gradient(135deg,#12bafa,#0564df)',mark(`<text x="60" y="26" text-anchor="middle" font-size="22" letter-spacing="-1" font-weight="750">prime video</text><path d="M28 31Q57 46 88 31Q62 53 28 31M81 31Q87 27 93 29Q93 34 88 39L90 31Z"/>`,76)],
 'com.apple.atve.androidtv.appletv':['linear-gradient(135deg,#343437,#09090b)',svg('Appletv')],
 'com.spotify.tv.android':['#1ed760',mark(`<g fill="#07150c"><g transform="translate(1 9) scale(1.33)">${icons.Spotify}</g><text x="37" y="34" font-size="26" font-weight="800" letter-spacing="-1.5">Spotify</text></g>`,72)],
 'com.plexapp.android':['linear-gradient(130deg,#34363a,#19191b)',mark(`<text x="12" y="39" textLength="65" lengthAdjust="spacingAndGlyphs" font-size="49" letter-spacing="-3" font-weight="680">Ple</text><path fill="#e9a72b" d="M78 13H89L98 26 89 39H78L87 26Z"/><path d="M98 26L107 13H96L92 19ZM98 26L107 39H96L92 33Z"/>`,65)],
 'com.hbo.hbonow':['linear-gradient(145deg,#6540f5,#2117ac)',mark(icons.Hbomax.replace('<path','<path transform="translate(10 -25) scale(4.16)"'),82)],
 'com.wbd.stream':['linear-gradient(145deg,#6540f5,#2117ac)',mark(icons.Hbomax.replace('<path','<path transform="translate(10 -25) scale(4.16)"'),82)],
 'tv.twitch.android.app':['linear-gradient(140deg,#a466ff,#7429e8)',svg('Twitch')],
 'com.crunchyroll.crunchyroid':['linear-gradient(145deg,#ff9a41,#f4540a)',svg('Crunchyroll')],
 'com.google.android.youtube.tvmusic':['linear-gradient(145deg,#ff3147,#d20015)',svg('Youtubemusic')],
 'org.videolan.vlc':['#fff',`<div style="width:100%;display:flex;justify-content:center;color:#ff7900">${svg('Vlcmediaplayer')}</div>`],
 'com.android.vending':['linear-gradient(145deg,#283949,#111c29)',mark(`<path fill="#40bfff" d="M40 1L65 25 40 49Z"/><path fill="#38d183" d="M40 1Q42 -1 47 2L77 18 65 26Z"/><path fill="#ff4757" d="M40 49Q42 51 47 48L77 32 65 24Z"/><path fill="#ffcc35" d="M65 25L75 17 85 22Q89 25 85 28L75 33Z"/>`,60)]
}

const demoCatalog=[
 {id:'com.netflix.ninja',name:'Netflix'},
 {id:'com.google.android.youtube.tv',name:'YouTube'},
 {id:'com.amazon.amazonvideo.livingroom',name:'Prime Video'},
 {id:'com.apple.atve.androidtv.appletv',name:'Apple TV'},
 {id:'com.spotify.tv.android',name:'Spotify'},
 {id:'com.plexapp.android',name:'Plex'},
 {id:'com.wbd.stream',name:'HBO Max'},
 {id:'tv.twitch.android.app',name:'Twitch'},
 {id:'com.crunchyroll.crunchyroid',name:'Crunchyroll'},
 {id:'com.google.android.youtube.tvmusic',name:'YouTube Music'},
 {id:'org.videolan.vlc',name:'VLC'},
 {id:'com.android.vending',name:'Google Play'}
]

let pref={}
try{pref=JSON.parse(localStorage.vespa||'{}')}catch{}
function save(){try{localStorage.vespa=JSON.stringify(pref)}catch{}}

let appsById=new Map()
let order=[]

function esc(s){
 return String(s||'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))
}

function tileVisual(app){
 const brand=brandArt[app.id]
 if(brand) return {bg:brand[0], html:brand[1]}
 const iconUrl=`https://vespera.local/icon/${encodeURIComponent(app.id)}`
 if(app.hasBanner){
  return {bg:'#131c2e', html:`<img class="banner" src="${iconUrl}" alt="" loading="lazy">`}
 }
 return {
  bg:'linear-gradient(145deg,#25344d,#141d2e)',
  html:`<div class="app-fallback"><img src="${iconUrl}" alt="" loading="lazy"><b>${esc(app.name)}</b></div>`
 }
}

function loadApps(){
 appsById=new Map()
 let list=[]
 if(native){
  try{
   const raw=JSON.parse(native.getAppsJson()||'[]')
   list=raw.map(a=>({id:a.pkg,name:a.name,isTv:!!a.isTv,hasBanner:!!a.hasBanner}))
  }catch{list=[]}
 }else{
  list=demoCatalog.map(a=>({...a,isTv:true,hasBanner:false}))
 }
 for(const app of list) appsById.set(app.id,app)

 const saved=Array.isArray(pref.pkgOrder)?pref.pkgOrder:[]
 const seen=new Set()
 const next=[]
 for(const id of saved){
  if(appsById.has(id)&&!seen.has(id)){next.push(id);seen.add(id)}
 }
 const rest=list.filter(a=>!seen.has(a.id)).sort((a,b)=>{
  const ba=brandArt[a.id]?0:1, bb=brandArt[b.id]?0:1
  if(ba!==bb) return ba-bb
  if(a.isTv!==b.isTv) return a.isTv?-1:1
  return a.name.localeCompare(b.name)
 })
 for(const a of rest) next.push(a.id)
 order=next
}

const dialog=$('dialog'), grid=$('#apps'), panel=$('#panel')
const main=$('main'), systemHome=$('#system'), splash=$('#splash')

const quotes=[
 ['Above all, don’t lie to yourself.', 'Fyodor Dostoevsky',28054],
 ['Heaven is under our feet as well as over our heads.', 'Henry David Thoreau',205],
 ['To define is to limit.', 'Oscar Wilde',174],
 ['Love life more than the meaning of it?', 'Fyodor Dostoevsky',28054],
 ['And if thou gaze long into an abyss, the abyss will also gaze into thee.', 'Friedrich Nietzsche',4363]
]

const wallEl=$('.wall')
let repoWallpapers=[]
let wallIndex=Number.isInteger(pref.wallIndex)?pref.wallIndex:0
let lastRotateAt=Date.now()
const ROTATE_MS=5*60*1000

function applyWallpaper(url){
 if(!url){
  wallEl.style.backgroundImage=''
  return
 }
 const img=new Image()
 img.onload=()=>{wallEl.style.backgroundImage=`url("${url}")`}
 img.src=url
}

function loadCachedWallpapers(){
 if(native){
  try{repoWallpapers=JSON.parse(native.getWallpapersJson()||'[]')}catch{repoWallpapers=[]}
 }else{
  repoWallpapers=['wallpapers/wallpaper-1.jpg','wallpapers/wallpaper-2.jpg','wallpapers/wallpaper-3.jpg']
 }
 if(repoWallpapers.length){
  wallIndex=wallIndex%repoWallpapers.length
  applyWallpaper(repoWallpapers[wallIndex])
 }else{
  applyWallpaper(null)
 }
}

function nextWallpaper(){
 if(!repoWallpapers.length) return
 wallIndex=(wallIndex+1)%repoWallpapers.length
 pref.wallIndex=wallIndex
 save()
 lastRotateAt=Date.now()
 applyWallpaper(repoWallpapers[wallIndex])
}

window.vesperaWallpapersUpdated=(raw,changed,forced)=>{
 try{
  const list=JSON.parse(raw||'[]')
  if(list.length){
   repoWallpapers=list
   if(wallIndex>=repoWallpapers.length) wallIndex=0
   applyWallpaper(repoWallpapers[wallIndex])
  }
  if(forced){
   const btn=$('#syncWallBtn')
   if(btn) btn.innerHTML=`Sync wallpapers <b>${repoWallpapers.length}</b>`
   notify(changed?`Updated ${repoWallpapers.length} wallpapers`:`${repoWallpapers.length} wallpapers up to date`)
  }
 }catch{}
}

function update(){
 const now=new Date(),h=now.getHours()
 $('time').textContent=(pref.full?String(h).padStart(2,'0'):h%12||12)+':'+String(now.getMinutes()).padStart(2,'0')
 $('small').textContent=pref.full?'':h>=12?'PM':'AM'
 $('#date').textContent=now.toLocaleDateString('en-US',{weekday:'long',month:'long',day:'numeric'})
 const dayNumber=Math.floor(Date.UTC(now.getFullYear(),now.getMonth(),now.getDate())/86400000)
 const [quote,author,id]=quotes[dayNumber % quotes.length]
 $('blockquote').textContent='“'+quote+'”'
 $('blockquote').cite='https://www.gutenberg.org/files/'+id+'/'+id+'-h/'+id+'-h.htm'
 $('figcaption').textContent='— '+author
 const day=pref.auto?h>=6&&h<18:!!pref.day
 document.body.classList.toggle('day',day)
 if(pref.rotate!==false&&repoWallpapers.length>1&&Date.now()-lastRotateAt>=ROTATE_MS){
  nextWallpaper()
 }
}
loadCachedWallpapers()
if(native) native.syncWallpapers(false)
update()
setInterval(update,10000)

function tile(id){
 const app=appsById.get(id)
 if(!app) return ''
 const v=tileVisual(app)
 return `<button class="tile" data-app="${esc(id)}" style="--bg:${v.bg}" aria-label="${esc(app.name)}">${v.html}</button>`
}

const homeCount=9
const running=new Set()
let library=false, move=null, noticeTimer
const allApps=`<button class="tile" id="allApps" aria-label="View all apps"><svg aria-hidden="true" viewBox="0 0 24 24">${Array.from({length:9},(_,i)=>`<rect x="${1+i%3*8}" y="${1+Math.floor(i/3)*8}" width="6" height="6" rx="1.5"/>`).join('')}</svg></button>`

function draw(index=0){
 const expanded=library||!!move
 main.classList.toggle('library',expanded)
 $('header').hidden=expanded
 const moveApp=move?appsById.get(move.id):null
 $('#appTitle').textContent=moveApp?'Move '+moveApp.name:library?'All apps':'My apps'
 $('#leaveLibrary').hidden=!expanded
 $('#leaveLibrary').textContent=move?'Cancel':'← Back'
 $('#moveHint').hidden=!move
 const homeSlice=order.slice(0,homeCount)
 const showAllBtn=!expanded&&order.length>0
 grid.innerHTML=expanded?order.map(tile).join(''):homeSlice.map(tile).join('')+(showAllBtn?allApps:'')
 for(const button of grid.children){
  if(button.id==='allApps'){
   button.onclick=()=>{library=true;draw()}
   continue
  }
  const id=button.dataset.app
  if(move?.id===id)button.classList.add('moving')
  button.onclick=()=>{if(!dialog.open)move?place(id):launch(id,button)}
  button.oncontextmenu=e=>{
   e.preventDefault()
   if(!move&&!dialog.open)options(button)
  }
 }
 const target=grid.children[Math.max(0,Math.min(index,grid.children.length-1))]
 target?.focus({preventScroll:true})
}

function notify(message){
 clearTimeout(noticeTimer)
 $('#notice').textContent=message
 $('#notice').hidden=false
 noticeTimer=setTimeout(()=>$('#notice').hidden=true,2200)
}

function options(button){
 cancelHold()
 const id=button.dataset.app, app=appsById.get(id)
 if(!app) return
 button.focus()
 dialog.classList.add('compact')
 show(app.name,`<button id="moveApp">Move</button>${native?'<button id="appInfo">App info</button>':''}<button id="closeApp">Close app</button>`)
 $('#moveApp').onclick=()=>{
  dialog.close()
  move={id,original:order.slice()}
  draw(order.indexOf(id))
 }
 if($('#appInfo')) $('#appInfo').onclick=()=>{
  dialog.close()
  native.openAppInfo(id)
 }
 $('#closeApp').onclick=()=>{
  dialog.close()
  if(native){
   native.closeApp(id)
   running.delete(id)
   notify(app.name+' closed')
  }else{
   notify(app.name+(running.delete(id)?' closed':' is already closed'))
  }
 }
}

function swapWith(target){
 const from=order.indexOf(move.id)
 if(from<0||target<0||target>=order.length) return
 order[from]=order[target]
 order[target]=move.id
}

function place(id){
 const target=order.indexOf(id)
 swapWith(target)
 move=null
 pref.pkgOrder=order.slice()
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
  draw(Math.min(homeCount,grid.children.length-1))
 }
}
$('#leaveLibrary').onclick=leaveLibrary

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

let previousTile
function launch(id,button){
 const app=appsById.get(id)
 if(!app) return
 running.add(id)
 if(native){
  const ok=native.launchApp(id)
  if(!ok) notify('Could not open '+app.name)
  return
 }
 const v=tileVisual(app)
 previousTile=button
 button.closest('main,section#system').hidden=true
 splash.style.background=v.bg
 splash.setAttribute('aria-label',app.name)
 $('#brand').innerHTML=v.html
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
 if(native){
  native.exitToAndroidTv()
  return
 }
 main.hidden=true
 systemHome.hidden=false
 $('#vespa').focus()
}
$('#vespa').onclick=()=>{
 systemHome.hidden=true
 main.hidden=false
 grid.firstChild?.focus()
}

$('#close').innerHTML=svg('X',true)
$('#close').onclick=()=>dialog.close()
dialog.onclick=e=>{const r=dialog.getBoundingClientRect();if(e.target===dialog&&(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom))dialog.close()}
$('#settings').innerHTML=svg('Settings',true)
dialog.addEventListener('close',()=>{
 dialog.classList.remove('compact')
})

function wallCountLabel(){
 return repoWallpapers.length?`${wallIndex+1}/${repoWallpapers.length}`:'Default'
}

// Update state shared between Settings UI and native callbacks
let pendingUpdateUrl=null
let updateBusy=false

window.vesperaUpdateCheckResult=raw=>{
 updateBusy=false
 const btn=$('#updateBtn')
 try{
  const res=JSON.parse(raw)
  if(!res.ok){
   if(btn) btn.innerHTML='Check for updates <b>Failed</b>'
   notify('Update check failed')
   return
  }
  if(res.available){
   pendingUpdateUrl=res.apkUrl||''
   if(btn) btn.innerHTML=`Update app <b>v${esc(res.versionName)}</b>`
   notify('Update v'+res.versionName+' available')
  }else{
   pendingUpdateUrl=null
   if(btn) btn.innerHTML='Check for updates <b>Up to date</b>'
   notify('Already on latest version')
  }
 }catch{
  if(btn) btn.innerHTML='Check for updates <b>Error</b>'
 }
}

window.vesperaUpdateProgress=pct=>{
 const btn=$('#updateBtn')
 if(btn) btn.innerHTML=`Downloading… <b>${pct}%</b>`
}

window.vesperaUpdateReady=()=>{
 updateBusy=false
 const btn=$('#updateBtn')
 if(btn) btn.innerHTML='Update app <b>Installing…</b>'
}

window.vesperaUpdateError=msg=>{
 updateBusy=false
 const btn=$('#updateBtn')
 if(btn) btn.innerHTML='Update app <b>Retry</b>'
 notify(msg||'Update failed')
}

$('#settings').onclick=()=>{
 dialog.classList.add('compact')
 const redirectOn=native?native.isHomeRedirectEnabled():false
 const rotateOn=pref.rotate!==false
 const nativeRows=native?`
  <button id="syncWallBtn">Sync wallpapers <b>${repoWallpapers.length}</b></button>
  <button id="homeRedirect">Home redirect <b>${redirectOn?'Active':'Off'}</b></button>
  <button id="wifiSettings">Wi-Fi</button>
  <button id="tvSettings">TV settings</button>
  <button id="updateBtn">${pendingUpdateUrl?'Update app <b>Ready</b>':'Check for updates'}</button>
 `:''
 show('Settings',`
  <button id="wallBtn">Next wallpaper <b>${wallCountLabel()}</b></button>
  <button id="rotateBtn">Auto-change wallpaper <b>${rotateOn?'On':'Off'}</b></button>
  <button id="format">24-hour clock <b>${pref.full?'On':'Off'}</b></button>
  ${nativeRows}
  <button id="reset">Reset app order</button>
 `)

 $('#wallBtn').onclick=()=>{
  if(!repoWallpapers.length){
   notify('No repo wallpapers synced yet')
   return
  }
  nextWallpaper()
  $('#wallBtn b').textContent=wallCountLabel()
 }
 $('#rotateBtn').onclick=()=>{
  pref.rotate=pref.rotate===false?true:false
  save()
  $('#rotateBtn b').textContent=pref.rotate?'On':'Off'
 }
 $('#format').onclick=()=>{
  pref.full=!pref.full;save();update();$('#format b').textContent=pref.full?'On':'Off'
 }
 if($('#syncWallBtn')) $('#syncWallBtn').onclick=()=>{
  $('#syncWallBtn b').textContent='…'
  native.syncWallpapers(true)
 }
 if($('#homeRedirect')) $('#homeRedirect').onclick=()=>{
  dialog.close()
  notify('Enable "Vespa Home Button" in Accessibility')
  native.openAccessibilitySettings()
 }
 if($('#wifiSettings')) $('#wifiSettings').onclick=()=>{
  dialog.close()
  native.openWifiSettings()
 }
 if($('#tvSettings')) $('#tvSettings').onclick=()=>{
  dialog.close()
  native.openSystemSettings()
 }
 if($('#updateBtn')) $('#updateBtn').onclick=()=>{
  if(updateBusy) return
  updateBusy=true
  if(pendingUpdateUrl){
   $('#updateBtn').innerHTML='Downloading… <b>0%</b>'
   native.downloadAndInstallUpdate(pendingUpdateUrl)
  }else{
   $('#updateBtn').innerHTML='Checking…'
   native.checkForUpdate()
  }
 }
 $('#reset').onclick=()=>{
  delete pref.pkgOrder
  save()
  loadApps()
  dialog.close()
  draw()
  notify('App order reset')
 }
}

const sourceButton=$('#source')
const demoSources=[{id:'home',name:'Home',connected:true},{id:'hdmi1',name:'HDMI 1',connected:false},{id:'hdmi2',name:'HDMI 2',connected:false},{id:'hdmi3',name:'HDMI 3',connected:false}]
icons.Input='<path d="M5 7V5a1 1 0 0 1 1-1h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-2M2 12h13m-4-4 4 4-4 4"/>'

function showSource(){
 sourceButton.innerHTML=svg('Input',true)+'Inputs'
}
showSource()

function openInputsDialog(){
 let inputs=demoSources
 if(native){
  try{
   const raw=JSON.parse(native.getInputsJson()||'[]')
   if(raw.length) inputs=raw
  }catch{}
 }
 dialog.classList.add('compact')
 show('Select input',inputs.map((inp,i)=>
  `<button data-in="${i}">${esc(inp.name)}${inp.connected?'<span class="tick">✓</span>':''}</button>`
 ).join(''))
 ;[...panel.children].forEach((button,i)=>button.onclick=()=>{
  const chosen=inputs[i]
  dialog.close()
  if(native){
   const ok=native.openInput(chosen.id)
   if(!ok) notify('Could not switch to '+chosen.name)
  }else{
   notify('Switched to '+chosen.name)
  }
  sourceButton.focus()
 })
 panel.children[0]?.focus()
}
sourceButton.onclick=openInputsDialog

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
  const buttons=[...$('#favorites').children]
  const columns=getComputedStyle($('#favorites')).gridTemplateColumns.split(' ').length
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
 if(i<0)return grid.firstChild?.focus()
 const next=i+step*(dir<2?1:cols)
 if(next<0&&dir===2){returnTile=i;return top[Math.max(0,i-cols+top.length)]?.focus()}
 if(!grid.children[next]||dir<2&&Math.floor(i/cols)!==Math.floor(next/cols))return
 if(move){swapWith(next);draw(next)}
 else grid.children[next].focus()
})

window.vesperaRefreshApps=()=>{
 loadApps()
 draw(0)
}
window.vesperaOnResume=()=>{
 update()
 if(native) native.syncWallpapers(false)
}
window.vesperaOpenInputs=()=>{
 if(!dialog.open) openInputsDialog()
}

loadApps()
draw()
