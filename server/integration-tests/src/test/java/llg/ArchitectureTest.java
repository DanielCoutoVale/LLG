package llg;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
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
