package llg;

import org.junit.jupiter.api.Test;

import com.sun.source.tree.RequiresTree;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SensorialBoundaryTest {
 @Test void productionSourcesAndDependenciesRespectTheBoundary() throws Exception {
  Path server=Path.of("..");
  var descriptors=new HashMap<String,String>();
  var projectNames=new HashMap<String,String>();
  var modules=new HashSet<String>();
  try(var paths=Files.walk(server)) {
   for(Path root:paths.filter(Files::isDirectory)
    .filter(path->path.endsWith(Path.of("src/main/java")) && !path.toString().contains("/build/")).toList()) {
    Path project=root.getParent().getParent().getParent();
    String projectPath=":server:"+server.relativize(project).toString().replace('/',':');
    Path moduleInfo=root.resolve("module-info.java");
    String owner=projectPath;
    if(Files.exists(moduleInfo)) {
     String content=Files.readString(moduleInfo);
     String name=SensorialBoundary.descriptor(content).getName().toString();
     assertNull(descriptors.put(name,content),"Duplicate module "+name);
     projectNames.put(projectPath,name);
     if(projectPath.startsWith(":server:modules:")) modules.add(name);
     if(!projectPath.equals(":server:application")) owner=name;
    }
    try(var sources=Files.walk(root)) {
     for(Path source:sources.filter(path->path.toString().endsWith(".java"))
      .filter(path->!path.getFileName().toString().equals("module-info.java")).toList()) {
      try { SensorialBoundary.checkSource(owner,Files.readString(source)); }
      catch(AssertionError error) { throw new AssertionError(source+": "+error.getMessage(),error); }
     }
    }
   }
  }
  SensorialBoundary.checkDescriptors(descriptors);
  var graph=new HashMap<String,Set<String>>();
  for(var entry:descriptors.entrySet()) {
   for(var directive:SensorialBoundary.descriptor(entry.getValue()).getDirectives()) {
    if(directive instanceof RequiresTree requires) {
     graph.computeIfAbsent(entry.getKey(),ignored->new HashSet<>()).add(requires.getModuleName().toString());
    }
   }
  }
  String dependencies=System.getProperty("llg.projectDependencies");
  assertNotNull(dependencies);
  for(String edge:dependencies.split("\n")) {
   if(edge.isBlank()) continue;
   String[] projects=edge.split(" ",2);
   assertEquals(2,projects.length,"Invalid project dependency: "+edge);
   String from=projectNames.getOrDefault(projects[0],projects[0]);
   String to=projectNames.getOrDefault(projects[1],projects[1]);
   graph.computeIfAbsent(from,ignored->new HashSet<>()).add(to);
  }
  SensorialBoundary.checkGraph(graph,modules);
 }
 @Test void rejectsDirectAndQualifiedWorldAccess() {
  for(String source: Set.of(
   "package llg.activation; import llg.world.State; class A {}",
   "package llg.activation; import static llg.world.State.current; class A {}",
   "package llg.activation; class A { llg.world.State state; }",
   "package llg.activation; class A { Object state = llg.world.State.current(); }",
   "package llg.activation; class A { llg.wor\\u006cd.State state; }")) {
   assertThrows(AssertionError.class,()->SensorialBoundary.checkSource("llg.activation",source));
  }
  assertDoesNotThrow(()->SensorialBoundary.checkSource("llg.activation",
   "package llg.activation; // llg.world.State\n class A { String s = \"llg.world.State\"; }"));
 }

 @Test void rejectsWorldTypesInSensorialAndApplicationApis() {
  for(String source: Set.of(
   "package llg.sensorial; import llg.world.State; public class View { public State get() { return null; } }",
   "package llg.sensorial; import llg.world.State; public class View { public java.util.List<State> values; }",
   "package llg.sensorial; import llg.world.State; public interface View { State get(); }",
   "package llg.sensorial; import llg.world.State; public interface View { State STATE = null; }",
   "package llg.sensorial; public class View extends llg.world.State {}",
   "package llg.sensorial; import llg.world.State; public record View(State state) {}",
   "package llg.application; public class Coordinator { public llg.world.State world; }",
   "package llg.application; class Coordinator { llg.world.State world() { return null; } }")) {
   String owner=source.contains("llg.application") ? ":server:application" : "llg.sensorial";
   assertThrows(AssertionError.class,()->SensorialBoundary.checkSource(owner,source));
  }
  assertDoesNotThrow(()->SensorialBoundary.checkSource("llg.sensorial",
   "package llg.sensorial; import llg.world.State; public class View { private State state; public Object perceive() { return null; } }"));
  assertThrows(AssertionError.class,()->SensorialBoundary.checkSource("llg.sensorial",
   "package llg.world; public class View { public State get() { return null; } }"));
 }

 @Test void allowsSeparatedOrchestrationButRejectsCharacterWorldCoupling() {
  assertDoesNotThrow(()->SensorialBoundary.checkSource(":server:application",
   "package llg.application; import llg.world.State; import llg.sensorial.View; class Simulation { private State state; private View view; }"));
  assertThrows(AssertionError.class,()->SensorialBoundary.checkSource(":server:application",
   "package llg.application; import llg.world.State; import llg.decision.Decision; class Coordinator { State world; Decision decision; }"));
  assertDoesNotThrow(()->SensorialBoundary.checkSource(":server:application",
   "package llg.application; import llg.sensorial.View; import llg.decision.Decision; class Coordinator { View view; Decision decision; }"));
 }

 @Test void rejectsDependencyPathsAroundSensorialIncludingGradleHelpers() {
  var graph=Map.of(
   "llg.activation",Set.of(":server:helper"),
   ":server:helper",Set.of("llg.world"),
   "llg.sensorial",Set.of("llg.world"));
  assertThrows(AssertionError.class,()->SensorialBoundary.checkGraph(graph,Set.of("llg.activation","llg.sensorial")));
  assertDoesNotThrow(()->SensorialBoundary.checkGraph(Map.of(
   "llg.activation",Set.of("llg.sensorial"),
   "llg.sensorial",Set.of("llg.world"),
   ":server:application",Set.of("llg.world","llg.sensorial")),Set.of("llg.activation","llg.sensorial")));
 }

 @Test void rejectsTransitiveWorldExposureAndParsesDescriptorSyntax() {
  assertThrows(AssertionError.class,()->SensorialBoundary.checkDescriptors(Map.of(
   "llg.activation","module llg.activation { requires llg.world; }")));
  var descriptors=Map.of(
   "llg.sensorial","module llg.sensorial { requires static transitive llg.wor\\u006cd; }",
   "llg.activation","module llg.activation { requires llg.sensorial; }");
  assertThrows(AssertionError.class,()->SensorialBoundary.checkDescriptors(descriptors));
  assertDoesNotThrow(()->SensorialBoundary.checkDescriptors(Map.of(
   "llg.sensorial","module llg.sensorial { /* requires transitive llg.world; */ requires llg.world; }",
   "llg.activation","module llg.activation { requires llg.sensorial; }")));
 }
}
