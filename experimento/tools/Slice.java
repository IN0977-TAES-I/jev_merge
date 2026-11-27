// Isola as mudanças REAIS de um cenário de merge (base/left/right/merge .java) e o contexto mínimo para analisá-las.
// Uso (Java 17+): java tools/Slice.java <pasta-do-cenario> [--max-callee-lines 25] [--max-users 12]   -> Markdown em stdout
//
// Mudança real = membro (método, construtor, campo, inicializador) cujo AST normalizado difere da base.
// Comentários, Javadoc, formatação e imports NÃO contam (só são reportados como ignorados).
// Para cada mudança real:
//   1. variáveis da classe/objeto usadas dentro do corpo (campos da classe, externas/herdadas, tipos referenciados);
//   2. métodos invocados no corpo (candidatos no mesmo arquivo, por nome e aridade; o resto como externo);
//   3. métodos que usam as variáveis (campos) modificadas dentro do corpo.
// Sem resolução de símbolos (só parse): sobrecarga é aproximada por nome+aridade e "modificado por chamada"
// usa uma heurística de nomes (add/put/remove/set*...).
import com.sun.source.tree.*;
import com.sun.source.util.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import javax.tools.*;

public class Slice {
  record Member(String key, String kind, String name, int argc, boolean varargs, Tree tree, List<Map<String, String>> fieldScopes,
                String ownerName, int start, int end, String norm, String raw, String signature) {}

  static class Ver {
    String id; List<String> lines; Map<String, Member> members = new LinkedHashMap<>(); Set<String> imports = new TreeSet<>();
  }

  static int maxCallee = 25, maxUsers = 12;
  static final Set<String> PKG_ROOTS = Set.of("java", "javax", "org", "com", "net", "io");
  static final Pattern MUTATOR = Pattern.compile("^(add\\w*|put\\w*|remove\\w*|clear|set\\w*|push|pop|append|insert|delete|offer|poll|reset|increment\\w*|decrement\\w*|sort|replace\\w*)$");

