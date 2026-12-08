#!/usr/bin/env python3
"""Dependency-free source/schema checks. This is not a Java compiler or MySQL execution."""
from pathlib import Path
import re
import sys
ROOT=Path(__file__).resolve().parents[1]
LEX=re.compile(r'""".*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*.*?\*/',re.S)

def stripped(source):
    return LEX.sub(lambda m:'\n'*m.group().count('\n')+' ',source)

def split_columns(body):
    chunks=[];depth=0;start=0
    for i,c in enumerate(body):
        if c=='(':depth+=1
        elif c==')':depth-=1
        elif c==',' and depth==0:chunks.append(body[start:i]);start=i+1
    chunks.append(body[start:]);return chunks

def check():
    errors=[];graph={};sources=list((ROOT/'src').rglob('*.java'))
    for p in sources:
        raw=p.read_text();text=stripped(raw);stack=[]
        for c in text:
            if c in '([{':stack.append(c)
            elif c in ')]}':
                if not stack or stack.pop()!={')':'(',']':'[','}':'{'}[c]:errors.append(f'Unbalanced delimiters: {p.name}');break
        if stack:errors.append(f'Unclosed delimiters: {p.name}')
        package=re.search(r'\bpackage\s+([\w.]+)\s*;',text)
        if package and not p.parent.as_posix().endswith(package.group(1).replace('.','/')):
            errors.append(f'Package/path mismatch: {p.name}')
        if p.is_relative_to(ROOT/'src/main/java') and package:
            feature=package.group(1).split('.')[2] if len(package.group(1).split('.'))>2 else None
            if feature:
                graph.setdefault(feature,set())
                for dependency in re.findall(r'com\.smartlogistics\.([a-z]\w*)',text):
                    if dependency!=feature:graph[feature].add(dependency)
            if '.planning.engine' in package.group(1):
                for imp in re.findall(r'import\s+(?:static\s+)?([\w.*]+)\s*;',text):
                    if not imp.startswith(('java.','com.smartlogistics.planning.engine.')):errors.append(f'Engine external dependency: {p.name}')
    visiting=set();visited=set()
    def visit(node):
        if node in visiting:errors.append('Feature dependency cycle: '+node);return
        if node in visited:return
        visiting.add(node)
        for child in graph.get(node,()):visit(child)
        visiting.remove(node);visited.add(node)
    for node in graph:visit(node)
    tables={};versions=set()
    for p in sorted((ROOT/'src/main/resources/db/migration').glob('V*__*.sql')):
        version=int(re.match(r'V(\d+)__',p.name).group(1))
        if version in versions:errors.append('Duplicate migration version')
        versions.add(version)
        for table,body in re.findall(r'CREATE\s+TABLE\s+(\w+)\s*\((.*?)\);',p.read_text(),re.I|re.S):
            if table in tables:errors.append('Duplicate table: '+table)
            tables[table]={}
            for chunk in split_columns(body):
                m=re.match(r'\s*(\w+)\s+(BIGINT|INT|VARCHAR|DATETIME|DATE|DECIMAL|BOOLEAN)\b',chunk,re.I)
                if m:tables[table][m.group(1)]=m.group(2).upper()
    for p in (ROOT/'src/main/java').rglob('*.java'):
        text=p.read_text()
        table=re.search(r'@Table\(name\s*=\s*"(\w+)"',text)
        if not table:continue
        name=table.group(1)
        if name not in tables:errors.append(f'Entity table missing: {p.name}');continue
        for annotations,typ,field in re.findall(r'((?:@\w+(?:\([^;]*?\))?\s*)*)private\s+([\w.<>]+)\s+(\w+)(?:\s*=[^;]*)?;',text):
            if '@Transient' in annotations or 'static ' in typ:continue
            override=re.search(r'@(?:JoinColumn|Column)\([^)]*\bname\s*=\s*"(\w+)"',annotations)
            column=override.group(1) if override else re.sub(r'(?<!^)(?=[A-Z])','_',field).lower()
            # The generic snake_case approximation cannot reliably resolve a terminal single capital (e.g. weightG).
            # Require an explicit mapping when the SQL schema separates that suffix.
            if not override and re.search(r'[a-z][A-Z]$',field) and column in tables[name]:
                errors.append(f'Explicit column mapping required: {p.name}:{field} -> {column}')
            if column not in tables[name]:errors.append(f'Entity column missing: {p.name}:{column}')
            expected={'Long':'BIGINT','long':'BIGINT','int':'INT','String':'VARCHAR','boolean':'BOOLEAN','BigDecimal':'DECIMAL','Instant':'DATETIME','LocalDate':'DATE'}.get(typ)
            if expected and column in tables[name] and tables[name][column]!=expected:errors.append(f'Entity column type mismatch: {p.name}:{column}')
    return errors,len(sources),len(tables),graph

if __name__=='__main__':
    errors,count,tables,graph=check()
    for e in errors:print('FAIL:',e)
    if not errors:print(f'PASS: {count} Java delimiter/package checks, feature DAG, engine imports, {tables} SQL tables and entity columns/types')
    print('LIMIT: Java type resolution, Spring wiring, SQL syntax/constraints and runtime behavior require local verify')
    sys.exit(bool(errors))
