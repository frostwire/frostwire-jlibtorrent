#!/usr/bin/env python3
"""
Carry libtorrent's upstream documentation over into jlibtorrent's Javadoc.

Documentation text adapted from libtorrent, BSD-3-Clause, (c) Arvid Norberg.

The libtorrent checkout lives in ./libtorrent (git submodule). Its public headers
(include/libtorrent/*.hpp) carry "//" doc comments on every class, member, enum value and
flag, and src/session_stats.cpp carries the description of every session metric. This tool

  1. extracts those comments into an index keyed by C++ symbol ("scope::member"),
  2. maps jlibtorrent's hand written Java declarations to those symbols, and
  3. writes the upstream text, converted from reStructuredText to Javadoc HTML, into the Java
     source as a Javadoc block that carries a marker line "<!-- libtorrent:SYMBOL -->".

The marker is what makes it repeatable: when the libtorrent pin moves, `sync` re-extracts the
upstream text and rewrites every marked block (keeping the hand written @param/@return/@see tags
of that block), and `check` reports which marked blocks are out of date. A block without the
marker is hand written and is never touched.

Usage (run from the repository root):

  tools/lt_docs.py export  [--out FILE] [--libtorrent DIR]  symbol -> Markdown JSON, the shared source for rlibtorrent
  tools/lt_docs.py index   [--out FILE]   dump the upstream symbol index as JSON
  tools/lt_docs.py fill    [--dry-run]    document the declarations listed in doc-coverage-baseline.txt
                                          (and any other undocumented public declaration) that map
                                          unambiguously to an upstream symbol
  tools/lt_docs.py sync    [--dry-run]    refresh every marked block from the current libtorrent sources
  tools/lt_docs.py check                  exit 1 if a marked block differs from upstream
  tools/lt_docs.py unmapped               list undocumented declarations that have no upstream symbol
  tools/lt_docs.py fill-tags [--dry-run]  fill empty @return/@param tags from the description
  tools/lt_docs.py units   [--strict]     report numeric getters whose Javadoc names no unit or quantity

After `fill` run ./gradlew javadocCoverage -PdocCoverageUpdate to shrink the ratchet baseline.
Never edit generated SWIG output (src/main/java/.../swig): it is not part of the published API.
"""
import argparse
import html
import json
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LT = os.path.join(ROOT, 'libtorrent')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'com', 'frostwire', 'jlibtorrent')
BASELINE = os.path.join(ROOT, 'doc-coverage-baseline.txt')
MARK = '<!-- libtorrent:%s -->'
MARK_RE = re.compile(r'<!-- libtorrent:([^ ]+) -->')

# ---------------------------------------------------------------------------------------------
# 1. upstream index
# ---------------------------------------------------------------------------------------------

SKIP_WORDS = {'if', 'for', 'while', 'switch', 'return', 'sizeof', 'static_assert', 'defined', 'noexcept',
              'decltype', 'operator'}


def pinned_revision():
    """The libtorrent revision jlibtorrent is built from: LibTorrent.revision()."""
    src = open(os.path.join(JAVA, 'LibTorrent.java'), encoding='utf-8').read()
    m = re.search(r'public static String revision\(\) \{\s*return "([0-9a-f]{40})"', src)
    return m.group(1) if m else None


REV = None  # set from --rev / the pin; None reads the working tree of ./libtorrent


def lt_read(rel):
    """Text of a libtorrent file at the pinned revision (the checkout in ./libtorrent may have moved)."""
    if REV:
        return subprocess.run(['git', '-C', LT, 'show', '%s:%s' % (REV, rel)], capture_output=True, check=True).stdout.decode('utf-8', 'replace')
    return open(os.path.join(LT, rel), encoding='utf-8', errors='replace').read()


def read_headers():
    files = []
    for d in ('include/libtorrent', 'include/libtorrent/extensions', 'include/libtorrent/kademlia'):
        if REV:
            out = subprocess.run(['git', '-C', LT, 'ls-tree', '--name-only', REV, d + '/'], capture_output=True).stdout.decode().split()
            names = [o for o in out if o.endswith('.hpp')]
        else:
            p = os.path.join(LT, d)
            names = [d + '/' + f for f in sorted(os.listdir(p)) if f.endswith('.hpp')] if os.path.isdir(p) else []
        files.extend(names)
    return files


