from pathlib import Path
import re,json,xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
def source_with_strings(path):
 strings={}
 for p in (ROOT/'android-client/app/src/main/res/values').glob('*.xml'):
  for e in ET.parse(p).getroot().findall('string'):strings[e.attrib['name']]=''.join(e.itertext()).replace("\\'", "'")
 def value(m):
  if m[1] not in strings:raise AssertionError('Missing resource '+m[1])
  return json.dumps(strings[m[1]],ensure_ascii=False)
 return re.sub(r'(?:androidx\.compose\.ui\.res\.)?stringResource\(R\.string\.(\w+)\)',value,Path(path).read_text())
