package llg;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;
class ArchitectureTest {
 private static final Map<String, String> BASE_MODULES = Map.of(
  "m04-interpersonal-base", "llg.interpersonal.base",
  "m05-textual-base", "llg.textual.base",
  "m06-experiential-base", "llg.experiential.base",
  "m07-logical-base", "llg.logical.base"
 );
 private static final Pattern REQUIRES = Pattern.compile("\\brequires\\s+(?:(?:static|transitive)\\s+)*([\\w.]+)\\s*;");
 private static final Pattern TRANSITIVE_WORLD = Pattern.compile("\\brequires\\s+(?:(?:static|transitive)\\s+)*transitive\\s+llg\\.world\\s*;");
 private static final Pattern MODULE_NAME = Pattern.compile("\\bmodule\\s+([\\w.]+)\\s*\\{");
 private static final Pattern WORLD_IMPORT = Pattern.compile("\\bimport\\s+(?:static\\s+)?llg\\.world(?:\\.[\\w*]+)*\\s*;");

 private static void assertWorldAccessUsesSensorialBoundary(String moduleName, String descriptor, String source) {
  var requires=REQUIRES.matcher(descriptor);
  while(requires.find()) {
   if(requires.group(1).equals("llg.world") && !moduleName.equals("llg.sensorial")) {
    fail(moduleName+" must access llg.world only through llg.sensorial");
   }
  }
  if(TRANSITIVE_WORLD.matcher(descriptor).find()) {
   fail(moduleName+" must not expose llg.world transitively");
  }
  if(!moduleName.equals("llg.sensorial") && WORLD_IMPORT.matcher(source).find()) {
   fail(moduleName+" must not import llg.world directly");
  }
 }

 private static void assertNoCrossBaseDependencies(Map<String, String> descriptors) {
  Set<String> baseModuleNames=Set.copyOf(BASE_MODULES.values());
  for(var entry:descriptors.entrySet()) {
   var requires=REQUIRES.matcher(entry.getValue());
   while(requires.find()) {
    String requiredModule=requires.group(1);
    if(baseModuleNames.contains(requiredModule) && !entry.getKey().equals(requiredModule)) {
     fail(entry.getKey()+" must not require another base module: "+requiredModule);
    }
   }
  }
 }

 private static Set<String> reachable(String start, Map<String, Set<String>> graph) {
  var seen=new HashSet<String>();
  var pending=new ArrayDeque<String>(graph.getOrDefault(start,Set.of()));
  while(!pending.isEmpty()) {
   String node=pending.removeFirst();
   if(seen.add(node)) pending.addAll(graph.getOrDefault(node,Set.of()));
  }
  return seen;
 }

 private static void assertComputationalIsolation(Map<String, Set<String>> graph, Set<String> modules) {
  Set<String> bases=Set.copyOf(BASE_MODULES.values());
  for(String base:bases) {
   for(String dependency:reachable(base,graph)) {
    if(bases.contains(dependency) && !base.equals(dependency)) {
     fail(base+" must not depend on another base module: "+dependency);
    }
   }
  }
  var owners=new HashMap<String, String>();
  for(String module:modules) {
   for(String dependency:reachable(module,graph)) {
    if(dependency.startsWith(":")) {
     String owner=owners.putIfAbsent(dependency,module);
     if(owner!=null && !owner.equals(module)) {
      fail("Project "+dependency+" is shared by modules "+owner+" and "+module);
     }
    }
   }
  }
 }

 private static Map<String, Set<String>> dependencyGraph(
  Map<String, String> descriptors, Map<String, String> namesByProject, String dependencies
 ) {
  var graph=new HashMap<String, Set<String>>();
  for(var entry:descriptors.entrySet()) {
   var requires=REQUIRES.matcher(entry.getValue().replaceAll("(?s)/\\*.*?\\*/|//[^\\r\\n]*",""));
   while(requires.find()) graph.computeIfAbsent(entry.getKey(),ignored->new HashSet<>()).add(requires.group(1));
  }
  for(String edge:dependencies.split("\n")) {
   if(edge.isBlank()) continue;
   String[] projects=edge.split(" ",2);
   assertEquals(2,projects.length,"Invalid project dependency: "+edge);
   String from=namesByProject.getOrDefault(projects[0],projects[0]);
   String to=namesByProject.getOrDefault(projects[1],projects[1]);
   graph.computeIfAbsent(from,ignored->new HashSet<>()).add(to);
  }
  return graph;
 }