def parse_header(path, index):
    """Collect "//" doc comments and map them to the declaration that follows (or, for a trailing
    comment, the one on the same line)."""
    lines = lt_read(path).split('\n')
    scopes = []  # (kind, name, depth)
    depth = 0
    pending = []  # doc comment lines
    pending_scope = None
    sticky = []
    group_id = [0]
    skip_depth = None  # inside "#if TORRENT_ABI_VERSION == 1": deprecated, do not index
    abi_stack = []
    for raw in lines:
        s = raw.strip()
        if s.startswith('#'):
            if re.match(r'#\s*if.*TORRENT_ABI_VERSION\s*==\s*1', s) or re.match(r'#\s*if\s+TORRENT_USE_I2P', s) and False:
                abi_stack.append(True)
            elif re.match(r'#\s*if', s):
                abi_stack.append(False)
            elif re.match(r'#\s*endif', s) and abi_stack:
                abi_stack.pop()
            elif re.match(r'#\s*else', s) and abi_stack and abi_stack[-1]:
                abi_stack[-1] = False
            pending = []
            continue
        deprecated = any(abi_stack)
        if s.startswith('//'):
            pending.append(s[2:][1:] if s[2:].startswith(' ') else s[2:])
            continue
        if not s:
            pending = []
            sticky = []
            continue
        code, _, trailing = s.partition('//')
        code = code.strip()
        trailing = trailing.strip()
        in_enum = bool(scopes) and scopes[-1][0].startswith('enum') and depth == scopes[-1][2]
        if pending:
            sticky = list(pending) if in_enum else []
            group_id[0] += 1
        doc = pending if pending else ([trailing] if trailing else (sticky if in_enum else []))
        # drop upstream "internal" markers: not API
        internal = bool(doc) and doc[0].strip().lower() in ('internal', 'hidden')
        # scope opening
        m = re.match(r'(?:template\s*<[^>]*>\s*)?(?:(?:TORRENT_\w+)\s+)*(struct|class|enum\s+class|enum\s+struct|enum|namespace)\s+(?:TORRENT_\w+\s+)*(\w+)(?:\s+final)?\s*(?::[^{;]*)?(\{|$)', code)
        if m and not code.endswith(';'):
            kind, name = m.group(1).split()[0], m.group(2)
            if kind != 'namespace' and doc and not internal and not deprecated:
                index.setdefault(name, {'kind': kind, 'doc': clean(doc), 'file': os.path.basename(path)})
            pending_scope = (kind, name)
            if '{' in code:
                depth += code.count('{') - code.count('}')
                scopes.append((pending_scope[0], pending_scope[1], depth))
                pending_scope = None
            pending = []
            continue
        if pending_scope and code.startswith('{'):
            depth += 1
            scopes.append((pending_scope[0], pending_scope[1], depth))
            pending_scope = None
            pending = []
            continue
        opens, closes = code.count('{'), code.count('}')
        at_scope_level = bool(scopes) and depth == scopes[-1][2]
        if not at_scope_level and not scopes:
            at_scope_level = depth == 0
        if at_scope_level and code and not internal and not deprecated and doc:
            record(code, doc, scopes, index, path, (os.path.basename(path), group_id[0]) if in_enum else None)
        elif at_scope_level and code and doc is not None and trailing == '' and pending == []:
            pass
        depth += opens - closes
        while scopes and depth < scopes[-1][2]:
            scopes.pop()
        pending = []
    return index


def record(code, doc, scopes, index, path, group=None):
    scope = scopes[-1][1] if scopes else ''
    kind = scopes[-1][0] if scopes else 'namespace'
    names = []
    if kind.startswith('enum'):
        m = re.match(r'(\w+)\s*(?:=[^,]*)?,?$', code)
        if m and not m.group(1).startswith('deprecated'):
            names = [(m.group(1), 'enum_value')]
    else:
        m = re.search(r'\b(\w+)\s*(?:\[[^\]]*\])?\s*=\s*[^=;]*;?$', code)
        if 'constexpr' in code and m:
            names = [(m.group(1), 'constant')]
        elif '(' in code:
            before = code.split('(')[0]
            ids = re.findall(r'~?\w+', before)
            ids = [i for i in ids if not i.startswith('TORRENT_') and i not in ('static', 'virtual', 'inline', 'explicit', 'const', 'constexpr', 'friend')]
            if ids and ids[-1] not in SKIP_WORDS:
                names = [(ids[-1], 'method')]
        elif code.endswith(';') or code.endswith('{') or code.endswith(','):
            body = code.rstrip(';{,')
            body = re.sub(r'=.*$', '', body).strip()
            for part in body.split(','):
                mm = re.search(r'(\w+)\s*(?:\[[^\]]*\])?\s*$', part.strip())
                if mm and not part.strip().startswith(('using', 'typedef', 'friend', 'return', '}')):
                    names.append((mm.group(1), 'field'))
                    break
    for name, k in names[:1]:
        key = '%s::%s' % (scope, name) if scope else name
        index.setdefault(key, {'kind': k, 'doc': clean(doc), 'file': os.path.basename(path), 'group': group})


def clean(doc):
    # strip leading/trailing blank lines
    while doc and not doc[0].strip():
        doc = doc[1:]
    while doc and not doc[-1].strip():
        doc = doc[:-1]
    return '\n'.join(doc)


def load_metrics(index):
    """session_stats.cpp: a comment group describes every METRIC(category, name) up to the next comment."""
    types = {}
    cur = None
    for line in lt_read('include/libtorrent/performance_counters.hpp').split('\n'):
        line = line.split('//')[0].strip()
        if 'enum stats_counter_t' in line:
            cur = 'counter'
        elif 'enum stats_gauge_t' in line:
            cur = 'gauge'
        elif cur and line.endswith(',') and not any(c in line for c in '{}#'):
            n = line.rstrip(',').split('=')[0].strip()
            types[n] = cur
    desc = []
    group = []
    last_was_comment = False
    abi1 = False
    for raw in lt_read('src/session_stats.cpp').split('\n'):
        s = raw.strip()
        if 'TORRENT_ABI_VERSION == 1' in s:
            abi1 = True
        if abi1:
            if s.startswith('#endif'):
                abi1 = False
            continue
        if s.startswith('//'):
            if not last_was_comment:
                desc = []
            desc.append(s[3:] if s.startswith('// ') else s[2:])
            last_was_comment = True
            continue
        last_was_comment = False
        m = re.match(r'METRIC\((\w+),\s*(\w+)\)', s)
        if m:
            cat, name = m.groups()
            index['metric:%s.%s' % (cat, name)] = {
                'kind': 'metric', 'type': types.get(name, 'counter'), 'doc': clean(desc), 'file': 'session_stats.cpp'}


