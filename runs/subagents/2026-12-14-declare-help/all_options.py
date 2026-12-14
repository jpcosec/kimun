import glob,re,subprocess
opts=set()
for f in glob.glob('src/kimun/face/cli/commands/*.cljc')+['src/kimun/ops/plugins.cljc','src/kimun/face/cli/main.cljc']:
    s=open(f).read()
    for m in re.finditer(r'\(def spec.*?\n  \{.*?\n(?:.*?\n)*?\s*\}?\)', s):
        pass
    # simpler: option keys in spec maps are :name followed by { :ref/:desc/:coerce
    for m in re.finditer(r':([a-z][a-z0-9-]*)\s+\{(?=[^}]*:(?:ref|desc|coerce|alias))', s):
        opts.add('--'+m.group(1))
h=subprocess.run(['bin/kimun','--help'],capture_output=True,text=True).stdout
missing=sorted(o for o in opts if o not in h)
print('opciones encontradas:',len(opts))
print('faltan en --help:',missing)
