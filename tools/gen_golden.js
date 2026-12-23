const e=require('./v9_engine.js');
const fs=require('fs');
const cases=[
 ['sade ekmek','İçindekiler: Tam buğday unu, su, zeytinyağı, tuz, maya',{verifiedIngredients:true}],
 ['sade ekmek header only','İçindekiler: Tam buğday unu, su, zeytinyağı, tuz, maya',null],
 ['büyük harf başlık','İÇİNDEKİLER: BUĞDAY UNU, ŞEKER, PALM YAĞI, TUZ, KABARTMA TOZU',null],
 ['negasyon','İçindekiler: şeker içermez, badem içermez, gluten içermez',{verifiedIngredients:true}],
 ['benzoat ailesi','İçindekiler: Sodyum Benzoat, Benzoik Asit, E211',{verifiedIngredients:true}],
 ['hurma fındık kakao','Fındık (%36), Hurma Tozu, Shea Yağı, Süt tozu (Yağsız), Kakao Tozu (%68), Hindiba Kökü Lifi, Hindistan cevizi yağı',{verifiedIngredients:true}],
 ['doğal tatlandırıcılar','İçindekiler: Bal, Hurma Tozu, Stevia, Pektin',{verifiedIngredients:true}],
 ['english clean','Ingredients: whole wheat flour, water, olive oil, salt, yeast',{verifiedIngredients:true}],
 ['english negation','Ingredients: sugar free, no added sugar, without nuts',{verifiedIngredients:true}],
 ['ocr diacritic','İçindekiler: aycicek yagi, bugday unu, tuz, maya',{verifiedIngredients:true}],
 ['cross language dup','İçindekiler: E211, Sodyum Benzoat, Sodium Benzoate',{verifiedIngredients:true}],
 ['kola','İçindekiler: Su, Şeker, Karbondioksit, Fosforik Asit, Karamel, Aroma\nBesin Değerleri\n100 ml\nEnerji 42 kcal\nYağ 0 g\nDoymuş yağ 0 g\nŞekerler 10.6 g\nProtein 0 g\nTuz 0 g',{productName:'Kola',categoryText:'gazli icecek',verifiedIngredients:true}],
 ['granola','İçindekiler: Yulaf, kuru üzüm, fındık, hurma püresi, ayçiçek yağı',{verifiedIngredients:true}],
 ['bisküvi tablo 100g','İçindekiler: Buğday unu, şeker, palm yağı, glikoz şurubu, kabartıcılar (E500, E503), tuz, emülgatör (soya lesitini), aroma vericiler\nBesin Değerleri\n100 g\nEnerji 480 kcal\nYağ 19 g\nDoymuş yağ 9 g\nŞekerler 24 g\nProtein 6 g\nLif 2 g\nTuz 0.8 g',{productName:'Bisküvi',categoryText:'biskuvi',verifiedIngredients:true}],
 ['çift sütun 100g ilk','İçindekiler: Yulaf, bal, fındık\nBesin Değerleri\n100 g\t1 porsiyon\nEnerji 450 kcal\t90 kcal\nYağ 20 g\t4 g\nDoymuş yağ 8 g\t1.6 g\nŞekerler 15 g\t3 g\nProtein 8 g\t1.6 g\nLif 5 g\t1 g\nTuz 0.5 g\t0.1 g',null],
 ['çift sütun belirsiz','İçindekiler: Yulaf, bal, fındık\nBesin Değerleri\n100 g\n1 porsiyon\nEnerji 450 kcal 90 kcal\nYağ 20 g 4 g\nŞekerler 15 g 3 g\nProtein 8 g 1.6 g',null],
 ['sadece porsiyon','İçindekiler: Un, şeker\nBesin Değerleri\n1 porsiyon\nEnerji 200 kcal\nŞekerler 4 g\nYağ 5 g\nProtein 3 g\nLif 2 g\nTuz 0.2 g',null],
 ['tek 100g sütunu','İçindekiler: Yulaf, kuru üzüm\nBesin Değerleri\n100 g\nEnerji 450 kcal\nYağ 20 g\nDoymuş yağ 8 g\nŞekerler 15 g\nProtein 8 g\nLif 5 g\nTuz 0.5 g',{productName:'Granola',categoryText:'granola'}],
 ['boş','',null],
 ['gürültü','sxn tuz seker un',null],
 ['iki önemsiz','un, tuz',null],
 ['saçma','asdkfj 123 xzzz',null],
 ['aspartam','İçindekiler: Su, tatlandırıcılar (aspartam, asesülfam K), asitlik düzenleyici (sitrik asit), aroma',{productName:'Light içecek',verifiedIngredients:true}],
 ['sucuk nitrit','İçindekiler: Dana eti, tuz, baharat, sarımsak, koruyucu (E250), antioksidan (E300)\nBesin Değerleri\n100 g\nEnerji 380 kcal\nYağ 32 g\nDoymuş yağ 12 g\nŞekerler 1 g\nProtein 20 g\nTuz 3.2 g',{productName:'Sucuk',categoryText:'sarkuteri'}],
 ['E kod boşluklu','İçindekiler: Şekerli mamul, E 211, tuz, E-102, boya',null],
 ['çikolata','İçindekiler: Şeker, kakao yağı, kakao kitlesi, süt tozu, emülgatör (lesitin), vanilin\nBesin Değerleri\n100 g\nEnerji 540 kcal\nYağ 31 g\nDoymuş yağ 18 g\nŞekerler 52 g\nProtein 7 g\nLif 3 g\nTuz 0.2 g',{productName:'Sütlü Çikolata',categoryText:'cikolata'}],
 ['yoğurt','İçindekiler: Pastörize süt, yoğurt kültürü',{productName:'Yoğurt',verifiedIngredients:true}],
 ['uzun liste','İçindekiler: Şeker, glikoz şurubu, palm yağı, buğday unu, modifiye nişasta, maltodekstrin, emülgatör (E471), aroma vericiler, renklendirici (E102, E110), koruyucu (E202), asitlik düzenleyici (E330), kıvam arttırıcı (E412), tuz, süt tozu, peynir altı suyu tozu, kakao, yumurta tozu, lesitin, vanilin, E500, E503, E450',null],
 ['stop bölümü','İçindekiler: Un, su, tuz. Saklama koşulları: serin yerde saklayın. Besin Değerleri 100 g Enerji 250 kcal',null],
 ['fuzzy','İçindekiler: aycicek yagı, seker, kakao tozu, fistik ezmesi, palm yag, emulgatör',null],
 ['soya süt','İçindekiler: Su, soya (%8), şeker, kalsiyum karbonat, tuz, aroma',{productName:'Soya içeceği',categoryText:'icecek'}],
 ['meyve suyu','İçindekiler: Elma suyu, vitamin C (askorbik asit)\nBesin Değerleri\n100 ml\nEnerji 46 kcal\nYağ 0 g\nDoymuş yağ 0 g\nŞekerler 10 g\nProtein 0.1 g\nTuz 0 g',{productName:'Meyve suyu',categoryText:'icecek'}],
 ['kraker tuz','İçindekiler: Buğday unu, bitkisel yağ (ayçiçek), tuz (%2), maya, kabartıcı\nBesin Değerleri\n100 g\nEnerji 450 kcal\nYağ 14 g\nDoymuş yağ 1.6 g\nŞekerler 2 g\nProtein 10 g\nLif 3 g\nSodyum 800 mg',{productName:'Kraker',categoryText:'kraker'}],
 ['karma english','Ingredients: Sugar, palm oil, hazelnuts (13%), skimmed milk powder (8.7%), cocoa (7.4%), emulsifier: lecithins (soy), vanillin. Nutrition facts per 100g Energy 2252 kJ',null],
 ['sadece baharat','İçindekiler: Karabiber, kırmızı biber, kimyon, kekik',{verifiedIngredients:true}],
 ['mercimek','İçindekiler: Kırmızı mercimek',{verifiedIngredients:true}],
 ['jelatinli','İçindekiler: Şeker, glikoz şurubu, jelatin, aroma, renklendirici (karmin), asitlik düzenleyici (sitrik asit)',null],
 ['ocr bozuk','lçindekiler: Bugday unu, sekeı, palm yagi, tuz, emulsifier E 322, E-471',null],
 ['üç satır','İçindekiler:\nSu,\nSebze (domates %70,\nsoğan),\nTuz,\nSitrik asit',null],
 ['mayonez','İçindekiler: Ayçiçek yağı, su, yumurta sarısı (%6), sirke, tuz, şeker, hardal, koruyucu (potasyum sorbat), antioksidan (E385)\nBesin Değerleri\n100 g\nEnerji 690 kcal\nYağ 75 g\nDoymuş yağ 6 g\nŞekerler 1.5 g\nProtein 1 g\nLif 0 g\nTuz 1.6 g',{productName:'Mayonez',categoryText:'sos'}],
];
function nz(v){return v===undefined?null:v;}
const out=cases.map(([name,text,meta])=>{
  const r=e.analyzeText(text,meta||undefined);
  const nu=r.nutrition||{};
  return {name,text,meta:meta||null,expect:{
    score:r.score,verdict:r.verdict,confidence:r.confidence,
    matchedIds:r.matched.map(m=>m.id),
    matchMethods:r.matched.map(m=>m._matchMethod),
    tokenCount:r.ingredientTokenCount,naturalCount:r.ingredientNaturalCount,additiveCount:r.additiveCount,
    percentCount:r.explicitPercentages.length,
    nova:r.novaEstimate?{group:r.novaEstimate.group,confidence:r.novaEstimate.confidence}:null,
    nutriGrade:r.nutriEstimate?nz(r.nutriEstimate.grade):null,
    nutriScore:r.nutriEstimate?nz(r.nutriEstimate.score):null,
    nutriConfidence:r.nutriEstimate?nz(r.nutriEstimate.confidence):null,
    nutritionFound:nu.found||[],columnMode:nu.columnMode||null,
    nutrition:{energyKcal:nz(nu.energyKcal),energyKj:nz(nu.energyKj),sugars:nz(nu.sugars),fat:nz(nu.fat),saturatedFat:nz(nu.saturatedFat),salt:nz(nu.salt),proteins:nz(nu.proteins),fiber:nz(nu.fiber)},
    breakdown:{cleanLabel:r.scoreBreakdown.cleanLabel,nutrition:nz(r.scoreBreakdown.nutrition),processing:r.scoreBreakdown.processing,overall:r.scoreBreakdown.overall,category:r.scoreBreakdown.category,caps:r.scoreBreakdown.caps,issues:r.scoreBreakdown.issues,positives:r.scoreBreakdown.positives},
    sectionFoundHeader:r.ocrEvidence.foundHeader,sectionConfidence:r.ocrEvidence.confidence
  }};
});
fs.writeFileSync('golden.json',JSON.stringify(out,null,1));
fs.writeFileSync('ingredients.json',JSON.stringify(e.INGREDIENT_DB.map(x=>({id:x.id,display:x.display,cat:x.cat,tier:x.tier,weight:x.weight===undefined?null:x.weight,match:x.match,note:x.note===undefined?null:x.note,flags:x.flags||[],canonicalId:x.canonicalId,isFoodIngredient:x.isFoodIngredient,isFoodAdditive:x.isFoodAdditive})),null,0));
console.log('cases',out.length);
out.forEach(c=>console.log(c.name.padEnd(24),String(c.expect.score).padStart(3),c.expect.verdict.padEnd(8),c.expect.matchedIds.slice(0,6).join(','), c.expect.nova?('nova'+c.expect.nova.group):'' , c.expect.nutriGrade||''));