def build_index():
    index = {}
    for h in read_headers():
        parse_header(h, index)
    # An enum comment that sits above several values is a group header ("invalid bittorrent
    # messages"), not a description of each value: drop groups of more than 3 values.
    sizes = {}
    for e in index.values():
        g = e.get('group')
        if g:
            sizes[tuple(g)] = sizes.get(tuple(g), 0) + 1
    for k in [k for k, e in index.items() if e.get('group') and sizes[tuple(e['group'])] > 3]:
        del index[k]
    load_metrics(index)
    return index


# ---------------------------------------------------------------------------------------------
# 2. reStructuredText -> Javadoc HTML
# ---------------------------------------------------------------------------------------------

def rst_to_html(text):
    out = []
    paras = re.split(r'\n\s*\n', text)
    in_ul = False

    def inline(t):
        t = html.escape(t, quote=False)
        t = t.replace('@', '&#64;').replace('{', '&#123;').replace('}', '&#125;')
        t = re.sub(r'``([^`]+)``', r'<code>\1</code>', t)
        t = re.sub(r'`([^`<]+?)(?:\s*&lt;[^`]*&gt;)?`_{1,2}', r'\1', t)  # rst links
        t = re.sub(r':\w+:`([^`]+)`', r'<code>\1</code>', t)
        t = re.sub(r'(?<![\w*])\*([^\s*][^*]*?)\*(?![\w*])', r'<i>\1</i>', t)
        t = re.sub(r'\*\*([^*]+)\*\*', r'<b>\1</b>', t)
        return t

    literal_next = False
    literal_open = False

    def dedent(block):
        import textwrap
        return textwrap.dedent('\n'.join(block)).strip('\n')

    for p in paras:
        lines = p.split('\n')
        esc = lambda t: html.escape(t, quote=False).replace('@', '&#64;').replace('{', '&#123;').replace('}', '&#125;')
        if literal_next or (literal_open and p[:1] in ' \t'):
            # a literal block is every indented paragraph that follows its introducer
            block = [l.rstrip() for l in lines]
            if literal_open and out and out[-1].startswith('<pre>'):
                prev = out.pop()[len('<pre>'):-len('</pre>')]
                out.append('<pre>' + prev + '\n\n' + esc(dedent(block)) + '</pre>')
            else:
                out.append('<pre>' + esc(dedent(block)) + '</pre>')
            literal_next = False
            literal_open = True
            continue
        literal_open = False
        if len(lines) == 1 and re.match(r'\s*\.\.\s+(code|code-block|parsed-literal)', p):
            literal_next = True
            continue
        if p.strip() == '::':
            literal_next = True
            continue
        if p.rstrip().endswith('::') and not p.lstrip().startswith('..'):
            literal_next = True
            p = p.rstrip()[:-1]
            lines = p.split('\n')
        if re.match(r'\s*\.\.\s+(code|code-block|parsed-literal)', lines[0]) or all(l.startswith(('\t', '  ')) for l in lines[1:]) and re.match(r'.*::\s*$', lines[0]) and len(lines) > 1:
            body = lines[1:] if re.match(r'.*::\s*$', lines[0]) else lines[1:]
            body = [l for l in body if not l.strip().startswith(':')]
            out.append('<pre>' + html.escape('\n'.join(l.strip('\r') for l in body).strip('\n'), quote=False).replace('@', '&#64;').replace('{', '&#123;').replace('}', '&#125;') + '</pre>')
            continue
        if re.match(r'^[ ]*([*\-]|\d+\.)\s+', lines[0]):
            items = []
            for l in lines:
                m = re.match(r'^[ ]*(?:[*\-]|\d+\.)\s+(.*)$', l)
                if m:
                    items.append(m.group(1))
                elif items:
                    items[-1] += ' ' + l.strip()
            out.append('<ul>' + ''.join('<li>%s</li>' % inline(i) for i in items) + '</ul>')
            continue
        if all(re.match(r'^[=\-+| ]+$', l) or '|' in l for l in lines) and len(lines) > 2:
            out.append('<pre>' + html.escape(p, quote=False) + '</pre>')
            continue
        out.append('<p>' + inline(' '.join(l.strip() for l in lines)) + '</p>')
    html_text = '\n'.join(out)
    return html_text


