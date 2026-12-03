"""Draws the ER diagram from schema.sql with Graphviz (no PlantUML needed).

Usage:  python er_dot.py schema.sql > er-diagram-generated.dot
        dot -Tpng er-diagram-generated.dot -o png/er-diagram-generated.png
Tables are grouped like schema.md; PK/FK/UK are marked and a "?" after a column name means nullable.
"""
import re, sys, html
sql=open(sys.argv[1]).read()
fks=re.findall(r"alter table if exists (\w+) add constraint \w+ foreign key \((\w+)\) references (\w+)",sql)
fkcols={(t,c) for t,c,_ in fks}
groups={'People':['app_users','customers','vehicles','mechanics'],'Scheduling':['appointments'],
 'Repair work':['repair_orders','repair_jobs','repair_job_mechanics','work_logs'],'Parts':['spare_parts','part_usages'],
 'Money':['quotes','invoices','payments','payment_rule_settings'],'No foreign keys':['audit_log','record_locks','notification_log']}
colors={'People':'#e8f1f8','Scheduling':'#fdf3e1','Repair work':'#eaf6ec','Parts':'#f3ecf8','Money':'#fdeceb','No foreign keys':'#f1f1f1'}
tables={}
for t,body in re.findall(r"create table (\w+) \((.*?)\);\n",sql):
    parts=[p.strip() for p in re.split(r",\s(?![^()]*\))",body)]
    pk=None; cols=[]
    for p in parts:
        m=re.match(r"primary key \((\w+)\)",p)
        if m: pk=m.group(1); continue
        if p.startswith('constraint'): continue
        m=re.match(r"(\w+) (enum \([^)]*\)|[\w]+(?:\(\d+(?:,\d+)?\))?)(.*)",p)
        cols.append(m.groups())
    order=['id','code']
    cols.sort(key=lambda c:(order.index(c[0]) if c[0] in order else 1 if (t,c[0]) in fkcols else 2))
    tables[t]=(pk,cols)
out=['digraph ER {','graph [rankdir=LR, fontname="Helvetica", fontsize=11, nodesep=0.35, ranksep=0.9, splines=true];',
     'node [shape=plain, fontname="Helvetica", fontsize=9];','edge [fontname="Helvetica", fontsize=8, color="#555555", arrowhead=crow, arrowtail=tee, dir=both];']
for g,ts in groups.items():
    out.append(f'subgraph "cluster_{g}" {{ label="{g}"; style="rounded"; color="#bbbbbb";')
    for t in ts:
        pk,cols=tables[t]
        rows=[f'<tr><td bgcolor="#1f5f8b" colspan="2"><font color="white"><b>{t}</b></font></td></tr>']
        for n,ty,rest in cols:
            tag='PK ' if n==pk else 'FK ' if (t,n) in fkcols else ('UK ' if 'unique' in rest else '')
            ty2='enum' if ty.startswith('enum') else ty
            nn='' if ('not null' in rest or n==pk) else '?'
            rows.append(f'<tr><td align="left" port="{n}">{('<b>'+tag+'</b>') if tag else ''}{n}{nn}</td><td align="left" port="{n}_t"><font color="#666666">{html.escape(ty2)}</font></td></tr>')
        out.append(f'{t} [label=<<table border="0" cellborder="1" cellspacing="0" cellpadding="3" bgcolor="{colors[g]}">{"".join(rows)}</table>>];')
    out.append('}')
for t,c,r in fks:
    out.append(f'{r}:id_t:e -> {t}:{c}:w [];')
out.append('}')
print('\n'.join(out))