 @Test void computationalDependenciesAreIsolated() throws Exception {
  var descriptors=new HashMap<String, String>();
  var namesByProject=new HashMap<String, String>();
  try(var paths=Files.list(Path.of("../modules"))) {
   for(var module:paths.filter(Files::isDirectory).toList()) {
    String descriptor=Files.readString(module.resolve("src/main/java/module-info.java"));
    var moduleName=MODULE_NAME.matcher(descriptor);
    assertTrue(moduleName.find(),module.toString());
    String name=moduleName.group(1);
    namesByProject.put(":server:modules:"+module.getFileName(),name);
    descriptors.put(name,descriptor);
   }
  }
  String dependencies=System.getProperty("llg.projectDependencies");
  assertNotNull(dependencies,"Gradle project dependency graph must be supplied to the test");
  var graph=dependencyGraph(descriptors,namesByProject,dependencies);
  assertComputationalIsolation(graph,Set.copyOf(namesByProject.values()));
 }

 @Test void allModulesInitiallyIsolated() throws Exception {
  Path modules=Path.of("../modules");
  try(var paths=Files.list(modules)) {
   var dirs=paths.filter(Files::isDirectory).toList();
   assertEquals(22,dirs.size());
   for(var dir:dirs) assertTrue(Files.exists(dir.resolve("src/main/java/module-info.java")));
  }
  try(var paths=Files.walk(Path.of(".."))) {
   assertEquals(22,paths.filter(path -> path.getFileName().toString().equals("module-info.java")).count());
  }
 }

 @Test void baseModulesDoNotDependOnEachOther() throws Exception {
  var descriptors=new java.util.HashMap<String, String>();
  for(var entry:BASE_MODULES.entrySet()) {
   descriptors.put(entry.getValue(),Files.readString(Path.of("../modules",entry.getKey(),"src/main/java/module-info.java")));
  }
  assertNoCrossBaseDependencies(descriptors);
 }

 @Test void forbiddenCrossBaseDependencyIsRejected() {
  var descriptors=Map.of(
   "llg.interpersonal.base","module llg.interpersonal.base { requires llg.textual.base; }",
   "llg.textual.base","module llg.textual.base { }"
  );
  assertThrows(AssertionError.class,()->assertNoCrossBaseDependencies(descriptors));
 }

 @Test void indirectCrossBaseDependenciesAreRejected() {
  var graph=Map.of(
   "llg.interpersonal.base",Set.of("llg.language"),
   "llg.language",Set.of("llg.textual.base"),
   "llg.textual.base",Set.<String>of()
  );
  assertThrows(AssertionError.class,()->assertComputationalIsolation(graph,Set.of()));
 }

 @Test void mixedGradleAndJpmsDependenciesAreRejected() {
  var descriptors=Map.of(
   "llg.interpersonal.base","module llg.interpersonal.base { requires static transitive llg.language; }",
   "llg.language","module llg.language { /* requires llg.logical.base; */ }"
  );
  var projects=Map.of(":server:language","llg.language",":server:textual","llg.textual.base");
  var graph=dependencyGraph(descriptors,projects,":server:language :server:helper\n:server:helper :server:textual");
  assertFalse(graph.get("llg.language").contains("llg.logical.base"));
  assertThrows(AssertionError.class,()->assertComputationalIsolation(graph,Set.of()));
 }

 @Test void sharedMechanismProjectsAreRejectedEvenThroughAnIntermediateProject() {
  var graph=Map.of(
   "llg.language",Set.of(":server:helper"),
   "llg.culture",Set.of(":server:shared"),
   ":server:helper",Set.of(":server:shared")
  );
  assertThrows(AssertionError.class,()->assertComputationalIsolation(graph,Set.of("llg.language","llg.culture")));
 }

 @Test void independentProjectsAndResourceReferencesRemainAllowed() {
  var graph=Map.of(
   "llg.interpersonal.base",Set.of("llg.language"),
   "llg.textual.base",Set.of(":server:textual-helper"),
   "llg.language",Set.<String>of()
  );
  assertDoesNotThrow(()->assertComputationalIsolation(graph,Set.of(
   "llg.interpersonal.base","llg.textual.base","llg.language")));
  assertDoesNotThrow(()->assertNoCrossBaseDependencies(Map.of(
   "llg.interpersonal.base","module llg.interpersonal.base { } // resource refers to llg.textual.base")));
 }