def rst_to_md(text):
    """libtorrent's reStructuredText comments as Markdown, for rustdoc."""
    out = []
    lit = False
    for para in re.split(r'\n\s*\n', text):
        lines = para.split('\n')
        if len(lines) == 1 and re.match(r'\s*\.\.\s+(code|code-block|parsed-literal)', para):
            lit = True
            continue
        if lit and para[:1] in ' \t':
            import textwrap
            blk = '```text\n' + textwrap.dedent(para).strip('\n') + '\n```'
            if out and out[-1].startswith('```text') and out[-1].endswith('```') and lit == 2:
                out[-1] = out[-1][:-3] + '\n' + textwrap.dedent(para).strip('\n') + '\n```'
            else:
                out.append(blk)
            lit = 2
            continue
        lit = False
        if para.rstrip().endswith('::') and not para.lstrip().startswith('..'):
            para = para.rstrip()[:-1]
            lit = True
        items = []
        for l in lines:
            if re.match(r'^\s*([*\-]|\d+\.)\s', l):
                items.append(l.strip())
            elif items:
                items[-1] += ' ' + l.strip()
            else:
                items.append(l.strip())
        t = '\n'.join(items)
        t = re.sub(r'``([^`]+)``', r'`\1`', t)
        t = re.sub(r'`([^`<]+?)(?:\s*<[^`]*>)?`_{1,2}', r'\1', t)
        t = re.sub(r':\w+:`([^`]+)`', r'`\1`', t)
        if not re.match(r'^([*\-]|\d+\.)\s', t):
            t = ' '.join(l.strip() for l in lines)
            t = re.sub(r'``([^`]+)``', r'`\1`', t)
            t = re.sub(r'`([^`<]+?)(?:\s*<[^`]*>)?`_{1,2}', r'\1', t)
            t = re.sub(r':\w+:`([^`]+)`', r'`\1`', t)
        out.append(t)
    return '\n\n'.join(out)


def export_json(index, path):
    """One source of truth for other bindings: symbol -> {kind, type, markdown}. Internal rows are left out."""
    data = {}
    for k, e in sorted(index.items()):
        if not e['doc'].strip():
            continue
        row = {'kind': e['kind'], 'md': rst_to_md(e['doc'])}
        if e.get('type'):
            row['type'] = e['type']
        data[k] = row
    with open(path, 'w', encoding='utf-8') as f:
        json.dump({'libtorrent_revision': REV or 'worktree', 'symbols': data}, f, indent=1, sort_keys=True)
        f.write('\n')
    print('%d symbols -> %s' % (len(data), path))


def to_javadoc(symbol, entry, indent, extra_tags=None, first_paragraph=False):
    doc = entry['doc']
    if first_paragraph:
        doc = re.split(r'\n\s*\n', doc)[0]
    body = rst_to_html(doc)
    if entry['kind'] == 'metric':
        body = ('<p><b>Metric</b> <code>%s</code> (%s).</p>\n' % (symbol[len('metric:'):], 'counter: cumulative, only increases' if entry['type'] == 'counter' else 'gauge: instantaneous value')) + body
    # a <p> must not open the block: javadoc's first sentence is the summary
    body = re.sub(r'^<p>', '', body)
    body = re.sub(r'</p>\n<p>', '\n<p>', body)
    body = re.sub(r'</p>', '', body)
    lines = body.split('\n')
    lines.append(MARK % symbol)
    if extra_tags:
        lines.append('')
    for t in (extra_tags or []):
        lines.append(t)
    pad = ' ' * indent
    return pad + '/**\n' + '\n'.join(pad + ' * ' + l if l else pad + ' *' for l in lines) + '\n' + pad + ' */\n'


# ---------------------------------------------------------------------------------------------
# 3. Java side: map declarations to symbols
# ---------------------------------------------------------------------------------------------

def camel_to_snake(n):
    return re.sub(r'(?<=[a-z0-9])([A-Z])', r'_\1', n).lower()


def swig_member(call):
    """alert.getSocket_type() -> socket_type; get_endpoint -> get_endpoint (a real C++ name)."""
    if call.startswith('get_') or call.startswith('set_'):
        return [call, call[4:]]
    if call.startswith('get') and len(call) > 3 and call[3].isupper():
        c = call[3].lower() + call[4:]
        return [c, camel_to_snake(c)]
    return [call, camel_to_snake(call)]


def java_files():
    for dp, dn, fn in os.walk(JAVA):
        if os.sep + 'swig' in dp.replace(JAVA, ''):
            continue
        for f in fn:
            if f.endswith('.java'):
                yield os.path.join(dp, f)


def alert_cpp_class(java_class):
    n = java_class
    if n.endswith('Alert'):
        return camel_to_snake(n)
    return None


DECL_RE = re.compile(r'^\s*(public|protected)\b')


def has_javadoc_before(lines, i):
    j = i - 1
    while j >= 0 and (lines[j].strip().startswith('@') or lines[j].strip() == ''):
        j -= 1
    return j >= 0 and lines[j].strip().endswith('*/') and not lines[j].strip().startswith('//') and is_javadoc_end(lines, j)


def is_javadoc_end(lines, j):
    k = j
    while k >= 0 and '/*' not in lines[k]:
        k -= 1
    return k >= 0 and lines[k].strip().startswith('/**')


def block_start(lines, j):
    k = j
    while k >= 0 and '/*' not in lines[k]:
        k -= 1
    return k


