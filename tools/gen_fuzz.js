const e=require('./v9_engine.js'); const fs=require('fs');
let seed=12345; const rnd=()=>{seed=(seed*1664525+1013904223)>>>0;return seed/4294967296;};
const pick=a=>a[Math.floor(rnd()*a.length)];
const db=e.INGREDIENT_DB;
const aliasPool=[]; db.forEach(x=>x.match.forEach(a=>aliasPool.push(a)));
const noise=['sxn','ve','içerir','%12','(%8)','aroma','E 211','E-102','şekersiz','içermez','without','may contain','eser miktarda','100 g','porsiyon','1 porsiyon','kcal','abc','xyz1','un','su','tuz'];
const caps=s=>rnd()<.3?s.toUpperCase().replace(/I/g,'İ'):s;
const metas=[null,{verifiedIngredients:true},{productName:'Kola',categoryText:'icecek'},{productName:'Çikolata'},{productName:'Sucuk'},{productName:'Bisküvi',verifiedIngredients:true},{productName:'Yoğurt'},{productName:'Granola'},{productName:'Ekmek'}];
function nutri(){
  const mode=pick(['none','none','100','both1','both2','serving','amb']);
  if(mode==='none') return '';
  const v=()=>(rnd()*60).toFixed(rnd()<.5?1:0).replace('.',rnd()<.3?',':'.');
  const rows=['Enerji '+Math.round(rnd()*600)+' kcal','Yağ '+v()+' g','Doymuş yağ '+v()+' g','Şekerler '+v()+' g','Protein '+v()+' g','Lif '+v()+' g','Tuz '+(rnd()*4).toFixed(1)+' g'];
  let head='\nBesin Değerleri\n';
  if(mode==='100') return head+'100 g\n'+rows.join('\n');
  if(mode==='serving') return head+'1 porsiyon\n'+rows.join('\n');
  if(mode==='amb') return head+'100 g\n1 porsiyon\n'+rows.map(r=>r+' '+r.split(' ').slice(-2).join(' ')).join('\n');
  const second=r=>{const m=r.match(/([\d.,]+) (kcal|g)/);return r+' \t'+(parseFloat(m[1].replace(',','.'))/3).toFixed(1)+' '+m[2];};
  if(mode==='both1') return head+'100 g\t1 porsiyon\n'+rows.map(second).join('\n');
  return head+'1 porsiyon\t100 g\n'+rows.map(r=>{const m=r.match(/([\d.,]+) (kcal|g)/);return r+' \t'+(parseFloat(m[1].replace(',','.'))/3).toFixed(1)+' '+m[2]+'\t'+m[1]+' '+m[2];}).join('\n');
}
const cases=[];
for(let i=0;i<600;i++){
  const n=1+Math.floor(rnd()*14); const parts=[];
  for(let k=0;k<n;k++){ let p=rnd()<.8?pick(aliasPool):pick(noise); if(rnd()<.15) p+=' '+pick(noise); if(rnd()<.1) p=p.replace(/[aeiou]/,'');  parts.push(caps(p)); }
  const sep=pick([', ',', ',' , ','; ','\n',', ']);
  let text=(rnd()<.75?pick(['İçindekiler: ','İÇİNDEKİLER: ','Ingredients: ','Içindekiler:\n','']):'')+parts.join(sep)+nutri();
  cases.push({name:'fuzz'+i,text,meta:pick(metas)});
}
const out=cases.map(({name,text,meta})=>{
  const r=e.analyzeText(text,meta||undefined); const nu=r.nutrition||{}; const nz=v=>v===undefined?null:v;
  return {name,text,meta:meta||null,expect:{score:r.score,verdict:r.verdict,confidence:r.confidence,matchedIds:r.matched.map(m=>m.id),matchMethods:r.matched.map(m=>m._matchMethod),tokenCount:r.ingredientTokenCount,naturalCount:r.ingredientNaturalCount,additiveCount:r.additiveCount,percentCount:r.explicitPercentages.length,nova:r.novaEstimate?{group:r.novaEstimate.group,confidence:r.novaEstimate.confidence}:null,nutriGrade:r.nutriEstimate?nz(r.nutriEstimate.grade):null,nutriScore:r.nutriEstimate?nz(r.nutriEstimate.score):null,nutriConfidence:r.nutriEstimate?nz(r.nutriEstimate.confidence):null,nutritionFound:nu.found||[],columnMode:nu.columnMode||null,nutrition:{energyKcal:nz(nu.energyKcal),energyKj:nz(nu.energyKj),sugars:nz(nu.sugars),fat:nz(nu.fat),saturatedFat:nz(nu.saturatedFat),salt:nz(nu.salt),proteins:nz(nu.proteins),fiber:nz(nu.fiber)},breakdown:{cleanLabel:r.scoreBreakdown.cleanLabel,nutrition:nz(r.scoreBreakdown.nutrition),processing:r.scoreBreakdown.processing,overall:r.scoreBreakdown.overall,category:r.scoreBreakdown.category,caps:r.scoreBreakdown.caps,issues:r.scoreBreakdown.issues,positives:r.scoreBreakdown.positives},sectionFoundHeader:r.ocrEvidence.foundHeader,sectionConfidence:r.ocrEvidence.confidence}};
});
fs.writeFileSync('golden_fuzz.json',JSON.stringify(out));
const vc={};out.forEach(o=>vc[o.expect.verdict]=(vc[o.expect.verdict]||0)+1); console.log('fuzz cases',out.length,vc);
