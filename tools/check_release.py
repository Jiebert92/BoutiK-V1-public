#!/usr/bin/env python3
"""Read evidence without converting a partial delivery into a final release."""
from pathlib import Path
import json,sys
root=Path(__file__).resolve().parents[1]
checks={
 'native_build_pass':False,
 'native_connected_tests_pass':False,
 'functional_scope_complete':False,
 'visual_acceptance_complete':False,
 'security_release_review_pass':False,
 'signed_installable_available':False,
}
for key,name in [('native_build_pass','build'),('native_connected_tests_pass','connected')]:
 p=root/'evidence/native'/f'{name}.json'
 if p.exists():
  try:
   data=json.loads(p.read_text())
   sys.path.insert(0,str(root/'tools'))
   from native_gate import source_hash
   checks[key]=data.get('status')=='PASS' and data.get('source_sha256')==source_hash()
  except (ValueError,OSError):pass
report={'final_release':all(checks.values()),'checks':checks,'note':'Les validations produit, visuelles et sécurité exigent des preuves dédiées ; elles ne sont jamais déduites des tests Python.'}
print(json.dumps(report,indent=2,ensure_ascii=False))
sys.exit(0 if report['final_release'] else 2)