def enclosing_classes(lines, i):
    """Names of the classes/enums enclosing line i (outermost first), by brace tracking."""
    stack = []
    depth = 0
    for n in range(i):
        l = re.sub(r'//.*', '', lines[n])
        l = re.sub(r'"(\\.|[^"\\])*"', '""', l)
        m = re.search(r'\b(class|enum|interface)\s+(\w+)', l)
        if m and ('{' in l or True) and not l.strip().startswith('*') and not l.strip().startswith('/*'):
            pending = m.group(2)
            if '{' in l:
                depth += l.count('{') - l.count('}')
                stack.append((pending, depth))
                continue
        depth += l.count('{') - l.count('}')
        while stack and depth < stack[-1][1]:
            stack.pop()
    return [s[0] for s in stack]


def swig_imports(lines):
    return [m.group(1) for l in lines for m in [re.match(r'import com\.frostwire\.jlibtorrent\.swig\.(\w+);', l)] if m]


def declaration_body(lines, i, limit=40):
    """The declaration line and, for a method, its body up to the closing brace (not what follows)."""
    out = []
    depth = 0
    opened = False
    for l in lines[i:i + limit]:
        out.append(l)
        code = re.sub(r'//.*', '', re.sub(r'"(\\.|[^"\\])*"', '""', l))
        depth += code.count('{') - code.count('}')
        if '{' in code:
            opened = True
        if opened and depth <= 0:
            break
        if not opened and code.rstrip().endswith(';'):
            break
    return '\n'.join(out)


def map_declaration(path, lines, i, index):
    """Return (symbol, tags) for the declaration at line i, or None."""
    decl = lines[i].strip()
    classes = enclosing_classes(lines, i)
    body = declaration_body(lines, i, 25)
    imports = swig_imports(lines)
    # enum constant:  NAME(foo_t.bar.swigValue()), NAME(foo.bar),  NAME(foo_alert.alert_type)
    m = re.match(r'^([A-Z][A-Z0-9_]*)\((.*)\)[,;]?\s*(//.*)?$', decl)
    if m:
        arg = m.group(2)
        mm = re.search(r'\b(\w+)\.(\w+)\.swigValue\(\)', arg) or re.search(r'\b(\w+)\.(\w+)', arg)
        if mm:
            cls, mem = mm.groups()
            if mem == 'alert_type' and cls in index:
                return cls, []
            if '%s::%s' % (cls, mem) in index:
                return '%s::%s' % (cls, mem), []
        # enum values named after the java constant (BlockInfo.UNKNOWN(-1) has no upstream)
        for t in imports:
            k = '%s::%s' % (t, m.group(1).lower())
            if k in index:
                return k, []
        return None
    # an alert class: DhtLiveNodesAlert -> dht_live_nodes_alert
    m = re.match(r'^public (?:abstract )?(?:final )?class (\w+Alert)\b', decl)
    if m and camel_to_snake(m.group(1)) in index:
        return camel_to_snake(m.group(1)), []
    # Alert category flags: alert.error_notification is alert_category::error
    m = re.match(r'^(?:public static final )?\w+ (\w+) = alert\.(\w+);', decl)
    if m:
        c = m.group(2)
        c = 'all' if c == 'all_categories' else re.sub(r'_notification$', '', c)
        if 'alert_category::' + c in index:
            return 'alert_category::' + c, []
    # static final constant referencing swig: PARTIAL_RATIO = picker_log_alert.partial_ratio;
    m = re.match(r'^(?:public static final )?[\w<>\[\]. ]+ (\w+) = (\w+)\.(\w+);', decl)
    if m and '%s::%s' % (m.group(2), m.group(3)) in index:
        return '%s::%s' % (m.group(2), m.group(3)), []
    # StatsMetric: metric name constants
    m = re.match(r'^public static final String (\w+)_NAME = "([\w.]+)";', decl)
    if m and 'metric:' + m.group(2) in index:
        return 'metric:' + m.group(2), []
    # methods in alert / wrapper classes: look at the swig call in the body
    if '(' in decl and not decl.startswith(('public enum', 'public class', 'public final class', 'public abstract')):
        owner = classes[-1] if classes else ''
        cands = []
        ac = alert_cpp_class(owner)
        # first "x.call(" in the method body, x being the wrapped native object
        mb = re.search(r'\b(?:alert|th|ti|sp|s|p|e|ec|fs|pi|ts|ct|st|r|h|handle|ses|session|status|info|params|swig\(\))\.(\w+)\(', body.split('\n', 1)[1] if '\n' in body else body)
        mname = None
        if mb:
            mname = mb.group(1)
        if mname:
            scopes = [ac] if ac else []
            scopes += [camel_to_snake(owner)]
            scopes += imports
            hits = []
            for sc in scopes:
                for cand in swig_member(mname):
                    k = '%s::%s' % (sc, cand)
                    if k in index and k not in hits:
                        hits.append(k)
                    if ac and sc == ac:
                        # inherited members: walk to base alert classes by documented members
                        pass
            if len(hits) >= 1:
                return hits[0], []
    return None


