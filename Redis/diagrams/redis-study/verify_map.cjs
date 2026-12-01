// Local artifact verification, not a Redis or SpringDemo integration test.
const fs = require('node:fs');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const {createRequire} = require('node:module');
const requireRuntime = createRequire('C:/Users/Administrator/.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules/playwright/package.json');
const {chromium} = requireRuntime('playwright');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const dir = __dirname;
async function main(){
 const payload=JSON.parse(fs.readFileSync(path.join(dir,'redis-map.json'),'utf8'));
 for(const s of payload.sources){const raw=fs.readFileSync(path.resolve(dir,s.path));assert.equal(crypto.createHash('sha256').update(raw).digest('hex'),s.sha256);}
 const browser=await chromium.launch({headless:true,executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe'});
 try{
  const page=await browser.newPage({viewport:{width:1640,height:1040},deviceScaleFactor:1});
  const errors=[],remote=[];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('request',r=>{if(/^https?:/.test(r.url()))remote.push(r.url());});
  await page.goto(pathToFileURL(path.join(dir,'index.html')).href);
  await page.waitForFunction(()=>window.redisMapDiagnostics);
  await page.evaluate(()=>document.fonts.ready);
  let diag=await page.evaluate(()=>window.redisMapDiagnostics());
  assert.equal(diag.nodes,payload.stats.nodes);assert.equal(diag.visible,9);assert.equal(diag.sources,19);
  await page.screenshot({path:path.join(dir,'redis-map-preview.png')});
  // Root: expand all four levels and verify complete coverage and no same-column overlaps.
  await page.locator('[data-depth="4"]').click();
  diag=await page.evaluate(()=>window.redisMapDiagnostics());assert.equal(diag.visible,payload.stats.nodes);
  const overlaps=await page.evaluate(()=>{const groups=new Map();for(const g of document.querySelectorAll('.map-node')){const r=g.querySelector('rect').getBoundingClientRect();const key=Math.round(r.x);if(!groups.has(key))groups.set(key,[]);groups.get(key).push({y:r.y,b:r.bottom,id:g.dataset.id});}const out=[];for(const a of groups.values()){a.sort((x,y)=>x.y-y.y);for(let i=1;i<a.length;i++)if(a[i].y<a[i-1].b-.1)out.push([a[i-1].id,a[i].id]);}return out;});
  assert.deepEqual(overlaps,[]);
  await page.locator('#nav button[data-id="r-7"]').click();
  assert.equal((await page.evaluate(()=>window.redisMapDiagnostics())).focus,'r-7');
  await page.locator('[data-depth="2"]').click();
  await page.screenshot({path:path.join(dir,'redis-cache-detail-preview.png')});
  await page.locator('#search').fill('XAUTOCLAIM');
  await page.waitForFunction(()=>window.redisMapDiagnostics().matches>0);
  await page.locator('#results button').first().click();
  assert.match(await page.locator('#details').innerText(),/XAUTOCLAIM/);
  await page.locator('#search').fill('zz-no-such-topic-991');
  await page.waitForFunction(()=>window.redisMapDiagnostics().matches===0);
  assert.match(await page.locator('#results').innerText(),/没有匹配/);
  await page.locator('#search').fill('');
  await page.waitForTimeout(200);
  await page.locator('#reset').click();
  await page.locator('#sourceIndex').click();
  assert.equal(await page.locator('.source-index button').count(),19);
  await page.locator('.source-index button').last().click();
  assert.equal(await page.locator('.source-text').textContent(),payload.sources[18].text);
  await page.locator('#closeDialog').click();
  // Native SVG export must produce XML and a real download.
  const downloading=page.waitForEvent('download');await page.locator('#exportSvg').click();const dl=await downloading;assert.match(dl.suggestedFilename(),/\.svg$/);
  await dl.saveAs(path.join(dir,'verified-current-view.svg'));
  const exported=fs.readFileSync(path.join(dir,'verified-current-view.svg'),'utf8');assert.match(exported,/Redis/);
  // Mobile layout: retain readable navigation, a real canvas and reachable details.
  await page.setViewportSize({width:390,height:844});
  await page.locator('#fit').click();
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),true);
  await page.screenshot({path:path.join(dir,'redis-map-mobile-preview.png'),fullPage:true});
  // Render the standalone overview at its full native resolution.
  await page.setViewportSize({width:1840,height:1400});
  await page.goto(pathToFileURL(path.join(dir,'redis-overview.svg')).href);
  await page.evaluate(()=>document.fonts.ready);
  await page.locator('svg').screenshot({path:path.join(dir,'redis-overview.png')});
  assert.deepEqual(errors,[]);assert.deepEqual(remote,[]);
  const result={status:'PASS',documents:19,nodes:payload.stats.nodes,initialVisible:9,fullTreeCoverage:true,overlaps:0,search:true,sourceSnapshots:true,svgExport:true,mobileOverflow:false,remoteRequests:0,pageErrors:0};
  fs.writeFileSync(path.join(dir,'verification.json'),JSON.stringify(result,null,2));
  console.log(JSON.stringify(result));
 }finally{await browser.close();}
}
main().catch(e=>{console.error(e);process.exitCode=1;});
