"""HTML (web sürümü) içindeki JS motorunu node'da çalıştırılabilir dosyaya çıkarır.
Kullanım:  python3 extract_engine.py temiz-etiket-v9.1.html   ->  v9_engine.js
Sonra:     node gen_golden.js && node gen_fuzz.js   ->  golden.json, golden_fuzz.json, ingredients.json
Çıktıları app/src/main/assets/ ve app/src/test/resources/ içine kopyala."""
import re, sys
h = open(sys.argv[1], encoding='utf-8').read()
s = re.search(r'<script>(.*?)</script>', h, re.S).group(1)
body = s[s.index('var INGREDIENT_DB'):s.index('var VERDICT_META')]
open('v9_engine.js', 'w', encoding='utf-8').write(
    body + "\nmodule.exports={INGREDIENT_DB,analyzeText,normalizeTr,extractIngredientSection,parseNutritionFromOCR,"
           "estimateNutriScore,estimateNova,getCategoryProfile,getNutritionQuality,applyNutritionCaps,isAdditiveEntry};\n")
print('v9_engine.js yazıldı')
