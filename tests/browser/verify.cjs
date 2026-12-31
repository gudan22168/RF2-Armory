/* Exercise only the generated offline pages. No browser profile or network access required.
 * Run with Node, Playwright, RF2_BROWSER pointing to an installed Chromium binary.
 * node tests/browser/verify.cjs <editor|guide|design|review> <scratch-folder>
 */
const fs = require('node:fs');
const path = require('node:path');
const {pathToFileURL} = require('node:url');
const check = require('node:assert/strict');
const {chromium} = require("playwright");
const root = path.resolve(__dirname, '../..');
const build = JSON.parse(fs.readFileSync(path.join(root,'RF2_Armory/assets/rf2/gunpack_info.json'),'utf8')).version;
const target = process.argv[2];
const dest = path.resolve(process.argv[3]);
const names = {editor:'整合包编辑器',guide:'速查',design:'武器设计与改装准则',review:'实机验收'};
const prefix = 'RF2-Armory-'+build;
if(!Object.hasOwn(names,target)) throw Error('Choose editor, guide, design or review');
const file = path.join(root,prefix+'-'+names[target]+'.html');
const bytes = f=>require('node:crypto').createHash('sha256').update(fs.readFileSync(f)).digest('hex');
const report = {page:target,version:build,html:bytes(file),sha256:bytes(path.join(root,prefix+'.jar')),cases:[]};
let p;
const capture = async name=>p.screenshot({path:path.join(dest,name+'.png')});
const use = async (selector,name,text)=>{
    const mimetype=name.endsWith('.json')?'application/json':'text/plain';
    await p.setInputFiles(selector,{name,mimeType:mimetype,buffer:Buffer.from(text,'utf8')});
};
const download = async selector=>{
    const [item] = await Promise.all([p.waitForEvent('download'),p.click(selector)]);
    const name=item.suggestedFilename();
    check.ok(['rf2-combat.toml','rf2-armory.json'].includes(name));
    const local=path.join(dest,name);
    await item.saveAs(local);
    return fs.readFileSync(local,'utf8');
};
const run = async (n,fn)=>{await fn();report.cases.push(n);console.log('OK',n)};
const fit = async w=>{
    await p.setViewportSize({width:w,height:w>800?960:844});
    check.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1),'horizontal overflow at '+w);
};
async function editor(){
    const pick=async name=>{await p.fill('#search',name);await p.click('[data-id="'+name+'"]')};
    await run('all refit records and input ranges',async()=>{
        const data=await p.evaluate(()=>{
            const choices=items.map(item=>{
                choose(item.id);
                return {id:item.id,caption:$('summary').innerText,art:$('art').firstElementChild.tagName};
            });
            const stale=[];
            for(const [id,v] of Object.entries(specs)){
                if(!numeric(id,v.min)||!numeric(id,v.max)||numeric(id,v.min-1)||numeric(id,v.max+1)||(v.integer&&numeric(id,v.min+.5)))stale.push(id);
            }
            return {choices,stale,inputs:Object.keys(specs).length,recipes:Object.keys(base.recipes).length,initial:delta().issues};
        });
        check.equal(data.choices.length,34);check.equal(data.recipes,33);
        check.deepEqual(data.stale,[]);check.deepEqual(data.initial,[]);
        check.ok(data.choices.every(c=>!c.caption.includes('undefined')));
        report.inputs=data.inputs;report.records=data.choices.length;
    });
    await run('trajectory module recipe, fixed output and undo',async()=>{
        await pick('trajectory_module');
        check.equal(await p.locator('[data-ingredient]').count(),3);
        check.equal(await p.locator('[data-num$="/count"]').count(),0);
        check.deepEqual(await p.locator('[data-amount]').evaluateAll(rows=>rows.map(e=>e.value)),['2','1','2']);
        await p.fill('[data-amount="1"]','5');
        await p.click('#undo');
        check.equal(await p.inputValue('[data-amount="1"]'),'1');
        await capture('editor-module');
    });
    await run('fuse material and fixed output',async()=>{
        await pick('short_fuse');
        check.equal(await p.locator('[data-ingredient]').count(),3);
        check.equal(await p.locator('[data-num$="/count"]').count(),0);
        await p.fill('[data-amount="0"]','2');
        check.match(await p.innerText('#status'),/未导出/);
        await p.click('#undo');
        check.equal(await p.inputValue('[data-amount="0"]'),'1');
        await capture('editor-fuse');
    });
    await run('contact fixed input guard, valid extra materials',async()=>{
        await pick('satchel_contact');
        check.equal(await p.locator('[data-ingredient]').count(),2);
        for(const invalid of ['rf2_reticles:satchel','rf2_reticles:satchel_contact','minecraft:redstone','minecraft:air']){
            await p.fill('[data-ingredient="0"]',invalid);
            check.ok(await p.isDisabled('#save'),invalid);
        }
        await p.fill('[data-ingredient="0"]','minecraft:diamond');
        await p.fill('[data-amount="0"]','2');
        check.ok(await p.isEnabled('#save'));
        await capture('editor-contact');
    });
    await run('Nano GL timing and JSON round trip',async()=>{
        await pick('nano_gl');
        const key='[data-num="field/nano_gl/bounce_ticks"]';
        await p.fill(key,'3');check.ok(await p.isDisabled('#save'));
        await p.fill(key,'10');check.ok(await p.isEnabled('#save'));
        await p.click('#view');const shown=await p.innerText('#code');
        const text=await download('#download');
        const parsed=JSON.parse(text);
        check.deepEqual(parsed,JSON.parse(shown));
        check.equal(parsed.field.nano_gl.bounce_ticks,10);
        check.deepEqual(parsed.recipes['refit/satchel_contact'].materials,{'minecraft:diamond':2,'minecraft:redstone':1});
        await p.fill(key,'18');
        await use('#file','rf2-armory.json',text);
        await p.waitForFunction(()=>delta().d.field.nano_gl.bounce_ticks===10);
        check.equal(await p.evaluate(()=>delta().count),2);
    });
    await run('bad imports cannot replace state',async()=>{
        const r=await p.evaluate(()=>{
            const original=delta().raw;
            const invalid=['[]','{"version":8}','{"guns":{},"guns":{}}','{"field":0}', '{"guns":{"bad":{"x":1}}}',
                 '{"field":{"nano_gl":{"bounce_ticks":121}}}','{"field":{"nano_gl":{"bounce_ticks":2.5}}}',
                 '{"recipes":{"refit/satchel_contact":{"count":9}}}','{"recipes":{"ammo/short_fuse":{"count":2}}}','{"recipes":{"ammo/trajectory_module":{"count":2}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{"rf2_reticles:satchel":1}}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{"rf2_reticles:satchel_contact":1}}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{}}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{"minecraft:air":1}}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{"minecraft:diamond":65}}}}',
                 '{"recipes":{"refit/satchel_contact":{"materials":{"minecraft:diamond":0}}}}',
                 '{"recipes":{"ammo/short_fuse":{"materials":{"minecraft:diamond":1,"minecraft:diamond":1}}}}',
                 '{"field":{"nano_gl":{"bounce_ticks":1e500}}}', '{"unknown":1}', '{"guns":{}}x', '{}'.padEnd(131073)];
            let count=0;
            for(const text of invalid){
                try{loadFile(text)}catch{count++}
                if(delta().raw!==original)throw Error('Changed state after invalid import '+count);
            }
            return {count,len:invalid.length};
        });
        check.equal(r.count,r.len);report.invalidImports=r.count;
    });
    await run('server defaults, contact flag, TOML export, import, undo',async()=>{
        await p.click('#combat-open');
        const selector='#c-monstersOnly';
        report.settings=await p.locator('#c-sections input').count();
        check.equal(await p.isChecked(selector),false);
        const original=await download('#c-save');
        fs.writeFileSync(path.join(dest,'defaults.toml'),original);
        check.match(original,/\[satchel\][\s\S]*monstersOnly\s*=\s*false/);
        await p.check(selector);check.ok(await p.isChecked(selector));
        await p.click('#c-undo');check.equal(await p.isChecked(selector),false);
        await p.check(selector);const change=await download('#c-save');
        check.match(change,/monstersOnly\s*=\s*true/);
        await use('#c-file','rf2-combat.toml',original);
        await p.waitForFunction(()=>!document.getElementById('c-monstersOnly').checked);
        await use('#c-file','rf2-combat.toml','[satchel]\nmonstersOnly = true\nmonstersOnly = false\n');
        await p.waitForFunction(()=>document.getElementById('c-msg').textContent.includes('未导入'));
        check.equal(await p.isChecked(selector),false);
        await use('#c-file','rf2-combat.toml',change);
        await p.waitForFunction(()=>document.getElementById('c-monstersOnly').checked);
        await p.locator(selector).scrollIntoViewIfNeeded();await capture('editor-toml');
        await p.click('#c-close');
    });
    await run('mobile editor',async()=>{
        await fit(390);
        await p.selectOption('#mobilePick','nano_gl');
        await capture('editor-mobile');
    });
}
async function guide(){
    await run('catalog and conversion batches',async()=>{
        const ids=await p.locator('#pick option').evaluateAll(items=>items.map(o=>o.value));
        check.equal(ids.length,34);
        await p.selectOption('#pick','refit_core');await p.fill('#count','1');
        check.deepEqual(await p.locator('#bill strong').allTextContents(),['4','2','2','1']);
        check.match(await p.innerText('#notes'),/右键 RF2 军械台/);
        check.deepEqual(await p.locator('optgroup[label="军械台 · 改装"] option').evaluateAll(l=>l.map(o=>o.value).sort()),
                    ['satchel_contact','short_fuse','trajectory_module']);
        for(const id of ids){
            await p.selectOption('#pick',id);
            check.ok(await p.locator('#bill .material').count()>0,id);
            check.ok(!/undefined|NaN/.test(await p.innerText('#bench')),id);
        }
        await p.selectOption('#pick','satchel_contact');await p.fill('#count','17');
        check.match(await p.innerText('#times'),/2 次/);
        check.deepEqual(await p.locator('#bill strong').allTextContents(),['17','17','17']);
        await capture('guide-batch');
        await p.selectOption('#pick','trajectory_module');await p.fill('#count','2');
        check.deepEqual(await p.locator('#bill strong').allTextContents(),['4','2','4']);
        check.match(await p.innerText('#notes'),/同时使用/);
        await p.selectOption('#pick','short_fuse');await p.fill('#count','0');
        check.ok(await p.isVisible('#err'));await p.fill('#count','1');
        check.deepEqual(await p.locator('#bill strong').allTextContents(),['1','1','1']);
    });
    await run('ten measured angles, two trace comparisons',async()=>{
        await p.click('#fly');
        const angles=await p.locator('#angle option').evaluateAll(list=>list.map(o=>o.value));
        check.equal(angles.length,10);
        for(const mode of ['archive','fuse']){
            await p.selectOption('#comparison',mode);
            for(const v of angles){
                await p.selectOption('#angle',v);
                check.equal(await p.locator('#plot path').count(),2);
                check.doesNotMatch(await p.innerHTML('#plot'),/NaN|Infinity|undefined/);
                check.match(await p.innerText('#detail'),new RegExp(v+'°'));
            }
        }
        await p.selectOption('#angle','45');await capture('guide-plot');
        await fit(390);await capture('guide-mobile');
    });
}
async function design(){
    const readyImage=async id=>p.locator(id).evaluate(async img=>{await img.decode();return [img.naturalWidth,img.naturalHeight]});
    const goto=async sel=>p.locator(sel).evaluate(e=>e.scrollIntoView({block:'start'}));
    await run('top screen stock and fitted, no missing assets',async()=>{
        check.deepEqual(await readyImage('#studioModel'),[512,256]);
        await p.evaluate(()=>Array.from(document.images).forEach(i=>{i.loading="eager"}));
        await p.waitForFunction(()=>Array.from(document.images).every(i=>i.complete && i.naturalWidth>0),null,{timeout:8000});
        const short=await p.getAttribute('#studioModel','src');
        await capture('design');
        await p.click('[data-view="0"]');
        check.ok(short!==await p.getAttribute('#studioModel','src'));
        await p.click('[data-view="1"]');
        check.ok(short===await p.getAttribute('#studioModel','src'));
    });
    await run('all 14 silhouettes, keyboard navigation, wrap',async()=>{
        const rack=p.locator('#rack button');
        check.equal(await rack.count(),14);
        for(const b of await rack.all()){
            await b.click();
            check.ok((await p.textContent('#readout')).startsWith(await b.textContent()));
            check.equal(await p.locator('#rack button[aria-pressed="true"]').count(),1);
        }
        await p.keyboard.press('ArrowRight');
        check.equal(await p.textContent('#index'),'01 / 14');
        await p.keyboard.press('End');check.equal(await p.textContent('#index'),'14 / 14');
        await p.click('#next');await p.click('#prev');
        check.equal(await p.textContent('#index'),'14 / 14');
        await p.click('#mono');
        check.ok((await p.locator('.profile img').first().evaluate(i=>getComputedStyle(i).filter)).includes('brightness'));
        await goto('#guns');await capture('design-silhouettes');
        await p.click('#mono');await p.click('#next');
        await goto('#guns');await capture('design-rack');
    });
    await run('measured corner points and hits for both target layouts',async()=>{
        await goto('#corner');
        await capture('design-corner');
        for(const k of [0,1]){
            await p.click('[data-layout="'+k+'"]');
            check.equal(await p.locator('#points rect').count(),10);
            check.equal(await p.locator('#points circle').count(),4);
            const captions=await p.locator('#points rect title').allTextContents();
            check.equal(captions.length,10);
            check.equal(captions.filter(txt=>txt.startsWith('命中即爆')).length,k?3:0);
            check.equal(await p.textContent('#b0'),k?'5 / 5':'0 / 5');
            check.equal(await p.textContent('#b1'),k?'0 / 5':'5 / 5');
            check.equal(await p.textContent('#a1'),'5 / 5');
        }
    });
    await run('seven full resolution captures, 8 review items and clear',async()=>{
        const captures=new Set();
        for(const b of await p.locator('[data-shot]').all()){
            await b.click();
            captures.add(await p.getAttribute('#shot','src'));
            check.deepEqual(await readyImage('#shot'),[1600,900]);
            check.equal(await p.textContent('#caption'),await p.getAttribute('#shot','alt'));
        }
        check.equal(captures.size,7);
        for(const b of await p.locator('.checkgrid input').all())await b.check();
        check.equal(await p.textContent('#score'),'8 / 8');
        await p.click('#reset');
        check.equal(await p.textContent('#score'),'0 / 8');
    });
    await run('no horizontal overflow 320 – 1440 px, printer layout',async()=>{
        for(const w of [1280,1050,960,801,768,500,390,360,320]){
            await fit(w);
            check.deepEqual(await p.evaluate(()=>Array.from(document.querySelectorAll('button')).filter(b=>b.scrollWidth>b.clientWidth+1).map(b=>b.textContent)),[]);
            if(w===390){await goto('#start');await capture('design-mobile');await goto('#guns');await capture('design-mobile-guns')}
        }
        await p.emulateMedia({media:'print'});
        check.equal(await p.locator('.gun .details:visible').count(),14);
        await p.emulateMedia({media:'screen'});
    });
}
async function checkStationReview(){
    const scene=async i=>p.locator('[data-scene="'+i+'"]').click();
    const key=async (k,selector='#after')=>{
        check.equal(await p.locator(selector).getAttribute('data-key'),k);
        check.ok(await p.locator(selector).evaluate(async img=>{await img.decode();return img.naturalWidth===1600&&img.naturalHeight===900}));
    };
    const press=async i=>p.locator('[data-pos="'+i+'"]').click();
    const value=async()=>+(await p.locator('#cut').inputValue());
    await run('local bank shot comparison plays and seeks to the wall shot',async()=>{
        await p.waitForFunction(()=>document.querySelector('#clip').readyState>=2);
        const info=await p.locator('#clip').evaluate(async v=>{
            v.muted=true;
            const sought=new Promise(resolve=>v.addEventListener('seeked',resolve,{once:true}));
            v.currentTime=10;await sought;
            await v.play();v.pause();
            return [v.videoWidth,v.videoHeight,Math.round(v.duration*10),v.currentTime>=10];
        });
        check.deepEqual(info,[1920,1080,124,true]);
    });
    await run('fresh build and default station',async()=>{
        check.equal(await p.locator('#ver').textContent(),build);
        check.ok((await p.locator('#digest').textContent()).includes(report.sha256));
        check.equal(await value(),0);
        check.equal(await p.locator('.recipe i').count(),9);
        await key('station-before','#before');await key('station-after');
        await p.locator('#core').evaluate(img=>img.decode());await capture('review');
    });
    await run('slider pointer, keyboard and end stops',async()=>{
        await press(50);check.equal(await value(),50);
        await p.locator('#cut').press('ArrowLeft');check.equal(await value(),49);
        const b=await p.locator('#cut').boundingBox();
        await p.mouse.move(b.x+b.width*.49,b.y+b.height/2);await p.mouse.down();
        await p.mouse.move(b.x+b.width*.7,b.y+b.height/2,{steps:6});await p.mouse.up();
        check.ok(Math.abs((await value())-70)<3);
        await press(100);check.ok(await p.locator('.rail').isHidden());
        await p.locator('#zoom').click();await key('station-before','#full');await p.keyboard.press('Escape');
        check.ok(await p.locator('#photo').isHidden());
    });
    await run('shader pair and neighbor',async()=>{
        await press(50);await p.locator('[data-lit="1"]').click();check.equal(await value(),50);
        await key('lit-after');await key('lit-before','#before');
        await scene(1);await key('lit-tool');check.ok(await p.locator('#cut').isHidden());
        await scene(2);await key('lit-pair');
        await p.locator('[data-lit="0"]').click();await key('station-pair');
    });
    await run('unlock, modules, JEI and restored state',async()=>{
        await scene(3);check.ok(await p.locator('#light').isHidden());
        await key('station-open');await key('station-closed','#before');
        await scene(4);await key('module-craft');await key('craft','#before');
        await scene(5);await key('stacked');
        await scene(6);await key('jei-refit');
        await scene(7);await key('station-reload');await key('station-after','#before');
    });
    await run('recipe and raw PNG dialog',async()=>{
        await p.locator('#recipe').click();await key('core-recipe','#full');
        await p.locator('#ratio').click();check.equal(await p.locator('#full').evaluate(i=>i.clientWidth),1600);
        await p.locator('#close').click();check.ok(await p.locator('#photo').isHidden());
    });
    await run('offline image index and complete logs',async()=>{
        await p.locator('summary').click();await p.locator('#wall img').first().waitFor();
        const info=await p.evaluate(async()=>{
            const d=JSON.parse(document.querySelector('#record').textContent);
            const images=[...document.querySelectorAll('#wall img')];
            for(const img of images) {img.loading='eager';await img.decode()}
            return [images.length,Object.keys(d.images).length,Object.keys(d.runs).length,
                    document.querySelectorAll('#log div').length,images.every(i=>i.naturalWidth===d.images[i.dataset.key][0])];
        });
        const scenarios=Object.keys(JSON.parse(fs.readFileSync(path.join(root,'validation-'+build,'refits.json'),'utf8')).runs).length;
        check.ok(scenarios>=49);
        check.deepEqual(info,[27,27,scenarios,scenarios,true]);
        await p.locator('[data-original="station-neighbor"]').click();await key('station-neighbor','#full');await p.keyboard.press('Escape');
    });
    await run('narrow display and compact controls',async()=>{
        for(const w of [1024,768,390,320])await fit(w);
        await scene(0);await press(50);await fit(360);
        await p.evaluate(()=>window.scrollTo(0,0));await capture('review-mobile');
        await p.locator('#zoom').click();await key('station-after','#full');
        await p.locator('#close').click();await fit(1440);
    });
}