def boilerplate(lines, i):
    """Javadoc lines (without indentation) for the mechanical declarations every wrapper has:
    swig() accessors, fromSwig() factories, the UNKNOWN fallback constant and wrapping
    constructors. Written by jlibtorrent, not taken from libtorrent, so they carry no marker."""
    d = re.sub(r'\s+', ' ', lines[i].strip())
    owner = (enclosing_classes(lines, i) or [''])[-1]
    m = re.match(r'^public (?:final )?(?:static )?(\w[\w<>, ]*) swig\(\) \{$', d)
    if m:
        if m.group(1) == 'int':
            return ['The native libtorrent numeric value of this constant.', '', '@return the native value']
        return ['Gives access to the native libtorrent object this class wraps.', '<p>', 'Advanced use only: the {@code swig} package is generated code and not part of the stable API.', '', '@return the underlying native object']
    m = re.match(r'^public static (\w+) fromSwig\((int|\w+) (\w+)\) \{$', d)
    if m:
        body = '\n'.join(lines[i:i + 14])
        if m.group(2) == 'int' and 'throw new' in body.split('fromSwig', 1)[-1].split('\n    }')[0]:
            return ['Finds the constant for a native libtorrent value.', '', '@param %s the native value' % m.group(3), '@return the matching constant', '@throws IllegalArgumentException if the value is not one of the known constants']
        if m.group(2) == 'int':
            return ['Finds the constant for a native libtorrent value.', '', '@param %s the native value' % m.group(3), '@return the matching constant, or {@code UNKNOWN} if jlibtorrent does not know the value (for example one added by a newer libtorrent)']
        return ['Finds the constant for a native libtorrent value.', '', '@param %s the native value' % m.group(3), '@return the matching constant']
    if re.match(r'^UNKNOWN\(-1\)[;,]$', d):
        return ['A native value jlibtorrent does not know, for example one added by a newer libtorrent.']
    m = re.match(r'^public (\w+)\((\w+) (\w+)\) \{$', d)
    if m and m.group(1) == owner and m.group(2) in swig_imports(lines):
        return ['Wraps an existing native libtorrent {@code %s} object. No copy is made.' % m.group(2), '', '@param %s the native object to wrap' % m.group(3)]
    return None


def declaration_lines(path):
    lines, res = declaration_lines_public(path)
    base = baseline_set()
    rp = relpath(path)
    for i, l in enumerate(lines):
        if i not in res and (rp, re.sub(r'\s+', ' ', l.strip())) in base and (not has_javadoc_before(lines, i) or empty_javadoc(lines, i)):
            res.append(i)
    return lines, sorted(res)


def declaration_lines_public(path):
    """(line index, text) of public/protected declarations lacking javadoc (any, not just baseline)."""
    lines = open(path, encoding='utf-8').read().split('\n')
    res = []
    for i, l in enumerate(lines):
        st = l.strip()
        is_decl = bool(DECL_RE.match(l)) or re.match(r'^[A-Z][A-Z0-9_]*(\(.*\))?[,;]?\s*(//.*)?$', st)
        if not is_decl:
            continue
        if st.startswith('//') or st.startswith('*'):
            continue
        if not has_javadoc_before(lines, i) or empty_javadoc(lines, i):
            res.append(i)
    return lines, res


def empty_javadoc(lines, i):
    """True for an empty javadoc block and for one that only has tags (no main description)."""
    j = i - 1
    while j >= 0 and (lines[j].strip().startswith('@') or lines[j].strip() == ''):
        j -= 1
    if j < 0 or not lines[j].strip().endswith('*/'):
        return False
    k = block_start(lines, j)
    txt = ' '.join(lines[k:j + 1])
    txt = re.sub(r'/\*\*|\*/|^\s*\*', '', txt)
    txt = re.sub(r'\s\*\s', ' ', txt)
    txt = re.sub(r'@\w+.*$', '', txt)
    return not txt.strip().strip('*').strip()


def baseline_set():
    b = set()
    for l in open(BASELINE):
        if l.startswith('#') or not l.strip():
            continue
        f, d = l.rstrip('\n').split('|', 1)
        b.add((f, d))
    return b


def relpath(p):
    return os.path.relpath(p, ROOT)


def fill(index, dry, only=None, verbose=True):
    base = baseline_set()
    total = 0
    for path in sorted(java_files()):
        if only and only not in path:
            continue
        lines, idxs = declaration_lines(path)
        edits = []
        for i in idxs:
            decl = re.sub(r'\s+', ' ', lines[i].strip())
            if (relpath(path), decl) not in base:
                continue
            res = map_declaration(path, lines, i, index)
            if not res:
                bp = boilerplate(lines, i)
                if bp:
                    indent = len(lines[i]) - len(lines[i].lstrip())
                    pad = ' ' * indent
                    text = pad + '/**\n' + '\n'.join(pad + ' * ' + l if l else pad + ' *' for l in bp) + '\n' + pad + ' */\n'
                    edits.append((i, text, 'boilerplate'))
                continue
            sym, tags = res
            e = index[sym]
            if path.endswith('AlertType.java'):
                m2 = re.match(r'(\w+)\(', decl)
                jc = ''.join(w.capitalize() for w in sym.split('_'))
                if os.path.exists(os.path.join(os.path.dirname(path), jc + '.java')):
                    tags = ['@see %s' % jc]
            if not e['doc'].strip():
                continue
            indent = len(lines[i]) - len(lines[i].lstrip())
            edits.append((i, to_javadoc(sym, e, indent, tags, path.endswith('AlertType.java')), sym))
        if not edits:
            continue
        for i, text, sym in sorted(edits, reverse=True):
            # replace an existing empty javadoc block, else insert above (above any annotations)
            j = i - 1
            while j >= 0 and lines[j].strip().startswith('@'):
                j -= 1
            if j >= 0 and lines[j].strip().endswith('*/') and is_javadoc_end(lines, j) and empty_javadoc(lines, i):
                k = block_start(lines, j)
                new = text.rstrip('\n').split('\n')
                old_tags = [l for l in lines[k:j + 1] if re.match(r'^\s*\*\s*@', l)]
                generic = re.compile(r'@(return|param \w+)\s*$|@(return|param \w+)\s+(the |a )?(native|swig|java|enum|operation|corresponding)', re.I)
                if sym == 'boilerplate':
                    # keep a hand written, informative tag instead of the generic one
                    if any(not generic.search(t) for t in old_tags):
                        continue
                elif old_tags:
                    new = new[:-1] + [t for t in old_tags if t.split()[1] not in ' '.join(n for n in new if '@' in n)] + new[-1:]
                lines[k:j + 1] = new
            else:
                lines[j + 1:j + 1] = text.rstrip('\n').split('\n')
            total += 1
        if verbose:
            print('%s: %d' % (relpath(path), len(edits)))
        if not dry:
            open(path, 'w', encoding='utf-8').write('\n'.join(lines))
    print('documented %d declaration(s)%s' % (total, ' (dry run)' if dry else ''))


