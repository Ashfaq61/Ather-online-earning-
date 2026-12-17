import fs from "node:fs/promises";
const DAY=new Intl.DateTimeFormat("en-CA",{timeZone:"Europe/Brussels",year:"numeric",month:"2-digit",day:"2-digit"}).format(new Date());
const API=(process.env.AETHER_API_URL||"https://aether-api-production-8cc58cfa.up.railway.app").replace(/\/+$/,"");
const sites=[
{id:"flowai",dir:"sites/flowai-guides",base:"https://flowai-guides-site.pages.dev",name:"FlowAI Guides",lang:"en-GB",scope:"AI tools, productivity, digital work and responsible AI use",match:/\b(ai|artificial intelligence|chatbot|productivity|software|cyber|privacy|digital|automation|online|technology|tech)\b/i,domains:["openai.com","platform.openai.com","learn.microsoft.com","support.microsoft.com","developers.google.com","cloud.google.com","ico.org.uk","europa.eu","nist.gov","csrc.nist.gov","gov.uk","edpb.europa.eu","reuters.com","bbc.co.uk","bbc.com","theguardian.com","euronews.com","apnews.com","dw.com","france24.com","techcrunch.com","arstechnica.com","wired.com","theverge.com","technologyreview.com"]},
{id:"brightnest",dir:"sites/brightnest-energy",base:"https://brightnest-energy-site.pages.dev",name:"BrightNest Energy",lang:"en-GB",scope:"home energy efficiency, heating, solar, smart home and electricity use",match:/\b(energy|solar|electricity|heating|home|household|smart home|thermostat|heat pump|insulation|battery|power|climate)\b/i,domains:["energysavingtrust.org.uk","ofgem.gov.uk","energy.gov","europa.eu","commission.europa.eu","iea.org","gov.uk","gov.de","gov.fr","gov.nl","gov.ie","gov.es","gov.it","reuters.com","bbc.co.uk","bbc.com","theguardian.com","euronews.com","apnews.com","dw.com","france24.com","rte.ie","independent.co.uk","ft.com","politico.eu","carbonbrief.org","energymonitor.ai"]}
];
const decode=s=>s.replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g,"$1").replace(/&amp;/g,"&").replace(/&lt;/g,"<").replace(/&gt;/g,">").replace(/&quot;/g,'"').replace(/&#39;|&apos;/g,"'").trim();
const tag=(s,n)=>{const m=s.match(new RegExp("<"+n+"(?:\s[^>]*)?>([\s\S]*?)</"+n+">","i"));return m?decode(m[1]):""};
const esc=s=>String(s).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const slug=s=>s.toLowerCase().normalize("NFKD").replace(/[\u0300-\u036f]/g,"").replace(/[^a-z0-9]+/g,"-").replace(/^-|-$/g,"").slice(0,58);
function validUrl(s,domains){try{const u=new URL(s);return u.protocol==="https:"&&domains.some(d=>u.hostname===d||u.hostname.endsWith("."+d))}catch{return false}}
async function getTrends(){
const regions=["GB","DE","FR","NL","ES","IT","IE"];
return (await Promise.all(regions.map(async region=>{
try{
const r=await fetch("https://trends.google.com/trending/rss?geo="+region,{headers:{"user-agent":"AETHER-DailyPublisher/1.0"},signal:AbortSignal.timeout(12000)});
if(!r.ok)return[];
const xml=await r.text();
return(xml.match(/<item(?:\s[^>]*)?>[\s\S]*?<\/item>/gi)||[]).map(i=>({
region,
query:tag(i,"title"),
url:tag(i,"ht:news_item_url")||tag(i,"link"),
headline:tag(i,"ht:news_item_title"),
source:tag(i,"ht:news_item_source"),
date:tag(i,"pubDate")
})).filter(x=>x.query&&/^https:\/\//i.test(x.url));
}catch{return[]}
}))).flat();
}
async function draft(site,trend){
const requestUrl=process.env.ACTIONS_ID_TOKEN_REQUEST_URL;
const requestToken=process.env.ACTIONS_ID_TOKEN_REQUEST_TOKEN;
if(!requestUrl||!requestToken)throw new Error("GitHub Actions OIDC identity is unavailable; publishing skipped.");
const separator=requestUrl.includes("?")?"&":"?";
const oidc=await fetch(requestUrl+separator+"audience=aether-daily-publisher",{headers:{authorization:"Bearer "+requestToken},signal:AbortSignal.timeout(15000)});
if(!oidc.ok)throw new Error("Could not obtain GitHub Actions identity token.");
const identity=(await oidc.json()).value;
const response=await fetch(API+"/api/editorial/draft",{method:"POST",headers:{authorization:"Bearer "+identity,"content-type":"application/json"},body:JSON.stringify({siteId:site.id,trend:trend.query,region:trend.region}),signal:AbortSignal.timeout(90000)});
if(!response.ok){const error=await response.json().catch(()=>({}));throw new Error(site.id+" AETHER draft endpoint rejected article: "+(error.error||response.status));}
return await response.json();
}
function featuredImage(site,trend){const q=trend.query.toLowerCase();if(site.id==="flowai")return {url:"https://images.unsplash.com/photo-1677442136019-21780ecad995?auto=format&fit=crop&w=1400&q=82",alt:"Artificial intelligence technology"};if(/solar|panel|battery|renewable/.test(q))return {url:"https://images.unsplash.com/photo-1509391366360-2e959784a276?auto=format&fit=crop&w=1200&q=80",alt:"Solar panels producing renewable electricity"};if(/smart home|thermostat|device|automation/.test(q))return {url:"https://images.unsplash.com/photo-1558002038-1055907df827?auto=format&fit=crop&w=1200&q=80",alt:"Smart home control device"};if(/heating|home|insulation|household/.test(q))return {url:"https://images.unsplash.com/photo-1484154218962-a197022b5858?auto=format&fit=crop&w=1200&q=80",alt:"Energy-efficient home interior"};return {url:"https://images.unsplash.com/photo-1509391366360-2e959784a276?auto=format&fit=crop&w=1200&q=80",alt:"Home energy and solar power"}}
function html(site,a,file,trend){const image=featuredImage(site,trend);const sections=a.sections.map(s=>"<section><h2>"+esc(s.heading)+"</h2>"+s.paragraphs.map(p=>"<p>"+esc(p)+"</p>").join("")+"</section>").join("");const checks=a.practical_checks.length?"<section><h2>Practical checks</h2><ul>"+a.practical_checks.map(x=>"<li>"+esc(x)+"</li>").join("")+"</ul></section>":"";const sources="<section><h2>Official sources</h2><ul>"+a.sources.map(s=>"<li><a href=\""+esc(s.url)+"\" rel=\"nofollow noopener\">"+esc(s.label)+"</a></li>").join("")+"</ul><p><small>Trend signal: "+esc(trend.query)+" ("+esc(trend.region)+"). A trend signal is not search-volume evidence or a guarantee of demand.</small></p></section>";
return "<!doctype html><html lang=\""+site.lang+"\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>"+esc(a.title)+" | "+site.name+"</title><meta name=\"description\" content=\""+esc(a.description)+"\"><meta property=\"og:image\" content=\""+image.url+"\"><meta name=\"twitter:card\" content=\"summary_large_image\"><meta name=\"robots\" content=\"index,follow\"><link rel=\"canonical\" href=\""+site.base+"/"+file+"\"><meta property=\"og:title\" content=\""+esc(a.title)+"\"><meta property=\"og:description\" content=\""+esc(a.description)+"\"><style>body{max-width:820px;margin:40px auto;padding:0 20px;font:17px/1.75 system-ui,sans-serif;color:#182437}a{color:#174eb8}h1{font-size:clamp(2rem,6vw,3.2rem);line-height:1.15}h2{margin-top:2rem}.featured-image{display:block;width:100%;max-height:430px;object-fit:cover;border-radius:16px;margin:24px 0 10px}.image-credit{font-size:.78rem;color:#64748b}footer{margin-top:3rem;padding:1.5rem 0;border-top:1px solid #ddd;color:#536277;font-size:.9rem}</style></head><body><p><a href=\"./\">"+site.name+"</a> · <time datetime=\""+DAY+"\">"+DAY+"</time></p><main><figure style=\"margin:24px 0\"><img class=\"featured-image\" src=\""+image.url+"\" alt=\""+esc(image.alt)+"\" loading=\"eager\" fetchpriority=\"high\"><figcaption class=\"image-credit\">Illustrative photo · <a href=\"https://unsplash.com/license\" rel=\"nofollow noopener\">Unsplash licence</a></figcaption></figure><h1>"+esc(a.title)+"</h1><p><strong>"+esc(a.description)+"</strong></p><p>"+esc(a.intro)+"</p>"+sections+checks+sources+"<section><h2>Share this guide</h2><p><a href=\"https://pinterest.com/pin/create/button/?url="+encodeURIComponent(site.base+"/"+file)+"&amp;media="+encodeURIComponent(image.url)+"&amp;description="+encodeURIComponent(a.title+" — "+a.description)+"\">Save on Pinterest</a> · <a href=\"https://www.facebook.com/sharer/sharer.php?u="+encodeURIComponent(site.base+"/"+file)+"\">Share on Facebook</a> · <a href=\"https://wa.me/?text="+encodeURIComponent(a.title+" "+site.base+"/"+file)+"\">Share on WhatsApp</a></p></section></main><footer>Independent educational information. Verify important details with linked official sources. <a href=\"privacy.html\">Privacy</a></footer>"+"<script src=\"consent.js\" defer></script>"+"</body></html>\n"}
async function publish(site,trend){const a=await draft(site,trend);const image=featuredImage(site,trend);const filename=DAY+"-"+slug(a.title)+".html";const path=site.dir+"/"+filename;try{await fs.access(path);console.log(site.id+" already published today");return false}catch{}await fs.writeFile(path,html(site,a,filename,trend));const ip=site.dir+"/index.html";let index=await fs.readFile(ip,"utf8");const card="<article class=\"card\"><img class=\"card-image\" src=\""+image.url+"\" alt=\""+esc(image.alt)+"\" loading=\"lazy\"><div class=\"meta\">TRENDING GUIDE · "+DAY+"</div><h2><a href=\""+filename+"\">"+esc(a.title)+"</a></h2><p>"+esc(a.description)+"</p></article>\n";const sid=site.id==="flowai"?"guides":"new-articles";const start=index.indexOf('id="'+sid+'"');const end=start<0?-1:index.indexOf("</div></section>",start);if(end<0)throw new Error(site.id+" homepage card area not found");index=index.slice(0,end)+card+index.slice(end);await fs.writeFile(ip,index);const sp=site.dir+"/sitemap.xml";let sm=await fs.readFile(sp,"utf8");sm=sm.replace("</urlset>","<url><loc>"+site.base+"/"+filename+"</loc><lastmod>"+DAY+"</lastmod></url>\n</urlset>");await fs.writeFile(sp,sm);console.log("Created "+path);return true}
async function googleNewsSearch(site){
const queries=site.id==="brightnest"
?["Europe household electricity bills energy policy when:14d","Europe winter heating energy efficiency advice when:14d","Europe solar home battery electricity grid policy when:14d"]
:["AI tools productivity workplace Europe when:14d","AI privacy cybersecurity guidance Europe when:14d","small business automation AI Europe when:14d"];
const results=(await Promise.all(queries.map(async q=>{try{
const url="https://news.google.com/rss/search?q="+encodeURIComponent(q)+"&hl=en-GB&gl=GB&ceid=GB:en";
const r=await fetch(url,{headers:{"user-agent":"AETHER-DailyPublisher/1.0"},signal:AbortSignal.timeout(12000)});
if(!r.ok)return[];const xml=await r.text();
return(xml.match(/<item(?:\s[^>]*)?>[\s\S]*?<\/item>/gi)||[]).map(i=>{
const source=i.match(/<source[^>]*url="([^"]+)"[^>]*>/i);
return {region:"GB",query:tag(i,"title"),url:source?decode(source[1]):"",date:tag(i,"pubDate")};
}).filter(x=>x.query&&validUrl(x.url,site.domains));
}catch{return[]}}))).flat();
const recentAfter=Date.now()-14*24*60*60*1000;
return results.filter(x=>Date.parse(x.date||"")>=recentAfter).sort((a,b)=>Date.parse(b.date||0)-Date.parse(a.date||0));
}

function xmlEscape(value){return String(value||"").replace(/&/g,"&amp;").replace(/</g,"&lt;").replace(/>/g,"&gt;").replace(/"/g,"&quot;").replace(/'/g,"&apos;")}
async function buildRssFeed(site){
const names=await fs.readdir(site.dir);
const files=names.filter(n=>/^\d{4}-\d{2}-\d{2}-.+\.html$/.test(n)).sort().reverse();
const items=[];
for(const name of files.slice(0,50)){
const body=await fs.readFile(site.dir+"/"+name,"utf8");
const title=(body.match(/<h1[^>]*>([\s\S]*?)<\/h1>/i)||body.match(/<title>([\s\S]*?)<\/title>/i)||[])[1]||name;
const desc=(body.match(/<meta name="description" content="([^"]*)"/i)||[])[1]||"";
const date=(name.match(/^(\d{4}-\d{2}-\d{2})/)||[])[1]||DAY;
const url=site.base+"/"+name;
items.push("<item><title>"+xmlEscape(title.replace(/<[^>]+>/g,"").replace(/&amp;/g,"&"))+"</title><link>"+xmlEscape(url)+"</link><guid isPermaLink=\"true\">"+xmlEscape(url)+"</guid><pubDate>"+new Date(date+"T12:00:00Z").toUTCString()+"</pubDate><description>"+xmlEscape(desc)+"</description></item>");
}
const feed="<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\"><channel><title>"+xmlEscape(site.name)+"</title><link>"+xmlEscape(site.base)+"/</link><description>"+xmlEscape(site.scope)+"</description><language>en-gb</language><lastBuildDate>"+new Date().toUTCString()+"</lastBuildDate>"+items.join("")+"</channel></rss>\n";
await fs.writeFile(site.dir+"/feed.xml",feed);
console.log(site.id+" RSS feed updated with "+items.length+" articles.");
}

let count=0;
const published=[];
const googleFallback=await getTrends();
for(const site of sites){
let candidates=googleFallback.filter(x=>site.match.test(x.query+" "+(x.headline||""))&&validUrl(x.url,site.domains)).sort((a,b)=>Date.parse(b.date||0)-Date.parse(a.date||0));
if(!candidates.length){
console.log(site.id+" Google Trends had no relevant topic; trying Google News search.");
candidates=await googleNewsSearch(site);
}
const trend=candidates[0];
if(!trend){console.log(site.id+" no relevant, source-verified Google result; safely skipped");continue}
if(await publish(site,trend)){count++;published.push(site)}
}
for(const site of published) await buildRssFeed(site);
if(count===0)console.log("No new articles were validated; existing RSS feeds left unchanged.");
console.log("Daily publisher finished; articles created: "+count);