async function checkUiReview(){
    const proof=JSON.parse(fs.readFileSync(path.join(root,'validation-'+build,'screens.json'),'utf8'));
    check.equal(report.sha256,proof.sha256);
    const select=async k=>p.click('[data-mode="'+k+'"]');
    const pick=async k=>p.click('[data-id="'+k+'"]');
    const inspect=async (name,side='current')=>{
        const r=await p.locator('#'+side).evaluate(async im=>{
            await im.decode();
            return [im.naturalWidth,im.naturalHeight,im.src.split(',')[1]];
        });
        const data=(side==='current'?proof.images:proof.before)[name];
        check.deepEqual(r.slice(0,2),[data.width,data.height]);
        check.equal(require('node:crypto').createHash('sha256').update(Buffer.from(r[2],'base64')).digest('hex'),data.sha256);
    };
    await run('five same-name slots, physical drums and moving shot metrics',async()=>{
        await inspect('rotor-mid');await capture('review');
        check.equal(await p.getAttribute('#zoom','aria-pressed'),'true');
        await p.click('#zoom');check.equal(await p.getAttribute('#zoom','aria-pressed'),'false');
        const all=await p.locator('#menu button').evaluateAll(a=>a.map(b=>b.dataset.id));
        check.equal(all.length,15);
        for(const key of all){await pick(key);await inspect(key);}
        await pick('hand-lift');await capture('review-hand');
        await pick('observer-lift');await capture('review-observer');
        await select('current');await pick('rack-bag');await capture('review-rack');
        await select('flight');
        const motion=await p.locator('#menu button').evaluateAll(a=>a.map(b=>b.dataset.id));
        check.equal(motion.length,8);
        for(const key of motion){
            await pick(key);await inspect(key);
            check.match(await p.innerText('#readings'),/开火前偏差/);
            check.match(await p.innerText('#readings'),/同视点偏差/);
        }
        await pick('move-left');await capture('review-flight');
        await select('arc');
    });
    await run('live module scope, magnifier and independent installation',async()=>{
        await inspect('wall-both');await capture('review-arc');
        check.match(await p.innerText('#readings'),/预计距离/);
        check.match(await p.innerText('#readings'),/首跳偏差/);
        await p.click('#zoom');check.equal(await p.getAttribute('#zoom','aria-pressed'),'true');
        await capture('review-loupe');await p.click('#zoom');
        for(const [tag,n] of [['arc',14],['bench',11]]){
            await select(tag);
            const rows=await p.locator('#menu button').evaluateAll(a=>a.map(b=>b.dataset.id));
            check.equal(rows.length,n);
            for(const key of rows){await pick(key);await inspect(key);}
        }
        await select('arc');await pick('cover');
        check.equal(await p.isVisible('#readings'),false);
        await pick('fast-wall-both');check.match(await p.innerText('#readings'),/0\.1 秒/);
    });
    await run('Bliss overlay compares equivalent native and shaded views',async()=>{
        await select('arc');
        for(const tag of ['wall-both','long-both']){
            await pick('bliss-'+tag);
            await inspect('bliss-'+tag);
            const original=await p.locator('#old').evaluate(async im=>{await im.decode();return im.src.split(',')[1]});
            check.equal(require('node:crypto').createHash('sha256').update(Buffer.from(original,'base64')).digest('hex'),proof.images[tag].sha256);
            check.equal(await p.innerText('#then'),'默认光照');
            check.equal(await p.innerText('#now'),'Bliss + YSM');
            check.equal(await p.isVisible('#zoom'),false);
            if(tag==='wall-both')await capture('review-bliss');
            await p.focus('#slider');await p.keyboard.press('End');
            check.equal(await p.isVisible('#now'),false);
        }
        await pick('wall-both');check.equal(await p.isVisible('#old'),false);
        check.equal(await p.isVisible('#zoom'),true);
    });
    await run('workbench and loadout frames match the tested JAR',async()=>{
        await select('current');await inspect('rack-main');
        const all=await p.locator('#menu button').evaluateAll(a=>a.map(b=>b.dataset.id));
        check.equal(all.length,14);
        for(const key of all){await pick(key);await inspect(key);}
        check.ok((await p.innerText('#foot')).includes(report.sha256));
    });
    await run('twelve earlier/current pairs and keyboard split',async()=>{
        await select('diff');
        check.equal(Object.keys(proof.before).length,12);
        for(const key of Object.keys(proof.before)){
            await pick(key);await inspect(key);await inspect(key,'old');
            await p.focus('#slider');await p.keyboard.press('Home');
            check.equal(await p.inputValue('#slider'),'0');
            check.equal(await p.isVisible('#then'),false);
            await p.keyboard.press('End');check.equal(await p.inputValue('#slider'),'100');
            check.equal(await p.isVisible('#now'),false);
            await p.locator('#slider').evaluate(e=>{e.value='50';e.dispatchEvent(new Event('input'))});
            if(key==='rotor-mid'){
                const [sx,left,top,split]=await p.evaluate(()=>{
                    const a=document.getElementById('current'),b=document.getElementById('old');
                    const first=a.getBoundingClientRect(),second=b.getBoundingClientRect();
                    const rect=document.getElementById('stage').getBoundingClientRect();
                    const fraction=parseFloat(getComputedStyle(b).getPropertyValue('--hubcut'))/100;
                    return [first.width/rect.width,first.left-second.left,first.top-second.top,
                        second.left+fraction*second.width-rect.left-rect.width/2];
                });
                check.ok(Math.abs(sx-3.4)<.005 && Math.max(Math.abs(left),Math.abs(top),Math.abs(split))<1);
                await capture('review-split');
            }
        }
    });
    await run('six screens in each locale and compact layout',async()=>{
        await select('lang');
        const all=await p.locator('#locale option').evaluateAll(a=>a.map(o=>o.value));
        check.equal(all.length,10);
        for(const iso of all){
            await p.selectOption('#locale',iso);
            for(const key of ['guide','unfit','install','convert','handover','list']){
                await pick(key);
                await inspect(key+'-'+iso);
            }
        }
    });
    await run('extra screenshots and current version references',async()=>{
        await select('current');
        const others=await p.locator('#more option').evaluateAll(a=>a.slice(1).map(e=>e.value));
        for(const name of others){await p.selectOption('#more',name);await inspect(name);}
        const primary=[];
        for(const mode of ['motion','flight','arc','bench','current']){
            await select(mode);
            primary.push(...await p.locator('#menu button').evaluateAll(a=>a.map(b=>b.dataset.id)));
        }
        const languages=await p.locator('#locale option').evaluateAll(a=>a.map(e=>e.value));
        const localized=languages.flatMap(iso=>['guide','unfit','install','convert','handover','list'].map(s=>s+'-'+iso));
        check.deepEqual([...primary,...others,...localized].sort(),Object.keys(proof.images).sort());
        await p.selectOption('#more','');await inspect('rack-main');
    });
    await run('save unedited PNG of the selected scene',async()=>{
        await select('current');await pick('infinite');
        const [dl]=await Promise.all([p.waitForEvent('download'),p.click('#save')]);
        const target=path.join(dest,'creative-saved.png');
        await dl.saveAs(target);check.equal(bytes(target),proof.images.infinite.sha256);
    });
    await run('mobile and desktop layouts from 320 to 1440 pixels',async()=>{
        for(const w of [320,390,600,820,980,1024,1280,1440]){
            for(const key of ['diff','lang','current','bench','arc','flight','motion']){
                await select(key);await fit(w);
                const bad=await p.evaluate(()=>[...document.querySelectorAll('button,select,a')].some(e=>e.getBoundingClientRect().right>window.innerWidth+1));
                check.equal(bad,false);
                const menu=await p.locator('#menu').evaluate(m=>[m.clientHeight,m.scrollHeight]);
                check.ok(menu[1]<=menu[0]+1,'clipped scene list '+key+' @ '+w);
                if(w===390 && key==='motion'){await p.evaluate(()=>window.scrollTo(0,0));await capture('review-mobile');}
            }
        }
    });
}
async function review(){
    const proof=JSON.parse(fs.readFileSync(path.join(root,'validation-'+build,'screens.json'),'utf8'));
    check.equal(proof.html,report.html);
    check.equal(proof.sha256,report.sha256);
    const seen=new Set();
    const dimensions=async()=>{
        const [left,right,width,height,x,y]=await p.evaluate(async()=>{
            const images=[document.querySelector('#leftImg'),document.querySelector('#rightImg')];
            await Promise.all(images.map(im=>im.decode()));
            return [...['getLeft','getRight'].map(id=>document.getElementById(id).download.slice(('RF2-'+data.version+'-').length,-4)),
                ...images.flatMap(im=>[im.naturalWidth,im.naturalHeight])];
        });
        check.equal(width*y,height*x,'comparable aspect ratios');
        check.ok(width>=960 && proof.images[left].width===width && proof.images[right].height===y);
        seen.add(left);seen.add(right);
    };
    await run('all pairs match unscaled game sizes, with slider and keyboard',async()=>{
        check.equal(await p.locator('#tabs button').count(),14);
        for(const tab of await p.locator('#tabs button').all()){
            await tab.click();await dimensions();
            check.equal(await p.inputValue('#cut'),'0');
            await p.click('#splitBtn');
            check.ok(await p.isVisible('#seam'));
            await p.locator('#cut').press('ArrowRight');
            check.equal(await p.inputValue('#cut'),'51');
            await p.click('#leftBtn');
            check.equal(await p.inputValue('#cut'),'100');
            await p.click('#rightBtn');
            check.equal(await p.inputValue('#cut'),'0');
        }
        await p.locator('#tabs button').first().click();
        await p.evaluate(()=>window.scrollTo(0,0));await capture('review');
        await p.click('#splitBtn');await capture('review-slide');
    });
    await run('native size and grayscale compare keep the true originals',async()=>{
        for(const w of [1280,320]){
            await fit(w);await p.click('#openPair');await p.waitForSelector('#inspect[open]');
            const look=()=>p.evaluate(async()=>{
                const v=document.querySelector('#fullView'),z=document.querySelector('#zoomImg');await z.decode();
                return [z.width,z.naturalWidth,z.height,z.naturalHeight,
                    z.src===document.querySelector('#leftImg').src,z.src===document.querySelector('#rightImg').src,
                    v.scrollLeft>0,getComputedStyle(z).filter];
            });
            check.deepEqual(await look(),[1600,1600,900,900,false,true,true,'none']);
            await p.click('#mono');await p.keyboard.press('ArrowLeft');
            check.deepEqual(await look(),[1600,1600,900,900,true,false,true,'grayscale(1)']);
            await p.click('#zoomB');await p.keyboard.press('Escape');await p.waitForSelector('#inspect',{state:'hidden'});
            await p.click('#openLocal');await p.waitForSelector('#inspect[open]');
            check.equal(await p.isVisible('#zoomA'),false);
            const loc=await look();check.deepEqual(loc.slice(0,4),[960,960,720,720]);check.equal(loc[7],'none');
            await p.click('#exitZoom');
        }
        await fit(1280);
    });
    await run('extra views and full-size PNG download',async()=>{
        for(const key of await p.locator('#extra option').evaluateAll(items=>items.map(i=>i.value).filter(Boolean))){
            await p.selectOption('#extra',key);await dimensions();
        }
        await p.selectOption('#extra','');
        const [item]=await Promise.all([p.waitForEvent('download'),p.click('#getRight')]);
        const file=path.join(dest,'checked-install.png');
        await item.saveAs(file);check.equal(bytes(file),proof.images.install.sha256);
    });
    await run('40 locale captures load and all attached images can be reached',async()=>{
        for(const opt of await p.locator('#lang option').all()){
            await p.selectOption('#lang',await opt.getAttribute('value'));
            for(const mode of await p.locator('#localTabs button').all()){
                await mode.click();
                const key=await p.evaluate(async()=>{
                    const frame=document.getElementById('localImg');
                    await frame.decode();
                    if(frame.naturalWidth!==960 || frame.naturalHeight!==720)throw Error(frame.alt);
                    return document.getElementById('saveLocal').download.slice(('RF2-'+data.version+'-').length,-4);
                });
                seen.add(key);
            }
        }
        check.deepEqual([...seen].sort(),Object.keys(proof.images).sort());
    });
    await run('34 timing samples, distribution table and verified compressed CSV',async()=>{
        const readout=await p.evaluate(()=>[data.performance.length,data.performance.reduce((s,r)=>s+r.ticks,0)]);
        check.deepEqual(readout,[34,40800]);
        for(const task of ['still','cross','settled']){
            await p.selectOption('#motion',task);
            const single=task==='settled';
            check.equal(await p.isDisabled('#sample'),single);
            check.equal(await p.locator('#measure tr').count(),single?4:5);
            for(const n of (single?['1']:['0','1','2','3'])){
                if(!single)await p.selectOption('#sample',n);
                check.doesNotMatch(await p.innerText('#measure'),/NaN|undefined|Infinity/);
            }
        }
        const [item]=await Promise.all([p.waitForEvent('download'),p.click('#csv')]);
        const file=path.join(dest,'checked.csv.gz');await item.saveAs(file);
        check.equal(bytes(file),bytes(path.join(root,'validation-'+build,'timings.csv.gz')));
        await p.selectOption('#motion','still');await p.locator('#perf').scrollIntoViewIfNeeded();await capture('review-ticks');
    });
    await run('workbench, language and metric views from 320 to 1440 pixels',async()=>{
        for(const w of [320,390,600,820,1050,1280,1440]){
            await fit(w);
            const issues=await p.evaluate(()=>[...document.querySelectorAll('button, select')].filter(b=>b.getBoundingClientRect().right>window.innerWidth+1).map(b=>b.id||b.textContent));
            check.deepEqual(issues,[]);
            if(w===390){await p.evaluate(()=>window.scrollTo(0,0));await capture('review-mobile')}
        }
    });
}
async function main(){
    fs.mkdirSync(dest,{recursive:true});
    const browser=await chromium.launch({headless:true,executablePath:process.env.RF2_BROWSER,args:['--disable-background-networking','--disable-extensions','--disable-gpu']});
    try{
        const c=await browser.newContext({acceptDownloads:true,offline:true,locale:'zh-CN',viewport:{width:1440,height:960}});
        p=await c.newPage();p.setDefaultTimeout(4500);
        const errors=[];
        p.on('pageerror',err=>errors.push(err.message));
        p.on('request',r=>{if(/^https?:/.test(r.url()))errors.push('external request')});
        await p.goto(pathToFileURL(file).href,{timeout:12000});
        await fit(1440);
        if(target==='editor')await editor();
        else if(target==='guide')await guide();
        else if(target==="review" && build==='1.2.0')await checkStationReview();
        else if(target==="review" && build==='1.2.0-alpha.6')await checkUiReview();
        else if(target==="review")await review();
        else await design();
        check.deepEqual(errors,[]);
        fs.writeFileSync(path.join(dest,target+'.json'),JSON.stringify(report,null,2)+'\n');
    }finally{await browser.close()}
}
main().catch(err=>{console.error(err);process.exitCode=1});