def marked_blocks(path):
    lines = open(path, encoding='utf-8').read().split('\n')
    blocks = []
    for n, l in enumerate(lines):
        m = MARK_RE.search(l)
        if m:
            s = n
            while s >= 0 and '/**' not in lines[s]:
                s -= 1
            e = n
            while e < len(lines) and '*/' not in lines[e]:
                e += 1
            blocks.append((s, e, m.group(1)))
    return lines, blocks


def sync(index, dry, check_only=False):
    drift = 0
    for path in sorted(java_files()):
        lines, blocks = marked_blocks(path)
        if not blocks:
            continue
        # a marked block must sit on the declaration that maps to its symbol
        for s, e, sym in blocks:
            j = e + 1
            while j < len(lines) and lines[j].strip().startswith('@'):
                j += 1
            r = map_declaration(path, lines, j, index) if j < len(lines) else None
            if not r or r[0] != sym:
                print('%s:%d: %s does not describe %s' % (relpath(path), s + 1, sym, lines[j].strip() if j < len(lines) else '?'))
                drift += 1
        for s, e, sym in sorted(blocks, reverse=True):
            if sym not in index:
                print('%s: symbol %s no longer upstream' % (relpath(path), sym))
                drift += 1
                continue
            indent = len(lines[s]) - len(lines[s].lstrip())
            tags = [re.sub(r'^\s*\*\s?', '', l) for l in lines[s:e + 1] if re.match(r'^\s*\*\s*@', l)]
            new = to_javadoc(sym, index[sym], indent, tags, path.endswith('AlertType.java')).rstrip('\n').split('\n')
            if new != lines[s:e + 1]:
                drift += 1
                print('%s:%d: %s out of date' % (relpath(path), s + 1, sym))
                lines[s:e + 1] = new
        if not check_only and not dry:
            open(path, 'w', encoding='utf-8').write('\n'.join(lines))
    print('%d block(s) %s' % (drift, 'differ' if check_only or dry else 'refreshed'))
    return drift


PARAM_MEANING = {
    'piece': 'the piece index, counted from 0', 'pieceIndex': 'the piece index, counted from 0',
    'file': 'the file index, counted from 0', 'fileIndex': 'the file index, counted from 0',
    'offset': 'the offset in bytes', 'size': 'the size in bytes', 'index': 'the index, counted from 0',
    'path': 'the path', 'name': 'the name', 'url': 'the URL', 'ec': 'the error code',
    'flags': 'the flags', 'priority': 'the priority', 'n': 'the number', 'l': 'the length in bytes',
}


def first_sentence(desc):
    desc = re.sub(r'<[^>]+>', '', desc)
    desc = re.sub(r'\{@code ([^}]*)\}', r'\1', desc)
    desc = re.sub(r'\s+', ' ', desc).strip()
    protected = desc.replace('i.e.', 'i\x00e\x00').replace('e.g.', 'e\x00g\x00')
    m = re.match(r'(.+?[.!?])(\s|$)', protected)
    sent = (m.group(1) if m else protected).replace('\x00', '.')
    sent = sent.rstrip('.')
    if len(sent) > 220 or not sent:
        return None
    if sent.lower().startswith('returns '):
        sent = sent[8:]
    elif sent.lower().startswith('get '):
        sent = sent[4:]
    first = sent.split()[0].lower().strip(',:')
    if first not in ('the', 'a', 'an', 'true', 'false', 'number', 'total', 'string', 'list', 'current', 'whether', 'if', 'this', 'these', 'it'):
        return None
    return sent[0].lower() + sent[1:] if not sent[:2].isupper() else sent


