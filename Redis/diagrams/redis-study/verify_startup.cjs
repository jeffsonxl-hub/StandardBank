// Browser-independent startup regression checks. This does not verify Chrome layout.
const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict'),crypto=require('node:crypto'),path=require('node:path');
const html=fs.readFileSync(path.join(__dirname,'index.html'),'utf8');
const scripts=[...html.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g)].map(m=>m[1]);
const payload=JSON.parse(scripts[0]);
for(const source of payload.sources){
 const bytes=fs.readFileSync(path.resolve(__dirname,source.path));
 assert.equal(crypto.createHash('sha256').update(bytes).digest('hex'),source.sha256);
}
assert(!html.includes('__STATIC_MAP__'));
assert.match(html,/<div class="map-fallback"[^>]*>[\s\S]*?<svg[^>]+viewBox="0 0 1840 1400"/);
for(const branch of payload.root.children)assert(html.slice(0,html.indexOf('id="mapData"')).includes(branch.title.replace(/&/g,'&amp;')));
for(const js of scripts.slice(1))new vm.Script(js);
function start({width=1000,height=700,nullCanvas=false,failDrawing=false}={}){
 const all=[];
 class Element {
  constructor(tag='div'){this.tagName=tag.toUpperCase();this.children=[];this.attrs={};this.dataset={};this.style={};this.textContent='';this.value='';this.classes=new Set();all.push(this);this.classList={add:(...xs)=>xs.forEach(x=>this.classes.add(x)),remove:(...xs)=>xs.forEach(x=>this.classes.delete(x)),toggle:(x,on)=>on?this.classes.add(x):this.classes.delete(x)};}
  setAttribute(k,v){this.attrs[k]=String(v);if(k==='class')this.classes=new Set(String(v).split(' '));if(k.startsWith('data-'))this.dataset[k.slice(5)]=String(v);}
  getAttribute(k){return this.attrs[k]??null;}
  append(...xs){this.children.push(...xs);}
  replaceChildren(...xs){if(failDrawing&&this===ids.map)throw Error('simulated SVG render failure');this.children=[...xs];}
  addEventListener(){}
  getBoundingClientRect(){return {width,height,left:0,top:0};}
  getContext(){return nullCanvas?null:{measureText:t=>({width:Array.from(t).length*16})};}
 }
 const ids=Object.fromEntries(['canvas','map','mapData','nav','stats','focusTitle','scopeText','details','results','search','visibleCount','zoomLabel','sourceIndex','reset','zoomIn','zoomOut','fit','exportSvg','closeDialog','sourceDialog','mapStatus'].map(id=>[id,new Element()]));
 ids.mapData.textContent=scripts[0];
 const depthButtons=[1,2,3,4].map(d=>{const e=new Element('button');e.dataset.depth=String(d);return e;});
 const document={getElementById:id=>{assert(ids[id],id);return ids[id];},createElement:tag=>new Element(tag),createElementNS:(_,tag)=>new Element(tag),createTextNode:t=>({textContent:t}),addEventListener(){},querySelectorAll:s=>s==='[data-depth]'?depthButtons:s==='#nav button'?ids.nav.children:[]};
 const context={document,console,requestAnimationFrame:f=>f(),addEventListener(){},setTimeout,clearTimeout};context.window=context;
 vm.createContext(context);for(const code of scripts.slice(1))vm.runInContext(code,context);
 return {context,ids,depthButtons};
}
for(const options of [{},{width:390,height:420},{width:1,height:1},{nullCanvas:true}]){
 const {context,ids,depthButtons}=start(options);
 assert.equal(typeof context.redisMapDiagnostics,'function');
 assert.equal(context.redisMapDiagnostics().visible,9);
 assert(ids.canvas.classes.has('interactive-ready'));
 depthButtons[3].onclick();assert.equal(context.redisMapDiagnostics().visible,155);
 const view=context.redisMapDiagnostics().viewBox.split(' ').map(Number);
 assert(view.every(Number.isFinite)&&view[2]>0&&view[3]>0);
 assert(parseFloat(ids.map.style.height)>0&&parseFloat(ids.map.style.width)>0);
}
const failure=start({failDrawing:true});
assert(!failure.ids.canvas.classes.has('interactive-ready'));
assert.match(failure.ids.mapStatus.textContent,/simulated SVG render failure/);
const result={status:'PASS',scope:'Static content, JS syntax and simulated DOM startup; no Chrome rendering assertion',sourceHashes:19,initialNodes:9,expandedNodes:155,positiveViewport:true,nullCanvasStartup:true,missingResizeObserver:true,renderErrorFallback:true};
fs.writeFileSync(path.join(__dirname,'startup-verification.json'),JSON.stringify(result,null,2));
console.log(JSON.stringify(result));
