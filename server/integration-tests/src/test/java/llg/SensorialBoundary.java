package llg;

import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreeScanner;

import javax.lang.model.element.Modifier;
import javax.tools.*;
import java.net.URI;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

final class SensorialBoundary {
 private static final String WORLD="llg.world";
 private static final String SENSORIAL="llg.sensorial";
 private static final String APPLICATION=":server:application";
 private static final Set<String> CHARACTER_PACKAGES=Set.of(
  "llg.discourse", "llg.interpersonal.base", "llg.textual.base", "llg.experiential.base",
  "llg.logical.base", "llg.culture", "llg.language", "llg.knowledge", "llg.activation",
  "llg.combination", "llg.interpersonal.reasoning", "llg.textual.reasoning",
  "llg.experiential.reasoning", "llg.logical.reasoning", "llg.compatibilisation",
  "llg.actualisation", "llg.contextual.evidence", "llg.decision", "llg.praxis",
  "llg.historical.transformation");

 private SensorialBoundary() {}

 private static CompilationUnitTree parse(String source, String filename) {
  var compiler=ToolProvider.getSystemJavaCompiler();
  assertNotNull(compiler,"A JDK is required for architecture checks");
  var diagnostics=new DiagnosticCollector<JavaFileObject>();
  var file=new SimpleJavaFileObject(URI.create("string:///"+filename),JavaFileObject.Kind.SOURCE) {
   @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return source; }
  };
  var task=(JavacTask)compiler.getTask(null,null,diagnostics,List.of("-proc:none"),null,List.of(file));
  try {
   var unit=task.parse().iterator().next();
   assertTrue(diagnostics.getDiagnostics().stream().noneMatch(d->d.getKind()==Diagnostic.Kind.ERROR),
    ()->"Cannot parse "+filename+": "+diagnostics.getDiagnostics());
   return unit;
  } catch(java.io.IOException e) {
   throw new AssertionError("Cannot parse "+filename,e);
  }
 }

 private static boolean under(String name, String prefix) {
  return name.equals(prefix) || name.startsWith(prefix+".");
 }

 static ModuleTree descriptor(String source) {
  var module=parse(source,"module-info.java").getModule();
  assertNotNull(module,"Missing module declaration");
  return module;
 }

 static void checkDescriptors(Map<String,String> descriptors) {
  for(var entry:descriptors.entrySet()) {
   var module=descriptor(entry.getValue());
   assertEquals(entry.getKey(),module.getName().toString());
   for(var directive:module.getDirectives()) {
    if(directive instanceof RequiresTree requires && requires.getModuleName().toString().equals(WORLD)) {
     assertTrue(entry.getKey().equals(SENSORIAL) || entry.getKey().equals("llg.application"),
      "Only M02 and simulation orchestration may require M01");
     assertFalse(requires.isTransitive(),"M02 must not expose M01 transitively");
    }
   }
  }
 }

 static void checkGraph(Map<String,Set<String>> graph, Set<String> modules) {
  for(String module:modules) {
   if(module.equals(WORLD) || module.equals(SENSORIAL)) continue;
   var seen=new HashSet<String>();
   var pending=new ArrayDeque<String>(graph.getOrDefault(module,Set.of()));
   while(!pending.isEmpty()) {
    String node=pending.removeFirst();
    if(node.equals(SENSORIAL) || !seen.add(node)) continue;
    assertNotEquals(WORLD,node,module+" reaches M01 without passing through M02");
    pending.addAll(graph.getOrDefault(node,Set.of()));
   }
  }
 }

 static void checkSource(String owner, String source) {
  var unit=parse(source,"Source.java");
  String packageName=unit.getPackageName()==null ? "" : unit.getPackageName().toString();
  if(owner.startsWith("llg.") || owner.equals(APPLICATION)) {
   String root=owner.equals(APPLICATION) ? "llg.application" : owner;
   assertTrue(under(packageName,root),owner+" source must remain in its own package root");
  } else {
   assertFalse(under(packageName,WORLD),"Only M01 may declare world packages");
  }
  var worldNames=new HashSet<String>();
  boolean[] world={false}, character={false};
  for(var imp:unit.getImports()) {
   String name=imp.getQualifiedIdentifier().toString();
   if(under(name,WORLD)) {
    world[0]=true;
    assertFalse(name.endsWith(".*") && (owner.equals(SENSORIAL) || owner.equals(APPLICATION)),
     "Use explicit world imports so exposed types can be checked");
    worldNames.add(name.substring(name.lastIndexOf('.')+1));
   }
   if(CHARACTER_PACKAGES.stream().anyMatch(prefix->under(name,prefix))) character[0]=true;
  }
  new TreeScanner<Void,Void>() {
   @Override public Void visitMemberSelect(MemberSelectTree tree, Void unused) {
    String name=tree.toString();
    if(under(name,WORLD)) world[0]=true;
    if(CHARACTER_PACKAGES.stream().anyMatch(prefix->under(name,prefix))) character[0]=true;
    return super.visitMemberSelect(tree,unused);
   }
  }.scan(unit.getTypeDecls(),null);
  if(!owner.equals(WORLD) && !owner.equals(SENSORIAL) && !owner.equals(APPLICATION)) {
   assertFalse(world[0],owner+" must not refer to M01 directly");
  }
  if(owner.equals(APPLICATION)) {
   assertFalse(world[0] && character[0],"Application world orchestration must be separate from character coordination");
  }
  if(owner.equals(SENSORIAL) || owner.equals(APPLICATION)) {
   var signatureScanner=new TreeScanner<Void,Void>() {
    @Override public Void visitIdentifier(IdentifierTree tree, Void unused) {
     assertFalse(worldNames.contains(tree.getName().toString()),owner+" exposes an M01 type: "+tree);
     return super.visitIdentifier(tree,unused);
    }
    @Override public Void visitMemberSelect(MemberSelectTree tree, Void unused) {
     assertFalse(under(tree.toString(),WORLD),owner+" exposes an M01 type: "+tree);
     return super.visitMemberSelect(tree,unused);
    }
   };
   new TreeScanner<Void,Void>() {
    private boolean inInterface;
    private void signature(Tree tree) { if(tree!=null) signatureScanner.scan(tree,null); }
    private void signatures(Iterable<? extends Tree> trees) { trees.forEach(this::signature); }
    private boolean exposed(ModifiersTree modifiers) {
     return modifiers.getFlags().contains(Modifier.PUBLIC) || modifiers.getFlags().contains(Modifier.PROTECTED)
      || (inInterface && !modifiers.getFlags().contains(Modifier.PRIVATE))
      || (owner.equals(APPLICATION) && !modifiers.getFlags().contains(Modifier.PRIVATE));
    }
    @Override public Void visitClass(ClassTree tree, Void unused) {
     if(exposed(tree.getModifiers())) {
      signature(tree.getModifiers()); signatures(tree.getTypeParameters()); signature(tree.getExtendsClause());
      signatures(tree.getImplementsClause()); signatures(tree.getPermitsClause());
      if(tree.getKind()==Tree.Kind.RECORD) {
       for(Tree member:tree.getMembers()) {
        if(member instanceof VariableTree variable && !variable.getModifiers().getFlags().contains(Modifier.STATIC)) signature(variable.getType());
       }
      }
     }
     boolean previous=inInterface;
     inInterface=tree.getKind()==Tree.Kind.INTERFACE || tree.getKind()==Tree.Kind.ANNOTATION_TYPE;
     try { return super.visitClass(tree,unused); }
     finally { inInterface=previous; }
    }
    @Override public Void visitMethod(MethodTree tree, Void unused) {
     if(exposed(tree.getModifiers())) {
      signature(tree.getModifiers()); signature(tree.getReturnType()); signatures(tree.getTypeParameters());
      signatures(tree.getParameters()); signature(tree.getReceiverParameter()); signatures(tree.getThrows());
      signature(tree.getDefaultValue());
     }
     return super.visitMethod(tree,unused);
    }
    @Override public Void visitVariable(VariableTree tree, Void unused) {
     if(exposed(tree.getModifiers())) { signature(tree.getModifiers()); signature(tree.getType()); }
     return super.visitVariable(tree,unused);
    }
   }.scan(unit.getTypeDecls(),null);
  }
 }
}