  public static void main(String[] args) throws Exception {
    Path dir = Path.of(args[0]);
    for (int i = 1; i < args.length; i++) {
      if (args[i].equals("--max-callee-lines")) maxCallee = Integer.parseInt(args[++i]);
      if (args[i].equals("--max-users")) maxUsers = Integer.parseInt(args[++i]);
    }
    Map<String, Ver> vs = new LinkedHashMap<>();
    for (String id : List.of("base", "left", "right", "merge")) vs.put(id, parse(id, dir.resolve(id + ".java")));
    Ver B = vs.get("base"), L = vs.get("left"), R = vs.get("right"), M = vs.get("merge");

    // chaves de membros com mudança real em qualquer versão
    LinkedHashSet<String> changed = new LinkedHashSet<>();
    int cosmetic = 0;
    for (Ver v : List.of(L, R, M)) {
      for (var e : v.members.entrySet()) {
        Member b = B.members.get(e.getKey());
        if (b == null || !b.norm().equals(e.getValue().norm())) changed.add(e.getKey());
        else if (!b.raw().equals(e.getValue().raw())) cosmetic++;
      }
      for (String k : B.members.keySet()) if (!v.members.containsKey(k)) changed.add(k);
    }

    StringBuilder o = new StringBuilder();
    o.append("# Mudanças reais isoladas (").append(dir.getFileName()).append(")\n\n");
    o.append("Membros com mudança real: ").append(changed.size()).append(" | mudanças só de comentário/formatação ignoradas: ")
        .append(cosmetic).append("\n");
    for (Ver v : List.of(L, R, M)) {
      Set<String> add = new TreeSet<>(v.imports), rem = new TreeSet<>(B.imports);
      add.removeAll(B.imports); rem.removeAll(v.imports);
      if (!add.isEmpty() || !rem.isEmpty()) o.append("- imports ").append(v.id).append(": +").append(add.size()).append(" -").append(rem.size()).append(" (ignorados)\n");
    }

    int n = 0;
    for (String key : changed) {
      Member b = B.members.get(key), l = L.members.get(key), r = R.members.get(key), m = M.members.get(key);
      n++;
      o.append("\n---\n## Mudança real ").append(n).append(": `").append(key).append("`\n\n");
      o.append("| versão | estado | linhas |\n|---|---|---|\n");
      for (var p : List.of(new AbstractMap.SimpleEntry<>("base", b), new AbstractMap.SimpleEntry<>("left", l), new AbstractMap.SimpleEntry<>("right", r), new AbstractMap.SimpleEntry<>("merge", m))) {
        Member x = p.getValue();
        String st = x == null ? (p.getKey().equals("base") ? "ausente" : (b == null ? "ausente" : "REMOVIDO"))
            : p.getKey().equals("base") ? "presente" : b == null ? "ADICIONADO" : b.norm().equals(x.norm()) ? "igual à base" : "MODIFICADO";
        o.append("| ").append(p.getKey()).append(" | ").append(st).append(" | ").append(x == null ? "-" : x.start() + "-" + x.end()).append(" |\n");
      }
      o.append("\nIgualdades: L==R ").append(eq(l, r)).append(" | M==L ").append(eq(m, l)).append(" | M==R ").append(eq(m, r)).append("\n");

      o.append("\n### Diff real (AST normalizado, sem comentários/formatação)\n");
      for (var p : List.of(new AbstractMap.SimpleEntry<>("left", l), new AbstractMap.SimpleEntry<>("right", r), new AbstractMap.SimpleEntry<>("merge", m))) {
        Member x = p.getValue();
        if (x != null && b != null && b.norm().equals(x.norm())) continue;
        if (x == null && b == null) continue;
        String same = p.getKey().equals("merge") ? (eq(m, l).equals("sim") ? "left" : eq(m, r).equals("sim") ? "right" : null) : null;
        o.append("\n**base → ").append(p.getKey()).append("**");
        if (same != null) { o.append(" — idêntico ao diff base → ").append(same).append("\n"); continue; }
        o.append("\n```diff\n").append(lcs(b == null ? "" : b.norm(), x == null ? "" : x.norm())).append("```\n");
      }

      // dependências por versão, unidas com marcação de versões
      Map<String, Set<String>> fields = new TreeMap<>(), ext = new TreeMap<>(), types = new TreeMap<>(), ext2 = new TreeMap<>();
      Map<String, Set<String>> modified = new TreeMap<>(), invoked = new TreeMap<>();
      Map<String, Member> candSrc = new LinkedHashMap<>();
      Map<String, Set<String>> candVers = new LinkedHashMap<>();
      Map<String, String> fieldDecl = new TreeMap<>();
      for (Ver v : vs.values()) {
        Member x = v.members.get(key);
        if (x == null) continue;
        Deps d = analyze(x);
        d.fields.forEach((k, decl) -> { tag(fields, k, v.id); fieldDecl.putIfAbsent(k, decl); });
        d.external.forEach(k -> tag(ext, k, v.id));
        d.types.forEach(k -> tag(types, k, v.id));
        d.modified.forEach(k -> tag(modified, k, v.id));
        for (Inv inv : d.invocations) {
          boolean local = inv.recv == null || inv.recv.equals("this") || inv.recv.equals(x.ownerName().replaceAll(".*\\.", ""));
          List<Member> cands = local ? candidates(v, inv.name, inv.argc) : List.of();
          if (!local || cands.isEmpty()) { tag(ext2, (inv.recv == null ? "" : inv.recv + ".") + inv.name + "/" + inv.argc, v.id); continue; }
          for (Member c : cands) {
            tag(invoked, c.key(), v.id);
            candSrc.putIfAbsent(c.key() + "@" + v.id, c);
            candVers.computeIfAbsent(c.key(), k -> new TreeSet<>()).add(v.id);
          }
        }
      }
      o.append("\n### 1. Variáveis usadas no corpo\n");
      if (fields.isEmpty() && ext.isEmpty() && types.isEmpty()) o.append("(nenhuma além de parâmetros/locais)\n");
      fields.forEach((k, vv) -> o.append("- campo da classe `").append(k).append("` ").append(vv).append(" — `").append(fieldDecl.get(k)).append("`\n"));
      ext.forEach((k, vv) -> o.append("- externa/herdada (não resolvida) `").append(k).append("` ").append(vv).append("\n"));
      types.forEach((k, vv) -> o.append("- tipo/estático referenciado `").append(k).append("` ").append(vv).append("\n"));

      o.append("\n### 2. Métodos invocados no corpo\n");
      if (invoked.isEmpty() && ext2.isEmpty()) o.append("(nenhum)\n");
      ext2.forEach((k, vv) -> o.append("- externo `").append(k).append("` ").append(vv).append("\n"));
      Set<String> printed = new HashSet<>();
      for (var e : invoked.entrySet()) {
        String ck = e.getKey();
        o.append("- candidato no arquivo `").append(ck).append("` ").append(e.getValue()).append("\n");
        if (ck.equals(key) || !printed.add(ck)) continue;
        Member c = candSrc.get(ck + "@" + candVers.get(ck).iterator().next());
        o.append("  ```java\n").append(clip(c.raw(), maxCallee)).append("  ```\n");
      }

      o.append("\n### 3. Métodos que usam variáveis modificadas aqui\n");
      if (modified.isEmpty()) o.append("(nenhuma variável de classe/objeto é modificada nesta mudança)\n");
      for (var e : modified.entrySet()) {
        String var = e.getKey();
        o.append("- variável `").append(var).append("` modificada em ").append(e.getValue()).append("\n");
        Ver v0 = vs.get(Map.of("B", "base", "L", "left", "R", "right", "M", "merge").get(e.getValue().iterator().next()));
        int shown = 0, total = 0;
        for (Member u : v0.members.values()) {
          if (u.key().equals(key)) continue;
          Deps ud = analyze(u);
          if (!ud.fields.containsKey(var) && !ud.refs.contains(var)) continue;
          total++;
          if (shown++ >= maxUsers) continue;
          o.append("  - `").append(u.key()).append("` (").append(u.start()).append("-").append(u.end()).append(")\n");
          for (int ln = u.start(); ln <= u.end(); ln++) {
            String t = v0.lines.get(ln - 1);
            if (Pattern.compile("\\b" + Pattern.quote(var) + "\\b").matcher(t).find()) o.append("      ").append(ln).append(": ").append(t.strip()).append("\n");
          }
        }
        if (total > shown) o.append("  - … mais ").append(total - shown).append(" métodos\n");
        if (total == 0) o.append("  - (nenhum outro método usa `").append(var).append("`)\n");
      }
    }
    System.out.print(o);
  }

