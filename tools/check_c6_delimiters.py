"""Lexical delimiter check only. This is not a Kotlin parser or compiler."""
from pathlib import Path
import sys,json

def check(text):
 n=len(text)
 def string(i,quote):
  raw=text.startswith('"""',i);end='"""' if raw else quote;i+=len(end)
  while i<n:
   if text.startswith(end,i):return i+len(end)
   if not raw and text[i]=='\\':i+=2;continue
   if quote=='"' and text.startswith('${',i):i=code(i+2,'}');continue
   i+=1
  raise ValueError('Unterminated string')
 def code(i,until=None):
  stack=[]
  while i<n:
   if text.startswith('//',i):
    j=text.find('\n',i);i=n if j<0 else j+1;continue
   if text.startswith('/*',i):
    depth=1;i+=2
    while i<n and depth:
     if text.startswith('/*',i):depth+=1;i+=2
     elif text.startswith('*/',i):depth-=1;i+=2
     else:i+=1
    if depth:raise ValueError('Unterminated comment')
    continue
   c=text[i]
   if c in ('"',"'"):i=string(i,c);continue
   if c=='`':
    j=text.find('`',i+1)
    if j<0:raise ValueError('Unterminated identifier')
    i=j+1;continue
   if c in '([{':stack.append((c,i))
   elif c in ')]}':
    if not stack and until==c:return i+1
    if not stack or '([{'.index(stack[-1][0])!=')]}'.index(c):raise ValueError('Mismatched delimiter at '+str(i))
    stack.pop()
   i+=1
  if stack or until:raise ValueError('Unclosed delimiter '+str(stack[-1:] or until))
  return i
 code(0);return True

if __name__=='__main__':
 results={}
 for name in sys.argv[1:]:
  try:check(Path(name).read_text());results[name]='PASS'
  except Exception as e:results[name]=str(e)
 print(json.dumps(results,indent=2));sys.exit(0 if all(x=='PASS' for x in results.values()) else 1)