def fill_tags(dry):
    """Empty @return / @param tags: reuse the first sentence of the description for @return and
    the parameter name's usual meaning for @param (only for names whose meaning is fixed)."""
    n = 0
    for path in sorted(java_files()):
        lines = open(path, encoding='utf-8').read().split('\n')
        changed = False
        for i, l in enumerate(lines):
            m = re.match(r'^(\s*\* @)(return|param (\w+))\s*$', l)
            if not m:
                continue
            k = i
            while k >= 0 and '/**' not in lines[k]:
                k -= 1
            desc = []
            for x in lines[k + 1:i]:
                t = re.sub(r'^\s*\*\s?', '', x)
                if t.startswith('@'):
                    break
                desc.append(t)
            text = ' '.join(desc)
            text = re.sub(r'<!--.*?-->', '', text)
            if m.group(2) == 'return':
                fs = first_sentence(text)
                if fs:
                    lines[i] = l.rstrip() + ' ' + fs
                    changed = True
                    n += 1
            else:
                meaning = PARAM_MEANING.get(m.group(3))
                if meaning:
                    lines[i] = l.rstrip() + ' ' + meaning
                    changed = True
                    n += 1
        if changed and not dry:
            open(path, 'w', encoding='utf-8').write('\n'.join(lines))
    print('filled %d empty tag(s)%s' % (n, ' (dry run)' if dry else ''))


def unmapped(index):
    base = baseline_set()
    n = 0
    for path in sorted(java_files()):
        lines, idxs = declaration_lines(path)
        for i in idxs:
            decl = re.sub(r'\s+', ' ', lines[i].strip())
            if (relpath(path), decl) in base and not map_declaration(path, lines, i, index):
                print('%s|%s' % (relpath(path), decl))
                n += 1
    print('%d unmapped' % n, file=sys.stderr)


UNIT_WORDS = re.compile(r'\b(bytes?|bits?|seconds?|milliseconds?|microseconds?|minutes?|hours?|ms|kib|kb|mib|percent|per ?mille|ppm|parts per|count|counts|number of|index|indices|id|ids|port|version|flags?|bitmask|ratio|fraction|enum|native|timestamp|epoch|ratio|fraction|limit|capacity|samples?|position|sequence|user data|integer)\b', re.I)
NUMERIC_RET = re.compile(r'^\s*public\s+(?:static\s+)?(?:final\s+)?(int|long|short|float|double)\s+(\w+)\(')


def units(strict):
    """Report numeric-valued public methods whose Javadoc names no unit or quantity. Heuristic: a
    description that mentions bytes, seconds, a count, an index, ... passes. Reports only; it
    exits 1 only with --strict, so a wording choice never breaks the build by accident."""
    bad = 0
    for path in sorted(java_files()):
        lines = open(path, encoding='utf-8').read().split('\n')
        for i, l in enumerate(lines):
            m = NUMERIC_RET.match(l)
            if not m or m.group(2) in ('hashCode', 'swig', 'getSwig', 'value', 'size', 'compareTo', 'ordinal'):
                continue
            j = i - 1
            deprecated = False
            while j >= 0 and lines[j].strip().startswith('@'):
                deprecated = deprecated or lines[j].strip().startswith('@Deprecated')
                j -= 1
            if deprecated or j < 0 or not lines[j].strip().endswith('*/'):
                continue
            k = block_start(lines, j)
            text = ' '.join(re.sub(r'^\s*(/\*\*|\*/|\*)', '', x) for x in lines[k:j + 1])
            if not UNIT_WORDS.search(text):
                print('%s:%d %s' % (relpath(path), i + 1, l.strip()))
                bad += 1
    print('%d numeric method(s) without a unit or quantity in their Javadoc' % bad, file=sys.stderr)
    return bad


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('cmd', choices=['export', 'index', 'fill', 'sync', 'check', 'unmapped', 'units', 'fill-tags'])
    ap.add_argument('--out')
    ap.add_argument('--strict', action='store_true', help='units: exit 1 when something is reported')
    ap.add_argument('--dry-run', action='store_true')
    ap.add_argument('--only', help='only Java files whose path contains this text')
    ap.add_argument('--rev', help='libtorrent revision to read (default: the pin, LibTorrent.revision(); "worktree" reads ./libtorrent as is)')
    ap.add_argument('--libtorrent', help='libtorrent checkout to read (default: ./libtorrent)')
    a = ap.parse_args()
    global REV, LT
    if a.libtorrent:
        LT = os.path.abspath(a.libtorrent)
        if not a.rev:
            a.rev = 'worktree'
    REV = None if a.rev == 'worktree' else (a.rev or pinned_revision())
    print('libtorrent revision: %s' % (REV or 'working tree'), file=sys.stderr)
    index = build_index()
    if a.cmd == 'export':
        export_json(index, a.out or 'lt-docs.json')
        return
    if a.cmd == 'index':
        txt = json.dumps(index, indent=1, sort_keys=True)
        if a.out:
            open(a.out, 'w').write(txt)
        else:
            print(txt)
    elif a.cmd == 'fill':
        fill(index, a.dry_run, a.only)
    elif a.cmd == 'sync':
        sync(index, a.dry_run)
    elif a.cmd == 'check':
        sys.exit(1 if sync(index, True, True) else 0)
    elif a.cmd == 'unmapped':
        unmapped(index)
    elif a.cmd == 'fill-tags':
        fill_tags(a.dry_run)
    elif a.cmd == 'units':
        sys.exit(1 if units(False) and a.strict else 0)


if __name__ == '__main__':
    main()