  static String eq(Member a, Member b) {
    if (a == null || b == null) return a == b ? "sim (ambos ausentes)" : "não";
    return a.norm().equals(b.norm()) ? "sim" : "não";
  }

  static void tag(Map<String, Set<String>> m, String k, String v) { m.computeIfAbsent(k, x -> new TreeSet<>()).add(v.substring(0, 1).toUpperCase()); }

  static String clip(String raw, int max) {
    String[] ls = raw.split("\n", -1);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < Math.min(ls.length, max); i++) sb.append("  ").append(ls[i]).append("\n");
    if (ls.length > max) sb.append("  // ... ").append(ls.length - max).append(" linhas omitidas\n");
    return sb.toString().replaceAll("(?m)^  ", "  ");
  }

  static List<Member> candidates(Ver v, String name, int argc) {
    List<Member> out = new ArrayList<>();
    for (Member m : v.members.values())
      if (m.kind().equals("method") && m.name().equals(name) && (m.argc() == argc || (m.varargs() && argc >= m.argc() - 1))) out.add(m);
    return out;
  }

  // ---------- parse ----------
  static Ver parse(String id, Path file) throws Exception {
    Ver v = new Ver(); v.id = id;
    String src = Files.readString(file);
    v.lines = Arrays.asList(src.split("\n", -1));
    JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
    var fm = jc.getStandardFileManager(null, null, null);
    JavacTask task = (JavacTask) jc.getTask(null, fm, d -> {}, List.of("-proc:none"), null, fm.getJavaFileObjects(file));
    CompilationUnitTree cu = task.parse().iterator().next();
    SourcePositions sp = Trees.instance(task).getSourcePositions();
    for (ImportTree it : cu.getImports()) v.imports.add(it.getQualifiedIdentifier().toString());
    for (Tree t : cu.getTypeDecls()) if (t instanceof ClassTree ct) collect(v, cu, sp, ct, "", new ArrayList<>());
    return v;
  }

  static void collect(Ver v, CompilationUnitTree cu, SourcePositions sp, ClassTree ct, String prefix, List<Map<String, String>> outer) {
    String owner = prefix.isEmpty() ? ct.getSimpleName().toString() : prefix + "." + ct.getSimpleName();
    Map<String, String> fs = new LinkedHashMap<>();
    for (Tree t : ct.getMembers())
      if (t instanceof VariableTree vt) fs.put(vt.getName().toString(), oneLine(vt.getType() + " " + vt.getName()) + " (L" + cu.getLineMap().getLineNumber(sp.getStartPosition(cu, vt)) + ")");
    List<Map<String, String>> scopes = new ArrayList<>(); scopes.add(fs); scopes.addAll(outer);
    int init = 0;
    for (Tree t : ct.getMembers()) {
      if (t instanceof ClassTree inner) { collect(v, cu, sp, inner, owner, scopes); continue; }
      String key, kind, name; int argc = 0; boolean va = false; String sig;
      if (t instanceof MethodTree mt) {
        kind = mt.getName().contentEquals("<init>") ? "ctor" : "method";
        name = kind.equals("ctor") ? ct.getSimpleName().toString() : mt.getName().toString();
        argc = mt.getParameters().size(); va = !mt.getParameters().isEmpty() && mt.getParameters().get(argc - 1).toString().contains("...");
        StringBuilder ps = new StringBuilder();
        for (VariableTree p : mt.getParameters()) ps.append(ps.length() > 0 ? "," : "").append(erase(p.getType().toString()));
        key = owner + "#" + name + "(" + ps + ")"; sig = key;
      } else if (t instanceof VariableTree vt) {
        kind = "field"; name = vt.getName().toString(); key = owner + "#field " + name; sig = key;
      } else if (t instanceof BlockTree) {
        kind = "init"; name = "init" + init; key = owner + "#" + name + (((BlockTree) t).isStatic() ? " static" : ""); init++; sig = key;
      } else continue;
      int s = (int) cu.getLineMap().getLineNumber(sp.getStartPosition(cu, t)), e = (int) cu.getLineMap().getLineNumber(sp.getEndPosition(cu, t));
      String raw = String.join("\n", v.lines.subList(s - 1, e));
      v.members.put(key, new Member(key, kind, name, argc, va, t, scopes, owner, s, e, t.toString().strip(), raw, sig));
    }
  }

  static String erase(String t) { return t.replaceAll("<.*>", "").replaceAll("\\s+", ""); }
  static String oneLine(String s) { return s.replaceAll("\\s+", " "); }

  // ---------- análise de dependências ----------
  record Inv(String name, int argc, String recv) {}
  static class Deps {
    Map<String, String> fields = new TreeMap<>(); Set<String> external = new TreeSet<>(), types = new TreeSet<>(), modified = new TreeSet<>(), refs = new TreeSet<>();
    List<Inv> invocations = new ArrayList<>();
  }

  static Deps analyze(Member m) {
    Deps d = new Deps();
    Set<String> locals = new HashSet<>();
    Tree body;
    if (m.tree() instanceof MethodTree mt) { for (VariableTree p : mt.getParameters()) locals.add(p.getName().toString()); body = mt.getBody(); }
    else if (m.tree() instanceof VariableTree vt) body = vt.getInitializer();
    else body = m.tree();
    if (body == null) return d;
    Set<String> idents = new TreeSet<>(), thisRefs = new TreeSet<>(), assigned = new TreeSet<>();
    new TreeScanner<Void, Void>() {
      @Override public Void visitModifiers(ModifiersTree t, Void p) { return null; }
      @Override public Void visitVariable(VariableTree t, Void p) { locals.add(t.getName().toString()); return super.visitVariable(t, p); }
      @Override public Void visitMethodInvocation(MethodInvocationTree t, Void p) {
        ExpressionTree sel = t.getMethodSelect();
        if (sel instanceof IdentifierTree id) d.invocations.add(new Inv(id.getName().toString(), t.getArguments().size(), null));
        else if (sel instanceof MemberSelectTree ms) {
          String recv = ms.getExpression().toString();
          d.invocations.add(new Inv(ms.getIdentifier().toString(), t.getArguments().size(), recv));
          if (ms.getExpression() instanceof IdentifierTree rid && MUTATOR.matcher(ms.getIdentifier()).matches()) assigned.add(rid.getName().toString());
          scan(ms.getExpression(), p);
        }
        scan(t.getArguments(), p);
        return null;
      }
      @Override public Void visitMemberSelect(MemberSelectTree t, Void p) {
        if (t.getExpression() instanceof IdentifierTree id && id.getName().contentEquals("this")) { thisRefs.add(t.getIdentifier().toString()); return null; }
        return scan(t.getExpression(), p);
      }
      @Override public Void visitIdentifier(IdentifierTree t, Void p) { idents.add(t.getName().toString()); return null; }
      @Override public Void visitAssignment(AssignmentTree t, Void p) { mark(t.getVariable()); return super.visitAssignment(t, p); }
      @Override public Void visitCompoundAssignment(CompoundAssignmentTree t, Void p) { mark(t.getVariable()); return super.visitCompoundAssignment(t, p); }
      @Override public Void visitUnary(UnaryTree t, Void p) {
        switch (t.getKind()) { case POSTFIX_INCREMENT, POSTFIX_DECREMENT, PREFIX_INCREMENT, PREFIX_DECREMENT -> mark(t.getExpression()); default -> {} }
        return super.visitUnary(t, p);
      }
      void mark(ExpressionTree e) {
        if (e instanceof IdentifierTree id) assigned.add(id.getName().toString());
        else if (e instanceof MemberSelectTree ms) { if (ms.getExpression().toString().equals("this")) assigned.add("this." + ms.getIdentifier()); else assigned.add(ms.toString()); }
        else if (e instanceof ArrayAccessTree aa) mark(aa.getExpression());
      }
    }.scan(body, null);

    Set<String> all = new TreeSet<>(idents); all.addAll(thisRefs);
    for (String n : all) {
      boolean viaThis = thisRefs.contains(n);
      if (locals.contains(n) && !viaThis) continue;
      String decl = null;
      for (Map<String, String> sc : m.fieldScopes()) if (sc.containsKey(n)) { decl = sc.get(n); break; }
      if (decl != null) { d.fields.put(n, decl); d.refs.add(n); }
      else if (PKG_ROOTS.contains(n) || n.equals("this") || n.equals("super")) continue;
      else if (Character.isUpperCase(n.charAt(0))) d.types.add(n);
      else d.external.add(n);
    }
    for (String a : assigned) {
      String base = a.startsWith("this.") ? a.substring(5) : a;
      boolean viaThis = a.startsWith("this.");
      if (locals.contains(base) && !viaThis) continue;
      boolean isField = m.fieldScopes().stream().anyMatch(sc -> sc.containsKey(base));
      if (isField || (!base.contains(".") && !locals.contains(base))) d.modified.add(base);
    }
    return d;
  }

  // ---------- diff por LCS (só linhas alteradas) ----------
  static String lcs(String a, String b) {
    String[] x = a.isEmpty() ? new String[0] : a.split("\n"), y = b.isEmpty() ? new String[0] : b.split("\n");
    int[][] t = new int[x.length + 1][y.length + 1];
    for (int i = x.length - 1; i >= 0; i--) for (int j = y.length - 1; j >= 0; j--)
      t[i][j] = x[i].equals(y[j]) ? t[i + 1][j + 1] + 1 : Math.max(t[i + 1][j], t[i][j + 1]);
    StringBuilder sb = new StringBuilder();
    int i = 0, j = 0;
    while (i < x.length || j < y.length) {
      if (i < x.length && j < y.length && x[i].equals(y[j])) { i++; j++; }
      else if (j < y.length && (i == x.length || t[i][j + 1] >= t[i + 1][j])) sb.append("+ ").append(y[j++]).append("\n");
      else sb.append("- ").append(x[i++]).append("\n");
    }
    return sb.toString();
  }
}
