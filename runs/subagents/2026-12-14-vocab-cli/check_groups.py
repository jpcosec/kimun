import re, sys
m=open('src/kimun/face/cli/main.cljc').read()
block=m[m.find('(def groups'):m.find('(defn ', m.find('(def groups'))]
groups=set(re.findall(r'^   "([a-z-]+)" ', block, re.M))
import subprocess
h=subprocess.run(['bin/kimun','--help'],capture_output=True,text=True).stdout
missing=[g for g in sorted(groups) if not re.search(r'(^|\s)'+g+r'(\s|\[|$)', h)]
print('groups:', sorted(groups))
print('missing in help:', missing)
sys.exit(1 if missing else 0)