 @Test void cyclesWithoutCrossBaseDependenciesAreAllowed() {
  var graph=Map.of(
   "llg.interpersonal.base",Set.of("llg.language"),
   "llg.language",Set.of("llg.interpersonal.base")
  );
  assertDoesNotThrow(()->assertComputationalIsolation(graph,Set.of("llg.interpersonal.base","llg.language")));
 }

 @Test void worldAccessIsRestrictedToTheSensorialBoundary() throws Exception {
  try(var paths=Files.list(Path.of("../modules"))) {
   for(var module:paths.filter(Files::isDirectory).toList()) {
    String descriptor=Files.readString(module.resolve("src/main/java/module-info.java"));
    var moduleNameMatcher=MODULE_NAME.matcher(descriptor);
    assertTrue(moduleNameMatcher.find(),module.toString());
    String moduleName=moduleNameMatcher.group(1);
    var source=new StringBuilder();
    try(var files=Files.walk(module.resolve("src/main/java"))) {
     for(var file:files.filter(path -> path.toString().endsWith(".java")).toList()) {
      source.append(Files.readString(file)).append('\n');
     }
    }
    assertWorldAccessUsesSensorialBoundary(moduleName,descriptor,source.toString());
   }
  }
 }

 @Test void worldAccessBoundaryRejectsDirectImportsAndTransitiveExposure() {
  assertDoesNotThrow(()->assertWorldAccessUsesSensorialBoundary(
   "llg.sensorial","module llg.sensorial { requires llg.world; }",""));
  assertThrows(AssertionError.class,()->assertWorldAccessUsesSensorialBoundary(
   "llg.activation","module llg.activation { requires llg.world; }",""));
  assertThrows(AssertionError.class,()->assertWorldAccessUsesSensorialBoundary(
   "llg.activation","module llg.activation { }","import llg.world.internal.State;"));
  assertThrows(AssertionError.class,()->assertWorldAccessUsesSensorialBoundary(
   "llg.sensorial","module llg.sensorial { requires transitive llg.world; }",""));
 }

 @Test void modulesUseDescriptiveNamesAndPackageRoots() throws Exception {
  var names=Map.ofEntries(
   Map.entry("m01-world", "llg.world"),
   Map.entry("m02-sensorial", "llg.sensorial"),
   Map.entry("m03-discourse", "llg.discourse"),
   Map.entry("m04-interpersonal-base", "llg.interpersonal.base"),
   Map.entry("m05-textual-base", "llg.textual.base"),
   Map.entry("m06-experiential-base", "llg.experiential.base"),
   Map.entry("m07-logical-base", "llg.logical.base"),
   Map.entry("m08-culture", "llg.culture"),
   Map.entry("m09-language", "llg.language"),
   Map.entry("m10-knowledge", "llg.knowledge"),
   Map.entry("m11-activation", "llg.activation"),
   Map.entry("m12-combination", "llg.combination"),
   Map.entry("m13-interpersonal-reasoning", "llg.interpersonal.reasoning"),
   Map.entry("m14-textual-reasoning", "llg.textual.reasoning"),
   Map.entry("m15-experiential-reasoning", "llg.experiential.reasoning"),
   Map.entry("m16-logical-reasoning", "llg.logical.reasoning"),
   Map.entry("m17-compatibilisation", "llg.compatibilisation"),
   Map.entry("m18-actualisation", "llg.actualisation"),
   Map.entry("m19-contextual-evidence", "llg.contextual.evidence"),
   Map.entry("m20-decision", "llg.decision"),
   Map.entry("m21-praxis", "llg.praxis"),
   Map.entry("m22-historical-transformation", "llg.historical.transformation")
  );
  for(var entry:names.entrySet()) {
   Path source=Path.of("../modules",entry.getKey(),"src/main/java");
   String name=entry.getValue();
   String descriptor=Files.readString(source.resolve("module-info.java"));
   assertTrue(descriptor.matches("(?s).*\\bmodule\\s+"+java.util.regex.Pattern.quote(name)+"\\s*\\{.*"),entry.getKey());
   Path packageInfo=source.resolve(name.replace('.','/')).resolve("package-info.java");
   assertTrue(Files.readString(packageInfo).matches("(?s).*\\bpackage\\s+"+java.util.regex.Pattern.quote(name)+"\\s*;.*"),entry.getKey());
  }
 }
}
